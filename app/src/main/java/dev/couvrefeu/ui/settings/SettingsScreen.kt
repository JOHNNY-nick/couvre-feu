package dev.couvrefeu.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.couvrefeu.R
import dev.couvrefeu.domain.model.AppTheme
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.system.PinCheck
import dev.couvrefeu.ui.common.CfCard
import dev.couvrefeu.ui.common.PinField
import dev.couvrefeu.ui.common.SectionLabel
import dev.couvrefeu.ui.common.SystemIntents
import dev.couvrefeu.ui.common.errorText
import dev.couvrefeu.ui.theme.SpaceGrotesk
import dev.couvrefeu.ui.theme.Tokens
import kotlinx.coroutines.launch

private val WARNING_CHOICES = listOf(0, 5, 10, 15)
private val THEME_CHOICES = listOf(
    AppTheme.LIGHT to R.string.theme_light,
    AppTheme.DARK to R.string.theme_dark,
    AppTheme.SYSTEM to R.string.theme_system
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit, onChangePin: () -> Unit, onJournal: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        containerColor = Tokens.Bg,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Tokens.Bg)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SectionLabel(stringResource(R.string.settings_mode))
            ModeCard(EnforcementMode.STANDARD, R.string.mode_standard, R.string.mode_standard_desc, state.mode) {
                vm.setMode(EnforcementMode.STANDARD)
            }
            ModeCard(EnforcementMode.FORCED, R.string.mode_forced, R.string.mode_forced_desc, state.mode) {
                if (!vm.setMode(EnforcementMode.FORCED)) dialog = DIALOG_FORCED
            }
            ModeCard(EnforcementMode.SHUTDOWN, R.string.mode_shutdown, R.string.mode_shutdown_desc, state.mode) {
                dialog = DIALOG_SHUTDOWN
            }

            SectionLabel(stringResource(R.string.settings_security))
            CfCard {
                val c = state.checks
                CheckRow(stringResource(R.string.check_exact_alarms), c.exactAlarms) {
                    SystemIntents.exactAlarms(context)
                }
                CheckRow(stringResource(R.string.check_admin), c.admin) { SystemIntents.deviceAdmin(context) }
                CheckRow(stringResource(R.string.check_device_owner), c.deviceOwner, onFix = null)
                CheckRow(stringResource(R.string.check_notifications), c.notifications) {
                    SystemIntents.notificationSettings(context)
                }
                CheckRow(stringResource(R.string.check_fullscreen), c.fullScreen) {
                    SystemIntents.fullScreenIntent(context)
                }
                CheckRow(stringResource(R.string.check_overlay), c.overlay) {
                    SystemIntents.overlay(context)
                }
                CheckRow(stringResource(R.string.check_network), c.noNetwork, onFix = null)
            }

            SectionLabel(stringResource(R.string.settings_theme))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                THEME_CHOICES.forEach { (theme, label) ->
                    FilterChip(
                        selected = state.theme == theme,
                        onClick = { vm.setTheme(theme) },
                        label = { Text(stringResource(label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Tokens.Accent,
                            selectedLabelColor = Tokens.OnAccent,
                            labelColor = Tokens.TextMuted
                        )
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_warning))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WARNING_CHOICES.forEach { minutes ->
                    FilterChip(
                        selected = state.warningMinutes == minutes,
                        onClick = { vm.setWarningMinutes(minutes) },
                        label = {
                            Text(
                                if (minutes == 0) {
                                    stringResource(R.string.settings_warning_none)
                                } else {
                                    stringResource(R.string.settings_minutes, minutes)
                                }
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Tokens.Accent,
                            selectedLabelColor = Tokens.OnAccent,
                            labelColor = Tokens.TextMuted
                        )
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_pin))
            CfCard(onClick = onChangePin) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_pin),
                            color = Tokens.Text,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            stringResource(R.string.settings_pin_desc),
                            color = Tokens.TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        stringResource(R.string.action_edit),
                        color = Tokens.Accent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_journal))
            CfCard(primary = true, onClick = onJournal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stat(
                        stringResource(R.string.hours_short, state.stats.blockedHours),
                        stringResource(R.string.settings_blocked_hours)
                    )
                    Spacer(Modifier.width(24.dp))
                    Stat(state.stats.emergencyExits.toString(), stringResource(R.string.settings_emergency_exits))
                }
            }

            if (state.checks.deviceOwner) {
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = { dialog = DIALOG_LEAVE_OWNER }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_leave_owner), color = Tokens.TextMuted)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.settings_privacy),
                color = Tokens.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                stringResource(R.string.settings_version, state.version),
                color = Tokens.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (dialog) {
        DIALOG_FORCED -> InfoDialog(
            stringResource(R.string.mode_forced_unavailable_title),
            stringResource(R.string.mode_forced_unavailable_text, context.packageName),
            onConfirm = { dialog = null },
            onDismiss = null
        )
        DIALOG_SHUTDOWN -> InfoDialog(
            stringResource(R.string.mode_shutdown_confirm_title),
            stringResource(R.string.mode_shutdown_confirm_text),
            onConfirm = {
                vm.setMode(EnforcementMode.SHUTDOWN)
                dialog = null
            },
            onDismiss = { dialog = null }
        )
        DIALOG_LEAVE_OWNER -> LeaveOwnerDialog(vm, onClose = { dialog = null })
    }
}

private const val DIALOG_FORCED = "forced"
private const val DIALOG_SHUTDOWN = "shutdown"
private const val DIALOG_LEAVE_OWNER = "leave_owner"

@Composable
private fun ModeCard(mode: EnforcementMode, title: Int, desc: Int, selected: EnforcementMode, onSelect: () -> Unit) {
    val isSelected = mode == selected
    CfCard(highlighted = isSelected, onClick = onSelect, modifier = Modifier.padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = Tokens.Text)
                Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = Tokens.TextMuted)
            }
            RadioButton(
                selected = isSelected,
                onClick = onSelect,
                colors = RadioButtonDefaults.colors(selectedColor = Tokens.Accent, unselectedColor = Tokens.TextMuted)
            )
        }
    }
}

@Composable
private fun CheckRow(label: String, ok: Boolean, onFix: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Tokens.Text, modifier = Modifier.weight(1f))
        if (!ok && onFix != null) {
            TextButton(onClick = onFix) { Text(stringResource(R.string.action_allow), color = Tokens.Accent) }
        }
        Icon(
            if (ok) Icons.Filled.Check else Icons.Filled.Close,
            contentDescription = stringResource(if (ok) R.string.check_ok else R.string.check_missing),
            tint = if (ok) Tokens.Success else Tokens.TextMuted
        )
    }
    HorizontalDivider(color = Tokens.Border.copy(alpha = 0.5f))
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, fontFamily = SpaceGrotesk, style = MaterialTheme.typography.headlineMedium, color = Tokens.Accent)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Tokens.TextMuted)
    }
}

@Composable
private fun InfoDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: (() -> Unit)?) {
    AlertDialog(
        onDismissRequest = onDismiss ?: onConfirm,
        containerColor = Tokens.Surface,
        title = { Text(title) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_ok), color = Tokens.Accent) }
        },
        dismissButton = onDismiss?.let {
            { TextButton(onClick = it) { Text(stringResource(R.string.action_cancel)) } }
        }
    )
}

@Composable
private fun LeaveOwnerDialog(vm: SettingsViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Tokens.Surface,
        title = { Text(stringResource(R.string.settings_leave_owner)) },
        text = {
            Column {
                Text(stringResource(R.string.settings_leave_owner_text), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                PinField(code, { code = it }, stringResource(R.string.pin_code), isError = error != null)
                error?.let { Text(it, color = Tokens.Danger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    val result = vm.leaveDeviceOwner(code)
                    code = ""
                    if (result == PinCheck.Accepted) onClose() else error = result.errorText(context)
                }
            }) { Text(stringResource(R.string.action_validate), color = Tokens.Accent) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } }
    )
}
