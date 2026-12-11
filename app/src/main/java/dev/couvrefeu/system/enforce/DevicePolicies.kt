package dev.couvrefeu.system.enforce

import android.app.admin.DevicePolicyManager
import android.os.Build
import android.os.UserManager
import dev.couvrefeu.system.DeviceState

/**
 * Politiques Device Owner (§6.2). Appelées uniquement depuis le code interne : aucune activité
 * exportée ne peut les déclencher (menace M07).
 */
class DevicePolicies(private val device: DeviceState) {
    private val dpm get() = device.dpm
    private val admin get() = device.admin

    fun applyBlockPolicies() {
        if (!device.isDeviceOwner()) return
        dpm.setLockTaskPackages(admin, device.lockTaskAllowedPackages())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Menu marche/arrêt conservé (redémarrage = reprise du blocage, M02) ; l'écran de
            // verrouillage de l'utilisateur reste actif (sinon Android le désactive en Lock Task)
            dpm.setLockTaskFeatures(
                admin,
                DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD
            )
        }
        TEMPORARY_RESTRICTIONS.forEach { dpm.addUserRestriction(admin, it) }
        dpm.setUninstallBlocked(admin, device.admin.packageName, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) dpm.setAutoTimeEnabled(admin, true)
    }

    /** Fin de blocage : on lève les restrictions temporaires, la désinstallation reste bloquée. */
    fun clearBlockPolicies() {
        if (!device.isDeviceOwner()) return
        TEMPORARY_RESTRICTIONS.forEach { dpm.clearUserRestriction(admin, it) }
    }

    /** Sortie du mode Device Owner (bouton Réglages, protégé par le code de secours). */
    @Suppress("DEPRECATION") // clearDeviceOwnerApp reste la seule voie pour un DPC hors entreprise
    fun leaveDeviceOwner() {
        if (!device.isDeviceOwner()) return
        clearBlockPolicies()
        dpm.setUninstallBlocked(admin, device.admin.packageName, false)
        dpm.setLockTaskPackages(admin, emptyArray())
        dpm.clearDeviceOwnerApp(device.admin.packageName)
    }

    private companion object {
        val TEMPORARY_RESTRICTIONS = listOf(UserManager.DISALLOW_SAFE_BOOT, UserManager.DISALLOW_FACTORY_RESET)
    }
}
