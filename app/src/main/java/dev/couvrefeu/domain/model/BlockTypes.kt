package dev.couvrefeu.domain.model

/** Méthode de blocage choisie dans les réglages (§6 du cahier technique). */
enum class EnforcementMode {
    /** Device Admin : verrouillage + reverrouillage à chaque réveil de l'écran. */
    STANDARD,

    /** Device Owner + Lock Task Mode, sans root. */
    FORCED,

    /** Extinction via root (expérimental). */
    SHUTDOWN
}

enum class ReleaseReason { EXPIRED, EMERGENCY_CODE }

/** Types d'événements du journal local (aucune donnée personnelle). */
enum class EventType {
    BLOCK_STARTED,
    BLOCK_ENDED,
    EMERGENCY_EXIT,
    BYPASS_ATTEMPT,
    REBOOT_RESUME,
    OCCURRENCE_SKIPPED
}

data class JournalEvent(
    val id: Long = 0,
    val type: EventType,
    val wallClock: Long,
    val detail: String? = null,
    val durationMinutes: Int? = null
)

/** Blocage en cours. La fin est portée par un [Deadline] résistant au changement d'heure. */
data class ActiveBlock(
    val scheduleId: Long,
    val startWall: Long,
    val deadline: Deadline,
    val mode: EnforcementMode
)
