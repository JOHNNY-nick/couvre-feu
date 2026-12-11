package dev.couvrefeu.ui.common

import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import dev.couvrefeu.R
import dev.couvrefeu.system.admin.AdminReceiver

/** Ouvre les écrans système où l'utilisateur accorde lui-même les droits. */
object SystemIntents {
    private const val TAG = "SystemIntents"

    fun exactAlarms(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            open(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)))
        }
    }

    fun fullScreenIntent(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            open(context, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context)))
        }
    }

    fun overlay(context: Context) {
        open(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context)))
    }

    fun notificationSettings(context: Context) {
        open(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }

    fun deviceAdmin(context: Context) {
        open(
            context,
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(context, AdminReceiver::class.java))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, context.getString(R.string.admin_explanation))
        )
    }

    /** Numéroteur d'urgence, accessible même écran verrouillé (F-20) ; repli sur le numéroteur. */
    fun emergencyCall(context: Context) {
        val emergency = Intent(EMERGENCY_DIAL_ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!open(context, emergency)) {
            open(context, Intent(Intent.ACTION_DIAL, "tel:112".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun packageUri(context: Context) = "package:${context.packageName}".toUri()

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "écran système indisponible : ${intent.action}", e)
        false
    }

    private const val EMERGENCY_DIAL_ACTION = "com.android.phone.EmergencyDialer.DIAL"
}
