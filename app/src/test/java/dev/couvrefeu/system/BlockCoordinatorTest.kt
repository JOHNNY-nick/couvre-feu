package dev.couvrefeu.system

import android.app.AlarmManager
import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.couvrefeu.data.db.AppDatabase
import dev.couvrefeu.data.prefs.SettingsStore
import dev.couvrefeu.data.repository.JournalRepository
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.data.repository.ScheduleRepository
import dev.couvrefeu.domain.EmergencyPinVerifier
import dev.couvrefeu.domain.FakeClock
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.system.alarm.AlarmScheduler
import dev.couvrefeu.system.enforce.BlockService
import dev.couvrefeu.system.enforce.EnforcerFactory
import dev.couvrefeu.system.notify.Notifier
import dev.couvrefeu.ui.block.BlockActivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BlockCoordinatorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val minute = 60_000L
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var schedules: ScheduleRepository
    private lateinit var journal: JournalRepository
    private lateinit var clock: FakeClock
    private lateinit var coordinator: BlockCoordinator
    private val verifier = EmergencyPinVerifier(iterations = 1_000)

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = testScope.backgroundScope) {
                    java.io.File(tmp.root, "s.preferences_pb")
                }
            )
        schedules = ScheduleRepository(db.scheduleDao())
        journal = JournalRepository(db.eventDao())
        clock = FakeClock.at("2026-12-11T21:00")
        val device = DeviceState(app)
        coordinator = BlockCoordinator(
            schedules = { schedules },
            journal = { journal },
            settings = settings,
            alarms = AlarmScheduler(app, device),
            notifier = Notifier(app).also { it.createChannels() },
            enforcers = EnforcerFactory(app, device),
            clock = clock,
            device = device,
            pinVerifier = verifier
        )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun createSchedule(
        start: Int = 22 * 60,
        minutes: Int = 30,
        mask: Int = Schedule.ALL_DAYS_MASK
    ): Long {
        val s = Schedule(label = "Test", startMinuteOfDay = start, durationMinutes = minutes, daysMask = mask)
        return (schedules.save(s, clock.nowZoned()) as SaveResult.Saved).id
    }

    private suspend fun events() = journal.recent().first().map { it.type }

    private suspend fun startBlockAt2200(): Long {
        val id = createSchedule()
        clock.advance(60 * minute) // 22:00
        coordinator.onStartAlarm(id)
        return id
    }

    @Test
    fun `reprogrammation pose l'alarme de debut et l'avertissement`() = testScope.runTest {
        createSchedule()
        coordinator.rescheduleAll()
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(2, alarms.size)
        assertTrue(alarms.any { it.alarmClockInfo != null })
    }

    @Test
    fun `T0 demarre le blocage, le service et l'ecran de blocage`() = testScope.runTest {
        startBlockAt2200()
        val block = settings.current().activeBlock
        assertNotNull(block)
        assertEquals(30 * minute, coordinator.remainingMs(block!!))
        assertEquals(listOf(EventType.BLOCK_STARTED), events())
        assertEquals(BlockService::class.java.name, shadowOf(app).nextStartedService?.component?.className)
        assertEquals(BlockActivity::class.java.name, shadowOf(app).nextStartedActivity?.component?.className)
    }

    @Test
    fun `alarme perimee sans occurrence en cours ne bloque pas`() = testScope.runTest {
        val id = createSchedule()
        coordinator.onStartAlarm(id) // 21:00, la plage commence à 22:00
        assertNull(settings.current().activeBlock)
    }

    @Test
    fun `changer l'heure ne leve pas le blocage et est journalise`() = testScope.runTest {
        startBlockAt2200()
        clock.wallMs += 5 * 60 * minute // l'utilisateur avance l'heure de 5 h
        clock.elapsedMs += minute
        coordinator.onTimeChanged()
        coordinator.checkExpiry()
        assertNotNull(settings.current().activeBlock)
        assertTrue(EventType.BYPASS_ATTEMPT in events())
    }

    @Test
    fun `fin de duree leve le blocage et journalise la duree`() = testScope.runTest {
        startBlockAt2200()
        clock.advance(31 * minute)
        coordinator.checkExpiry()
        assertNull(settings.current().activeBlock)
        val ended = journal.recent().first().first { it.type == EventType.BLOCK_ENDED }
        assertEquals(31, ended.durationMinutes)
    }

    @Test
    fun `code de secours avec limitation des essais`() = testScope.runTest {
        settings.setPin(verifier.create("246810".toCharArray()))
        startBlockAt2200()
        repeat(2) { assertEquals(PinCheck.Rejected(0), coordinator.emergencyRelease("000000".toCharArray())) }
        assertEquals(PinCheck.Rejected(30_000), coordinator.emergencyRelease("000000".toCharArray()))
        // Même le bon code est refusé pendant le délai
        assertTrue(coordinator.emergencyRelease("246810".toCharArray()) is PinCheck.LockedOut)
        assertNotNull(settings.current().activeBlock)
        clock.advance(31_000)
        assertEquals(PinCheck.Accepted, coordinator.emergencyRelease("246810".toCharArray()))
        assertNull(settings.current().activeBlock)
        assertEquals(0, settings.current().failedAttempts)
        assertTrue(EventType.EMERGENCY_EXIT in events())
    }

    @Test
    fun `sans code configure, aucune sortie possible`() = testScope.runTest {
        startBlockAt2200()
        assertEquals(PinCheck.NoPin, coordinator.emergencyRelease("123456".toCharArray()))
        assertNotNull(settings.current().activeBlock)
    }

    @Test
    fun `redemarrage pendant le blocage reprend sur l'heure murale`() = testScope.runTest {
        startBlockAt2200()
        clock.bootCount += 1
        clock.elapsedMs = 20_000
        clock.wallMs += 10 * minute
        coordinator.onBoot(lockedBoot = true)
        coordinator.onBoot(lockedBoot = false)
        val block = settings.current().activeBlock!!
        assertEquals(20 * minute, coordinator.remainingMs(block))
        assertTrue(block.deadline.isSameBoot(clock.snapshot()))
        assertEquals(1, events().count { it == EventType.REBOOT_RESUME })
    }

    @Test
    fun `telephone eteint a T0 puis rallume pendant la plage`() = testScope.runTest {
        createSchedule()
        clock.advance(70 * minute) // 22:10
        clock.bootCount += 1
        coordinator.onBoot(lockedBoot = false)
        assertEquals(20 * minute, coordinator.remainingMs(settings.current().activeBlock!!))
    }

    @Test
    fun `plage unique desactivee apres son declenchement`() = testScope.runTest {
        val id = createSchedule(mask = 0)
        clock.advance(60 * minute)
        coordinator.onStartAlarm(id)
        assertFalse(schedules.get(id)!!.enabled)
    }

    @Test
    fun `report via l'avertissement`() = testScope.runTest {
        val id = createSchedule()
        clock.advance(55 * minute) // 21:55
        coordinator.onWarningAlarm(id)
        assertTrue(coordinator.skipNext(id) is SaveResult.Saved)
        clock.advance(5 * minute)
        coordinator.onStartAlarm(id)
        assertNull(settings.current().activeBlock)
        assertTrue(EventType.OCCURRENCE_SKIPPED in events())
    }

    @Test
    fun `aucun report pendant un blocage`() = testScope.runTest {
        val id = startBlockAt2200()
        assertEquals(SaveResult.Locked, coordinator.skipNext(id))
    }

    @Test
    fun `mode Force sans Device Owner retombe sur Standard`() = testScope.runTest {
        settings.setMode(EnforcementMode.FORCED)
        startBlockAt2200()
        assertEquals(EnforcementMode.FORCED, settings.current().activeBlock!!.mode)
        assertEquals(BlockService::class.java.name, shadowOf(app).nextStartedService?.component?.className)
    }

    @Test
    fun `desactivation de l'admin pendant un blocage journalisee`() = testScope.runTest {
        startBlockAt2200()
        coordinator.onAdminDisabled()
        coordinator.onScreenOn(userPresent = true)
        assertEquals(1, events().count { it == EventType.BYPASS_ATTEMPT })
    }
}
