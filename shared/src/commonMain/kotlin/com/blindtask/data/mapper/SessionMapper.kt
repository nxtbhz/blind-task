package com.blindtask.data.mapper

import com.benasher44.uuid.uuidFrom
import com.blindtask.domain.entity.ActiveSession
import com.blindtask.domain.entity.enums.SessionState
import kotlinx.datetime.Instant

fun com.blindtask.db.Active_session.toDomain(): ActiveSession {
    return ActiveSession(
        id = uuidFrom(id),
        taskId = uuidFrom(task_id),
        drawnAt = Instant.fromEpochSeconds(drawn_at),
        lockUntil = lock_until?.let { Instant.fromEpochSeconds(it) },
        state = SessionState.valueOf(state)
    )
}
