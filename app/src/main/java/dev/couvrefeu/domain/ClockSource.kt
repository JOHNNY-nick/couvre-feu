package dev.couvrefeu.domain

import dev.couvrefeu.domain.model.ClockSnapshot
import java.time.ZoneId
import java.time.ZonedDateTime

/** Abstraction des horloges : remplacée par une horloge factice dans les tests. */
interface ClockSource {
    fun snapshot(): ClockSnapshot

    fun zone(): ZoneId

    fun nowZoned(): ZonedDateTime =
        ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(snapshot().wallMs), zone())
}
