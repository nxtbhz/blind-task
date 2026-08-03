package com.blindtask.domain.entity

import com.blindtask.domain.entity.enums.BadgeCode
import kotlinx.datetime.Instant

/**
 * Badge desbloqueada. Se unlockedAt == null, a badge existe apenas como registro de progresso.
 * Badge considerada desbloqueada quando unlockedAt != null.
 */
data class BadgeUnlock(
    val badgeCode: BadgeCode,
    val unlockedAt: Instant?,
    val progressCurrent: Int,
    val progressTarget: Int,
) {
    val isUnlocked: Boolean get() = unlockedAt != null
    val progressFraction: Float
        get() = if (progressTarget > 0) progressCurrent.toFloat() / progressTarget else 0f
}
