package dev.couvrefeu.system.receiver

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Changement d'heure / de fuseau : journalisé comme tentative de contournement pendant un blocage (M01). */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                runAsync(context) { it.coordinator.onTimeChanged() }
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                runAsync(context) { it.coordinator.rescheduleAll() }
            else -> Unit
        }
    }
}
