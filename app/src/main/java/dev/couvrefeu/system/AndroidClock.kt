package dev.couvrefeu.system

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dev.couvrefeu.domain.ClockSource
import dev.couvrefeu.domain.model.ClockSnapshot
import java.time.ZoneId

class AndroidClock(private val context: Context) : ClockSource {
    override fun snapshot() = ClockSnapshot(
        elapsedMs = SystemClock.elapsedRealtime(),
        wallMs = System.currentTimeMillis(),
        bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    )

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
