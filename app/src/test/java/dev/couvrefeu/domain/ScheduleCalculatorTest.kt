package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.Schedule
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleCalculatorTest {
    private val zone = FakeClock.PARIS

    private fun at(text: String): ZonedDateTime = ZonedDateTime.of(LocalDateTime.parse(text), zone)

    private fun schedule(
        start: String,
        minutes: Int,
        mask: Int = Schedule.ALL_DAYS_MASK,
        id: Long = 1,
        strict: Boolean = false
    ): Schedule {
        val (h, m) = start.split(":").map(String::toInt)
        return Schedule(
            id = id,
            startMinuteOfDay = h * 60 + m,
            durationMinutes = minutes,
            daysMask = mask,
            strict = strict
        )
    }

    @Test
    fun `plage dans le futur aujourd'hui`() {
        val next = ScheduleCalculator.nextOccurrence(schedule("22:00", 30), at("2026-12-11T20:00"))
        assertEquals(at("2026-12-11T22:00"), next?.start)
        assertEquals(at("2026-12-11T22:30"), next?.end)
    }

    @Test
    fun `heure deja passee aujourd'hui donne demain`() {
        val next = ScheduleCalculator.nextOccurrence(schedule("07:00", 60), at("2026-12-11T09:00"))
        assertEquals(at("2026-12-12T07:00"), next?.start)
    }

    @Test
    fun `plage qui passe minuit`() {
        val next = ScheduleCalculator.nextOccurrence(schedule("23:30", 8 * 60), at("2026-12-11T12:00"))!!
        assertEquals(at("2026-12-11T23:30"), next.start)
        assertEquals(at("2026-12-12T07:30"), next.end)
    }

    @Test
    fun `respecte les jours de la semaine`() {
        // 2026-12-11 est un vendredi ; plage uniquement le lundi
        val monday = schedule("23:30", 60, Schedule.maskOf(DayOfWeek.MONDAY))
        val next = ScheduleCalculator.nextOccurrence(monday, at("2026-12-11T12:00"))!!
        assertEquals(DayOfWeek.MONDAY, next.start.dayOfWeek)
        assertEquals(at("2026-12-14T23:30"), next.start)
    }

    @Test
    fun `plage desactivee n'a pas d'occurrence`() {
        assertNull(
            ScheduleCalculator.nextOccurrence(schedule("22:00", 30).copy(enabled = false), at("2026-12-11T20:00"))
        )
        assertNull(
            ScheduleCalculator.activeOccurrence(schedule("22:00", 30).copy(enabled = false), at("2026-12-11T22:10"))
        )
    }

    @Test
    fun `passage a l'heure d'ete pendant la plage garde la duree reelle`() {
        // Nuit du 28 au 29 mars 2026 : 02:00 → 03:00 à Paris
        val occ = ScheduleCalculator.nextOccurrence(schedule("23:00", 8 * 60), at("2026-03-28T12:00"))!!
        assertEquals(Duration.ofHours(8), Duration.between(occ.start.toInstant(), occ.end.toInstant()))
        assertEquals(at("2026-03-29T08:00"), occ.end)
    }

    @Test
    fun `passage a l'heure d'hiver pendant la plage garde la duree reelle`() {
        // Nuit du 24 au 25 octobre 2026 : 03:00 → 02:00 à Paris
        val occ = ScheduleCalculator.nextOccurrence(schedule("23:00", 8 * 60), at("2026-10-24T12:00"))!!
        assertEquals(Duration.ofHours(8), Duration.between(occ.start.toInstant(), occ.end.toInstant()))
        assertEquals(at("2026-10-25T06:00"), occ.end)
    }

    @Test
    fun `debut dans le trou de l'heure d'ete est decale`() {
        val occ = ScheduleCalculator.nextOccurrence(schedule("02:30", 60), at("2026-03-28T12:00"))!!
        assertEquals(3, occ.start.hour)
    }

    @Test
    fun `occurrence active commencee la veille`() {
        val active = ScheduleCalculator.activeOccurrence(schedule("23:30", 8 * 60), at("2026-12-12T03:00"))
        assertEquals(at("2026-12-11T23:30"), active?.start)
    }

    @Test
    fun `pas d'occurrence active apres la fin`() {
        assertNull(ScheduleCalculator.activeOccurrence(schedule("23:30", 8 * 60), at("2026-12-12T07:30")))
        assertNull(ScheduleCalculator.activeOccurrence(schedule("23:30", 8 * 60), at("2026-12-11T23:29")))
    }

    @Test
    fun `occurrence active le jour non coche est ignoree`() {
        val saturdayOnly = schedule("23:00", 120, Schedule.maskOf(DayOfWeek.SATURDAY))
        assertNull(ScheduleCalculator.activeOccurrence(saturdayOnly, at("2026-12-11T23:30"))) // vendredi
        // dimanche 00:30, occurrence commencée samedi
        assertNotNull(ScheduleCalculator.activeOccurrence(saturdayOnly, at("2026-12-13T00:30")))
    }

    @Test
    fun `report saute la prochaine occurrence`() {
        val s = schedule("22:00", 30)
        val now = at("2026-12-11T20:00")
        val first = ScheduleCalculator.nextOccurrence(s, now)!!
        val skipped = s.copy(skipUntilWall = first.startMs + 1)
        assertEquals(at("2026-12-12T22:00"), ScheduleCalculator.nextOccurrence(skipped, now)?.start)
        assertNull(ScheduleCalculator.activeOccurrence(skipped, at("2026-12-11T22:10")))
    }

    @Test
    fun `prochain blocage toutes plages confondues`() {
        val a = schedule("23:30", 60, id = 1)
        val b = schedule("20:00", 60, id = 2)
        assertEquals(2L, ScheduleCalculator.nextBlock(listOf(a, b), at("2026-12-11T12:00"))?.schedule?.id)
        assertNull(ScheduleCalculator.nextBlock(emptyList(), at("2026-12-11T12:00")))
    }

    @Test
    fun `plages adjacentes ne se chevauchent pas`() {
        assertFalse(ScheduleCalculator.overlaps(schedule("20:00", 120, id = 1), schedule("22:00", 60, id = 2)))
    }

    @Test
    fun `chevauchement detecte`() {
        assertTrue(ScheduleCalculator.overlaps(schedule("20:00", 121, id = 1), schedule("22:00", 60, id = 2)))
    }

    @Test
    fun `chevauchement a travers minuit et le dimanche soir`() {
        val sundayNight = schedule("23:00", 8 * 60, Schedule.maskOf(DayOfWeek.SUNDAY), id = 1)
        val mondayMorning = schedule("06:00", 60, Schedule.maskOf(DayOfWeek.MONDAY), id = 2)
        assertTrue(ScheduleCalculator.overlaps(sundayNight, mondayMorning))
        val tuesdayMorning = schedule("06:00", 60, Schedule.maskOf(DayOfWeek.TUESDAY), id = 3)
        assertFalse(ScheduleCalculator.overlaps(sundayNight, tuesdayMorning))
    }

    @Test
    fun `jours disjoints ne se chevauchent pas`() {
        val mon = schedule("20:00", 60, Schedule.maskOf(DayOfWeek.MONDAY), id = 1)
        val tue = schedule("20:00", 60, Schedule.maskOf(DayOfWeek.TUESDAY), id = 2)
        assertFalse(ScheduleCalculator.overlaps(mon, tue))
        assertTrue(ScheduleCalculator.overlaps(mon, schedule("20:30", 60, 0, id = 3))) // plage unique = prudence
    }

    @Test
    fun `findOverlap ignore la plage elle-meme et les plages desactivees`() {
        val a = schedule("20:00", 60, id = 1)
        val disabled = schedule("20:30", 60, id = 2).copy(enabled = false)
        assertNull(ScheduleCalculator.findOverlap(a, listOf(a, disabled)))
        val active = schedule("20:30", 60, id = 3)
        assertEquals(3L, ScheduleCalculator.findOverlap(a, listOf(a, active))?.id)
    }

    @Test
    fun `validation des bornes`() {
        assertEquals(listOf(ValidationError.DURATION_TOO_SHORT), ScheduleCalculator.validate(schedule("20:00", 10)))
        // Version de test : 1 min autorisée, 0 refusée
        assertEquals(
            emptyList<ValidationError>(),
            ScheduleCalculator.validate(schedule("20:00", 1), minDurationMinutes = 1)
        )
        assertEquals(
            listOf(ValidationError.DURATION_TOO_SHORT),
            ScheduleCalculator.validate(schedule("20:00", 0), minDurationMinutes = 1)
        )
        assertEquals(listOf(ValidationError.DURATION_TOO_LONG), ScheduleCalculator.validate(schedule("20:00", 721)))
        assertEquals(
            listOf(ValidationError.START_OUT_OF_RANGE, ValidationError.DAYS_INVALID),
            ScheduleCalculator.validate(Schedule(startMinuteOfDay = 1440, durationMinutes = 60, daysMask = 0x80))
        )
        assertTrue(ScheduleCalculator.validate(schedule("23:30", 720)).isEmpty())
    }

    @Test
    fun `mode strict fige la plage 30 minutes avant`() {
        val strict = schedule("22:00", 60, strict = true)
        assertTrue(ScheduleCalculator.canModify(strict, at("2026-12-11T21:29")))
        assertFalse(ScheduleCalculator.canModify(strict, at("2026-12-11T21:31")))
        assertFalse(ScheduleCalculator.canModify(strict, at("2026-12-11T22:15")))
        assertTrue(ScheduleCalculator.canModify(schedule("22:00", 60), at("2026-12-11T21:59")))
    }

    @Test
    fun `plage unique`() {
        val once = schedule("22:00", 30, mask = 0)
        assertTrue(once.isOneShot)
        assertEquals(at("2026-12-11T22:00"), ScheduleCalculator.nextOccurrence(once, at("2026-12-11T21:00"))?.start)
        assertEquals(22 * 60 + 30, once.endMinuteOfDay)
    }
}
