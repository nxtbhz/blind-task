package com.blindtask.domain.usecase

import com.benasher44.uuid.Uuid
import com.benasher44.uuid.uuid4
import com.blindtask.domain.entity.ActiveSession
import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.RewardEvent
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.enums.BadgeCode
import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.provider.RandomProvider
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.CompletedTaskStats
import com.blindtask.domain.repository.PendingCounts
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.Instant

// ── FakeTaskRepository ────────────────────────────────────────────────────────

class FakeTaskRepository(initial: List<Task> = emptyList()) : TaskRepository {
    val tasks = initial.toMutableList()

    override suspend fun insert(task: Task) { tasks.add(task) }
    override suspend fun update(task: Task) {
        val idx = tasks.indexOfFirst { it.id == task.id }
        if (idx >= 0) tasks[idx] = task
    }
    override suspend fun getPendingTasks() = tasks.filter { it.isEligibleForDraw() }
    override suspend fun getCompletedTasks() = tasks.filter { it.status == TaskStatus.COMPLETED }
    override suspend fun getPendingTaskAtOffset(urgency: UrgencyLevel, offset: Int) =
        tasks.filter { it.status == TaskStatus.PENDING && it.urgency == urgency }
            .getOrNull(offset)
    override suspend fun getPendingTaskCount(urgency: UrgencyLevel) =
        tasks.count { it.status == TaskStatus.PENDING && it.urgency == urgency }
    override suspend fun getCompletedTaskStats() = CompletedTaskStats(
        completed = tasks.count { it.status == TaskStatus.COMPLETED },
        urgentCompleted = tasks.count { it.status == TaskStatus.COMPLETED && it.urgency == UrgencyLevel.URGENT },
        rewarded = tasks.count { it.status == TaskStatus.COMPLETED && it.rewardGrantedAt != null },
    )
    override suspend fun getById(id: Uuid) = tasks.find { it.id == id }
    override fun observePendingCounts() = flow {
        emit(
            PendingCounts(
                urgent = tasks.count { it.status == TaskStatus.PENDING && it.urgency == UrgencyLevel.URGENT },
                normal = tasks.count { it.status == TaskStatus.PENDING && it.urgency == UrgencyLevel.NORMAL },
            )
        )
    }
}

// ── FakeSessionRepository ─────────────────────────────────────────────────────

class FakeSessionRepository(private var session: ActiveSession? = null) : SessionRepository {
    override suspend fun getActiveSession() = session
    override suspend fun upsertSession(s: ActiveSession) { session = s }
    override suspend fun clearSession() { session = null }
    override fun observeSession() = flow { emit(session) }
}

// ── FakeProgressRepository ────────────────────────────────────────────────────

class FakeProgressRepository : ProgressRepository {
    private var userProgress: UserProgress? = null
    val rewardEvents = mutableListOf<RewardEvent>()
    private val ledgers = mutableMapOf<String, DailyRerollLedger>()
    private val snapshots = mutableMapOf<String, HabitSnapshot>()
    private val progressFlow = MutableStateFlow(userProgress)

    override suspend fun getUserProgress() = userProgress
    override suspend fun upsertUserProgress(progress: UserProgress) {
        userProgress = progress
        progressFlow.value = progress
    }
    override fun observeUserProgress(): Flow<UserProgress?> = progressFlow

    override suspend fun insertRewardEvent(event: RewardEvent) { rewardEvents.add(event) }
    override suspend fun getRewardEventsForTask(taskId: Uuid) =
        rewardEvents.filter { it.taskId == taskId }

    override suspend fun getLedger(dayKey: String) = ledgers[dayKey]
    override suspend fun upsertLedger(ledger: DailyRerollLedger) {
        ledgers[ledger.dayKey] = ledger
    }

    override suspend fun getSnapshot(dayKey: String) = snapshots[dayKey]
    override suspend fun upsertSnapshot(snapshot: HabitSnapshot) {
        snapshots[snapshot.dayKey] = snapshot
    }
    override suspend fun getSnapshotsOrderedDesc(limit: Int) =
        snapshots.values.sortedByDescending { it.dayKey }.take(limit)
}

// ── FakeBadgeRepository ───────────────────────────────────────────────────────

class FakeBadgeRepository : BadgeRepository {
    private val badges = mutableMapOf<BadgeCode, BadgeUnlock>()
    private val badgesFlow = MutableStateFlow(badges.values.toList())

    override suspend fun getAll() = badges.values.toList()
    override suspend fun getByCode(code: BadgeCode) = badges[code]
    override suspend fun upsert(badge: BadgeUnlock) {
        badges[badge.badgeCode] = badge
        badgesFlow.value = badges.values.toList()
    }
    override fun observeAll(): Flow<List<BadgeUnlock>> = badgesFlow
}

// ── FakeClockProvider ─────────────────────────────────────────────────────────

class FakeClockProvider(private val fixedEpoch: Long = 1_700_000_000L) : ClockProvider {
    var epoch = fixedEpoch
    override fun now(): Instant = Instant.fromEpochSeconds(epoch)
}

// ── FakeRandomProvider ────────────────────────────────────────────────────────

class FakeRandomProvider(private val pickIndex: Int = 0) : RandomProvider {
    override fun <T> pickFrom(list: List<T>): T = list[pickIndex.coerceIn(0, list.lastIndex)]
    override fun nextInt(bound: Int): Int = pickIndex.coerceIn(0, bound - 1)
}

// ── Helpers ───────────────────────────────────────────────────────────────────

fun makeTask(
    urgency: UrgencyLevel = UrgencyLevel.NORMAL,
    status: TaskStatus = TaskStatus.PENDING,
    title: String = "Tarefa de teste",
    rewardGrantedAt: Instant? = null,
) = Task(
    id = uuid4(),
    title = title,
    urgency = urgency,
    status = status,
    createdAt = Instant.fromEpochSeconds(1_700_000_000L),
    rewardGrantedAt = rewardGrantedAt,
)

fun makeSession(
    taskId: Uuid = uuid4(),
    state: SessionState = SessionState.ACTIVE,
    lockUntil: Instant? = null,
) = ActiveSession(
    id = uuid4(),
    taskId = taskId,
    drawnAt = Instant.fromEpochSeconds(1_700_000_000L),
    lockUntil = lockUntil,
    state = state,
)

fun makeProgress(
    totalXp: Int = 0,
    availableXp: Int = 0,
    energy: Int = 0,
) = UserProgress(
    totalXp = totalXp,
    availableXp = availableXp,
    currentEnergy = energy,
    maxEnergy = 3,
    updatedAt = Instant.fromEpochSeconds(1_700_000_000L),
)
