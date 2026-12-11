package dev.couvrefeu.system

import dev.couvrefeu.data.prefs.SettingsStore
import dev.couvrefeu.data.repository.JournalRepository
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.data.repository.ScheduleRepository
import dev.couvrefeu.domain.BlockEffect
import dev.couvrefeu.domain.BlockEvent
import dev.couvrefeu.domain.BlockState
import dev.couvrefeu.domain.BlockStateMachine
import dev.couvrefeu.domain.ClockSource
import dev.couvrefeu.domain.EmergencyPinVerifier
import dev.couvrefeu.domain.LockoutPolicy
import dev.couvrefeu.domain.Occurrence
import dev.couvrefeu.domain.ScheduleCalculator
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.Deadline
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.system.alarm.AlarmScheduler
import dev.couvrefeu.system.enforce.EnforcerFactory
import dev.couvrefeu.system.notify.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PinCheck {
    data object Accepted : PinCheck

    data class Rejected(val lockoutMs: Long) : PinCheck

    data class LockedOut(val remainingMs: Long) : PinCheck

    data object NoPin : PinCheck
}

/**
 * Chef d'orchestre : traduit les événements système en [BlockEvent], fait tourner la
 * [BlockStateMachine] et exécute les effets (persistance, alarmes, enforcers, journal).
 */
@Suppress("LongParameterList", "TooManyFunctions")
class BlockCoordinator(
    private val schedules: () -> ScheduleRepository,
    private val journal: () -> JournalRepository,
    private val settings: SettingsStore,
    private val alarms: AlarmScheduler,
    private val notifier: Notifier,
    private val enforcers: EnforcerFactory,
    private val clock: ClockSource,
    private val device: DeviceState,
    private val pinVerifier: EmergencyPinVerifier
) {
    private val mutex = Mutex()

    val activeBlock: Flow<ActiveBlock?> = settings.settings.map { it.activeBlock }.distinctUntilChanged()

    fun remainingMs(block: ActiveBlock): Long = block.deadline.remainingMs(clock.snapshot())

    suspend fun rescheduleAll() = mutex.withLock { rescheduleLocked() }

    suspend fun onStartAlarm(scheduleId: Long) = mutex.withLock {
        val schedule = schedules().get(scheduleId)
        val occurrence = schedule?.let { ScheduleCalculator.activeOccurrence(it, clock.nowZoned()) }
        if (occurrence == null) rescheduleLocked() else startLocked(occurrence)
    }

    suspend fun onWarningAlarm(scheduleId: Long) = mutex.withLock {
        val now = clock.nowZoned()
        val schedule = schedules().get(scheduleId) ?: return@withLock
        val next = ScheduleCalculator.nextOccurrence(schedule, now) ?: return@withLock
        val warningMs = settings.current().warningMinutes * MINUTE_MS
        if (next.startMs - now.toInstant().toEpochMilli() > warningMs + WARNING_TOLERANCE_MS) return@withLock
        val allowSkip = ScheduleCalculator.canModify(schedule, now)
        val transition = BlockStateMachine.reduce(currentState(), BlockEvent.WarningDue(next.startMs, !allowSkip))
        if (BlockEffect.ShowWarning in transition.effects) notifier.showWarning(scheduleId, next.startMs, allowSkip)
    }

    /** Report de la prochaine occurrence (F-31), refusé pour une plage stricte à moins de 30 min (F-32). */
    suspend fun skipNext(scheduleId: Long): SaveResult = mutex.withLock {
        if (currentState() is BlockState.Blocking) return@withLock SaveResult.Locked
        val now = clock.nowZoned()
        val schedule = schedules().get(scheduleId) ?: return@withLock SaveResult.Invalid(emptyList())
        val next = ScheduleCalculator.nextOccurrence(schedule, now)
        val warning = BlockState.Warning(next?.startMs ?: 0, ScheduleCalculator.canModify(schedule, now))
        val transition = BlockStateMachine.reduce(warning, BlockEvent.CancelRequested)
        if (transition.effects.isEmpty()) return@withLock SaveResult.Locked
        val result = schedules().skipNext(scheduleId, now)
        if (result is SaveResult.Saved) {
            notifier.cancelWarning(scheduleId)
            execute(transition.effects, null)
        }
        result
    }

    suspend fun onScreenOn(userPresent: Boolean) = mutex.withLock {
        val block = settings.current().activeBlock ?: return@withLock
        val remaining = remainingMs(block)
        dispatch(if (remaining > 0) BlockEvent.ScreenOn(userPresent) else BlockEvent.Tick(0))
    }

    suspend fun checkExpiry() = mutex.withLock {
        val block = settings.current().activeBlock ?: return@withLock
        dispatch(BlockEvent.Tick(remainingMs(block)))
    }

    suspend fun onTimeChanged() = mutex.withLock { dispatch(BlockEvent.TimeChanged) }

    suspend fun onAdminDisabled() = mutex.withLock { dispatch(BlockEvent.AdminDisabled) }

    /**
     * Redémarrage (F-15, M02). Au démarrage verrouillé, seul le stockage device-protected est lisible :
     * on relance l'application du blocage sans toucher au journal ni aux plages.
     */
    suspend fun onBoot(lockedBoot: Boolean) = mutex.withLock {
        val now = clock.snapshot()
        val block = settings.current().activeBlock
        if (block != null) {
            val remaining = block.deadline.remainingMs(now)
            val rebased = if (block.deadline.isSameBoot(
                    now
                )
            ) {
                block
            } else {
                block.copy(deadline = Deadline.startingAt(now, remaining))
            }
            if (remaining > 0) settings.setActiveBlock(rebased)
            if (lockedBoot) {
                if (remaining > 0) enforcers.forMode(rebased.mode, afterReboot = true).start(rebased)
            } else {
                dispatch(BlockEvent.Rebooted(remaining), afterReboot = true)
            }
        } else if (!lockedBoot) {
            // Téléphone éteint à l'heure de début : la plage en cours démarre au rallumage
            val current = schedules().all().firstNotNullOfOrNull {
                ScheduleCalculator.activeOccurrence(it, clock.nowZoned())
            }
            if (current != null) startLocked(current)
        }
        if (!lockedBoot) rescheduleLocked()
    }

    /** Mise à jour de l'app : le service a été tué, on réapplique le blocage sans le journaliser. */
    suspend fun onPackageReplaced() = mutex.withLock {
        settings.current().activeBlock?.let { block ->
            if (remainingMs(block) > 0) enforcers.forMode(block.mode).start(block)
        }
        rescheduleLocked()
    }

    /** Vérifie le code de secours avec limitation des essais (M08). */
    suspend fun checkPin(pin: CharArray): PinCheck = mutex.withLock { checkPinLocked(pin) }

    /** Sortie d'urgence (F-21) : code valide → levée du blocage, journalisée. */
    suspend fun emergencyRelease(pin: CharArray): PinCheck = mutex.withLock {
        val result = checkPinLocked(pin)
        if (result == PinCheck.Accepted) dispatch(BlockEvent.EmergencyCodeAccepted)
        result
    }

    private suspend fun checkPinLocked(pin: CharArray): PinCheck {
        val s = settings.current()
        val stored = s.pin ?: return PinCheck.NoPin
        val now = clock.snapshot()
        val lockedFor = s.lockout?.remainingMs(now) ?: 0
        if (lockedFor > 0) return PinCheck.LockedOut(lockedFor)
        val ok = withContext(Dispatchers.Default) { pinVerifier.verify(pin, stored) }
        pin.fill('\u0000')
        return if (ok) {
            settings.resetFailures()
            PinCheck.Accepted
        } else {
            val failures = s.failedAttempts + 1
            val delay = LockoutPolicy.delayAfter(failures)
            settings.recordFailure(failures, if (delay > 0) Deadline.startingAt(now, delay) else null)
            PinCheck.Rejected(delay)
        }
    }

    private suspend fun currentState(): BlockState =
        settings.current().activeBlock?.let { BlockState.Blocking(it) } ?: BlockState.Idle

    private suspend fun startLocked(occurrence: Occurrence) {
        val now = clock.snapshot()
        val remaining = (occurrence.endMs - now.wallMs).coerceIn(0, Schedule.MAX_DURATION_MINUTES * MINUTE_MS)
        if (remaining == 0L) return
        val block = ActiveBlock(
            scheduleId = occurrence.schedule.id,
            startWall = now.wallMs,
            deadline = Deadline.startingAt(now, remaining),
            mode = settings.current().mode
        )
        if (occurrence.schedule.isOneShot) schedules().disableAfterRun(occurrence.schedule.id)
        dispatch(BlockEvent.StartDue(block))
    }

    private suspend fun dispatch(event: BlockEvent, afterReboot: Boolean = false) {
        val previous = settings.current().activeBlock
        val state = previous?.let { BlockState.Blocking(it) } ?: BlockState.Idle
        execute(BlockStateMachine.reduce(state, event).effects, previous, afterReboot)
    }

    private suspend fun execute(effects: List<BlockEffect>, previous: ActiveBlock?, afterReboot: Boolean = false) {
        effects.forEach { effect ->
            when (effect) {
                is BlockEffect.Enforce -> enforce(effect.block, afterReboot)
                is BlockEffect.Relock -> previous?.let {
                    enforcers.forMode(it.mode, afterReboot = true).onScreenOn(effect.userPresent)
                }
                is BlockEffect.Release -> {
                    settings.setActiveBlock(null)
                    alarms.cancelEnd()
                    previous?.let { enforcers.forMode(it.mode, afterReboot = true).stop(effect.reason) }
                }
                is BlockEffect.Log -> log(effect, previous)
                BlockEffect.RescheduleAll -> if (device.isUserUnlocked()) rescheduleLocked()
                BlockEffect.ShowWarning -> Unit // géré par onWarningAlarm, qui connaît la plage
            }
        }
    }

    private suspend fun enforce(block: ActiveBlock, afterReboot: Boolean) {
        settings.setActiveBlock(block)
        notifier.cancelWarning(block.scheduleId)
        alarms.scheduleEnd(block.deadline.endElapsed)
        enforcers.forMode(block.mode, afterReboot).start(block)
    }

    private suspend fun log(effect: BlockEffect.Log, previous: ActiveBlock?) {
        // Le journal (Room) est en stockage credential-encrypted : illisible avant le premier déverrouillage
        if (!device.isUserUnlocked()) return
        val nowWall = clock.snapshot().wallMs
        val minutes = if (effect.type == EventType.BLOCK_ENDED || effect.type == EventType.EMERGENCY_EXIT) {
            previous?.let { ((nowWall - it.startWall) / MINUTE_MS).toInt().coerceIn(0, Schedule.MAX_DURATION_MINUTES) }
        } else {
            null
        }
        journal().log(effect.type, nowWall, effect.detail, minutes)
    }

    private suspend fun rescheduleLocked() {
        val now = clock.nowZoned()
        val nowMs = now.toInstant().toEpochMilli()
        val s = settings.current()
        val all = schedules().all()
        all.forEach { schedule ->
            alarms.cancel(schedule.id)
            val next = ScheduleCalculator.nextOccurrence(schedule, now) ?: return@forEach
            alarms.scheduleStart(schedule.id, next.startMs)
            val warnAt = next.startMs - s.warningMinutes * MINUTE_MS
            if (s.warningMinutes > 0 && warnAt > nowMs) alarms.scheduleWarning(schedule.id, warnAt)
        }
        val block = s.activeBlock
        if (block != null && block.deadline.isSameBoot(clock.snapshot())) {
            alarms.scheduleEnd(block.deadline.endElapsed)
        } else if (block == null) {
            alarms.cancelEnd()
        }
    }

    /** Suppression d'une plage : ses alarmes disparaissent aussi. */
    fun cancelAlarms(scheduleId: Long) {
        alarms.cancel(scheduleId)
        notifier.cancelWarning(scheduleId)
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val WARNING_TOLERANCE_MS = 2 * MINUTE_MS
    }
}
