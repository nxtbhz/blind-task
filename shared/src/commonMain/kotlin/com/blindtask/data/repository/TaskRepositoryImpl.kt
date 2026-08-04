package com.blindtask.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import com.benasher44.uuid.Uuid
import com.blindtask.data.mapper.toDomain
import com.blindtask.db.BlindTaskDatabase
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.repository.CompletedTaskStats
import com.blindtask.domain.repository.PendingCounts
import com.blindtask.domain.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TaskRepositoryImpl(
    private val database: BlindTaskDatabase,
) : TaskRepository {

    override suspend fun insert(task: Task) = withContext(Dispatchers.IO) {
        database.taskQueries.insertTask(
            id = task.id.toString(),
            title = task.title,
            urgency = task.urgency.name,
            status = task.status.name,
            created_at = task.createdAt.epochSeconds,
            started_at = task.startedAt?.epochSeconds,
            completed_at = task.completedAt?.epochSeconds,
            postpone_count = task.postponeCount.toLong(),
            last_postpone_reason = task.lastPostponeReason,
            reward_granted_at = task.rewardGrantedAt?.epochSeconds,
        )
    }

    override suspend fun update(task: Task) = withContext(Dispatchers.IO) {
        database.taskQueries.updateTask(
            title = task.title,
            urgency = task.urgency.name,
            status = task.status.name,
            started_at = task.startedAt?.epochSeconds,
            completed_at = task.completedAt?.epochSeconds,
            postpone_count = task.postponeCount.toLong(),
            last_postpone_reason = task.lastPostponeReason,
            reward_granted_at = task.rewardGrantedAt?.epochSeconds,
            id = task.id.toString(),
        )
    }

    override suspend fun getPendingTasks(): List<Task> = withContext(Dispatchers.IO) {
        database.taskQueries.selectPendingTasks()
            .executeAsList()
            .map { it.toDomain() }
    }

    override suspend fun getCompletedTasks(): List<Task> = withContext(Dispatchers.IO) {
        database.taskQueries.selectCompletedTasks()
            .executeAsList()
            .map { it.toDomain() }
    }

    override suspend fun getPendingTaskAtOffset(urgency: UrgencyLevel, offset: Int): Task? =
        withContext(Dispatchers.IO) {
            database.taskQueries.selectPendingTaskAtOffset(
                urgency = urgency.name,
                value_ = offset.toLong(),
            ).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getPendingTaskCount(urgency: UrgencyLevel): Int = withContext(Dispatchers.IO) {
        database.taskQueries.selectPendingTaskCountByUrgency(urgency.name)
            .executeAsOne()
            .toInt()
    }

    override suspend fun getCompletedTaskStats(): CompletedTaskStats = withContext(Dispatchers.IO) {
        database.taskQueries.selectCompletedTaskStats()
            .executeAsOne()
            .let { row ->
                CompletedTaskStats(
                    completed = row.completed_count.toInt(),
                    urgentCompleted = row.urgent_completed_count.toInt(),
                    rewarded = row.rewarded_count.toInt(),
                )
            }
    }

    override suspend fun getById(id: Uuid): Task? = withContext(Dispatchers.IO) {
        database.taskQueries.selectById(id.toString())
            .executeAsOneOrNull()
            ?.toDomain()
    }

    override fun observePendingCounts(): Flow<PendingCounts> {
        return database.taskQueries.observePendingCounts()
            .asFlow()
            .mapToOne(Dispatchers.Default)
            .map { row -> PendingCounts(row.urgent_count.toInt(), row.normal_count.toInt()) }
    }
}
