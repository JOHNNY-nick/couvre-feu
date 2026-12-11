package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.ClockSnapshot
import dev.couvrefeu.domain.model.Deadline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeadlineTest {
    private val hour = 3_600_000L
    private val start = ClockSnapshot(elapsedMs = 10_000, wallMs = 1_000_000_000, bootCount = 5)
    private val deadline = Deadline.startingAt(start, 2 * hour)

    @Test
    fun `le temps restant suit l'horloge monotone`() {
        val later = start.copy(elapsedMs = start.elapsedMs + hour, wallMs = start.wallMs + hour)
        assertEquals(hour, deadline.remainingMs(later))
        assertEquals(2 * hour, deadline.durationMs)
    }

    @Test
    fun `avancer l'heure systeme ne raccourcit pas le blocage`() {
        val cheated = start.copy(elapsedMs = start.elapsedMs + 60_000, wallMs = start.wallMs + 10 * hour)
        assertEquals(2 * hour - 60_000, deadline.remainingMs(cheated))
        assertFalse(deadline.isExpired(cheated))
    }

    @Test
    fun `apres redemarrage on retombe sur l'heure murale`() {
        val rebooted = ClockSnapshot(elapsedMs = 5_000, wallMs = start.wallMs + hour + 30 * 60_000, bootCount = 6)
        assertFalse(deadline.isSameBoot(rebooted))
        assertEquals(30 * 60_000L, deadline.remainingMs(rebooted))
    }

    @Test
    fun `redemarrage detecte sans compteur de demarrage`() {
        val noCount = Deadline.startingAt(start.copy(bootCount = -1), hour)
        val rebooted = ClockSnapshot(elapsedMs = 1_000, wallMs = start.wallMs + hour / 2, bootCount = -1)
        assertFalse(noCount.isSameBoot(rebooted))
        assertEquals(hour / 2, noCount.remainingMs(rebooted))
    }

    @Test
    fun `le temps restant ne depasse jamais la duree initiale`() {
        val rebootedClockBack = ClockSnapshot(elapsedMs = 1_000, wallMs = start.wallMs - 24 * hour, bootCount = 6)
        assertEquals(2 * hour, deadline.remainingMs(rebootedClockBack))
    }

    @Test
    fun `echeance passee`() {
        val after = start.copy(elapsedMs = start.elapsedMs + 3 * hour)
        assertEquals(0, deadline.remainingMs(after))
        assertTrue(deadline.isExpired(after))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duree negative refusee`() {
        Deadline.startingAt(start, -1)
    }
}
