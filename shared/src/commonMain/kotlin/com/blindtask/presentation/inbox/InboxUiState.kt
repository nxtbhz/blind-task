package com.blindtask.presentation.inbox

import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.usecase.InboxStats
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.BadgeUnlock

data class InboxUiState(
    val titleInput: String = "",
    val urgency: UrgencyLevel = UrgencyLevel.NORMAL,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val savedFeedback: Boolean = false,
    val stats: InboxStats = InboxStats(0, 0),
    val userProgress: UserProgress? = null,
    val badges: List<BadgeUnlock> = emptyList()
)
