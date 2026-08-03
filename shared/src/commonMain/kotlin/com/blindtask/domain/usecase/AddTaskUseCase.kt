package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.repository.TaskRepository
import com.blindtask.domain.provider.ClockProvider

class AddTaskUseCase(
    private val taskRepository: TaskRepository,
    private val clock: ClockProvider,
) {
    sealed class Result {
        data object Success : Result()
        data object TitleBlank : Result()
        data object TitleTooLong : Result()
    }

    suspend operator fun invoke(title: String, urgency: UrgencyLevel): Result {
        val trimmed = title.trim()
        if (trimmed.isBlank()) return Result.TitleBlank
        if (trimmed.length > 200) return Result.TitleTooLong

        val task = Task(
            id = uuid4(),
            title = trimmed,
            urgency = urgency,
            status = TaskStatus.PENDING,
            createdAt = clock.now(),
        )
        taskRepository.insert(task)
        return Result.Success
    }
}
