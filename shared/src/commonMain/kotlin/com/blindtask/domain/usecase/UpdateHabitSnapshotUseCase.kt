package com.blindtask.domain.usecase

import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.ProgressRepository
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class UpdateHabitSnapshotUseCase(
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend fun onTaskCompleted(urgency: UrgencyLevel) {
        val now = clock.now()
        val tz = TimeZone.currentSystemDefault()
        val localDt = now.toLocalDateTime(tz)
        val dayKey = localDt.date.toString()
        val isBeforeNoon = localDt.time < LocalTime(12, 0)

        val existing = progressRepository.getSnapshot(dayKey)
        val updated = HabitSnapshot(
            dayKey = dayKey,
            completedCount = (existing?.completedCount ?: 0) + 1,
            urgentCompletedCount = (existing?.urgentCompletedCount ?: 0) +
                    if (urgency == UrgencyLevel.URGENT) 1 else 0,
            postponedCount = existing?.postponedCount ?: 0,
            completedBeforeNoonCount = (existing?.completedBeforeNoonCount ?: 0) +
                    if (isBeforeNoon) 1 else 0,
        )
        progressRepository.upsertSnapshot(updated)
    }

    suspend fun onTaskPostponed() {
        val now = clock.now()
        val tz = TimeZone.currentSystemDefault()
        val dayKey = now.toLocalDateTime(tz).date.toString()

        val existing = progressRepository.getSnapshot(dayKey)
        val updated = HabitSnapshot(
            dayKey = dayKey,
            completedCount = existing?.completedCount ?: 0,
            urgentCompletedCount = existing?.urgentCompletedCount ?: 0,
            postponedCount = (existing?.postponedCount ?: 0) + 1,
            completedBeforeNoonCount = existing?.completedBeforeNoonCount ?: 0,
        )
        progressRepository.upsertSnapshot(updated)
    }
}
