package dev.couvrefeu.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Enregistré dynamiquement par BlockService, uniquement pendant un blocage. */
class ScreenOnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val userPresent = when (intent.action) {
            Intent.ACTION_USER_PRESENT -> true
            Intent.ACTION_SCREEN_ON -> false
            else -> return
        }
        runAsync(context) { it.coordinator.onScreenOn(userPresent) }
    }
}
