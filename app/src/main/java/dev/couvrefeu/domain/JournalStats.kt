package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.JournalEvent

data class WeeklyStats(val blockedMinutes: Int, val emergencyExits: Int, val bypassAttempts: Int) {
    val blockedHours: Int get() = blockedMinutes / MINUTES_PER_HOUR

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}

/** Statistiques simples sur 7 jours glissants (F-41). */
object JournalStats {
    const val WINDOW_MS = 7L * 24 * 60 * 60 * 1000

    fun lastSevenDays(events: List<JournalEvent>, nowWall: Long): WeeklyStats {
        val recent = events.filter { it.wallClock in (nowWall - WINDOW_MS)..nowWall }
        return WeeklyStats(
            blockedMinutes = recent
                .filter { it.type == EventType.BLOCK_ENDED || it.type == EventType.EMERGENCY_EXIT }
                .sumOf { it.durationMinutes ?: 0 },
            emergencyExits = recent.count { it.type == EventType.EMERGENCY_EXIT },
            bypassAttempts = recent.count { it.type == EventType.BYPASS_ATTEMPT }
        )
    }
}
