package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.ReleaseReason

/** États du blocage (§4 du cahier technique). */
sealed interface BlockState {
    data object Idle : BlockState

    data class Armed(val nextStartWall: Long) : BlockState

    data class Warning(val startWall: Long, val cancellable: Boolean) : BlockState

    data class Blocking(val block: ActiveBlock) : BlockState

    data class Released(val reason: ReleaseReason) : BlockState
}

sealed interface BlockEvent {
    /** Les alarmes ont été (re)posées ; null = aucune plage active. */
    data class Armed(val nextStartWall: Long?) : BlockEvent

    data class WarningDue(val startWall: Long, val strict: Boolean) : BlockEvent

    data object CancelRequested : BlockEvent

    data class StartDue(val block: ActiveBlock) : BlockEvent

    /** Écran rallumé ; [userPresent] = l'utilisateur vient de passer l'écran de verrouillage. */
    data class ScreenOn(val userPresent: Boolean) : BlockEvent

    data class Rebooted(val remainingMs: Long) : BlockEvent

    data class Tick(val remainingMs: Long) : BlockEvent

    data object EmergencyCodeAccepted : BlockEvent

    data object TimeChanged : BlockEvent

    data object AdminDisabled : BlockEvent
}

/** Actions que l'intégration système doit exécuter. */
sealed interface BlockEffect {
    data class Enforce(val block: ActiveBlock) : BlockEffect

    data class Relock(val userPresent: Boolean) : BlockEffect

    data class Release(val reason: ReleaseReason) : BlockEffect

    data class Log(val type: EventType, val detail: String? = null) : BlockEffect

    data object ShowWarning : BlockEffect

    data object RescheduleAll : BlockEffect
}

data class Transition(val state: BlockState, val effects: List<BlockEffect> = emptyList())

/**
 * Machine à états pure : aucune dépendance Android, entièrement testable.
 * L'intégration système (BlockCoordinator) exécute les effets retournés.
 */
object BlockStateMachine {
    fun reduce(state: BlockState, event: BlockEvent): Transition = when (state) {
        is BlockState.Blocking -> reduceBlocking(state, event)
        else -> reduceNotBlocking(state, event)
    }

    private fun reduceBlocking(state: BlockState.Blocking, event: BlockEvent): Transition = when (event) {
        // Une seule plage à la fois : un nouveau déclenchement pendant un blocage est ignoré
        is BlockEvent.StartDue -> Transition(state)
        is BlockEvent.ScreenOn -> Transition(state, listOf(BlockEffect.Relock(event.userPresent)))
        is BlockEvent.Tick ->
            if (event.remainingMs > 0) Transition(state) else release(ReleaseReason.EXPIRED, EventType.BLOCK_ENDED)
        is BlockEvent.Rebooted ->
            if (event.remainingMs > 0) {
                Transition(
                    state,
                    listOf(BlockEffect.Log(EventType.REBOOT_RESUME), BlockEffect.Enforce(state.block))
                )
            } else {
                release(ReleaseReason.EXPIRED, EventType.BLOCK_ENDED)
            }
        BlockEvent.EmergencyCodeAccepted -> release(ReleaseReason.EMERGENCY_CODE, EventType.EMERGENCY_EXIT)
        BlockEvent.TimeChanged ->
            Transition(
                state,
                listOf(BlockEffect.Log(EventType.BYPASS_ATTEMPT, "time_changed"), BlockEffect.RescheduleAll)
            )
        BlockEvent.AdminDisabled ->
            Transition(state, listOf(BlockEffect.Log(EventType.BYPASS_ATTEMPT, "admin_disabled")))
        // Ni annulation ni réarmement pendant un blocage
        is BlockEvent.Armed, is BlockEvent.WarningDue, BlockEvent.CancelRequested -> Transition(state)
    }

    private fun reduceNotBlocking(state: BlockState, event: BlockEvent): Transition = when (event) {
        is BlockEvent.StartDue -> Transition(
            BlockState.Blocking(event.block),
            listOf(BlockEffect.Log(EventType.BLOCK_STARTED), BlockEffect.Enforce(event.block))
        )
        is BlockEvent.Armed ->
            Transition(event.nextStartWall?.let { BlockState.Armed(it) } ?: BlockState.Idle)
        is BlockEvent.WarningDue -> Transition(
            BlockState.Warning(event.startWall, cancellable = !event.strict),
            listOf(BlockEffect.ShowWarning)
        )
        BlockEvent.CancelRequested ->
            if (state is BlockState.Warning && state.cancellable) {
                Transition(
                    BlockState.Idle,
                    listOf(BlockEffect.Log(EventType.OCCURRENCE_SKIPPED), BlockEffect.RescheduleAll)
                )
            } else {
                Transition(state)
            }
        BlockEvent.TimeChanged -> Transition(state, listOf(BlockEffect.RescheduleAll))
        is BlockEvent.ScreenOn, is BlockEvent.Tick, is BlockEvent.Rebooted,
        BlockEvent.EmergencyCodeAccepted, BlockEvent.AdminDisabled
        -> Transition(state)
    }

    private fun release(reason: ReleaseReason, logType: EventType) = Transition(
        BlockState.Released(reason),
        listOf(BlockEffect.Release(reason), BlockEffect.Log(logType), BlockEffect.RescheduleAll)
    )
}
