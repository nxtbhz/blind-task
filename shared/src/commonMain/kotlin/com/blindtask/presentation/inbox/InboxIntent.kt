package com.blindtask.presentation.inbox

import com.blindtask.domain.entity.enums.UrgencyLevel

sealed class InboxIntent {
    data class TitleChanged(val value: String) : InboxIntent()
    data class UrgencyChanged(val urgency: UrgencyLevel) : InboxIntent()
    data object SaveTask : InboxIntent()
    data object FeedbackConsumed : InboxIntent()
}
