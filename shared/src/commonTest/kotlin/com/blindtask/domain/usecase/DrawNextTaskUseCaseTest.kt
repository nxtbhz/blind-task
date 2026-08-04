package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.provider.FixedIndexRandomProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DrawNextTaskUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now(): Instant = Instant.fromEpochSeconds(1_700_000_000L)
    }
    private val fixedRandom = FixedIndexRandomProvider(index = 0)

    @Test
    fun `urgente sempre tem prioridade sobre normal`() = runTest {
        val tasks = listOf(
            makeTask(urgency = UrgencyLevel.NORMAL),
            makeTask(urgency = UrgencyLevel.URGENT, title = "URGENTE"),
        )
        val repo = FakeTaskRepository(tasks)
        val sessionRepo = FakeSessionRepository()
        val useCase = DrawNextTaskUseCase(repo, sessionRepo, fixedClock, fixedRandom)

        val result = useCase()

        assertTrue(result is DrawResult.TaskAssigned)
        assertEquals(UrgencyLevel.URGENT, result.task.urgency)
    }

    @Test
    fun `nunca sorteia task concluida`() = runTest {
        val tasks = listOf(makeTask(status = TaskStatus.COMPLETED))
        val repo = FakeTaskRepository(tasks)
        val useCase = DrawNextTaskUseCase(repo, FakeSessionRepository(), fixedClock, fixedRandom)

        val result = useCase()

        assertEquals(DrawResult.BacklogEmpty, result)
    }

    @Test
    fun `backlog vazio retorna BacklogEmpty`() = runTest {
        val repo = FakeTaskRepository(emptyList())
        val useCase = DrawNextTaskUseCase(repo, FakeSessionRepository(), fixedClock, fixedRandom)

        assertEquals(DrawResult.BacklogEmpty, useCase())
    }

    @Test
    fun `nao permite novo sorteio com tarefa ativa`() = runTest {
        val task = makeTask()
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val repo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val useCase = DrawNextTaskUseCase(repo, sessionRepo, fixedClock, fixedRandom)

        val result = useCase()

        assertTrue(result is DrawResult.AlreadyHasActiveTask)
    }

    @Test
    fun `nao permite novo sorteio durante cooldown`() = runTest {
        val task = makeTask()
        val cooldownUntil = fixedClock.now().plus(5.minutes)
        val session = makeSession(taskId = task.id, state = SessionState.COOLDOWN, lockUntil = cooldownUntil)
        val repo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val useCase = DrawNextTaskUseCase(repo, sessionRepo, fixedClock, fixedRandom)


        val result = useCase()

        assertTrue(result is DrawResult.CooldownActive)
    }

    @Test
    fun `limpa cooldown expirado antes de criar a nova sessao`() = runTest {
        val task = makeTask()
        val taskRepo = FakeTaskRepository(listOf(task))
        val expiredSession = makeSession(
            taskId = task.id,
            state = SessionState.COOLDOWN,
            lockUntil = fixedClock.now() - 1.seconds,
        )
        val sessionRepo = FakeSessionRepository(expiredSession)
        val useCase = DrawNextTaskUseCase(taskRepo, sessionRepo, fixedClock, fixedRandom)

        val result = useCase()

        assertTrue(result is DrawResult.TaskAssigned)
        assertEquals(SessionState.ACTIVE, sessionRepo.getActiveSession()?.state)
        assertEquals(task.id, sessionRepo.getActiveSession()?.taskId)
    }

    @Test
    fun `concluir libera nova missao`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository()
        val badgeRepo = FakeBadgeRepository()

        val grantReward = GrantTaskCompletionRewardUseCase(taskRepo, progressRepo, fixedClock)
        val updateHabitSnapshot = UpdateHabitSnapshotUseCase(progressRepo, fixedClock)
        val evaluateBadges = EvaluateBadgesUseCase(taskRepo, badgeRepo, progressRepo, fixedClock)

        val completeUseCase = CompleteTaskUseCase(
            taskRepo,
            sessionRepo,
            grantReward,
            updateHabitSnapshot,
            evaluateBadges,
            fixedClock
        )

        val result = completeUseCase()
        assertTrue(result is CompleteResult.Success)

        // Após completar, sorteio deve funcionar
        val pendingTask = makeTask() // nova task PENDING
        taskRepo.insert(pendingTask)
        val drawResult = DrawNextTaskUseCase(taskRepo, sessionRepo, fixedClock, fixedRandom)()
        assertTrue(drawResult is DrawResult.TaskAssigned)
    }
}
