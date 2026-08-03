package com.blindtask.domain.usecase

import com.blindtask.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class InboxStats(val urgentCount: Int, val normalCount: Int) {
    val total: Int get() = urgentCount + normalCount
}

class ObserveInboxStatsUseCase(
    private val taskRepository: TaskRepository,
) {
    operator fun invoke(): Flow<InboxStats> =
        taskRepository.observePendingCounts().map { counts ->
            InboxStats(urgentCount = counts.urgent, normalCount = counts.normal)
        }
}
