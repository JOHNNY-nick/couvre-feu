package dev.couvrefeu.system.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.couvrefeu.system.DeviceState
import dev.couvrefeu.system.receiver.BlockReceiver
import dev.couvrefeu.ui.MainActivity

/**
 * Planification via AlarmManager (§5 du cahier technique).
 * Intents explicites + PendingIntent immuables partout (menaces M05, M06).
 */
class AlarmScheduler(private val context: Context, private val device: DeviceState) {
    private val am: AlarmManager = context.getSystemService(AlarmManager::class.java)

    /** Début de plage : setAlarmClock, le plus fiable en Doze, et visible (icône réveil). */
    fun scheduleStart(scheduleId: Long, triggerAtWall: Long) {
        val operation = receiverIntent(BlockReceiver.ACTION_START, scheduleId)
        if (device.canScheduleExactAlarms()) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtWall, showIntent()), operation)
        } else {
            // Repli inexact : l'accueil affiche la carte « Alarmes exactes non autorisées »
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWall, operation)
        }
    }

    fun scheduleWarning(scheduleId: Long, triggerAtWall: Long) {
        val operation = receiverIntent(BlockReceiver.ACTION_WARN, scheduleId)
        if (device.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWall, operation)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWall, operation)
        }
    }

    /** Fin de blocage sur l'horloge monotone : changer l'heure ne l'avance pas (M01). */
    fun scheduleEnd(endElapsed: Long) {
        val operation = receiverIntent(BlockReceiver.ACTION_END, 0)
        if (device.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endElapsed, operation)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endElapsed, operation)
        }
    }

    fun cancel(scheduleId: Long) {
        am.cancel(receiverIntent(BlockReceiver.ACTION_START, scheduleId))
        am.cancel(receiverIntent(BlockReceiver.ACTION_WARN, scheduleId))
    }

    fun cancelEnd() = am.cancel(receiverIntent(BlockReceiver.ACTION_END, 0))

    private fun receiverIntent(action: String, scheduleId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        scheduleId.toInt(),
        BlockReceiver.intent(context, action, scheduleId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun showIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE
    )
}
