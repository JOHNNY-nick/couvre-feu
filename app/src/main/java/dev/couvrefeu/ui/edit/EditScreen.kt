package dev.couvrefeu.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.couvrefeu.BuildConfig
import dev.couvrefeu.R
import dev.couvrefeu.data.repository.SaveResult
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.ui.common.CfCard
import dev.couvrefeu.ui.common.DayChips
import dev.couvrefeu.ui.common.PrimaryButton
import dev.couvrefeu.ui.common.accentSwitchColors
import dev.couvrefeu.ui.common.formatDuration
import dev.couvrefeu.ui.common.formatMinuteOfDay
import dev.couvrefeu.ui.common.message
import dev.couvrefeu.ui.theme.Tokens
import kotlin.math.roundToInt

private const val DURATION_STEP = 15

/** Durées courtes proposées uniquement dans la version de test (debug). */
private val TEST_DURATIONS = listOf(1, 2, 5)
private const val MINUTES_PER_HOUR = 60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: EditViewModel, onDone: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val skippedMessage = stringResource(R.string.msg_skipped)

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                EditEvent.Done -> onDone()
                is EditEvent.Message -> {
                    val text = if (event.result is SaveResult.Saved) skippedMessage else event.result.message(context)
                    text?.let { snackbar.showSnackbar(it) }
                }
            }
        }
    }

    Scaffold(
        containerColor = Tokens.Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(if (state.isNew) R.string.edit_new else R.string.edit_existing),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Tokens.Bg)
            )
        }
    ) { padding ->
        if (!state.loaded) return@Scaffold
        val s = state.schedule
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = s.label,
                onValueChange = { text -> vm.update { it.copy(label = text.take(MAX_LABEL)) } },
                label = { Text(stringResource(R.string.edit_label)) },
                placeholder = { Text(stringResource(R.string.edit_label_hint)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Tokens.Accent,
                    unfocusedBorderColor = Tokens.Border,
                    focusedLabelColor = Tokens.Accent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            CfCard(onClick = { showTimePicker = true }) {
                FieldLabel(stringResource(R.string.edit_start))
                Text(
                    formatMinuteOfDay(s.startMinuteOfDay),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Tokens.Accent
                )
            }
            Spacer(Modifier.height(12.dp))
            DurationCard(s, onChange = { minutes -> vm.update { it.copy(durationMinutes = minutes) } })
            Spacer(Modifier.height(12.dp))
            CfCard {
                FieldLabel(stringResource(R.string.edit_days))
                Spacer(Modifier.height(8.dp))
                DayChips(s.daysMask, onToggle = vm::toggleDay)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.edit_days_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tokens.TextMuted
                )
            }
            Spacer(Modifier.height(12.dp))
            CfCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.edit_strict),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Tokens.Text
                        )
                        Text(
                            stringResource(R.string.edit_strict_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = Tokens.TextMuted
                        )
                    }
                    Switch(
                        checked = s.strict,
                        onCheckedChange = { checked -> vm.update { it.copy(strict = checked) } },
                        colors = accentSwitchColors()
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(stringResource(R.string.action_save), onClick = vm::save, enabled = state.canModify)
            if (!state.isNew) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = vm::skipNext, enabled = state.canModify, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.edit_skip_next), color = Tokens.Accent)
                }
                TextButton(onClick = {
                    confirmDelete = true
                }, enabled = state.canModify, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_delete), color = Tokens.TextMuted)
                }
            }
            if (!state.canModify) {
                Text(
                    stringResource(R.string.msg_locked),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tokens.TextMuted
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showTimePicker) {
        StartTimeDialog(
            initialMinute = state.schedule.startMinuteOfDay,
            onDismiss = { showTimePicker = false },
            onConfirm = { minute ->
                vm.update { it.copy(startMinuteOfDay = minute) }
                showTimePicker = false
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.edit_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete()
                }) { Text(stringResource(R.string.action_delete), color = Tokens.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            containerColor = Tokens.Surface
        )
    }
}

private const val MAX_LABEL = 40

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Tokens.TextMuted)
}

@Composable
private fun DurationCard(s: Schedule, onChange: (Int) -> Unit) {
    CfCard {
        FieldLabel(stringResource(R.string.edit_duration))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatDuration(s.durationMinutes),
                style = MaterialTheme.typography.headlineMedium,
                color = Tokens.Accent
            )
            Spacer(Modifier.padding(start = 10.dp))
            Text(
                stringResource(R.string.edit_duration_max),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.TextMuted,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        val steps = (Schedule.MAX_DURATION_MINUTES - Schedule.MIN_DURATION_MINUTES) / DURATION_STEP - 1
        Slider(
            value = s.durationMinutes.toFloat(),
            onValueChange = { onChange((it / DURATION_STEP).roundToInt() * DURATION_STEP) },
            valueRange = Schedule.MIN_DURATION_MINUTES.toFloat()..Schedule.MAX_DURATION_MINUTES.toFloat(),
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Tokens.Accent,
                activeTrackColor = Tokens.Accent,
                inactiveTrackColor = Tokens.Border,
                activeTickColor = Tokens.Accent,
                inactiveTickColor = Tokens.Border
            )
        )
        if (BuildConfig.DEBUG) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.edit_test_durations), style = MaterialTheme.typography.bodySmall)
                TEST_DURATIONS.forEach { minutes ->
                    FilterChip(
                        selected = s.durationMinutes == minutes,
                        onClick = { onChange(minutes) },
                        label = { Text(formatDuration(minutes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Tokens.Accent,
                            selectedLabelColor = Tokens.OnAccent,
                            labelColor = Tokens.TextMuted
                        )
                    )
                }
            }
        }
        Text(
            stringResource(R.string.edit_ends_at, formatMinuteOfDay(s.endMinuteOfDay)),
            style = MaterialTheme.typography.bodySmall,
            color = Tokens.TextMuted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartTimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val picker = rememberTimePickerState(
        initialHour = initialMinute / MINUTES_PER_HOUR,
        initialMinute = initialMinute % MINUTES_PER_HOUR,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_pick_time)) },
        text = {
            TimePicker(
                state = picker,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Tokens.Surface2,
                    selectorColor = Tokens.Accent,
                    timeSelectorSelectedContainerColor = Tokens.Accent,
                    timeSelectorSelectedContentColor = Tokens.OnAccent,
                    timeSelectorUnselectedContainerColor = Tokens.Surface2
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picker.hour * MINUTES_PER_HOUR + picker.minute) }) {
                Text(stringResource(R.string.action_ok), color = Tokens.Accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        containerColor = Tokens.Surface
    )
}
