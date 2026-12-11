package dev.couvrefeu.ui.block

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.couvrefeu.AppContainer
import dev.couvrefeu.system.PinCheck
import dev.couvrefeu.ui.common.errorText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TICK_MS = 1_000L

/**
 * Écran de blocage branché sur le coordinateur : compte à rebours et code de secours.
 * Partagé par [BlockActivity] et par la fenêtre superposée du mode Standard.
 */
@Composable
fun BlockContent(container: AppContainer, onEmergencyCall: () -> Unit) {
    val block by container.coordinator.activeBlock.collectAsState(initial = null)
    var remaining by remember { mutableLongStateOf(0L) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(block) {
        val current = block
        while (current != null) {
            remaining = container.coordinator.remainingMs(current)
            if (remaining <= 0) {
                container.coordinator.checkExpiry()
                break
            }
            delay(TICK_MS)
        }
    }

    BlockScreen(
        remainingMs = remaining,
        pinError = pinError,
        verifying = verifying,
        onEmergencyCall = onEmergencyCall,
        onSubmitCode = { code ->
            verifying = true
            scope.launch {
                val result = container.coordinator.emergencyRelease(code.toCharArray())
                pinError = if (result == PinCheck.Accepted) null else result.errorText(context)
                verifying = false
            }
        },
        onDismissError = { pinError = null }
    )
}
