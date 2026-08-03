package com.blindtask.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.blindtask.db.BlindTaskDatabase
import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.enums.BadgeCode
import com.blindtask.domain.repository.BadgeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant

class BadgeRepositoryImpl(
    private val database: BlindTaskDatabase,
) : BadgeRepository {

    override suspend fun getAll(): List<BadgeUnlock> = withContext(Dispatchers.IO) {
        database.badgeUnlockQueries.selectAllBadgeUnlocks()
            .executeAsList()
            .map { it.toDomain() }
    }

    override suspend fun getByCode(code: BadgeCode): BadgeUnlock? = withContext(Dispatchers.IO) {
        database.badgeUnlockQueries.selectBadgeUnlock(code.name)
            .executeAsOneOrNull()
            ?.toDomain()
    }

    override suspend fun upsert(badge: BadgeUnlock) = withContext(Dispatchers.IO) {
        database.badgeUnlockQueries.upsertBadgeUnlock(
            badge_code = badge.badgeCode.name,
            unlocked_at = badge.unlockedAt?.epochSeconds,
            progress_current = badge.progressCurrent.toLong(),
            progress_target = badge.progressTarget.toLong(),
        )
    }

    override fun observeAll(): Flow<List<BadgeUnlock>> =
        database.badgeUnlockQueries.selectAllBadgeUnlocks()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { list -> list.map { it.toDomain() } }

    private fun com.blindtask.db.Badge_unlock.toDomain() = BadgeUnlock(
        badgeCode = BadgeCode.valueOf(badge_code),
        unlockedAt = unlocked_at?.let { Instant.fromEpochSeconds(it) },
        progressCurrent = progress_current.toInt(),
        progressTarget = progress_target.toInt(),
    )
}
