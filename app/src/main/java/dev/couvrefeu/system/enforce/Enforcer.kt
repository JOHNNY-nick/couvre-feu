package dev.couvrefeu.system.enforce

import android.content.Context
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.domain.model.ReleaseReason
import dev.couvrefeu.system.DeviceState

/** Interface commune aux trois modes de blocage (§6.4). */
interface Enforcer {
    fun start(block: ActiveBlock)

    /** Écran rallumé pendant la plage ; [userPresent] = l'écran de verrouillage vient d'être passé. */
    fun onScreenOn(userPresent: Boolean)

    fun stop(reason: ReleaseReason)
}

class EnforcerFactory(context: Context, private val device: DeviceState) {
    private val standard = StandardEnforcer(context, device, BlockOverlay(context))
    private val lockTask = LockTaskEnforcer(context, device, DevicePolicies(device))
    private val root = RootEnforcer(fallback = standard)

    /**
     * Mode effectif : le mode Forcé exige Device Owner, sinon repli sur Standard.
     * Après un redémarrage, le mode Extinction se replie aussi sur Standard : rééteindre en boucle
     * priverait l'utilisateur des appels d'urgence (F-20, menace M11).
     */
    fun forMode(mode: EnforcementMode, afterReboot: Boolean = false): Enforcer = when (mode) {
        EnforcementMode.FORCED -> if (device.isDeviceOwner()) lockTask else standard
        EnforcementMode.SHUTDOWN -> if (afterReboot) standard else root
        EnforcementMode.STANDARD -> standard
    }
}
