package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.enums.RewardType
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository

private const val ABANDON_PENALTY_XP = -10
private const val ABANDON_MIN_REASON_LENGTH = 30

sealed class AbandonTaskResult {
    data object Success : AbandonTaskResult()
    data object NoActiveTask : AbandonTaskResult()
    data object ReasonTooShort : AbandonTaskResult()
}

/**
 * "Não consigo fazer agora" — abandons the active task with a mandatory reason
 * and an XP penalty if the user has any XP. The task returns to PENDING status.
 * No cooldown is applied on abandon — the philosophy is: abandoning has a social cost (XP),
 * not a time cost. Time cost comes via the normal postpone flow.
 */
class AbandonActiveTaskWithPenaltyUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(reason: String): AbandonTaskResult {
        val now = clock.now()

        if (reason.trim().length < ABANDON_MIN_REASON_LENGTH) {
            return AbandonTaskResult.ReasonTooShort
        }

        val session = sessionRepository.getActiveSession()
        if (session == null || !session.isTaskActive()) {
            return AbandonTaskResult.NoActiveTask
        }

        val task = taskRepository.getById(session.taskId) ?: return AbandonTaskResult.NoActiveTask

        // Return task to PENDING
        taskRepository.update(
            task.copy(
                status = TaskStatus.PENDING,
                startedAt = null,
                postponeCount = task.postponeCount + 1,
                lastPostponeReason = reason.trim(),
            )
        )

        // End session (clear without cooldown — abandon != postpone)
        sessionRepository.clearSession()

        // Apply XP penalty (floor at 0 — cannot go negative)
        val progress = progressRepository.getUserProgress()
        if (progress != null && (progress.availableXp > 0 || progress.totalXp > 0)) {
            val newAvailableXp = maxOf(0, progress.availableXp + ABANDON_PENALTY_XP)
            val newTotalXp = maxOf(0, progress.totalXp + ABANDON_PENALTY_XP)
            val penaltyApplied = newAvailableXp - progress.availableXp
            progressRepository.upsertUserProgress(
                progress.copy(
                    availableXp = newAvailableXp,
                    totalXp = newTotalXp,
                    updatedAt = now,
                )
            )
            progressRepository.insertRewardEvent(
                RewardEvent(
                    id = uuid4(),
                    taskId = task.id,
                    type = RewardType.ABANDON_PENALTY,
                    xpDelta = penaltyApplied,
                    energyDelta = 0,
                    createdAt = now,
                    metadataJson = null,
                )
            )
        }

        return AbandonTaskResult.Success
    }
}
