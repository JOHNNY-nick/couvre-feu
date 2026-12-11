package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.ClockSnapshot
import java.time.ZoneId
import java.time.ZonedDateTime

class FakeClock(
    var wallMs: Long,
    var elapsedMs: Long = 1_000_000,
    var bootCount: Int = 1,
    private val zone: ZoneId = PARIS
) : ClockSource {
    override fun snapshot() = ClockSnapshot(elapsedMs, wallMs, bootCount)

    override fun zone(): ZoneId = zone

    /** Le temps s'écoule normalement : les deux horloges avancent. */
    fun advance(ms: Long) {
        wallMs += ms
        elapsedMs += ms
    }

    companion object {
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")

        fun at(dateTime: String) = FakeClock(
            ZonedDateTime.of(java.time.LocalDateTime.parse(dateTime), PARIS).toInstant().toEpochMilli()
        )
    }
}
