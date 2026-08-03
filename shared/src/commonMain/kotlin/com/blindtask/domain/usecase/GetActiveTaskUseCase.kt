package com.blindtask.domain.usecase

import com.blindtask.domain.entity.Task
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository

class GetActiveTaskUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke(): Task? {
        val session = sessionRepository.getActiveSession() ?: return null
        if (!session.isTaskActive()) return null
        return taskRepository.getById(session.taskId)
    }
}
