package dev.couvrefeu.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Exporté (obligatoire pour BOOT_COMPLETED) : l'action est vérifiée, tout le reste est ignoré.
 * LOCKED_BOOT_COMPLETED reprend le blocage avant même le premier déverrouillage (M02).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> runAsync(context) { it.coordinator.onBoot(lockedBoot = true) }
            Intent.ACTION_BOOT_COMPLETED -> runAsync(context) { it.coordinator.onBoot(lockedBoot = false) }
            Intent.ACTION_MY_PACKAGE_REPLACED -> runAsync(context) { it.coordinator.onPackageReplaced() }
            else -> Unit
        }
    }
}
