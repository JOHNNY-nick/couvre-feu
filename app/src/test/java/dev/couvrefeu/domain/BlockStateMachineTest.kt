package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.ClockSnapshot
import dev.couvrefeu.domain.model.Deadline
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.ReleaseReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockStateMachineTest {
    private val block = ActiveBlock(
        scheduleId = 1,
        startWall = 0,
        deadline = Deadline.startingAt(ClockSnapshot(0, 0, 1), 3_600_000),
        mode = EnforcementMode.STANDARD
    )
    private val blocking = BlockState.Blocking(block)

    private fun reduce(state: BlockState, event: BlockEvent) = BlockStateMachine.reduce(state, event)

    @Test
    fun `armement`() {
        assertEquals(BlockState.Armed(42), reduce(BlockState.Idle, BlockEvent.Armed(42)).state)
        assertEquals(BlockState.Idle, reduce(BlockState.Armed(42), BlockEvent.Armed(null)).state)
    }

    @Test
    fun `T0 demarre le blocage, journalise et applique`() {
        val t = reduce(BlockState.Armed(0), BlockEvent.StartDue(block))
        assertEquals(blocking, t.state)
        assertEquals(listOf(BlockEffect.Log(EventType.BLOCK_STARTED), BlockEffect.Enforce(block)), t.effects)
    }

    @Test
    fun `un second declenchement pendant un blocage est ignore`() {
        val t = reduce(blocking, BlockEvent.StartDue(block.copy(scheduleId = 2)))
        assertEquals(blocking, t.state)
        assertTrue(t.effects.isEmpty())
    }

    @Test
    fun `avertissement puis annulation si non strict`() {
        val warning = reduce(BlockState.Armed(100), BlockEvent.WarningDue(100, strict = false))
        assertEquals(BlockState.Warning(100, cancellable = true), warning.state)
        assertEquals(listOf(BlockEffect.ShowWarning), warning.effects)
        val cancelled = reduce(warning.state, BlockEvent.CancelRequested)
        assertEquals(BlockState.Idle, cancelled.state)
        assertTrue(BlockEffect.RescheduleAll in cancelled.effects)
    }

    @Test
    fun `annulation refusee en mode strict`() {
        val warning = reduce(BlockState.Armed(100), BlockEvent.WarningDue(100, strict = true)).state
        val t = reduce(warning, BlockEvent.CancelRequested)
        assertEquals(warning, t.state)
        assertTrue(t.effects.isEmpty())
        assertTrue(reduce(BlockState.Idle, BlockEvent.CancelRequested).effects.isEmpty())
    }

    @Test
    fun `ecran rallume pendant le blocage reverrouille`() {
        assertEquals(listOf(BlockEffect.Relock(true)), reduce(blocking, BlockEvent.ScreenOn(true)).effects)
        assertTrue(reduce(BlockState.Idle, BlockEvent.ScreenOn(true)).effects.isEmpty())
    }

    @Test
    fun `fin de duree leve le blocage`() {
        assertTrue(reduce(blocking, BlockEvent.Tick(1)).effects.isEmpty())
        val t = reduce(blocking, BlockEvent.Tick(0))
        assertEquals(BlockState.Released(ReleaseReason.EXPIRED), t.state)
        assertEquals(
            listOf(
                BlockEffect.Release(ReleaseReason.EXPIRED),
                BlockEffect.Log(EventType.BLOCK_ENDED),
                BlockEffect.RescheduleAll
            ),
            t.effects
        )
    }

    @Test
    fun `redemarrage pendant le blocage reprend`() {
        val t = reduce(blocking, BlockEvent.Rebooted(1_000))
        assertEquals(blocking, t.state)
        assertEquals(listOf(BlockEffect.Log(EventType.REBOOT_RESUME), BlockEffect.Enforce(block)), t.effects)
        assertEquals(BlockState.Released(ReleaseReason.EXPIRED), reduce(blocking, BlockEvent.Rebooted(0)).state)
    }

    @Test
    fun `code de secours leve le blocage et journalise`() {
        val t = reduce(blocking, BlockEvent.EmergencyCodeAccepted)
        assertEquals(BlockState.Released(ReleaseReason.EMERGENCY_CODE), t.state)
        assertTrue(BlockEffect.Log(EventType.EMERGENCY_EXIT) in t.effects)
        assertTrue(BlockEffect.Release(ReleaseReason.EMERGENCY_CODE) in t.effects)
    }

    @Test
    fun `changement d'heure pendant un blocage = tentative de contournement`() {
        val t = reduce(blocking, BlockEvent.TimeChanged)
        assertEquals(blocking, t.state)
        assertTrue(BlockEffect.Log(EventType.BYPASS_ATTEMPT, "time_changed") in t.effects)
        assertEquals(listOf(BlockEffect.RescheduleAll), reduce(BlockState.Idle, BlockEvent.TimeChanged).effects)
    }

    @Test
    fun `desactivation de l'administrateur journalisee`() {
        assertEquals(
            listOf(BlockEffect.Log(EventType.BYPASS_ATTEMPT, "admin_disabled")),
            reduce(blocking, BlockEvent.AdminDisabled).effects
        )
        assertTrue(reduce(BlockState.Idle, BlockEvent.AdminDisabled).effects.isEmpty())
    }

    @Test
    fun `rien ne rearme ni n'annule pendant un blocage`() {
        listOf(BlockEvent.Armed(5), BlockEvent.WarningDue(5, false), BlockEvent.CancelRequested).forEach {
            val t = reduce(blocking, it)
            assertEquals(blocking, t.state)
            assertTrue(t.effects.isEmpty())
        }
    }

    @Test
    fun `evenements sans effet hors blocage`() {
        listOf(BlockEvent.Tick(0), BlockEvent.Rebooted(10), BlockEvent.EmergencyCodeAccepted).forEach {
            assertTrue(reduce(BlockState.Idle, it).effects.isEmpty())
        }
    }
}
