package dev.couvrefeu.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.couvrefeu.AppContainer
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.domain.Occurrence
import dev.couvrefeu.domain.ScheduleCalculator
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.ui.common.DeviceChecks
import dev.couvrefeu.ui.common.checks
import java.time.ZonedDateTime
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val schedules: List<Schedule> = emptyList(),
    val next: Occurrence? = null,
    val now: ZonedDateTime? = null,
    val checks: DeviceChecks = DeviceChecks(),
    val mode: EnforcementMode = EnforcementMode.STANDARD
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val checks = MutableStateFlow(c.device.checks())
    private val minuteTicker = flow {
        while (true) {
            emit(Unit)
            delay(TICK_MS)
        }
    }
    private val messageChannel = Channel<SaveResult>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    val state: StateFlow<HomeUiState> =
        combine(c.schedules.schedules, c.settings.settings, checks, minuteTicker) { list, settings, checks, _ ->
            val now = c.clock.nowZoned()
            HomeUiState(list, ScheduleCalculator.nextBlock(list, now), now, checks, settings.mode)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    fun refresh() {
        checks.value = c.device.checks()
        viewModelScope.launch { c.coordinator.rescheduleAll() }
    }

    fun toggle(schedule: Schedule, enabled: Boolean) {
        viewModelScope.launch {
            val result = c.schedules.setEnabled(schedule.id, enabled, c.clock.nowZoned())
            if (result is SaveResult.Saved) c.coordinator.rescheduleAll() else messageChannel.send(result)
        }
    }

    private companion object {
        const val TICK_MS = 60_000L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
