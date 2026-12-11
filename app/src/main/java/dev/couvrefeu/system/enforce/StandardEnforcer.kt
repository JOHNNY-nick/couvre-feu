package dev.couvrefeu.system.enforce

import android.content.Context
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.ReleaseReason
import dev.couvrefeu.system.DeviceState
import dev.couvrefeu.ui.block.BlockActivity

/**
 * Mode Standard — Device Admin (§6.1).
 * `lockNow()` éteint l'écran : on ne l'appelle qu'au début et quand l'utilisateur passe l'écran
 * de verrouillage, jamais au simple allumage (sinon l'écran de blocage et l'appel d'urgence
 * seraient invisibles).
 */
class StandardEnforcer(private val context: Context, private val device: DeviceState) : Enforcer {
    override fun start(block: ActiveBlock) {
        BlockService.start(context)
        lock()
        BlockActivity.launch(context)
    }

    override fun onScreenOn(userPresent: Boolean) {
        if (userPresent) lock()
        BlockActivity.launch(context)
    }

    override fun stop(reason: ReleaseReason) {
        BlockService.stop(context)
    }

    private fun lock() {
        if (device.isAdminActive()) device.dpm.lockNow()
    }
}
