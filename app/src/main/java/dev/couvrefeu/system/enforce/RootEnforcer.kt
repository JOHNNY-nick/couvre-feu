package dev.couvrefeu.system.enforce

import android.util.Log
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.ReleaseReason
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Mode Extinction — root, expérimental (§6.3).
 * Le téléphone ne se rallume pas tout seul. Sans root accordé, repli sur le mode Standard.
 * Commande fixe, aucune entrée utilisateur : pas d'injection possible.
 */
class RootEnforcer(private val fallback: Enforcer) : Enforcer {
    override fun start(block: ActiveBlock) {
        if (!powerOff()) fallback.start(block)
    }

    override fun onScreenOn(userPresent: Boolean) = fallback.onScreenOn(userPresent)

    override fun stop(reason: ReleaseReason) = fallback.stop(reason)

    private fun powerOff(): Boolean = try {
        val process = ProcessBuilder("su", "-c", "reboot -p").redirectErrorStream(true).start()
        process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0
    } catch (e: IOException) {
        Log.w(TAG, "root indisponible, repli sur le mode Standard", e)
        false
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        Log.w(TAG, "extinction interrompue", e)
        false
    }

    private companion object {
        const val TAG = "RootEnforcer"
        const val TIMEOUT_SECONDS = 15L
    }
}
