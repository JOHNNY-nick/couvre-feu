package dev.couvrefeu.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Déclenchement des plages. Non exporté : seul un PendingIntent de l'application peut l'atteindre
 * (menace M05 ; `adb shell am broadcast` depuis une autre app est rejeté).
 */
class BlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ACTIONS) return
        val id = intent.getLongExtra(EXTRA_ID, -1)
        runAsync(context) { c ->
            when (action) {
                ACTION_START -> c.coordinator.onStartAlarm(id)
                ACTION_WARN -> c.coordinator.onWarningAlarm(id)
                ACTION_END -> c.coordinator.checkExpiry()
                ACTION_SKIP -> c.coordinator.skipNext(id)
            }
        }
    }

    companion object {
        const val ACTION_START = "dev.couvrefeu.action.START"
        const val ACTION_WARN = "dev.couvrefeu.action.WARN"
        const val ACTION_END = "dev.couvrefeu.action.END"
        const val ACTION_SKIP = "dev.couvrefeu.action.SKIP"
        const val EXTRA_ID = "dev.couvrefeu.extra.SCHEDULE_ID"
        private val ACTIONS = setOf(ACTION_START, ACTION_WARN, ACTION_END, ACTION_SKIP)

        fun intent(context: Context, action: String, scheduleId: Long): Intent =
            Intent(context, BlockReceiver::class.java).setAction(action).putExtra(EXTRA_ID, scheduleId)
    }
}
