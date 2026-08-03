package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.enums.RewardType
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val PAID_REROLL_COST_XP = 50

sealed class PaidRerollResult {
    data object Success : PaidRerollResult()
    data object NoActiveTask : PaidRerollResult()        // nothing to reroll from
    data object InsufficientXp : PaidRerollResult()
    data object DailyLimitReached : PaidRerollResult()
    data object ReasonTooShort : PaidRerollResult()
}

/**
 * Paid reroll is only valid when there IS an active task the user wants to abandon.
 * It delegates to AbandonActiveTaskWithPenaltyUseCase logic and then marks the daily reroll as used.
 * If there is no active task but no cooldown either, the user can just draw normally — no cost needed.
 */
class PurchasePaidRerollUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(abandonReason: String): PaidRerollResult {
        val now = clock.now()

        // Must have an active task to reroll from
        val session = sessionRepository.getActiveSession()
        if (session == null || !session.isTaskActive()) {
            return PaidRerollResult.NoActiveTask
        }

        // Reason check — same domain rule as postpone
        if (abandonReason.trim().length < 30) return PaidRerollResult.ReasonTooShort

        // Daily limit
        val tz = TimeZone.currentSystemDefault()
        val dayKey = now.toLocalDateTime(tz).date.toString()
        val ledger = progressRepository.getLedger(dayKey)
        if (ledger?.freePaidRerollUsed == true) return PaidRerollResult.DailyLimitReached

        // XP check
        val progress = progressRepository.getUserProgress() ?: return PaidRerollResult.InsufficientXp
        if (progress.availableXp < PAID_REROLL_COST_XP) return PaidRerollResult.InsufficientXp

        // Get and reset the active task
        val task = taskRepository.getById(session.taskId) ?: return PaidRerollResult.NoActiveTask
        taskRepository.update(
            task.copy(
                status = TaskStatus.PENDING,
                startedAt = null,
                postponeCount = task.postponeCount + 1,
                lastPostponeReason = abandonReason.trim(),
            )
        )

        // End current session
        sessionRepository.clearSession()

        // Deduct XP
        progressRepository.upsertUserProgress(
            progress.copy(
                availableXp = progress.availableXp - PAID_REROLL_COST_XP,
                updatedAt = now,
            )
        )

        // Audit event
        progressRepository.insertRewardEvent(
            RewardEvent(
                id = uuid4(),
                taskId = task.id,
                type = RewardType.PAID_REROLL,
                xpDelta = -PAID_REROLL_COST_XP,
                energyDelta = 0,
                createdAt = now,
                metadataJson = null,
            )
        )

        // Mark daily reroll as consumed
        progressRepository.upsertLedger(
            DailyRerollLedger(
                dayKey = dayKey,
                freePaidRerollUsed = true,
                cooldownBreakUsed = ledger?.cooldownBreakUsed ?: false,
                updatedAt = now,
            )
        )

        return PaidRerollResult.Success
    }
}
