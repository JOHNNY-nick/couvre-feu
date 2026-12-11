package dev.couvrefeu.ui.journal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.couvrefeu.AppContainer
import dev.couvrefeu.R
import dev.couvrefeu.domain.WeeklyStats
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.JournalEvent
import dev.couvrefeu.ui.common.CfCard
import dev.couvrefeu.ui.common.SectionLabel
import dev.couvrefeu.ui.theme.Tokens
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class JournalUiState(val events: List<JournalEvent> = emptyList(), val stats: WeeklyStats = WeeklyStats(0, 0, 0))

class JournalViewModel(c: AppContainer) : ViewModel() {
    val state: StateFlow<JournalUiState> =
        combine(c.journal.recent(), c.journal.weeklyStats(c.clock.snapshot().wallMs)) { events, stats ->
            JournalUiState(events, stats)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), JournalUiState())

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(vm: JournalViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    Scaffold(
        containerColor = Tokens.Bg,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.journal_title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Tokens.Bg)
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            item {
                CfCard(primary = true) {
                    Text(stringResource(R.string.settings_journal), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Column {
                            Text(
                                stringResource(R.string.hours_short, state.stats.blockedHours),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Tokens.Accent
                            )
                            Text(
                                stringResource(R.string.settings_blocked_hours),
                                style = MaterialTheme.typography.bodySmall,
                                color = Tokens.TextMuted
                            )
                        }
                        Spacer(Modifier.width(24.dp))
                        Column {
                            Text(
                                state.stats.emergencyExits.toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Tokens.Accent
                            )
                            Text(
                                stringResource(R.string.settings_emergency_exits),
                                style = MaterialTheme.typography.bodySmall,
                                color = Tokens.TextMuted
                            )
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.journal_title)) }
            if (state.events.isEmpty()) {
                item { Text(stringResource(R.string.journal_empty), color = Tokens.TextMuted) }
            }
            items(state.events, key = { it.id }) { event ->
                EventRow(event, format.format(Date(event.wallClock)))
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun EventRow(event: JournalEvent, time: String) {
    val alert = event.type == EventType.EMERGENCY_EXIT || event.type == EventType.BYPASS_ATTEMPT
    CfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(event.type.label()), color = if (alert) Tokens.Accent else Tokens.Text)
                val detail = when (event.detail) {
                    "time_changed" -> stringResource(R.string.event_detail_time)
                    "admin_disabled" -> stringResource(R.string.event_detail_admin)
                    else -> null
                }
                Text(
                    listOfNotNull(time, detail).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tokens.TextMuted
                )
            }
            event.durationMinutes?.let {
                Text(
                    stringResource(R.string.event_minutes, it),
                    style = MaterialTheme.typography.labelMedium,
                    color = Tokens.TextMuted
                )
            }
        }
    }
}

private fun EventType.label(): Int = when (this) {
    EventType.BLOCK_STARTED -> R.string.event_block_started
    EventType.BLOCK_ENDED -> R.string.event_block_ended
    EventType.EMERGENCY_EXIT -> R.string.event_emergency_exit
    EventType.BYPASS_ATTEMPT -> R.string.event_bypass_attempt
    EventType.REBOOT_RESUME -> R.string.event_reboot_resume
    EventType.OCCURRENCE_SKIPPED -> R.string.event_skipped
}
