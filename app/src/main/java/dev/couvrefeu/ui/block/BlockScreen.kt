package dev.couvrefeu.ui.block

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.couvrefeu.R
import dev.couvrefeu.ui.common.PinField
import dev.couvrefeu.ui.common.formatCountdown
import dev.couvrefeu.ui.theme.Tokens

/**
 * Écran de blocage : ferme mais bienveillant. L'appel d'urgence est toujours visible (F-20) ;
 * le code de secours est un lien discret, la friction est voulue (docs/04-design.md).
 */
@Composable
fun BlockScreen(
    remainingMs: Long,
    pinError: String?,
    verifying: Boolean,
    onEmergencyCall: () -> Unit,
    onSubmitCode: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var showCode by remember { mutableStateOf(false) }
    Surface(color = Tokens.BgBlock, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .systemBarsPadding()
                .padding(horizontal = 28.dp)
        ) {
            val moon = stringResource(R.string.block_moon_desc)
            MoonIcon(
                Modifier
                    .size(180.dp)
                    .semantics { contentDescription = moon }
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.block_title).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = Tokens.Text,
                textAlign = TextAlign.Center
            )
            Text(
                stringResource(R.string.block_rest),
                style = MaterialTheme.typography.bodyLarge,
                color = Tokens.TextMuted
            )
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.block_back_in),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.TextMuted
            )
            Text(
                formatCountdown(remainingMs),
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                color = Tokens.Accent,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Text(
                stringResource(R.string.block_remaining),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.TextMuted
            )
            Spacer(Modifier.height(36.dp))
            Button(
                onClick = onEmergencyCall,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Tokens.Danger, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Icon(Icons.Filled.Call, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.block_emergency_call).uppercase(), fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { showCode = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.block_emergency_code), color = Tokens.Accent)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.block_journal_notice),
                style = MaterialTheme.typography.bodySmall,
                color = Tokens.TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
    if (showCode) {
        EmergencyCodeDialog(
            error = pinError,
            verifying = verifying,
            onSubmit = onSubmitCode,
            onDismiss = {
                showCode = false
                onDismissError()
            }
        )
    }
}

@Composable
private fun EmergencyCodeDialog(error: String?, verifying: Boolean, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tokens.Surface,
        title = { Text(stringResource(R.string.block_code_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.block_code_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tokens.TextMuted
                )
                Spacer(Modifier.height(12.dp))
                PinField(code, { code = it }, stringResource(R.string.pin_code), isError = error != null)
                if (error != null) {
                    Text(
                        error,
                        color = Tokens.Danger,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !verifying && code.isNotEmpty(),
                onClick = {
                    onSubmit(code)
                    code = ""
                }
            ) { Text(stringResource(R.string.action_validate), color = Tokens.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
