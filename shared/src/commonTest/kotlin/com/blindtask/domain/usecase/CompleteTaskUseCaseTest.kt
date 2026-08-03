package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant

class CompleteTaskUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now() = Instant.fromEpochSeconds(1_700_000_000L)
    }

    @Test
    fun `completar task com sucesso atualiza status e limpa sessao`() = runTest {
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
        assertEquals(TaskStatus.COMPLETED, taskRepo.getById(task.id)?.status)
        assertEquals(fixedClock.now(), taskRepo.getById(task.id)?.completedAt)
        assertNull(sessionRepo.getActiveSession())
    }

    @Test
    fun `completar retorna NoActiveTask se nao houver sessao ativa`() = runTest {
        val taskRepo = FakeTaskRepository()
        val sessionRepo = FakeSessionRepository(null)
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

        assertEquals(CompleteResult.NoActiveTask, result)
    }
}
