package dev.couvrefeu.system.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import dev.couvrefeu.R
import dev.couvrefeu.system.receiver.runAsync

/**
 * Device Admin / Device Owner. Exporté mais protégé par BIND_DEVICE_ADMIN : seul le système
 * peut l'appeler. Politique demandée : force-lock uniquement (moindre privilège).
 */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        context.getString(R.string.admin_disable_warning)

    /** Désactivation pendant un blocage = tentative de contournement journalisée (M04). */
    override fun onDisabled(context: Context, intent: Intent) {
        runAsync(context) { it.coordinator.onAdminDisabled() }
    }
}
