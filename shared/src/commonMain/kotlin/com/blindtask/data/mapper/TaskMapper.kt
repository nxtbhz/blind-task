package com.blindtask.data.mapper

import com.benasher44.uuid.uuidFrom
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import kotlinx.datetime.Instant

fun com.blindtask.db.Task.toDomain(): Task {
    return Task(
        id = uuidFrom(id),
        title = title,
        urgency = UrgencyLevel.valueOf(urgency),
        status = TaskStatus.valueOf(status),
        createdAt = Instant.fromEpochSeconds(created_at),
        startedAt = started_at?.let { Instant.fromEpochSeconds(it) },
        completedAt = completed_at?.let { Instant.fromEpochSeconds(it) },
        postponeCount = postpone_count.toInt(),
        lastPostponeReason = last_postpone_reason,
        rewardGrantedAt = reward_granted_at?.let { Instant.fromEpochSeconds(it) },
    )
}
