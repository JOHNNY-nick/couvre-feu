package dev.couvrefeu.ui.common

import android.content.Context
import dev.couvrefeu.R
import dev.couvrefeu.data.repository.SaveResult

fun SaveResult.message(context: Context): String? = when (this) {
    is SaveResult.Saved -> null
    is SaveResult.Invalid -> context.getString(R.string.msg_invalid)
    is SaveResult.Locked -> context.getString(R.string.msg_locked)
    is SaveResult.Overlap -> context.getString(
        R.string.msg_overlap,
        other.label.ifBlank { context.getString(R.string.home_untitled) }
    )
}
