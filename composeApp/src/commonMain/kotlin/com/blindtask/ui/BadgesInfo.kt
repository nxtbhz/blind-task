package com.blindtask.ui

import com.blindtask.domain.entity.enums.BadgeCode

/**
 * UI-layer helper holding display metadata for badges.
 * The domain BadgeCode enum already has title and description; this adds an emoji.
 */
data class BadgeInfo(
    val code: BadgeCode,
    val emoji: String,
    val name: String,
    val description: String,
)

object Badges {
    val ALL: List<BadgeInfo> = listOf(
        BadgeInfo(
            code = BadgeCode.MORNING_WARRIOR,
            emoji = "🌅",
            name = BadgeCode.MORNING_WARRIOR.title,
            description = BadgeCode.MORNING_WARRIOR.description,
        ),
        BadgeInfo(
            code = BadgeCode.RESILIENT,
            emoji = "🛡️",
            name = BadgeCode.RESILIENT.title,
            description = BadgeCode.RESILIENT.description,
        ),
        BadgeInfo(
            code = BadgeCode.URGENT_HUNTER,
            emoji = "🎯",
            name = BadgeCode.URGENT_HUNTER.title,
            description = BadgeCode.URGENT_HUNTER.description,
        ),
        BadgeInfo(
            code = BadgeCode.CONSISTENT_FINISHER,
            emoji = "🔥",
            name = BadgeCode.CONSISTENT_FINISHER.title,
            description = BadgeCode.CONSISTENT_FINISHER.description,
        ),
    )

    fun getInfo(code: BadgeCode): BadgeInfo? = ALL.find { it.code == code }
}
