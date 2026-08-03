package com.blindtask.domain.usecase

import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.HabitSnapshot
import com.blindtask.domain.entity.enums.BadgeCode
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.TaskRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

data class BadgeEvaluationResult(
    val newlyUnlocked: List<BadgeCode>,
)

/**
 * After each task completion or habit snapshot update, call this to unlock badges.
 * All badge checks are based on persisted data, not in-memory state — safe to re-run.
 */
class EvaluateBadgesUseCase(
    private val taskRepository: TaskRepository,
    private val badgeRepository: BadgeRepository,
    private val progressRepository: ProgressRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(): BadgeEvaluationResult {
        val now = clock.now()
        val tz = TimeZone.currentSystemDefault()
        val today = now.toLocalDateTime(tz).date
        val todayKey = today.toString()

        val completedTasks = taskRepository.getCompletedTasks()
        val snapshot = progressRepository.getSnapshot(todayKey)
        val newlyUnlocked = mutableListOf<BadgeCode>()

        // ── MORNING_WARRIOR: 3 tasks before noon today ────────────────────────
        val morningWarrior = badgeRepository.getByCode(BadgeCode.MORNING_WARRIOR)
        val morningCount = snapshot?.completedBeforeNoonCount ?: 0
        if (!morningWarrior.isUnlocked) {
            val updated = BadgeUnlock(
                badgeCode = BadgeCode.MORNING_WARRIOR,
                unlockedAt = if (morningCount >= BadgeCode.MORNING_WARRIOR.progressTarget) now else null,
                progressCurrent = morningCount,
                progressTarget = BadgeCode.MORNING_WARRIOR.progressTarget,
            )
            badgeRepository.upsert(updated)
            if (updated.isUnlocked && morningWarrior?.isUnlocked != true) {
                newlyUnlocked.add(BadgeCode.MORNING_WARRIOR)
            }
        }

        // ── URGENT_HUNTER: 10 urgent completions total ────────────────────────
        val urgentCount = completedTasks.count { it.urgency.name == "URGENT" }
        val urgentHunter = badgeRepository.getByCode(BadgeCode.URGENT_HUNTER)
        if (!urgentHunter.isUnlocked) {
            val updated = BadgeUnlock(
                badgeCode = BadgeCode.URGENT_HUNTER,
                unlockedAt = if (urgentCount >= BadgeCode.URGENT_HUNTER.progressTarget) now else null,
                progressCurrent = urgentCount,
                progressTarget = BadgeCode.URGENT_HUNTER.progressTarget,
            )
            badgeRepository.upsert(updated)
            if (updated.isUnlocked && urgentHunter?.isUnlocked != true) newlyUnlocked.add(BadgeCode.URGENT_HUNTER)
        }

        // ── CONSISTENT_FINISHER: 7-day streak ─────────────────────────────────
        val snapshots = progressRepository.getSnapshotsOrderedDesc(30)
        val consistentHunter = badgeRepository.getByCode(BadgeCode.CONSISTENT_FINISHER)
        if (!consistentHunter.isUnlocked) {
            val streakLength = computeCurrentStreak(snapshots)
            val updated = BadgeUnlock(
                badgeCode = BadgeCode.CONSISTENT_FINISHER,
                unlockedAt = if (streakLength >= BadgeCode.CONSISTENT_FINISHER.progressTarget) now else null,
                progressCurrent = streakLength,
                progressTarget = BadgeCode.CONSISTENT_FINISHER.progressTarget,
            )
            badgeRepository.upsert(updated)
            if (updated.isUnlocked && consistentHunter?.isUnlocked != true) newlyUnlocked.add(BadgeCode.CONSISTENT_FINISHER)
        }

        // ── RESILIENT: 5 days without postponing ──────────────────────────────
        val resilient = badgeRepository.getByCode(BadgeCode.RESILIENT)
        if (!resilient.isUnlocked) {
            val noPpStreak = computeNoPostponeStreak(snapshots)
            val updated = BadgeUnlock(
                badgeCode = BadgeCode.RESILIENT,
                unlockedAt = if (noPpStreak >= BadgeCode.RESILIENT.progressTarget) now else null,
                progressCurrent = noPpStreak,
                progressTarget = BadgeCode.RESILIENT.progressTarget,
            )
            badgeRepository.upsert(updated)
            if (updated.isUnlocked && resilient?.isUnlocked != true) newlyUnlocked.add(BadgeCode.RESILIENT)
        }

        return BadgeEvaluationResult(newlyUnlocked = newlyUnlocked)
    }

    private fun computeCurrentStreak(snapshots: List<HabitSnapshot>): Int {
        // snapshots ordered desc by day_key string (YYYY-MM-DD sorts lexicographically)
        var streak = 0
        var prev: String? = null
        for (snapshot in snapshots.sortedByDescending { it.dayKey }) {
            if (snapshot.completedCount == 0) break
            if (prev == null) {
                streak = 1
                prev = snapshot.dayKey
            } else {
                // Verify consecutive day
                val prevDate = prev
                val currDate = snapshot.dayKey
                // Simple string comparison: if current is exactly 1 day before prev
                if (isOneDayBefore(currDate, prevDate)) {
                    streak++
                    prev = currDate
                } else {
                    break
                }
            }
        }
        return streak
    }

    private fun computeNoPostponeStreak(snapshots: List<HabitSnapshot>): Int {
        var streak = 0
        var prev: String? = null
        for (snapshot in snapshots.sortedByDescending { it.dayKey }) {
            if (snapshot.completedCount == 0 && snapshot.postponedCount == 0) continue
            if (snapshot.postponedCount > 0) break
            if (prev == null) {
                streak = 1
                prev = snapshot.dayKey
            } else {
                if (isOneDayBefore(snapshot.dayKey, prev!!)) {
                    streak++
                    prev = snapshot.dayKey
                } else {
                    break
                }
            }
        }
        return streak
    }

    /** Returns true if `a` is exactly one calendar day before `b` (both "YYYY-MM-DD"). */
    private fun isOneDayBefore(a: String, b: String): Boolean {
        val dateA = LocalDate.parse(a)
        val dateB = LocalDate.parse(b)
        return dateA.daysUntil(dateB) == 1
    }

    private fun BadgeUnlock?.isUnlocked(): Boolean = this?.isUnlocked == true
}

private val BadgeUnlock?.isUnlocked: Boolean get() = this?.isUnlocked ?: false
