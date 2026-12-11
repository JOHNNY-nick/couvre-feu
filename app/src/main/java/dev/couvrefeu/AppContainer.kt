package dev.couvrefeu

import android.content.Context
import dev.couvrefeu.data.db.AppDatabase
import dev.couvrefeu.data.prefs.SettingsStore
import dev.couvrefeu.data.repository.JournalRepository
import dev.couvrefeu.data.repository.ScheduleRepository
import dev.couvrefeu.domain.EmergencyPinVerifier
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.system.AndroidClock
import dev.couvrefeu.system.BlockCoordinator
import dev.couvrefeu.system.DeviceState
import dev.couvrefeu.system.alarm.AlarmScheduler
import dev.couvrefeu.system.enforce.DevicePolicies
import dev.couvrefeu.system.enforce.EnforcerFactory
import dev.couvrefeu.system.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Injection de dépendances manuelle (§1 du cahier technique).
 * La base Room (stockage credential-encrypted) n'est ouverte qu'à la première utilisation,
 * jamais pendant le démarrage verrouillé (direct boot).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val clock = AndroidClock(appContext)
    val device = DeviceState(appContext)
    val settings = SettingsStore.create(appContext)
    val notifier = Notifier(appContext)
    val pinVerifier = EmergencyPinVerifier()
    val policies = DevicePolicies(device)

    private val database by lazy { AppDatabase.create(appContext) }
    val schedules by lazy {
        val minDuration = if (BuildConfig.DEBUG) Schedule.TEST_MIN_DURATION_MINUTES else Schedule.MIN_DURATION_MINUTES
        ScheduleRepository(database.scheduleDao(), minDuration)
    }
    val journal by lazy { JournalRepository(database.eventDao()) }

    val coordinator = BlockCoordinator(
        schedules = { schedules },
        journal = { journal },
        settings = settings,
        alarms = AlarmScheduler(appContext, device),
        notifier = notifier,
        enforcers = EnforcerFactory(appContext, device),
        clock = clock,
        device = device,
        pinVerifier = pinVerifier
    )

    fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)
}
