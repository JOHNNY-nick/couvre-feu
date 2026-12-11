package dev.couvrefeu.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import dev.couvrefeu.AppContainer
import dev.couvrefeu.R
import dev.couvrefeu.system.PinCheck
import dev.couvrefeu.ui.common.PinField
import dev.couvrefeu.ui.common.PrimaryButton
import dev.couvrefeu.ui.common.errorText
import dev.couvrefeu.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PinSaveResult {
    data object Saved : PinSaveResult

    data object BadFormat : PinSaveResult

    data object Mismatch : PinSaveResult

    data class WrongCurrent(val check: PinCheck) : PinSaveResult
}

/** Création (F-21) ou modification du code de secours. */
class PinViewModel(private val c: AppContainer) : ViewModel() {
    suspend fun save(current: String?, newPin: String, confirm: String): PinSaveResult {
        val pin = newPin.toCharArray()
        val formatError = when {
            !c.pinVerifier.isValidFormat(pin) -> PinSaveResult.BadFormat
            newPin != confirm -> PinSaveResult.Mismatch
            else -> null
        }
        if (formatError != null) return formatError
        // Le code actuel n'est vérifié qu'ensuite : une faute de frappe sur le nouveau ne coûte pas un essai
        val currentCheck = current?.let { c.coordinator.checkPin(it.toCharArray()) }
        if (currentCheck != null && currentCheck != PinCheck.Accepted && currentCheck != PinCheck.NoPin) {
            return PinSaveResult.WrongCurrent(currentCheck)
        }
        val hash = withContext(Dispatchers.Default) { c.pinVerifier.create(pin) }
        pin.fill('\u0000')
        c.settings.setPin(hash)
        return PinSaveResult.Saved
    }
}

@Composable
fun PinSetupScreen(vm: PinViewModel, changing: Boolean, onDone: () -> Unit, onCancel: (() -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var current by rememberSaveable { mutableStateOf("") }
    var newPin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by rememberSaveable { mutableStateOf(false) }

    Surface(color = Tokens.Bg, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .systemBarsPadding()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (!changing) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = Tokens.Accent
                )
                Text(stringResource(R.string.slogan), style = MaterialTheme.typography.titleMedium, color = Tokens.Text)
                Spacer(Modifier.height(32.dp))
            }
            Text(
                stringResource(if (changing) R.string.pin_change_title else R.string.pin_setup_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Tokens.Text
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.pin_setup_text),
                style = MaterialTheme.typography.bodyMedium,
                color = Tokens.TextMuted
            )
            Spacer(Modifier.height(20.dp))
            if (changing) {
                PinField(current, { current = it }, stringResource(R.string.pin_current), Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            PinField(newPin, { newPin = it }, stringResource(R.string.pin_new), Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            PinField(
                confirm,
                { confirm = it },
                stringResource(R.string.pin_confirm),
                Modifier.fillMaxWidth(),
                isError =
                error != null
            )
            error?.let {
                Text(
                    it,
                    color = Tokens.Danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(stringResource(R.string.action_save), enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    val result = vm.save(if (changing) current else null, newPin, confirm)
                    busy = false
                    error = when (result) {
                        PinSaveResult.Saved -> null
                        PinSaveResult.BadFormat -> context.getString(R.string.pin_error_format)
                        PinSaveResult.Mismatch -> context.getString(R.string.pin_error_mismatch)
                        is PinSaveResult.WrongCurrent -> result.check.errorText(context)
                    }
                    if (result == PinSaveResult.Saved) onDone()
                }
            })
            onCancel?.let {
                TextButton(onClick = it, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_cancel), color = Tokens.TextMuted)
                }
            }
        }
    }
}
