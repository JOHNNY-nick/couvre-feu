package dev.couvrefeu.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import dev.couvrefeu.AppContainer
import dev.couvrefeu.CouvreFeuApp

/** Exécute un traitement asynchrone dans un receiver en gardant le processus éveillé (goAsync). */
internal fun BroadcastReceiver.runAsync(context: Context, block: suspend (AppContainer) -> Unit) {
    val container = (context.applicationContext as CouvreFeuApp).container
    val pending = goAsync()
    container.launch {
        try {
            block(container)
        } finally {
            pending.finish()
        }
    }
}
