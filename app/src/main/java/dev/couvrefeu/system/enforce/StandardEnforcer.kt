package dev.couvrefeu.system.enforce

import android.content.Context
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.ReleaseReason
import dev.couvrefeu.system.DeviceState
import dev.couvrefeu.ui.block.BlockActivity

/**
 * Mode Standard — Device Admin (§6.1).
 * L'écran de blocage vit de préférence dans une fenêtre superposée ([BlockOverlay]) que ni Accueil
 * ni Récents ne peuvent fermer ; sans le droit correspondant, on se rabat sur l'activité.
 *
 * `lockNow()` éteint l'écran : on ne l'appelle qu'au début et quand l'utilisateur passe l'écran
 * de verrouillage, jamais au simple allumage (sinon l'écran de blocage et l'appel d'urgence
 * seraient invisibles).
 */
class StandardEnforcer(
    private val context: Context,
    private val device: DeviceState,
    private val overlay: BlockOverlay
) : Enforcer {
    override fun start(block: ActiveBlock) {
        BlockService.start(context)
        lock()
        if (!overlay.show()) BlockActivity.launch(context)
    }

    override fun onScreenOn(userPresent: Boolean) {
        // La fenêtre superposée couvre déjà tout : inutile de reverrouiller
        if (overlay.show()) return
        if (userPresent) lock()
        BlockActivity.launch(context)
    }

    override fun stop(reason: ReleaseReason) {
        overlay.hide()
        BlockService.stop(context)
    }

    private fun lock() {
        if (device.isAdminActive()) device.dpm.lockNow()
    }
}
