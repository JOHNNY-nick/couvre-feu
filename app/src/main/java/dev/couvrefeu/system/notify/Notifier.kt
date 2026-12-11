package dev.couvrefeu.system.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.couvrefeu.R
import dev.couvrefeu.system.receiver.BlockReceiver
import dev.couvrefeu.ui.MainActivity
import dev.couvrefeu.ui.block.BlockActivity
import java.text.DateFormat
import java.util.Date

class Notifier(private val context: Context) {
    private val nm: NotificationManager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BLOCK,
                context.getString(R.string.channel_block),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_block_desc)
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_WARNING,
                context.getString(R.string.channel_warning),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.channel_warning_desc) }
        )
    }

    /** Notification permanente du service de blocage ; l'intent plein écran affiche l'écran de blocage. */
    fun blockNotification(): Notification {
        val block = PendingIntent.getActivity(
            context,
            0,
            BlockActivity.intent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(context, CHANNEL_BLOCK)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.notif_block_title))
            .setContentText(context.getString(R.string.notif_block_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(block)
            .setFullScreenIntent(block, true)
            .build()
    }

    /**
     * Affiche l'écran de blocage via un intent plein écran (seule voie autorisée depuis l'arrière-plan
     * sur Android 10+). L'intent plein écran ne lance l'activité que pour une notification **nouvelle**
     * publiée **écran verrouillé** : on retire puis republie une notification dédiée à chaque fois.
     */
    fun showBlockScreen() {
        val block = PendingIntent.getActivity(
            context,
            1,
            BlockActivity.intent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BLOCK)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.notif_block_title))
            .setContentText(context.getString(R.string.notif_block_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(block)
            .setFullScreenIntent(block, true)
            .setAutoCancel(true)
            .setTimeoutAfter(BLOCK_SCREEN_TIMEOUT_MS)
            .build()
        nm.cancel(BLOCK_SCREEN_NOTIFICATION_ID)
        nm.notify(BLOCK_SCREEN_NOTIFICATION_ID, notification)
    }

    fun cancelBlockScreen() = nm.cancel(BLOCK_SCREEN_NOTIFICATION_ID)

    /** F-30 : avertissement avant le début, avec « Reporter » si la plage n'est pas figée (F-31/F-32). */
    fun showWarning(scheduleId: Long, startWall: Long, allowSkip: Boolean) {
        if (!nm.areNotificationsEnabled()) return
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(startWall))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_WARNING)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.notif_warning_title, time))
            .setContentText(context.getString(R.string.notif_warning_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(startWall - System.currentTimeMillis())
        if (allowSkip) {
            val skip = PendingIntent.getBroadcast(
                context,
                scheduleId.toInt(),
                BlockReceiver.intent(context, BlockReceiver.ACTION_SKIP, scheduleId),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, context.getString(R.string.notif_warning_skip), skip)
        }
        nm.notify(WARNING_ID_BASE + scheduleId.toInt(), builder.build())
    }

    fun cancelWarning(scheduleId: Long) = nm.cancel(WARNING_ID_BASE + scheduleId.toInt())

    companion object {
        const val CHANNEL_BLOCK = "block"
        const val CHANNEL_WARNING = "warning"
        const val BLOCK_NOTIFICATION_ID = 1
        private const val BLOCK_SCREEN_NOTIFICATION_ID = 2
        private const val BLOCK_SCREEN_TIMEOUT_MS = 30_000L
        private const val WARNING_ID_BASE = 1000
    }
}
