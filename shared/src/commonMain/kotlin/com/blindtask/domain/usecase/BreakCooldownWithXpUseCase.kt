package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.enums.RewardType
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val COOLDOWN_BREAK_COST_XP = 30

sealed class BreakCooldownResult {
    data object Success : BreakCooldownResult()
    data object NotInCooldown : BreakCooldownResult()
    data object InsufficientXp : BreakCooldownResult()
    data object DailyLimitReached : BreakCooldownResult()
}

class BreakCooldownWithXpUseCase(
    private val sessionRepository: SessionRepository,
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(): BreakCooldownResult {
        val now = clock.now()

        // Guard: must have active cooldown
        val session = sessionRepository.getActiveSession()
        if (session == null || !session.isCooldownActive(now)) {
            return BreakCooldownResult.NotInCooldown
        }

        // Guard: check daily cooldown break limit
        val tz = TimeZone.currentSystemDefault()
        val dayKey = now.toLocalDateTime(tz).date.toString()
        val ledger = progressRepository.getLedger(dayKey)
        if (ledger?.cooldownBreakUsed == true) {
            return BreakCooldownResult.DailyLimitReached
        }

        // Guard: must have enough XP
        val progress = progressRepository.getUserProgress() ?: return BreakCooldownResult.InsufficientXp
        if (progress.availableXp < COOLDOWN_BREAK_COST_XP) {
            return BreakCooldownResult.InsufficientXp
        }

        // Deduct XP
        progressRepository.upsertUserProgress(
            progress.copy(
                availableXp = progress.availableXp - COOLDOWN_BREAK_COST_XP,
                updatedAt = now,
            )
        )

        // Audit event
        progressRepository.insertRewardEvent(
            RewardEvent(
                id = uuid4(),
                taskId = null,
                type = RewardType.COOLDOWN_BREAK,
                xpDelta = -COOLDOWN_BREAK_COST_XP,
                energyDelta = 0,
                createdAt = now,
                metadataJson = null,
            )
        )

        // Update Daily Ledger
        val ledgerToUpsert = (ledger ?: DailyRerollLedger(
            dayKey = dayKey,
            paidRerollUsed = false,
            cooldownBreakUsed = false,
            updatedAt = now,
        )).copy(
            cooldownBreakUsed = true,
            updatedAt = now
        )
        progressRepository.upsertLedger(ledgerToUpsert)

        // Clear cooldown — set session back to IDLE so arena can draw again
        sessionRepository.clearSession()

        return BreakCooldownResult.Success
    }
}
