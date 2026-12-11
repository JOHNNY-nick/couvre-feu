package dev.couvrefeu.domain.model

import java.time.DayOfWeek

/**
 * Plage de blocage récurrente (ou unique si [daysMask] = 0).
 *
 * @property startMinuteOfDay minute de début dans la journée, 0..1439 (23:30 → 1410)
 * @property durationMinutes durée, [MIN_DURATION_MINUTES]..[MAX_DURATION_MINUTES] (plafond F-22)
 * @property daysMask bit 0 = lundi … bit 6 = dimanche ; 0 = une seule fois
 * @property skipUntilWall les occurrences qui commencent avant cet instant (epoch ms) sont sautées (report, F-31)
 */
data class Schedule(
    val id: Long = 0,
    val label: String = "",
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val daysMask: Int,
    val enabled: Boolean = true,
    val strict: Boolean = false,
    val skipUntilWall: Long = 0
) {
    val isOneShot: Boolean get() = daysMask == 0

    val endMinuteOfDay: Int get() = (startMinuteOfDay + durationMinutes) % MINUTES_PER_DAY

    fun runsOn(day: DayOfWeek): Boolean = isOneShot || daysMask and dayBit(day) != 0

    companion object {
        const val MINUTES_PER_DAY = 1440
        const val DAYS_PER_WEEK = 7
        const val MIN_DURATION_MINUTES = 15

        /** Durée minimale des versions de test (debug) : vérifier un blocage sans attendre 15 min. */
        const val TEST_MIN_DURATION_MINUTES = 1
        const val MAX_DURATION_MINUTES = 720
        const val ALL_DAYS_MASK = 0b111_1111

        fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

        fun maskOf(vararg days: DayOfWeek): Int = days.fold(0) { acc, d -> acc or dayBit(d) }
    }
}
