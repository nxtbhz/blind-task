package com.blindtask.domain.entity

import kotlinx.datetime.Instant

/**
 * Progresso acumulado do usuário. userId é fixo como "local" no MVP offline-first.
 * level é calculado de totalXp: cada 100 XP = 1 nível.
 */
data class UserProgress(
    val userId: String = USER_ID,
    val totalXp: Int,
    val availableXp: Int,
    val currentEnergy: Int,
    val maxEnergy: Int = 3,
    val updatedAt: Instant,
) {
    val level: Int get() = (totalXp / 100) + 1

    /** XP accumulated within the current level (0 until 100). */
    fun xpProgressInCurrentLevel(): Int = totalXp % 100

    /** XP needed to complete the current level. Always 100. */
    fun xpNeededForNextLevel(): Int = 100

    init {
        require(totalXp >= 0) { "totalXp must be non-negative" }
        require(availableXp >= 0) { "availableXp must be non-negative" }
        require(availableXp <= totalXp) { "availableXp cannot exceed totalXp" }
        require(currentEnergy in 0..maxEnergy) { "currentEnergy must be in 0..maxEnergy" }
    }

    companion object {
        const val USER_ID = "local"

        fun initial(now: Instant) = UserProgress(
            totalXp = 0,
            availableXp = 0,
            currentEnergy = 0,
            maxEnergy = 3,
            updatedAt = now,
        )
    }
}
