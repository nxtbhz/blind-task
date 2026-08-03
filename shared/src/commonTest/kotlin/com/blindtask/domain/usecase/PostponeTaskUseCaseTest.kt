package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlin.time.Duration.Companion.minutes

class PostponeTaskUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now(): Instant = Instant.fromEpochSeconds(1_700_000_000L)
    }

    @Test
    fun `adiar exige motivo de pelo menos 30 caracteres`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository()
        val updateHabitSnapshot = UpdateHabitSnapshotUseCase(progressRepo, fixedClock)
        val useCase = PostponeTaskUseCase(taskRepo, sessionRepo, progressRepo, updateHabitSnapshot, fixedClock)

        val reasonShort = "curto demais"
        val result = useCase(reasonShort)
        assertEquals(PostponeResult.ReasonTooShort, result)

        // Verify task status and session state remain unchanged
        val fetchedTask = taskRepo.getById(task.id)
        assertEquals(TaskStatus.IN_PROGRESS, fetchedTask?.status)
        assertEquals(0, fetchedTask?.postponeCount)

        val fetchedSession = sessionRepo.getActiveSession()
        assertEquals(SessionState.ACTIVE, fetchedSession?.state)
    }

    @Test
    fun `cooldown e calculado corretamente`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository()
        val updateHabitSnapshot = UpdateHabitSnapshotUseCase(progressRepo, fixedClock)
        val useCase = PostponeTaskUseCase(taskRepo, sessionRepo, progressRepo, updateHabitSnapshot, fixedClock)

        val reasonLong = "Não consigo agora pois estou bloqueado por outra dependência crítica de infraestrutura."
        val result = useCase(reasonLong)

        assertTrue(result is PostponeResult.Success)
        val expectedCooldown = fixedClock.now().plus(5.minutes)
        assertEquals(expectedCooldown, result.cooldownUntil)

        // Verify task state updated to PENDING and postponeCount incremented
        val updatedTask = taskRepo.getById(task.id)
        assertEquals(TaskStatus.PENDING, updatedTask?.status)
        assertEquals(1, updatedTask?.postponeCount)
        assertEquals(reasonLong.trim(), updatedTask?.lastPostponeReason)

        // Verify session updated to COOLDOWN and lockUntil set
        val updatedSession = sessionRepo.getActiveSession()
        assertEquals(SessionState.COOLDOWN, updatedSession?.state)
        assertEquals(expectedCooldown, updatedSession?.lockUntil)
    }
}
