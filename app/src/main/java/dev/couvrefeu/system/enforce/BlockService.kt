package dev.couvrefeu.system.enforce

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.couvrefeu.CouvreFeuApp
import dev.couvrefeu.system.notify.Notifier
import dev.couvrefeu.system.receiver.ScreenOnReceiver

/**
 * Service de premier plan actif pendant la plage : notification permanente (transparence)
 * et receiver dynamique SCREEN_ON / USER_PRESENT pour le reverrouillage (F-11).
 */
class BlockService : Service() {
    private var screenReceiver: ScreenOnReceiver? = null

    override fun onCreate() {
        super.onCreate()
        val receiver = ScreenOnReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiver = receiver
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as CouvreFeuApp).container
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            Notifier.BLOCK_NOTIFICATION_ID,
            container.notifier.blockNotification(),
            type
        )
        // Redémarré par le système sans blocage en cours : on s'arrête
        container.launch { if (container.settings.current().activeBlock == null) stopSelf() }
        return START_STICKY
    }

    override fun onDestroy() {
        screenReceiver?.let(::unregisterReceiver)
        screenReceiver = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "BlockService"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, BlockService::class.java))
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException (Android 12+) hors fenêtre d'exemption
                Log.w(TAG, "service de blocage non démarré", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BlockService::class.java))
        }
    }
}
