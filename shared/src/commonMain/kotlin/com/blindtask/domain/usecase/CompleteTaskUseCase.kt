package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.BadgeCode
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository

sealed class CompleteResult {
    data class Success(
        val xpGained: Int,
        val energyGained: Int,
        val newlyUnlockedBadges: List<BadgeCode>,
    ) : CompleteResult()
    data object NoActiveTask : CompleteResult()
}

class CompleteTaskUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val grantReward: GrantTaskCompletionRewardUseCase,
    private val updateHabitSnapshot: UpdateHabitSnapshotUseCase,
    private val evaluateBadges: EvaluateBadgesUseCase,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(): CompleteResult {
        val session = sessionRepository.getActiveSession()
            ?: return CompleteResult.NoActiveTask

        if (!session.isTaskActive()) return CompleteResult.NoActiveTask

        val task = taskRepository.getById(session.taskId)
            ?: return CompleteResult.NoActiveTask

        val completedTask = task.copy(
            status = TaskStatus.COMPLETED,
            completedAt = clock.now(),
        )
        taskRepository.update(completedTask)

        // Encapsulate reward granting
        val rewardResult = grantReward(task.id)
        val (xpGained, energyGained) = if (rewardResult is GrantRewardResult.Rewarded) {
            rewardResult.xpGained to rewardResult.energyGained
        } else {
            0 to 0
        }

        // Encapsulate habit snapshot updates
        updateHabitSnapshot.onTaskCompleted(task.urgency)

        // Encapsulate badge evaluations
        val badgeResult = evaluateBadges()

        // Libera a arena — sem cooldown ao completar
        sessionRepository.clearSession()

        return CompleteResult.Success(
            xpGained = xpGained,
            energyGained = energyGained,
            newlyUnlockedBadges = badgeResult.newlyUnlocked,
        )
    }
}
