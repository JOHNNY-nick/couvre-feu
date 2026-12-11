package dev.couvrefeu.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.Settings
import android.telecom.TelecomManager
import dev.couvrefeu.system.admin.AdminReceiver

/** Lecture de l'état du système : droits accordés, rôle d'administrateur, etc. */
class DeviceState(private val context: Context) {
    val dpm: DevicePolicyManager = context.getSystemService(DevicePolicyManager::class.java)
    val admin = ComponentName(context, AdminReceiver::class.java)

    fun isAdminActive(): Boolean = dpm.isAdminActive(admin)

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun canUseFullScreenIntent(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /** Fenêtre de blocage superposée (mode Standard) : impossible à quitter avec Accueil ou Récents. */
    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun notificationsAllowed(): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /** NF-S01 : vérifié à l'exécution pour l'affichage « Accès réseau : aucun ». */
    fun hasNetworkPermission(): Boolean =
        context.packageManager.checkPermission(Manifest.permission.INTERNET, context.packageName) ==
            PackageManager.PERMISSION_GRANTED

    fun isUserUnlocked(): Boolean = context.getSystemService(UserManager::class.java).isUserUnlocked

    /** Applications autorisées en Lock Task : numéroteur et urgences (F-20), réveil (F-23). */
    fun lockTaskAllowedPackages(): Array<String> {
        val pm = context.packageManager
        val dialer = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        val clock = pm.resolveActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return listOfNotNull(context.packageName, dialer, clock, EMERGENCY_DIALER_PACKAGE, TELECOM_PACKAGE)
            .distinct()
            .toTypedArray()
    }

    companion object {
        const val EMERGENCY_DIALER_PACKAGE = "com.android.phone"
        const val TELECOM_PACKAGE = "com.android.server.telecom"
    }
}
