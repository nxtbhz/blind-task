package com.blindtask.domain.usecase

import com.blindtask.domain.entity.ActiveSession
import com.blindtask.domain.entity.DailyRerollLedger
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant

class PurchasePaidRerollUseCaseTest {

    private var currentInstant = Instant.fromEpochSeconds(1_700_000_000L) // UTC time

    private val mutableClock = object : ClockProvider {
        override fun now() = currentInstant
    }

    private val validReason = "Esta e uma justificativa valida com mais de trinta caracteres para abandonar a tarefa."

    @Test
    fun `subtrai 50 XP ao comprar reroll com sucesso`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository()
        
        progressRepo.upsertUserProgress(
            UserProgress(
                totalXp = 120,
                availableXp = 120,
                currentEnergy = 0,
                updatedAt = currentInstant
            )
        )

        val useCase = PurchasePaidRerollUseCase(taskRepo, sessionRepo, progressRepo, mutableClock)

        val result = useCase(validReason)
        assertEquals(PaidRerollResult.Success, result)
        assertEquals(70, progressRepo.getUserProgress()?.availableXp)
    }

    @Test
    fun `limite diario de apenas 1 paid reroll por dia`() = runTest {
        val task1 = makeTask(status = TaskStatus.IN_PROGRESS)
        val session1 = makeSession(taskId = task1.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task1))
        val sessionRepo = FakeSessionRepository(session1)
        val progressRepo = FakeProgressRepository()

        progressRepo.upsertUserProgress(
            UserProgress(
                totalXp = 200,
                availableXp = 200,
                currentEnergy = 0,
                updatedAt = currentInstant
            )
        )

        val useCase = PurchasePaidRerollUseCase(taskRepo, sessionRepo, progressRepo, mutableClock)

        // Primeira compra no mesmo dia - Sucesso
        val result1 = useCase(validReason)
        assertEquals(PaidRerollResult.Success, result1)
        assertEquals(150, progressRepo.getUserProgress()?.availableXp)

        // Segunda compra no mesmo dia - Falha (Limite diario)
        sessionRepo.upsertSession(makeSession(taskId = task1.id, state = SessionState.ACTIVE))
        val result2 = useCase(validReason)
        assertEquals(PaidRerollResult.DailyLimitReached, result2)
        assertEquals(150, progressRepo.getUserProgress()?.availableXp)

        // Mudar o relogio para o proximo dia (+24 horas)
        currentInstant = Instant.fromEpochSeconds(currentInstant.epochSeconds + 86400)

        // Compra no novo dia - Sucesso
        sessionRepo.upsertSession(makeSession(taskId = task1.id, state = SessionState.ACTIVE))
        val result3 = useCase(validReason)
        assertEquals(PaidRerollResult.Success, result3)
        assertEquals(100, progressRepo.getUserProgress()?.availableXp)
    }

    @Test
    fun `falha ao comprar se nao houver XP suficiente prevenindo saldo negativo`() = runTest {
        val task = makeTask(status = TaskStatus.IN_PROGRESS)
        val session = makeSession(taskId = task.id, state = SessionState.ACTIVE)
        val taskRepo = FakeTaskRepository(listOf(task))
        val sessionRepo = FakeSessionRepository(session)
        val progressRepo = FakeProgressRepository()

        progressRepo.upsertUserProgress(
            UserProgress(
                totalXp = 40,
                availableXp = 40,
                currentEnergy = 0,
                updatedAt = currentInstant
            )
        )

        val useCase = PurchasePaidRerollUseCase(taskRepo, sessionRepo, progressRepo, mutableClock)

        val result = useCase(validReason)
        assertEquals(PaidRerollResult.InsufficientXp, result)
        assertEquals(40, progressRepo.getUserProgress()?.availableXp) // Mantem 40 XP
    }
}
