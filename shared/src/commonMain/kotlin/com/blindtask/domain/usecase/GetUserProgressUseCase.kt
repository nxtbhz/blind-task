package com.blindtask.domain.usecase

import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.provider.ClockProvider

class GetUserProgressUseCase(
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    /**
     * Returns existing UserProgress, or creates and persists a fresh one on first call.
     */
    suspend operator fun invoke(): UserProgress {
        val existing = progressRepository.getUserProgress()
        if (existing != null) return existing

        val initial = UserProgress.initial(clock.now())
        progressRepository.upsertUserProgress(initial)
        return initial
    }
}
