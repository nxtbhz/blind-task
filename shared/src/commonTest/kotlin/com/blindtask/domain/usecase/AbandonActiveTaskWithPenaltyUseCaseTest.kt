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

class AbandonActiveTaskWithPenaltyUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now() = Instant.fromEpochSeconds(1_700_000_000L)
    }

    private val validReason = "Esta tarefa e muito complexa para ser resolvida agora, preciso de mais tempo."

    @Test
    fun `rejeita se a razao de abandono for menor que 30 caracteres`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 50, availableXp = 50, energy = 0))
        }
        val useCase = AbandonActiveTaskWithPenaltyUseCase(taskRepo, sessionRepo, progressRepo, fixedClock)

        val result = useCase("Muito curto")
        assertEquals(AbandonTaskResult.ReasonTooShort, result)
        
        // Verifica que nada mudou
        assertEquals(TaskStatus.IN_PROGRESS, taskRepo.getById(task.id)?.status)
        assertEquals(50, progressRepo.getUserProgress()?.availableXp)
        assertEquals(session, sessionRepo.getActiveSession())
        assertTrue(progressRepo.rewardEvents.isEmpty())
    }

    @Test
    fun `reseta task para PENDING e limpa sessao no abandono com sucesso`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 50, availableXp = 50, energy = 0))
        }
        val useCase = AbandonActiveTaskWithPenaltyUseCase(taskRepo, sessionRepo, progressRepo, fixedClock)

        val result = useCase(validReason)
        assertEquals(AbandonTaskResult.Success, result)

        // Task resetada
        assertEquals(TaskStatus.PENDING, taskRepo.getById(task.id)?.status)
        assertNull(taskRepo.getById(task.id)?.startedAt)

        // Sessao limpa
        assertNull(sessionRepo.getActiveSession())
    }

    @Test
    fun `aplica penalidade de XP e registra no ledger`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 50, availableXp = 50, energy = 0))
        }
        val useCase = AbandonActiveTaskWithPenaltyUseCase(taskRepo, sessionRepo, progressRepo, fixedClock)

        val result = useCase(validReason)
        assertEquals(AbandonTaskResult.Success, result)

        // XP subtraido (50 - 10 = 40)
        assertEquals(40, progressRepo.getUserProgress()?.availableXp)
        assertEquals(40, progressRepo.getUserProgress()?.totalXp)

        // Registro de recompensa/penalidade
        val rewardEvents = progressRepo.rewardEvents
        assertEquals(1, rewardEvents.size)
        val entry = rewardEvents.first()
        assertEquals(-10, entry.xpDelta)
        assertEquals(fixedClock.now(), entry.createdAt)
    }

    @Test
    fun `XP nao pode ficar negativo ao aplicar a penalidade`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 5, availableXp = 5, energy = 0))
        }
        val useCase = AbandonActiveTaskWithPenaltyUseCase(taskRepo, sessionRepo, progressRepo, fixedClock)

        val result = useCase(validReason)
        assertEquals(AbandonTaskResult.Success, result)

        // XP cai para 0 (nunca fica negativo)
        assertEquals(0, progressRepo.getUserProgress()?.availableXp)
        assertEquals(0, progressRepo.getUserProgress()?.totalXp)
    }
}
