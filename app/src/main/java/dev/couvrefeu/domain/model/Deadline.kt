package dev.couvrefeu.domain.model

/** Lecture instantanée des horloges du système. */
data class ClockSnapshot(
    /** `SystemClock.elapsedRealtime()` : insensible à l'heure système, remis à zéro au redémarrage. */
    val elapsedMs: Long,
    /** `System.currentTimeMillis()` : modifiable par l'utilisateur. */
    val wallMs: Long,
    /** `Settings.Global.BOOT_COUNT`, ou -1 si indisponible. */
    val bootCount: Int
)

/**
 * Échéance à double référence (§4.1 du cahier technique, menace M01).
 *
 * Tant que le téléphone n'a pas redémarré, seule l'horloge monotone compte : changer l'heure
 * système ne raccourcit rien. Après un redémarrage, on retombe sur l'heure murale.
 * Le temps restant ne dépasse jamais la durée initiale (un recul d'horloge ne peut pas
 * prolonger le blocage au-delà du plafond, menace M11).
 */
data class Deadline(
    val startElapsed: Long,
    val endElapsed: Long,
    val endWall: Long,
    val bootCount: Int
) {
    val durationMs: Long get() = endElapsed - startElapsed

    fun isSameBoot(now: ClockSnapshot): Boolean {
        val countMatches = bootCount < 0 || now.bootCount < 0 || bootCount == now.bootCount
        return countMatches && now.elapsedMs >= startElapsed
    }

    fun remainingMs(now: ClockSnapshot): Long {
        val raw = if (isSameBoot(now)) endElapsed - now.elapsedMs else endWall - now.wallMs
        return raw.coerceIn(0, durationMs)
    }

    fun isExpired(now: ClockSnapshot): Boolean = remainingMs(now) == 0L

    companion object {
        fun startingAt(now: ClockSnapshot, durationMs: Long): Deadline {
            require(durationMs >= 0) { "durée négative" }
            return Deadline(
                startElapsed = now.elapsedMs,
                endElapsed = now.elapsedMs + durationMs,
                endWall = now.wallMs + durationMs,
                bootCount = now.bootCount
            )
        }
    }
}
