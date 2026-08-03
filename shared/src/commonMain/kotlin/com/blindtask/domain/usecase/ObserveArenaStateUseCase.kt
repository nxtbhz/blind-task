package com.blindtask.domain.usecase

import com.blindtask.domain.entity.Task
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import com.blindtask.domain.provider.ClockProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.Instant

sealed class ArenaState {
    data object Idle : ArenaState()                          // sem sessão, backlog tem tasks
    data object BacklogEmpty : ArenaState()                  // sem tasks pendentes
    data class TaskActive(val task: Task) : ArenaState()     // missão em andamento
    data class Cooldown(val until: Instant) : ArenaState()   // bloqueado
}

class ObserveArenaStateUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val clock: ClockProvider,
) {
    operator fun invoke(): Flow<ArenaState> =
        combine(
            sessionRepository.observeSession(),
            taskRepository.observePendingCounts()
        ) { session, counts ->
            val now = clock.now()
            when {
                session != null && session.isTaskActive() -> {
                    val task = taskRepository.getById(session.taskId)
                    if (task != null) ArenaState.TaskActive(task) else ArenaState.Idle
                }
                session != null && session.isCooldownActive(now) ->
                    ArenaState.Cooldown(until = session.lockUntil!!)
                counts.urgent + counts.normal == 0 -> ArenaState.BacklogEmpty
                else -> ArenaState.Idle
            }
        }
}
