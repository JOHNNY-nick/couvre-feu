package dev.couvrefeu.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.couvrefeu.R
import dev.couvrefeu.domain.Occurrence
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.domain.model.Schedule
import dev.couvrefeu.ui.common.CfCard
import dev.couvrefeu.ui.common.SectionLabel
import dev.couvrefeu.ui.common.SystemIntents
import dev.couvrefeu.ui.common.WarningBanner
import dev.couvrefeu.ui.common.accentSwitchColors
import dev.couvrefeu.ui.common.daysOf
import dev.couvrefeu.ui.common.formatDuration
import dev.couvrefeu.ui.common.formatMinuteOfDay
import dev.couvrefeu.ui.common.message
import dev.couvrefeu.ui.theme.Tokens
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onSettings: () -> Unit,
    onJournal: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refresh()
    }

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        vm.messages.collect { result -> result.message(context)?.let { snackbar.showSnackbar(it) } }
    }

    Scaffold(
        containerColor = Tokens.Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.app_name),
                        color = Tokens.Accent,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = onJournal) {
                        Icon(Icons.Filled.DateRange, stringResource(R.string.home_journal), tint = Tokens.TextMuted)
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, stringResource(R.string.home_settings), tint = Tokens.TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Tokens.Bg)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                shape = CircleShape,
                containerColor = Tokens.Accent,
                contentColor = Tokens.OnAccent,
                modifier = Modifier.size(64.dp)
            ) { Icon(Icons.Filled.Add, stringResource(R.string.home_add)) }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            item { NextBlockCard(state.next, state.now) }
            item {
                val checks = state.checks
                if (!checks.overlay && state.mode != EnforcementMode.FORCED) {
                    WarningBanner(stringResource(R.string.banner_overlay), stringResource(R.string.action_allow)) {
                        SystemIntents.overlay(context)
                    }
                }
                if (!checks.exactAlarms) {
                    WarningBanner(stringResource(R.string.banner_exact_alarms), stringResource(R.string.action_allow)) {
                        SystemIntents.exactAlarms(context)
                    }
                }
                if (!checks.notifications) {
                    WarningBanner(
                        stringResource(R.string.banner_notifications),
                        stringResource(R.string.action_allow)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            SystemIntents.notificationSettings(context)
                        }
                    }
                }
                if (!checks.fullScreen) {
                    WarningBanner(stringResource(R.string.banner_fullscreen), stringResource(R.string.action_allow)) {
                        SystemIntents.fullScreenIntent(context)
                    }
                }
                if (!checks.admin && state.mode != EnforcementMode.FORCED) {
                    WarningBanner(stringResource(R.string.banner_admin), stringResource(R.string.action_enable)) {
                        SystemIntents.deviceAdmin(context)
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.home_my_schedules)) }
            items(state.schedules, key = { it.id }) { schedule ->
                ScheduleRow(schedule, onClick = { onEdit(schedule.id) }, onToggle = { vm.toggle(schedule, it) })
                Spacer(Modifier.height(10.dp))
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

@Composable
private fun NextBlockCard(next: Occurrence?, now: ZonedDateTime?) {
    CfCard(primary = true, modifier = Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.home_next_block), style = MaterialTheme.typography.titleSmall, color = Tokens.Text)
        Spacer(Modifier.height(12.dp))
        if (next == null || now == null) {
            Text(
                stringResource(R.string.home_no_block),
                style = MaterialTheme.typography.headlineSmall,
                color = Tokens.TextMuted
            )
            Text(
                stringResource(R.string.home_no_block_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.TextMuted
            )
        } else {
            val start = formatMinuteOfDay(next.start.hour * 60 + next.start.minute)
            val end = formatMinuteOfDay(next.end.hour * 60 + next.end.minute)
            Text(
                stringResource(R.string.time_range, start, end),
                style = MaterialTheme.typography.displayMedium,
                color = Tokens.Accent
            )
            val label = dayLabel(next.start, now) + " · " + formatDuration(next.schedule.durationMinutes)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Tokens.TextMuted)
        }
    }
}

@Composable
private fun dayLabel(start: ZonedDateTime, now: ZonedDateTime): String {
    val names = stringArrayResource(R.array.day_names)
    val label = when (start.toLocalDate()) {
        now.toLocalDate() -> stringResource(R.string.home_today)
        now.toLocalDate().plusDays(1) -> stringResource(R.string.home_tomorrow)
        else -> names[start.dayOfWeek.value - 1].replaceFirstChar { it.uppercase() }
    }
    return label
}

@Composable
private fun ScheduleRow(schedule: Schedule, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val title = schedule.label.ifBlank { stringResource(R.string.home_untitled) }
    CfCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = Tokens.Text)
                Text(
                    stringResource(
                        R.string.time_range,
                        formatMinuteOfDay(schedule.startMinuteOfDay),
                        formatMinuteOfDay(schedule.endMinuteOfDay)
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (schedule.enabled) Tokens.Accent else Tokens.TextMuted
                )
                Text(daysSummary(schedule), style = MaterialTheme.typography.bodySmall, color = Tokens.TextMuted)
            }
            val toggleDesc = stringResource(R.string.home_toggle_desc, title)
            Switch(
                checked = schedule.enabled,
                onCheckedChange = onToggle,
                colors = accentSwitchColors(),
                modifier = Modifier.semantics { contentDescription = toggleDesc }
            )
        }
    }
}

@Composable
private fun daysSummary(schedule: Schedule): String {
    val letters = stringArrayResource(R.array.day_letters)
    val base = when {
        schedule.isOneShot -> stringResource(R.string.home_once)
        schedule.daysMask == Schedule.ALL_DAYS_MASK -> stringResource(R.string.home_every_day)
        else -> daysOf(schedule.daysMask).joinToString(" ") { letters[it] }
    }
    return if (schedule.strict) "$base · ${stringResource(R.string.home_strict)}" else base
}
