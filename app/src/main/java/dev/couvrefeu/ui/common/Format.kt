package dev.couvrefeu.ui.common

import dev.couvrefeu.domain.model.Schedule
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_MINUTE = 60
private const val MS_PER_SECOND = 1000L

/** 1410 → « 23:30 ». */
fun formatMinuteOfDay(minuteOfDay: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR)

/** 510 → « 8 h 30 », 480 → « 8 h », 45 → « 45 min ». */
fun formatDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> String.format(Locale.ROOT, "%d h %02d", h, m)
    }
}

/** Compte à rebours « 6:42:15 ». */
fun formatCountdown(remainingMs: Long): String {
    val total = (remainingMs + MS_PER_SECOND - 1) / MS_PER_SECOND
    val h = total / (SECONDS_PER_MINUTE * MINUTES_PER_HOUR)
    val m = total / SECONDS_PER_MINUTE % MINUTES_PER_HOUR
    val s = total % SECONDS_PER_MINUTE
    return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
}

/** Délai court « 30 s », « 5 min ». */
fun formatShortDelay(ms: Long): String {
    val seconds = (ms + MS_PER_SECOND - 1) / MS_PER_SECOND
    return if (seconds <
        SECONDS_PER_MINUTE
    ) {
        "$seconds s"
    } else {
        "${(seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE} min"
    }
}

/** Indices (0 = lundi) des jours sélectionnés. */
fun daysOf(mask: Int): List<Int> = (0 until Schedule.DAYS_PER_WEEK).filter { mask and (1 shl it) != 0 }
