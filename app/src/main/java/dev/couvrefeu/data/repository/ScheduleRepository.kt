package dev.couvrefeu.data.repository

import dev.couvrefeu.data.db.ScheduleDao
import dev.couvrefeu.data.db.ScheduleEntity
import dev.couvrefeu.domain.ScheduleCalculator
import dev.couvrefeu.domain.ValidationError
import dev.couvrefeu.domain.model.Schedule
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult

    data class Invalid(val errors: List<ValidationError>) : SaveResult

    data class Overlap(val other: Schedule) : SaveResult

    /** Plage en cours, ou stricte et à moins de 30 minutes de son début (F-31, F-32). */
    data object Locked : SaveResult
}

class ScheduleRepository(
    private val dao: ScheduleDao,
    private val minDurationMinutes: Int = Schedule.MIN_DURATION_MINUTES
) {
    val schedules: Flow<List<Schedule>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun all(): List<Schedule> = dao.getAll().map { it.toDomain() }

    suspend fun get(id: Long): Schedule? = dao.get(id)?.toDomain()

    suspend fun save(schedule: Schedule, now: ZonedDateTime): SaveResult {
        val errors = ScheduleCalculator.validate(schedule, minDurationMinutes)
        val existing = if (schedule.id != 0L) get(schedule.id) else null
        val overlap = if (schedule.enabled) ScheduleCalculator.findOverlap(schedule, all()) else null
        return when {
            errors.isNotEmpty() -> SaveResult.Invalid(errors)
            existing != null && !ScheduleCalculator.canModify(existing, now) -> SaveResult.Locked
            overlap != null -> SaveResult.Overlap(overlap)
            else -> {
                val id = dao.upsert(ScheduleEntity.from(schedule))
                SaveResult.Saved(if (schedule.id != 0L) schedule.id else id)
            }
        }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean, now: ZonedDateTime): SaveResult {
        val existing = get(id) ?: return SaveResult.Invalid(emptyList())
        return save(existing.copy(enabled = enabled, skipUntilWall = 0), now)
    }

    /** Reporte la prochaine occurrence (F-31). */
    suspend fun skipNext(id: Long, now: ZonedDateTime): SaveResult {
        val existing = get(id) ?: return SaveResult.Invalid(emptyList())
        if (!ScheduleCalculator.canModify(existing, now)) return SaveResult.Locked
        val next = ScheduleCalculator.nextOccurrence(existing, now) ?: return SaveResult.Saved(id)
        dao.upsert(ScheduleEntity.from(existing.copy(skipUntilWall = next.startMs + 1)))
        return SaveResult.Saved(id)
    }

    suspend fun delete(id: Long, now: ZonedDateTime): SaveResult {
        val existing = get(id) ?: return SaveResult.Saved(id)
        if (!ScheduleCalculator.canModify(existing, now)) return SaveResult.Locked
        dao.delete(id)
        return SaveResult.Saved(id)
    }

    /** Une plage unique se désactive après son déclenchement ; utilisé par l'intégration système. */
    suspend fun disableAfterRun(id: Long) {
        val existing = dao.get(id) ?: return
        dao.upsert(existing.copy(enabled = false))
    }
}
