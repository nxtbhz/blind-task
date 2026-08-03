package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import kotlinx.datetime.Instant
import kotlin.time.Duration.Companion.minutes

private const val MIN_REASON_LENGTH = 30
private val COOLDOWN_DURATION = 5.minutes

sealed class PostponeResult {
    data class Success(val cooldownUntil: Instant) : PostponeResult()
    data object ReasonTooShort : PostponeResult()
    data object NoActiveTask : PostponeResult()
}

class PostponeTaskUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val progressRepository: ProgressRepository,
    private val updateHabitSnapshot: UpdateHabitSnapshotUseCase,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(reason: String): PostponeResult {
        if (reason.trim().length < MIN_REASON_LENGTH) {
            return PostponeResult.ReasonTooShort
        }

        val session = sessionRepository.getActiveSession()
            ?: return PostponeResult.NoActiveTask

        if (!session.isTaskActive()) return PostponeResult.NoActiveTask

        val task = taskRepository.getById(session.taskId)
            ?: return PostponeResult.NoActiveTask

        val now = clock.now()
        val cooldownUntil = now + COOLDOWN_DURATION

        val postponedTask = task.copy(
            status = TaskStatus.PENDING,
            startedAt = null,
            postponeCount = task.postponeCount + 1,
            lastPostponeReason = reason.trim(),
        )
        taskRepository.update(postponedTask)

        val cooldownSession = session.copy(
            lockUntil = cooldownUntil,
            state = SessionState.COOLDOWN,
        )
        sessionRepository.upsertSession(cooldownSession)

        // Deduct 1 energy on postpone (floor at 0)
        val progress = progressRepository.getUserProgress()
        if (progress != null && progress.currentEnergy > 0) {
            progressRepository.upsertUserProgress(
                progress.copy(
                    currentEnergy = progress.currentEnergy - 1,
                    updatedAt = now,
                )
            )
        }

        updateHabitSnapshot.onTaskPostponed()

        return PostponeResult.Success(cooldownUntil)
    }
}
