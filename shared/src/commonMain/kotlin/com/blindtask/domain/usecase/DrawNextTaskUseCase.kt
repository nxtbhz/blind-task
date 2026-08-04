package com.blindtask.domain.usecase

import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.ActiveSession
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.provider.RandomProvider
import kotlinx.datetime.Instant

sealed class DrawResult {
    data class TaskAssigned(val task: Task) : DrawResult()
    data object BacklogEmpty : DrawResult()
    data class CooldownActive(val until: Instant) : DrawResult()
    data class AlreadyHasActiveTask(val task: Task) : DrawResult()
}

class DrawNextTaskUseCase(
    private val taskRepository: TaskRepository,
    private val sessionRepository: SessionRepository,
    private val clock: ClockProvider,
    private val random: RandomProvider,
) {
    suspend operator fun invoke(): DrawResult {
        val now = clock.now()

        // Invariante 1: já há tarefa ativa?
        val session = sessionRepository.getActiveSession()
        if (session != null && session.isTaskActive()) {
            val activeTask = taskRepository.getById(session.taskId)
                ?: error("Inconsistência: sessão ativa sem task correspondente (${session.taskId})")
            return DrawResult.AlreadyHasActiveTask(activeTask)
        }

        // Invariante 2: cooldown ativo?
        if (session != null && session.isCooldownActive(now)) {
            return DrawResult.CooldownActive(until = session.lockUntil!!)
        }

        // An expired cooldown must never survive into the next draw. Besides
        // keeping the persisted state honest, this repairs databases created
        // by older versions that could contain stale session rows.
        if (session != null) {
            sessionRepository.clearSession()
        }

        // Prioridade absoluta para urgentes, sem materializar todo o backlog.
        val urgentCount = taskRepository.getPendingTaskCount(UrgencyLevel.URGENT)
        val urgency = if (urgentCount > 0) UrgencyLevel.URGENT else UrgencyLevel.NORMAL
        val count = if (urgentCount > 0) urgentCount else taskRepository.getPendingTaskCount(urgency)
        if (count == 0) return DrawResult.BacklogEmpty

        val chosen = taskRepository.getPendingTaskAtOffset(
            urgency = urgency,
            offset = random.nextInt(count),
        ) ?: return DrawResult.BacklogEmpty

        // Atualiza task para IN_PROGRESS
        val updatedTask = chosen.copy(
            status = TaskStatus.IN_PROGRESS,
            startedAt = now,
        )
        taskRepository.update(updatedTask)

        // Cria/substitui sessão ativa
        val newSession = ActiveSession(
            id = uuid4(),
            taskId = chosen.id,
            drawnAt = now,
            lockUntil = null,
            state = SessionState.ACTIVE,
        )
        sessionRepository.upsertSession(newSession)

        return DrawResult.TaskAssigned(updatedTask)
    }
}
