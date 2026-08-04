package com.blindtask.domain.repository

import com.benasher44.uuid.Uuid
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.enums.UrgencyLevel
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    /** Persiste uma nova task. Lança IllegalArgumentException se título inválido. */
    suspend fun insert(task: Task)

    /** Atualiza campos mutáveis de uma task existente. */
    suspend fun update(task: Task)

    /** Retorna todas as tasks com status PENDING. */
    suspend fun getPendingTasks(): List<Task>
    
    /** Retorna todas as tasks com status COMPLETED. */
    suspend fun getCompletedTasks(): List<Task>

    /** Retorna uma tarefa pendente específica sem materializar todo o backlog. */
    suspend fun getPendingTaskAtOffset(urgency: UrgencyLevel, offset: Int): Task?

    /** Quantidade de tarefas pendentes na urgência informada. */
    suspend fun getPendingTaskCount(urgency: UrgencyLevel): Int

    /** Agregados usados por recompensas e badges. */
    suspend fun getCompletedTaskStats(): CompletedTaskStats

    /** Retorna a task pelo id, ou null. */
    suspend fun getById(id: Uuid): Task?

    /** Flow com contagem de pendentes por urgência — para o Inbox. */
    fun observePendingCounts(): Flow<PendingCounts>
}

data class PendingCounts(val urgent: Int, val normal: Int)

data class CompletedTaskStats(
    val completed: Int,
    val urgentCompleted: Int,
    val rewarded: Int,
)
