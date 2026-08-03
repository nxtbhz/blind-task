package com.blindtask.domain.entity

import com.benasher44.uuid.Uuid
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import kotlinx.datetime.Instant

data class Task(
    val id: Uuid,
    val title: String,
    val urgency: UrgencyLevel,
    val status: TaskStatus,
    val createdAt: Instant,
    val startedAt: Instant? = null,
    val completedAt: Instant? = null,
    val postponeCount: Int = 0,
    val lastPostponeReason: String? = null,
    // Null = reward not yet granted. Set when GrantTaskCompletionRewardUseCase runs.
    val rewardGrantedAt: Instant? = null,
) {
    init {
        require(title.isNotBlank()) { "Task title must not be blank" }
        require(title.length <= 200) { "Task title must not exceed 200 chars" }
        require(postponeCount >= 0) { "postponeCount must be non-negative" }
    }

    fun isEligibleForDraw(): Boolean = status == TaskStatus.PENDING
    fun hasRewardBeenGranted(): Boolean = rewardGrantedAt != null
}
