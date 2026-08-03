package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.enums.RewardType
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.TaskRepository
import com.benasher44.uuid.Uuid

// XP economy constants
private const val XP_NORMAL = 10
private const val XP_URGENT = 20
// Energy: +1 per 3 completed tasks
private const val ENERGY_GAIN_EVERY_N = 3
private const val MAX_ENERGY = 3

sealed class GrantRewardResult {
    data class Rewarded(val xpGained: Int, val energyGained: Int) : GrantRewardResult()
    data object AlreadyRewarded : GrantRewardResult()
    data object TaskNotFound : GrantRewardResult()
    data object TaskNotCompleted : GrantRewardResult()
}

class GrantTaskCompletionRewardUseCase(
    private val taskRepository: TaskRepository,
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(taskId: Uuid): GrantRewardResult {
        val now = clock.now()
        val task = taskRepository.getById(taskId) ?: return GrantRewardResult.TaskNotFound

        // Guard: only completed tasks earn rewards
        if (task.completedAt == null) return GrantRewardResult.TaskNotCompleted

        // Idempotency: each task only rewards once
        if (task.hasRewardBeenGranted()) return GrantRewardResult.AlreadyRewarded

        val xpGained = if (task.urgency == UrgencyLevel.URGENT) XP_URGENT else XP_NORMAL

        // Get or create UserProgress
        val progress = progressRepository.getUserProgress() ?: UserProgress.initial(now)

        // Count total completed tasks that have actually been rewarded
        val rewardedCount = taskRepository.getCompletedTasks().count { it.rewardGrantedAt != null } + 1
        val energyGained = if (rewardedCount > 0 && rewardedCount % ENERGY_GAIN_EVERY_N == 0) 1 else 0

        val updatedProgress = progress.copy(
            totalXp = progress.totalXp + xpGained,
            availableXp = progress.availableXp + xpGained,
            currentEnergy = minOf(progress.currentEnergy + energyGained, MAX_ENERGY),
            updatedAt = now,
        )
        progressRepository.upsertUserProgress(updatedProgress)

        // Audit event
        progressRepository.insertRewardEvent(
            RewardEvent(
                id = uuid4(),
                taskId = taskId,
                type = if (task.urgency == UrgencyLevel.URGENT)
                    RewardType.TASK_COMPLETED_URGENT
                else
                    RewardType.TASK_COMPLETED_NORMAL,
                xpDelta = xpGained,
                energyDelta = energyGained,
                createdAt = now,
                metadataJson = null,
            )
        )

        // Mark task as rewarded for idempotency
        taskRepository.update(task.copy(rewardGrantedAt = now))

        return GrantRewardResult.Rewarded(xpGained = xpGained, energyGained = energyGained)
    }
}
