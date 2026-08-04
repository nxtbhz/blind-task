package com.blindtask.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.blindtask.data.mapper.toDomain
import com.blindtask.db.BlindTaskDatabase
import com.blindtask.domain.entity.ActiveSession
import com.blindtask.domain.repository.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepositoryImpl(
    private val database: BlindTaskDatabase
) : SessionRepository {

    override suspend fun getActiveSession(): ActiveSession? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        database.activeSessionQueries.selectActiveSession()
            .executeAsOneOrNull()
            ?.toDomain()
    }

    override suspend fun upsertSession(session: ActiveSession) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        // The schema historically allowed several rows. Replacing inside a
        // transaction preserves the one-session invariant even on old data.
        database.transaction {
            database.activeSessionQueries.deleteSession()
            database.activeSessionQueries.upsertSession(
                id = session.id.toString(),
                task_id = session.taskId.toString(),
                drawn_at = session.drawnAt.epochSeconds,
                lock_until = session.lockUntil?.epochSeconds,
                state = session.state.name
            )
        }
    }

    override suspend fun clearSession() = kotlinx.coroutines.withContext(Dispatchers.IO) {
        database.activeSessionQueries.deleteSession()
    }

    override fun observeSession(): Flow<ActiveSession?> {
        return database.activeSessionQueries.selectActiveSession()
            .asFlow()
            .mapToOneOrNull(Dispatchers.Default)
            .map { it?.toDomain() }
    }
}
