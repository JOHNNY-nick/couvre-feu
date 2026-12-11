package dev.couvrefeu.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.couvrefeu.AppContainer
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.domain.ScheduleCalculator
import dev.couvrefeu.domain.model.Schedule
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditUiState(
    val schedule: Schedule = DEFAULT,
    val isNew: Boolean = true,
    val loaded: Boolean = false,
    val canModify: Boolean = true
) {
    companion object {
        /** Valeurs de la maquette : 23:30, 8 h, du lundi au vendredi. */
        val DEFAULT = Schedule(
            startMinuteOfDay = 1410,
            durationMinutes = 480,
            daysMask = 0b001_1111
        )
    }
}

sealed interface EditEvent {
    data object Done : EditEvent

    data class Message(val result: SaveResult) : EditEvent
}

class EditViewModel(private val c: AppContainer, private val scheduleId: Long?) : ViewModel() {
    private val _state = MutableStateFlow(EditUiState(loaded = scheduleId == null))
    val state: StateFlow<EditUiState> = _state
    private val eventChannel = Channel<EditEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        if (scheduleId != null) {
            viewModelScope.launch {
                val existing = c.schedules.get(scheduleId)
                _state.value = if (existing == null) {
                    EditUiState(loaded = true)
                } else {
                    EditUiState(
                        existing,
                        isNew = false,
                        loaded = true,
                        ScheduleCalculator.canModify(existing, c.clock.nowZoned())
                    )
                }
            }
        }
    }

    fun update(transform: (Schedule) -> Schedule) = _state.update { it.copy(schedule = transform(it.schedule)) }

    fun toggleDay(index: Int) = update { it.copy(daysMask = it.daysMask xor (1 shl index)) }

    fun save() = run { c.schedules.save(state.value.schedule.copy(label = state.value.schedule.label.trim()), it) }

    fun skipNext() = run(closeOnSuccess = false) { c.coordinator.skipNext(scheduleId ?: 0) }

    fun delete() = run {
        val result = c.schedules.delete(scheduleId ?: 0, it)
        if (result is SaveResult.Saved) c.coordinator.cancelAlarms(scheduleId ?: 0)
        result
    }

    private fun run(closeOnSuccess: Boolean = true, action: suspend (java.time.ZonedDateTime) -> SaveResult) {
        viewModelScope.launch {
            val result = action(c.clock.nowZoned())
            if (result is SaveResult.Saved) {
                c.coordinator.rescheduleAll()
                eventChannel.send(if (closeOnSuccess) EditEvent.Done else EditEvent.Message(result))
            } else {
                eventChannel.send(EditEvent.Message(result))
            }
        }
    }
}
