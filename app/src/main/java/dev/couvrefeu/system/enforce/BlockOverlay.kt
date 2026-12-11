package dev.couvrefeu.system.enforce

import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.couvrefeu.CouvreFeuApp
import dev.couvrefeu.ui.block.BlockActivity
import dev.couvrefeu.ui.block.BlockContent
import dev.couvrefeu.ui.common.SystemIntents
import dev.couvrefeu.ui.theme.CouvreFeuTheme
import kotlinx.coroutines.launch

/**
 * Écran de blocage dans une fenêtre « par-dessus les autres applis » (mode Standard, menace M02).
 * Contrairement à une activité, cette fenêtre ne disparaît ni avec Accueil, ni avec Récents :
 * toute application ouverte passe dessous. Exige le droit SYSTEM_ALERT_WINDOW, accordé par
 * l'utilisateur ; sans lui, on revient à l'activité de blocage.
 *
 * Certaines applis système (Réglages, installateur) masquent toutes les fenêtres superposées,
 * par sécurité : une surveillance ramène alors l'activité de blocage au premier plan en moins
 * d'une seconde ([watchdog]), ce qui empêche d'atteindre « Forcer l'arrêt ».
 *
 * L'appel d'urgence retire la fenêtre le temps de composer le numéro ([EMERGENCY_GRACE_MS]),
 * et tant qu'un appel est en cours.
 */
class BlockOverlay(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val windows = app.getSystemService(WindowManager::class.java)

    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null

    /** Fenêtre retirée pour un appel d'urgence : [show] ne la remet pas avant [reshow]. */
    @Volatile private var emergencyPause = false

    fun isAllowed(): Boolean = Settings.canDrawOverlays(app)

    /**
     * Affiche la fenêtre (idempotent, thread quelconque).
     * @return `true` si la fenêtre tient le blocage, `false` s'il faut se rabattre sur l'activité.
     */
    fun show(): Boolean {
        if (!isAllowed() || !app.getSystemService(UserManager::class.java).isUserUnlocked) return false
        if (!emergencyPause) main.post(::attach)
        return true
    }

    fun hide() {
        main.post {
            main.removeCallbacks(reshow)
            emergencyPause = false
            detach()
        }
    }

    private fun attach() {
        if (view != null || emergencyPause) return
        val container = (app as CouvreFeuApp).container
        val lifecycleOwner = OverlayOwner().apply { start() }
        val compose = ComposeView(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent { CouvreFeuTheme(dark = true) { BlockContent(container, onEmergencyCall = ::emergencyCall) } }
        }
        try {
            windows.addView(compose, layoutParams())
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "fenêtre de blocage refusée", e)
            lifecycleOwner.destroy()
            return
        }
        view = compose
        owner = lifecycleOwner
        main.removeCallbacks(watchdog)
        main.post(watchdog)
        // Fin du blocage (durée écoulée ou code de secours) : on retire la fenêtre
        lifecycleOwner.lifecycleScope.launch {
            container.coordinator.activeBlock.collect { if (it == null) detach() }
        }
    }

    private fun detach() {
        main.removeCallbacks(watchdog)
        view?.let { windows.removeViewImmediate(it) }
        owner?.destroy()
        view = null
        owner = null
    }

    private fun emergencyCall() {
        emergencyPause = true
        detach()
        SystemIntents.emergencyCall(app)
        main.removeCallbacks(reshow)
        main.postDelayed(reshow, EMERGENCY_GRACE_MS)
    }

    /** Tant que la fenêtre est affichée : l'activité de blocage doit rester au premier plan. */
    private val watchdog = object : Runnable {
        override fun run() {
            if (view == null) return
            if (app.getSystemService(PowerManager::class.java).isInteractive && !BlockActivity.isInFront) {
                BlockActivity.bringToFront(app)
            }
            main.postDelayed(this, WATCHDOG_MS)
        }
    }

    private val reshow = object : Runnable {
        override fun run() {
            if (inCall()) {
                main.postDelayed(this, CALL_POLL_MS)
                return
            }
            emergencyPause = false
            val container = (app as CouvreFeuApp).container
            container.launch { if (container.settings.current().activeBlock != null) show() }
        }
    }

    private fun inCall(): Boolean {
        val mode = app.getSystemService(AudioManager::class.java).mode
        return mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
    }

    private fun layoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE
    ).apply {
        // Fenêtre focalisable : le clavier du code de secours doit pouvoir s'ouvrir, « Retour » est absorbé
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        title = "Couvre-Feu"
        // Couvre aussi les barres d'état et de navigation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    /** Cycle de vie minimal exigé par Compose hors d'une activité. */
    private class OverlayOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
        override val viewModelStore = ViewModelStore()

        fun start() {
            savedState.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }

    private companion object {
        const val TAG = "BlockOverlay"
        const val EMERGENCY_GRACE_MS = 45_000L
        const val CALL_POLL_MS = 5_000L
        const val WATCHDOG_MS = 800L
    }
}
