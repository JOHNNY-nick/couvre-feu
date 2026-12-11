package dev.couvrefeu.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.couvrefeu.AppContainer
import dev.couvrefeu.BuildConfig
import dev.couvrefeu.domain.WeeklyStats
import dev.couvrefeu.domain.model.AppTheme
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.system.PinCheck
import dev.couvrefeu.ui.common.DeviceChecks
import dev.couvrefeu.ui.common.checks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val mode: EnforcementMode = EnforcementMode.STANDARD,
    val warningMinutes: Int = 5,
    val theme: AppTheme = AppTheme.LIGHT,
    val checks: DeviceChecks = DeviceChecks(),
    val stats: WeeklyStats = WeeklyStats(0, 0, 0),
    val version: String = BuildConfig.VERSION_NAME
)

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    private val checks = MutableStateFlow(c.device.checks())

    val state: StateFlow<SettingsUiState> =
        combine(c.settings.settings, checks, c.journal.weeklyStats(c.clock.snapshot().wallMs)) { s, checks, stats ->
            SettingsUiState(s.mode, s.warningMinutes, s.theme, checks, stats)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    fun refresh() {
        checks.value = c.device.checks()
    }

    /** Le mode Forcé n'est sélectionnable qu'une fois l'app Device Owner : sinon l'UI affiche la procédure adb. */
    fun setMode(mode: EnforcementMode): Boolean {
        if (mode == EnforcementMode.FORCED && !c.device.isDeviceOwner()) return false
        viewModelScope.launch { c.settings.setMode(mode) }
        return true
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch { c.settings.setTheme(theme) }
    }

    fun setWarningMinutes(minutes: Int) {
        viewModelScope.launch {
            c.settings.setWarningMinutes(minutes)
            c.coordinator.rescheduleAll()
        }
    }

    /** Sortie du mode Device Owner, protégée par le code de secours (§6.2). */
    suspend fun leaveDeviceOwner(pin: String): PinCheck {
        val result = c.coordinator.checkPin(pin.toCharArray())
        if (result == PinCheck.Accepted) {
            c.policies.leaveDeviceOwner()
            if (c.settings.current().mode == EnforcementMode.FORCED) c.settings.setMode(EnforcementMode.STANDARD)
            refresh()
        }
        return result
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
