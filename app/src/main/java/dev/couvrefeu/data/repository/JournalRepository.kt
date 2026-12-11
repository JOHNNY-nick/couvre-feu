package dev.couvrefeu.data.repository

import dev.couvrefeu.data.db.EventDao
import dev.couvrefeu.data.db.EventEntity
import dev.couvrefeu.domain.JournalStats
import dev.couvrefeu.domain.WeeklyStats
import dev.couvrefeu.domain.model.EventType
import dev.couvrefeu.domain.model.JournalEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class JournalRepository(private val dao: EventDao) {
    fun recent(limit: Int = RECENT_LIMIT): Flow<List<JournalEvent>> =
        dao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    fun weeklyStats(nowWall: Long): Flow<WeeklyStats> =
        dao.observeSince(nowWall - JournalStats.WINDOW_MS).map { list ->
            JournalStats.lastSevenDays(list.map { it.toDomain() }, nowWall)
        }

    suspend fun log(type: EventType, wallClock: Long, detail: String? = null, durationMinutes: Int? = null) {
        dao.insert(EventEntity(type = type, wallClock = wallClock, detail = detail, durationMinutes = durationMinutes))
        dao.deleteOlderThan(wallClock - RETENTION_MS)
    }

    private companion object {
        const val RECENT_LIMIT = 200
        const val RETENTION_MS = 90L * 24 * 60 * 60 * 1000
    }
}
