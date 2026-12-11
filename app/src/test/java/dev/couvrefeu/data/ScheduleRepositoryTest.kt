package dev.couvrefeu.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.couvrefeu.data.db.AppDatabase
import dev.couvrefeu.data.repository.JournalRepository
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.data.repository.ScheduleRepository
import dev.couvrefeu.domain.FakeClock
import dev.couvrefeu.domain.ValidationError
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.Schedule
import java.time.LocalDateTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ScheduleRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ScheduleRepository
    private val now: ZonedDateTime = ZonedDateTime.of(LocalDateTime.parse("2026-12-11T12:00"), FakeClock.PARIS)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ScheduleRepository(db.scheduleDao())
    }

    @After
    fun tearDown() = db.close()

    private fun schedule(start: Int, minutes: Int, strict: Boolean = false) =
        Schedule(
            label = "Sommeil",
            startMinuteOfDay = start,
            durationMinutes = minutes,
            daysMask = Schedule.ALL_DAYS_MASK,
            strict = strict
        )

    @Test
    fun `enregistre puis relit une plage`() = runTest {
        val result = repo.save(schedule(1410, 480), now) as SaveResult.Saved
        val stored = repo.get(result.id)!!
        assertEquals(1410, stored.startMinuteOfDay)
        assertEquals("Sommeil", stored.label)
        assertEquals(1, repo.schedules.first().size)
    }

    @Test
    fun `refuse une plage invalide`() = runTest {
        val result = repo.save(schedule(1410, 721), now)
        assertEquals(SaveResult.Invalid(listOf(ValidationError.DURATION_TOO_LONG)), result)
    }

    @Test
    fun `refuse un chevauchement mais accepte des plages adjacentes`() = runTest {
        repo.save(schedule(20 * 60, 120), now)
        assertTrue(repo.save(schedule(21 * 60, 60), now) is SaveResult.Overlap)
        assertTrue(repo.save(schedule(22 * 60, 60), now) is SaveResult.Saved)
    }

    @Test
    fun `une plage desactivee ne bloque pas la creation`() = runTest {
        val id = (repo.save(schedule(20 * 60, 120), now) as SaveResult.Saved).id
        repo.setEnabled(id, false, now)
        assertTrue(repo.save(schedule(21 * 60, 60), now) is SaveResult.Saved)
        // …mais sa réactivation est refusée si elle chevauche
        assertTrue(repo.setEnabled(id, true, now) is SaveResult.Overlap)
    }

    @Test
    fun `plage stricte figee dans les 30 minutes`() = runTest {
        val id = (repo.save(schedule(12 * 60 + 20, 60, strict = true), now) as SaveResult.Saved).id
        assertEquals(SaveResult.Locked, repo.setEnabled(id, false, now))
        assertEquals(SaveResult.Locked, repo.delete(id, now))
        assertEquals(SaveResult.Locked, repo.skipNext(id, now))
    }

    @Test
    fun `report puis suppression`() = runTest {
        val id = (repo.save(schedule(22 * 60, 60), now) as SaveResult.Saved).id
        assertTrue(repo.skipNext(id, now) is SaveResult.Saved)
        assertTrue(repo.get(id)!!.skipUntilWall > now.toInstant().toEpochMilli())
        repo.delete(id, now)
        assertNull(repo.get(id))
    }

    @Test
    fun `plage unique desactivee apres execution`() = runTest {
        val id = (repo.save(schedule(22 * 60, 60).copy(daysMask = 0), now) as SaveResult.Saved).id
        repo.disableAfterRun(id)
        assertFalse(repo.get(id)!!.enabled)
    }

    @Test
    fun `journal et statistiques`() = runTest {
        val journal = JournalRepository(db.eventDao())
        val t = now.toInstant().toEpochMilli()
        journal.log(EventType.BLOCK_STARTED, t - 60_000)
        journal.log(EventType.EMERGENCY_EXIT, t, durationMinutes = 120)
        val events = journal.recent().first()
        assertEquals(EventType.EMERGENCY_EXIT, events.first().type)
        val stats = journal.weeklyStats(t).first()
        assertEquals(1, stats.emergencyExits)
        assertEquals(2, stats.blockedHours)
    }
}
