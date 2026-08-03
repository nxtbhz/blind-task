package com.blindtask.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.benasher44.uuid.Uuid
import com.benasher44.uuid.uuidFrom
import com.blindtask.db.BlindTaskDatabase
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.enums.RewardType
import com.blindtask.domain.repository.ProgressRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant

class ProgressRepositoryImpl(
    private val database: BlindTaskDatabase,
) : ProgressRepository {

    // ── UserProgress ──────────────────────────────────────────────────────────

    override suspend fun getUserProgress(): UserProgress? = withContext(Dispatchers.IO) {
        database.userProgressQueries.selectUserProgress(UserProgress.USER_ID)
            .executeAsOneOrNull()
            ?.toDomain()
    }

    override suspend fun upsertUserProgress(progress: UserProgress) = withContext(Dispatchers.IO) {
        database.userProgressQueries.upsertUserProgress(
            userId = progress.userId,
            total_xp = progress.totalXp.toLong(),
            available_xp = progress.availableXp.toLong(),
            current_energy = progress.currentEnergy.toLong(),
            max_energy = progress.maxEnergy.toLong(),
            updated_at = progress.updatedAt.epochSeconds,
        )
    }

    override fun observeUserProgress(): Flow<UserProgress?> =
        database.userProgressQueries.selectUserProgress(UserProgress.USER_ID)
            .asFlow()
            .mapToOneOrNull(Dispatchers.Default)
            .map { it?.toDomain() }

    // ── RewardEvent ──────────────────────────────────────────────────────────

    override suspend fun insertRewardEvent(event: RewardEvent) = withContext(Dispatchers.IO) {
        database.rewardEventQueries.insertRewardEvent(
            id = event.id.toString(),
            task_id = event.taskId?.toString(),
            type = event.type.name,
            xp_delta = event.xpDelta.toLong(),
            energy_delta = event.energyDelta.toLong(),
            created_at = event.createdAt.epochSeconds,
            metadata_json = event.metadataJson,
        )
    }

    override suspend fun getRewardEventsForTask(taskId: Uuid): List<RewardEvent> =
        withContext(Dispatchers.IO) {
            database.rewardEventQueries.selectRewardEventsForTask(taskId.toString())
                .executeAsList()
                .map { row ->
                    RewardEvent(
                        id = uuidFrom(row.id),
                        taskId = row.task_id?.let { uuidFrom(it) },
                        type = RewardType.valueOf(row.type),
                        xpDelta = row.xp_delta.toInt(),
                        energyDelta = row.energy_delta.toInt(),
                        createdAt = Instant.fromEpochSeconds(row.created_at),
                        metadataJson = row.metadata_json,
                    )
                }
        }

    // ── DailyRerollLedger ─────────────────────────────────────────────────────

    override suspend fun getLedger(dayKey: String): DailyRerollLedger? =
        withContext(Dispatchers.IO) {
            database.dailyRerollLedgerQueries.selectLedger(dayKey)
                .executeAsOneOrNull()
                ?.let { row ->
                    DailyRerollLedger(
                        dayKey = row.day_key,
                        paidRerollUsed = row.paid_reroll_used == 1L,
                        cooldownBreakUsed = row.cooldown_break_used == 1L,
                        updatedAt = Instant.fromEpochSeconds(row.updated_at),
                    )
                }
        }

    override suspend fun upsertLedger(ledger: DailyRerollLedger) = withContext(Dispatchers.IO) {
        database.dailyRerollLedgerQueries.upsertLedger(
            day_key = ledger.dayKey,
            paid_reroll_used = if (ledger.paidRerollUsed) 1L else 0L,
            cooldown_break_used = if (ledger.cooldownBreakUsed) 1L else 0L,
            updated_at = ledger.updatedAt.epochSeconds,
        )
    }

    // ── HabitSnapshot ─────────────────────────────────────────────────────────

    override suspend fun getSnapshot(dayKey: String): HabitSnapshot? =
        withContext(Dispatchers.IO) {
            database.habitSnapshotQueries.selectHabitSnapshot(dayKey)
                .executeAsOneOrNull()
                ?.let { row ->
                    HabitSnapshot(
                        dayKey = row.day_key,
                        completedCount = row.completed_count.toInt(),
                        urgentCompletedCount = row.urgent_completed_count.toInt(),
                        postponedCount = row.postponed_count.toInt(),
                        completedBeforeNoonCount = row.completed_before_noon_count.toInt(),
                    )
                }
        }

    override suspend fun upsertSnapshot(snapshot: HabitSnapshot) = withContext(Dispatchers.IO) {
        database.habitSnapshotQueries.upsertHabitSnapshot(
            day_key = snapshot.dayKey,
            completed_count = snapshot.completedCount.toLong(),
            urgent_completed_count = snapshot.urgentCompletedCount.toLong(),
            postponed_count = snapshot.postponedCount.toLong(),
            completed_before_noon_count = snapshot.completedBeforeNoonCount.toLong(),
        )
    }

    override suspend fun getSnapshotsOrderedDesc(limit: Int): List<HabitSnapshot> =
        withContext(Dispatchers.IO) {
            database.habitSnapshotQueries.selectSnapshotsOrderedDesc(limit.toLong())
                .executeAsList()
                .map { row ->
                    HabitSnapshot(
                        dayKey = row.day_key,
                        completedCount = row.completed_count.toInt(),
                        urgentCompletedCount = row.urgent_completed_count.toInt(),
                        postponedCount = row.postponed_count.toInt(),
                        completedBeforeNoonCount = row.completed_before_noon_count.toInt(),
                    )
                }
        }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun com.blindtask.db.User_progress.toDomain() = UserProgress(
        userId = userId,
        totalXp = total_xp.toInt(),
        availableXp = available_xp.toInt(),
        currentEnergy = current_energy.toInt(),
        maxEnergy = max_energy.toInt(),
        updatedAt = Instant.fromEpochSeconds(updated_at),
    )
}
