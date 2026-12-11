package dev.couvrefeu.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.JournalEvent
import dev.couvrefeu.domain.model.Schedule

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val daysMask: Int,
    val enabled: Boolean,
    val strict: Boolean,
    val skipUntilWall: Long
) {
    fun toDomain() = Schedule(id, label, startMinuteOfDay, durationMinutes, daysMask, enabled, strict, skipUntilWall)

    companion object {
        fun from(s: Schedule) = ScheduleEntity(
            s.id,
            s.label,
            s.startMinuteOfDay,
            s.durationMinutes,
            s.daysMask,
            s.enabled,
            s.strict,
            s.skipUntilWall
        )
    }
}

@Entity(tableName = "events", indices = [Index("wallClock")])
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EventType,
    val wallClock: Long,
    /** Jamais de donnée personnelle : uniquement des codes techniques. */
    val detail: String? = null,
    val durationMinutes: Int? = null
) {
    fun toDomain() = JournalEvent(id, type, wallClock, detail, durationMinutes)
}
