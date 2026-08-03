package com.blindtask.domain.usecase

import com.blindtask.domain.entity.enums.SessionState
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class BreakCooldownWithXpUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now() = Instant.fromEpochSeconds(1_700_000_000L)
    }

    @Test
    fun `quebrar cooldown com sucesso subtrai XP e limpa sessao`() = runTest {
        val sessionRepo = FakeSessionRepository(
            makeSession(
                state = SessionState.COOLDOWN,
                lockUntil = Instant.fromEpochSeconds(1_700_000_100L) // 100s no futuro
            )
        )
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 150, availableXp = 150, energy = 0))
        }
        val useCase = BreakCooldownWithXpUseCase(sessionRepo, progressRepo, fixedClock)

        val result = useCase()
        assertEquals(BreakCooldownResult.Success, result)
        assertEquals(120, progressRepo.getUserProgress()?.availableXp)
        assertNull(sessionRepo.getActiveSession())
        
        // Ledger update verified
        val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
        val dayKey = fixedClock.now().toLocalDateTime(tz).date.toString()
        val ledger = progressRepo.getLedger(dayKey)
        assertEquals(true, ledger?.cooldownBreakUsed)
    }

    @Test
    fun `falha se nao houver cooldown ativo`() = runTest {
        // Caso 1: Sem sessao
        val sessionRepo1 = FakeSessionRepository(null)
        val progressRepo1 = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 150, availableXp = 150, energy = 0))
        }
        val useCase1 = BreakCooldownWithXpUseCase(sessionRepo1, progressRepo1, fixedClock)
        
        assertEquals(BreakCooldownResult.NotInCooldown, useCase1())
        assertEquals(150, progressRepo1.getUserProgress()?.availableXp)

        // Caso 2: Sessao ativa em andamento (nao em cooldown)
        val sessionRepo2 = FakeSessionRepository(
            makeSession(
                state = SessionState.ACTIVE,
                lockUntil = null
            )
        )
        val progressRepo2 = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 150, availableXp = 150, energy = 0))
        }
        val useCase2 = BreakCooldownWithXpUseCase(sessionRepo2, progressRepo2, fixedClock)
        
        assertEquals(BreakCooldownResult.NotInCooldown, useCase2())
        assertEquals(150, progressRepo2.getUserProgress()?.availableXp)

        // Caso 3: Cooldown ja expirado
        val sessionRepo3 = FakeSessionRepository(
            makeSession(
                state = SessionState.COOLDOWN,
                lockUntil = Instant.fromEpochSeconds(1_700_000_000L - 10) // 10s no passado
            )
        )
        val progressRepo3 = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 150, availableXp = 150, energy = 0))
        }
        val useCase3 = BreakCooldownWithXpUseCase(sessionRepo3, progressRepo3, fixedClock)
        
        assertEquals(BreakCooldownResult.NotInCooldown, useCase3())
        assertEquals(150, progressRepo3.getUserProgress()?.availableXp)
    }

    @Test
    fun `falha se nao houver XP suficiente`() = runTest {
        val sessionRepo = FakeSessionRepository(
            makeSession(
                state = SessionState.COOLDOWN,
                lockUntil = Instant.fromEpochSeconds(1_700_000_100L)
            )
        )
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 20, availableXp = 20, energy = 0))
        }
        val useCase = BreakCooldownWithXpUseCase(sessionRepo, progressRepo, fixedClock)

        val result = useCase()
        assertEquals(BreakCooldownResult.InsufficientXp, result)
        assertEquals(20, progressRepo.getUserProgress()?.availableXp)
    }

    @Test
    fun `falha se o limite diario ja tiver sido atingido`() = runTest {
        val sessionRepo = FakeSessionRepository(
            makeSession(
                state = SessionState.COOLDOWN,
                lockUntil = Instant.fromEpochSeconds(1_700_000_100L)
            )
        )
        val progressRepo = FakeProgressRepository().apply {
            upsertUserProgress(makeProgress(totalXp = 150, availableXp = 150, energy = 0))
            
            val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
            val dayKey = fixedClock.now().toLocalDateTime(tz).date.toString()
            upsertLedger(
                com.blindtask.domain.entity.DailyRerollLedger(
                    dayKey = dayKey,
                    paidRerollUsed = false,
                    cooldownBreakUsed = true,
                    updatedAt = fixedClock.now()
                )
            )
        }
        val useCase = BreakCooldownWithXpUseCase(sessionRepo, progressRepo, fixedClock)

        val result = useCase()
        assertEquals(BreakCooldownResult.DailyLimitReached, result)
        assertEquals(150, progressRepo.getUserProgress()?.availableXp)
    }
}
