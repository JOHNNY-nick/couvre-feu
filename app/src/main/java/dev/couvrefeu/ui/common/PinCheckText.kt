package dev.couvrefeu.ui.common

import android.content.Context
import dev.couvrefeu.R
import dev.couvrefeu.system.PinCheck

fun PinCheck.errorText(context: Context): String? = when (this) {
    PinCheck.Accepted -> null
    PinCheck.NoPin -> context.getString(R.string.block_code_wrong)
    is PinCheck.Rejected ->
        if (lockoutMs > 0) {
            context.getString(R.string.block_code_wrong_wait, formatShortDelay(lockoutMs))
        } else {
            context.getString(R.string.block_code_wrong)
        }
    is PinCheck.LockedOut -> context.getString(R.string.block_code_locked, formatShortDelay(remainingMs))
}
