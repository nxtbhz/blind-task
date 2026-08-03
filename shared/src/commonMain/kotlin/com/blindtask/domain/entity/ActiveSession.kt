package com.blindtask.domain.entity

import com.benasher44.uuid.Uuid
import com.blindtask.domain.entity.enums.SessionState
import kotlinx.datetime.Instant

data class ActiveSession(
    val id: Uuid,
    val taskId: Uuid,
    val drawnAt: Instant,
    val lockUntil: Instant? = null,
    val state: SessionState,
) {
    // Verifica se o cooldown ainda está ativo dado o instante atual
    fun isCooldownActive(now: Instant): Boolean =
        state == SessionState.COOLDOWN && lockUntil != null && lockUntil > now

    fun isTaskActive(): Boolean = state == SessionState.ACTIVE
}
