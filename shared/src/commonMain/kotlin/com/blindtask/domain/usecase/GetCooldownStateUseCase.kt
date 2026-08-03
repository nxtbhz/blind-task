package com.blindtask.domain.usecase

import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.provider.ClockProvider
import kotlinx.datetime.Instant

sealed class CooldownState {
    data object None : CooldownState()
    data class Active(val remainingSeconds: Long, val until: Instant) : CooldownState()
}

class GetCooldownStateUseCase(
    private val sessionRepository: SessionRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(): CooldownState {
        val session = sessionRepository.getActiveSession() ?: return CooldownState.None
        val now = clock.now()

        if (!session.isCooldownActive(now)) return CooldownState.None

        val remaining = session.lockUntil!!.epochSeconds - now.epochSeconds
        return CooldownState.Active(remainingSeconds = remaining, until = session.lockUntil)
    }
}
