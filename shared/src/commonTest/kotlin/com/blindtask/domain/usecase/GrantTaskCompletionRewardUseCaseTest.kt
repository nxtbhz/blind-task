package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant

class GrantTaskCompletionRewardUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now() = Instant.fromEpochSeconds(1_700_000_000L)
    }

    @Test
    fun `recompensa de XP eh de 10 para normal e 20 para urgente`() = runTest {
        val taskRepo = FakeTaskRepository()
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 10, availableXp = 10, energy = 0))
        }
        val useCase = GrantTaskCompletionRewardUseCase(taskRepo, progressRepo, fixedClock)

        // 1. Task normal concluida
        val normalTask = makeTask(urgency = UrgencyLevel.NORMAL, status = TaskStatus.COMPLETED).copy(completedAt = fixedClock.now())
        taskRepo.insert(normalTask)

        val resultNormal = useCase(normalTask.id)
        assertTrue(resultNormal is GrantRewardResult.Rewarded)
        assertEquals(10, (resultNormal as GrantRewardResult.Rewarded).xpGained)
        assertEquals(20, progressRepo.getUserProgress()?.availableXp) // 10 + 10 = 20

        // 2. Task urgente concluida
        val urgentTask = makeTask(urgency = UrgencyLevel.URGENT, status = TaskStatus.COMPLETED).copy(completedAt = fixedClock.now())
        taskRepo.insert(urgentTask)

        val resultUrgent = useCase(urgentTask.id)
        assertTrue(resultUrgent is GrantRewardResult.Rewarded)
        assertEquals(20, (resultUrgent as GrantRewardResult.Rewarded).xpGained)
        assertEquals(40, progressRepo.getUserProgress()?.availableXp) // 20 + 20 = 40
    }

    @Test
    fun `idempotencia nao concede recompensa duplicada para a mesma task`() = runTest {
        val taskRepo = FakeTaskRepository()
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 0, availableXp = 0, energy = 0))
        }
        val useCase = GrantTaskCompletionRewardUseCase(taskRepo, progressRepo, fixedClock)

        val task = makeTask(status = TaskStatus.COMPLETED).copy(completedAt = fixedClock.now())
        taskRepo.insert(task)

        // Primeira chamada
        val result1 = useCase(task.id)
        assertTrue(result1 is GrantRewardResult.Rewarded)
        assertEquals(10, progressRepo.getUserProgress()?.availableXp)

        // Segunda chamada
        // The first call marks task as rewarded in repository, so we retrieve the updated task
        val updatedTask = taskRepo.getById(task.id)!!
        val result2 = useCase(updatedTask.id)
        assertEquals(GrantRewardResult.AlreadyRewarded, result2)
        assertEquals(10, progressRepo.getUserProgress()?.availableXp) // XP permanece o mesmo
    }

    @Test
    fun `concede incremento de energia a cada 3 conclusoes ate o limite maximo de 3`() = runTest {
        val taskRepo = FakeTaskRepository()
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 0, availableXp = 0, energy = 0))
        }
        val useCase = GrantTaskCompletionRewardUseCase(taskRepo, progressRepo, fixedClock)

        // Criar e concluir 10 tasks
        for (i in 1..10) {
            val task = makeTask(status = TaskStatus.COMPLETED).copy(completedAt = fixedClock.now())
            taskRepo.insert(task)
            val res = useCase(task.id)
            assertTrue(res is GrantRewardResult.Rewarded)
            
            val prog = progressRepo.getUserProgress()!!
            
            // Espera-se energia subir a cada 3 tarefas (3 -> energy=1, 6 -> energy=2, 9 -> energy=3, 10 -> energy=3)
            val expectedEnergy = when {
                i < 3 -> 0
                i in 3..5 -> 1
                i in 6..8 -> 2
                else -> 3
            }
            assertEquals(expectedEnergy, prog.currentEnergy, "Erro na task $i")
        }
    }
}
