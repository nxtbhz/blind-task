package com.blindtask.domain.usecase

import com.blindtask.domain.entity.Task
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import com.blindtask.domain.provider.ClockProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.datetime.Instant

sealed class ArenaState {
    data object Idle : ArenaState()                          // sem sessão, backlog tem tasks
    data object BacklogEmpty : ArenaState()                  // sem tasks pendentes
    data class TaskActive(val task: Task) : ArenaState()     // missão em andamento
    data class Cooldown(val until: Instant) : ArenaState()   // bloqueado
}

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveArenaStateUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val clock: ClockProvider,
) {
    operator fun invoke(): Flow<ArenaState> =
        sessionRepository.observeSession().flatMapLatest { session ->
            val now = clock.now()
            when {
                session != null && session.isTaskActive() -> {
                    flow {
                        val task = taskRepository.getById(session.taskId)
                        emit(if (task != null) ArenaState.TaskActive(task) else ArenaState.Idle)
                    }
                }
                session != null && session.isCooldownActive(now) ->
                    flowOf(ArenaState.Cooldown(until = session.lockUntil!!))
                else -> taskRepository.observePendingCounts().map { counts ->
                    if (counts.urgent + counts.normal == 0) ArenaState.BacklogEmpty else ArenaState.Idle
                }
            }
        }.distinctUntilChanged()
}
