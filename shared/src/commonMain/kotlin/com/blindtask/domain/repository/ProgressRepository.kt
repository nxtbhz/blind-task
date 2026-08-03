package com.blindtask.domain.repository

import com.benasher44.uuid.Uuid
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.UserProgress
import kotlinx.coroutines.flow.Flow

interface ProgressRepository {
    // UserProgress
    suspend fun getUserProgress(): UserProgress?
    suspend fun upsertUserProgress(progress: UserProgress)
    fun observeUserProgress(): Flow<UserProgress?>

    // RewardEvent — append-only audit trail
    suspend fun insertRewardEvent(event: RewardEvent)
    suspend fun getRewardEventsForTask(taskId: Uuid): List<RewardEvent>

    // DailyRerollLedger
    suspend fun getLedger(dayKey: String): DailyRerollLedger?
    suspend fun upsertLedger(ledger: DailyRerollLedger)

    // HabitSnapshot
    suspend fun getSnapshot(dayKey: String): HabitSnapshot?
    suspend fun upsertSnapshot(snapshot: HabitSnapshot)
    suspend fun getSnapshotsOrderedDesc(limit: Int): List<HabitSnapshot>
}
