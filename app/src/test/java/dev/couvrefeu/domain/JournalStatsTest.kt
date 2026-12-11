package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.JournalEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalStatsTest {
    private val now = 100L * 24 * 3_600_000

    @Test
    fun `statistiques sur sept jours glissants`() {
        val events = listOf(
            JournalEvent(type = EventType.BLOCK_ENDED, wallClock = now - 3_600_000, durationMinutes = 480),
            JournalEvent(type = EventType.EMERGENCY_EXIT, wallClock = now - 7_200_000, durationMinutes = 90),
            JournalEvent(type = EventType.BYPASS_ATTEMPT, wallClock = now - 10_000),
            JournalEvent(type = EventType.BLOCK_STARTED, wallClock = now - 10_000),
            JournalEvent(
                type = EventType.BLOCK_ENDED,
                wallClock = now - JournalStats.WINDOW_MS - 1,
                durationMinutes = 600
            )
        )
        val stats = JournalStats.lastSevenDays(events, now)
        assertEquals(570, stats.blockedMinutes)
        assertEquals(9, stats.blockedHours)
        assertEquals(1, stats.emergencyExits)
        assertEquals(1, stats.bypassAttempts)
    }
}
