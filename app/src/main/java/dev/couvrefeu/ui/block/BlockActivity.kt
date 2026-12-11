package dev.couvrefeu.ui.block

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import dev.couvrefeu.CouvreFeuApp
import dev.couvrefeu.domain.model.EnforcementMode
import dev.couvrefeu.ui.common.SystemIntents
import dev.couvrefeu.ui.theme.CouvreFeuTheme
import kotlinx.coroutines.launch

/**
 * Écran de blocage plein écran (F-10). Non exporté, affiché par-dessus l'écran de verrouillage ;
 * en mode Forcé, il s'épingle en Lock Task Mode (F-12).
 */
class BlockActivity : ComponentActivity() {
    private val container get() = (application as CouvreFeuApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = Unit // retour désactivé pendant le blocage
            }
        )
        setContent {
            CouvreFeuTheme(dark = true) {
                BlockContent(container, onEmergencyCall = { SystemIntents.emergencyCall(this) })
            }
        }
        // Blocage terminé (fin de durée ou code de secours) : on libère l'écran
        lifecycleScope.launch {
            container.coordinator.activeBlock.collect { block ->
                if (block == null) release()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isInFront = true
        container.notifier.cancelBlockScreen()
        lifecycleScope.launch {
            val block = container.settings.current().activeBlock
            if (block == null) {
                release()
            } else if (block.mode == EnforcementMode.FORCED && container.device.isDeviceOwner() && !isInLockTask()) {
                startLockTask()
            }
        }
    }

    override fun onPause() {
        isInFront = false
        super.onPause()
    }

    private fun release() {
        if (isInLockTask()) stopLockTask()
        finishAndRemoveTask()
    }

    private fun isInLockTask(): Boolean =
        getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        /** Lu par la surveillance de [dev.couvrefeu.system.enforce.BlockOverlay]. */
        @Volatile
        var isInFront = false
            private set

        /** Ramène l'écran de blocage devant l'appli courante (autorisé grâce au droit de superposition). */
        fun bringToFront(context: Context) {
            try {
                context.startActivity(intent(context))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "écran de blocage indisponible", e)
            }
        }

        fun intent(context: Context): Intent = Intent(context, BlockActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )

        private const val TAG = "BlockActivity"

        /** `lockNow()` est asynchrone : on laisse l'écran de verrouillage apparaître avant de republier. */
        private const val FULL_SCREEN_DELAY_MS = 1_200L

        /**
         * Affiche l'écran de blocage. Le lancement direct ne réussit que si l'app y est autorisée
         * (Device Owner, app au premier plan) ; sinon l'intent plein écran prend le relais.
         * Avant le premier déverrouillage (direct boot), l'activité n'est pas résolvable : le service et
         * l'écran de verrouillage tiennent le blocage jusqu'à USER_PRESENT.
         */
        fun launch(context: Context) {
            if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
            try {
                context.startActivity(intent(context))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "écran de blocage indisponible", e)
            }
            val notifier = (context.applicationContext as CouvreFeuApp).container.notifier
            Handler(Looper.getMainLooper()).postDelayed(notifier::showBlockScreen, FULL_SCREEN_DELAY_MS)
        }
    }
}
