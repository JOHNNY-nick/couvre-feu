package dev.couvrefeu.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.couvrefeu.data.prefs.AppSettings
import dev.couvrefeu.data.prefs.SettingsStore
import dev.couvrefeu.domain.EmergencyPinVerifier
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.AppTheme
import dev.couvrefeu.domain.model.ClockSnapshot
import dev.couvrefeu.domain.model.Deadline
import dev.couvrefeu.domain.model.EnforcementMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())

    private fun store() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = testScope.backgroundScope) {
            java.io.File(tmp.root, "settings.preferences_pb")
        }
    )

    @Test
    fun `valeurs par defaut`() = testScope.runTest {
        val s = store().current()
        assertEquals(AppSettings(), s)
        assertEquals(EnforcementMode.STANDARD, s.mode)
        assertNull(s.pin)
    }

    @Test
    fun `persiste le mode, l'avertissement, le code et le blocage`() = testScope.runTest {
        val store = store()
        val pin = EmergencyPinVerifier(iterations = 1_000).create("123456".toCharArray())
        val block = ActiveBlock(7, 123, Deadline.startingAt(ClockSnapshot(10, 20, 3), 60_000), EnforcementMode.FORCED)
        store.setMode(EnforcementMode.FORCED)
        store.setWarningMinutes(10)
        store.setPin(pin)
        store.setActiveBlock(block)
        val s = store.current()
        assertEquals(EnforcementMode.FORCED, s.mode)
        assertEquals(10, s.warningMinutes)
        assertEquals(pin, s.pin)
        assertEquals(block, s.activeBlock)
        store.setActiveBlock(null)
        assertNull(store.current().activeBlock)
    }

    @Test
    fun `theme clair par defaut puis persiste`() = testScope.runTest {
        val store = store()
        assertEquals(AppTheme.LIGHT, store.current().theme)
        store.setTheme(AppTheme.DARK)
        assertEquals(AppTheme.DARK, store.current().theme)
    }

    @Test
    fun `compteur d'echecs et verrouillage`() = testScope.runTest {
        val store = store()
        val lockout = Deadline.startingAt(ClockSnapshot(0, 0, 1), 30_000)
        store.recordFailure(3, lockout)
        assertEquals(3, store.current().failedAttempts)
        assertEquals(lockout, store.current().lockout)
        store.resetFailures()
        assertEquals(0, store.current().failedAttempts)
        assertNull(store.current().lockout)
        assertTrue(store.current().activeBlock == null)
    }
}
