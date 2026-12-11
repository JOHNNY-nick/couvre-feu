package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.Schedule
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Une occurrence concrète d'une plage. */
data class Occurrence(val schedule: Schedule, val start: ZonedDateTime) {
    /** Fin calculée sur la ligne du temps réelle : 8 h restent 8 h même au passage à l'heure d'été. */
    val end: ZonedDateTime get() = start.plusMinutes(schedule.durationMinutes.toLong())

    val startMs: Long get() = start.toInstant().toEpochMilli()
    val endMs: Long get() = end.toInstant().toEpochMilli()
}

enum class ValidationError { START_OUT_OF_RANGE, DURATION_TOO_SHORT, DURATION_TOO_LONG, DAYS_INVALID }

/** Logique de calendrier pure (aucune dépendance Android) : prochaines occurrences, chevauchements. */
object ScheduleCalculator {
    private const val SEARCH_DAYS = 15L
    private const val MINUTES_PER_HOUR = 60
    private const val MINUTES_PER_WEEK = Schedule.MINUTES_PER_DAY * Schedule.DAYS_PER_WEEK
    const val STRICT_LOCK_MINUTES = 30L

    fun validate(
        schedule: Schedule,
        minDurationMinutes: Int = Schedule.MIN_DURATION_MINUTES
    ): List<ValidationError> = buildList {
        if (schedule.startMinuteOfDay !in 0 until Schedule.MINUTES_PER_DAY) add(ValidationError.START_OUT_OF_RANGE)
        if (schedule.durationMinutes < minDurationMinutes) add(ValidationError.DURATION_TOO_SHORT)
        if (schedule.durationMinutes > Schedule.MAX_DURATION_MINUTES) add(ValidationError.DURATION_TOO_LONG)
        if (schedule.daysMask !in 0..Schedule.ALL_DAYS_MASK) add(ValidationError.DAYS_INVALID)
    }

    private fun startOn(schedule: Schedule, date: LocalDate, now: ZonedDateTime): ZonedDateTime {
        val time = LocalTime.of(
            schedule.startMinuteOfDay / MINUTES_PER_HOUR,
            schedule.startMinuteOfDay % MINUTES_PER_HOUR
        )
        // ZonedDateTime.of décale automatiquement une heure inexistante (saut d'heure d'été)
        return ZonedDateTime.of(date, time, now.zone)
    }

    private fun isCandidate(schedule: Schedule, start: ZonedDateTime): Boolean =
        schedule.runsOn(start.dayOfWeek) && start.toInstant().toEpochMilli() >= schedule.skipUntilWall

    /** Prochaine occurrence qui commence strictement après [now], ou null si la plage est désactivée. */
    fun nextOccurrence(schedule: Schedule, now: ZonedDateTime): Occurrence? {
        if (!schedule.enabled) return null
        val today = now.toLocalDate()
        for (offset in 0..SEARCH_DAYS) {
            val start = startOn(schedule, today.plusDays(offset), now)
            if (start.isAfter(now) && isCandidate(schedule, start)) return Occurrence(schedule, start)
        }
        return null
    }

    /** Occurrence en cours à [now] (début ≤ now < fin), y compris celle commencée la veille. */
    fun activeOccurrence(schedule: Schedule, now: ZonedDateTime): Occurrence? {
        if (!schedule.enabled) return null
        val today = now.toLocalDate()
        return listOf(today, today.minusDays(1))
            .map { Occurrence(schedule, startOn(schedule, it, now)) }
            .firstOrNull { !it.start.isAfter(now) && it.end.isAfter(now) && isCandidate(schedule, it.start) }
    }

    /** Prochain blocage, toutes plages confondues (F-05). */
    fun nextBlock(schedules: List<Schedule>, now: ZonedDateTime): Occurrence? =
        schedules.mapNotNull { nextOccurrence(it, now) }.minByOrNull { it.startMs }

    /** Intervalles [début, fin) en minutes de semaine (0 = lundi 00:00). */
    internal fun weekIntervals(schedule: Schedule): List<LongRange> {
        val days = if (schedule.isOneShot) {
            0 until Schedule.DAYS_PER_WEEK
        } else {
            (0 until Schedule.DAYS_PER_WEEK).filter { schedule.daysMask and (1 shl it) != 0 }
        }
        return days.map { day ->
            val start = day.toLong() * Schedule.MINUTES_PER_DAY + schedule.startMinuteOfDay
            start until start + schedule.durationMinutes
        }
    }

    fun overlaps(a: Schedule, b: Schedule): Boolean {
        val ia = weekIntervals(a)
        val ib = weekIntervals(b)
        return ia.any { x ->
            ib.any { y ->
                listOf(-MINUTES_PER_WEEK.toLong(), 0L, MINUTES_PER_WEEK.toLong()).any { shift ->
                    x.first < y.last + 1 + shift && y.first + shift < x.last + 1
                }
            }
        }
    }

    /** Première plage active qui chevauche [candidate] (F-04). Deux plages adjacentes ne se chevauchent pas. */
    fun findOverlap(candidate: Schedule, others: List<Schedule>): Schedule? =
        others.firstOrNull { it.id != candidate.id && it.enabled && overlaps(candidate, it) }

    /**
     * Une plage peut-elle être annulée, modifiée ou reportée maintenant ? (F-31, F-32)
     * Une plage stricte est figée pendant son occurrence et dans les 30 minutes qui la précèdent.
     * (Pendant un blocage, l'application entière est inaccessible : voir BlockCoordinator.)
     */
    fun canModify(schedule: Schedule, now: ZonedDateTime): Boolean {
        if (!schedule.strict) return true
        if (activeOccurrence(schedule, now) != null) return false
        val next = nextOccurrence(schedule, now) ?: return true
        return now.plusMinutes(STRICT_LOCK_MINUTES).isBefore(next.start)
    }
}
