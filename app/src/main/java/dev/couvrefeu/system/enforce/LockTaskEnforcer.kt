package dev.couvrefeu.system.enforce

import android.content.Context
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.ReleaseReason
import dev.couvrefeu.system.DeviceState
import dev.couvrefeu.ui.block.BlockActivity

/**
 * Mode Forcé — Device Owner + Lock Task (§6.2, ADR 0001).
 * L'écran de blocage s'épingle lui-même (`startLockTask`) : ni accueil, ni notifications, ni autres apps.
 */
class LockTaskEnforcer(
    private val context: Context,
    private val device: DeviceState,
    private val policies: DevicePolicies
) : Enforcer {
    override fun start(block: ActiveBlock) {
        policies.applyBlockPolicies()
        BlockService.start(context)
        BlockActivity.launch(context)
    }

    override fun onScreenOn(userPresent: Boolean) {
        if (device.isDeviceOwner()) BlockActivity.launch(context)
    }

    override fun stop(reason: ReleaseReason) {
        policies.clearBlockPolicies()
        BlockService.stop(context)
    }
}
