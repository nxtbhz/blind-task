package com.blindtask.domain.usecase

import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.enums.BadgeCode
import com.blindtask.domain.entity.enums.TaskStatus
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.provider.ClockProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant

class EvaluateBadgesUseCaseTest {

    private val fixedClock = object : ClockProvider {
        override fun now() = Instant.parse("2026-07-10T10:00:00Z") // 10:00 AM (before noon)
    }

    @Test
    fun `desbloqueia MORNING_WARRIOR se houver 3 tarefas concluidas antes do meio-dia`() = runTest {
        val taskRepo = FakeTaskRepository()
        val badgeRepo = FakeBadgeRepository().apply {
            upsert(BadgeUnlock(BadgeCode.MORNING_WARRIOR, null, 0, 3))
        }
        val progressRepo = FakeProgressRepository().apply {
            upsertSnapshot(
                HabitSnapshot(
                    dayKey = "2026-07-10",
                    completedCount = 3,
                    urgentCompletedCount = 0,
                    postponedCount = 0,
                    completedBeforeNoonCount = 3
                )
            )
        }
        val useCase = EvaluateBadgesUseCase(taskRepo, badgeRepo, progressRepo, fixedClock)

        val result = useCase()
        assertEquals(listOf(BadgeCode.MORNING_WARRIOR), result.newlyUnlocked)
        assertTrue(badgeRepo.getByCode(BadgeCode.MORNING_WARRIOR)?.isUnlocked == true)
    }

    @Test
    fun `desbloqueia URGENT_HUNTER se houver pelo menos 10 tarefas urgentes concluidas`() = runTest {
        val taskRepo = FakeTaskRepository()
        for (i in 1..10) {
            taskRepo.insert(makeTask(urgency = UrgencyLevel.URGENT, status = TaskStatus.COMPLETED))
        }
        val badgeRepo = FakeBadgeRepository().apply {
            upsert(BadgeUnlock(BadgeCode.URGENT_HUNTER, null, 0, 10))
        }
        val progressRepo = FakeProgressRepository()
        val useCase = EvaluateBadgesUseCase(taskRepo, badgeRepo, progressRepo, fixedClock)

        val result = useCase()
        assertEquals(listOf(BadgeCode.URGENT_HUNTER), result.newlyUnlocked)
        assertTrue(badgeRepo.getByCode(BadgeCode.URGENT_HUNTER)?.isUnlocked == true)
    }
}
