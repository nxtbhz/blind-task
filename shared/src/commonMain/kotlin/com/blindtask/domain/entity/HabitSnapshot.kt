package com.blindtask.domain.entity

/**
 * Snapshot diário de hábitos para cálculo de streaks e badges.
 * dayKey = "YYYY-MM-DD". Atualizado toda vez que uma task é concluída ou adiada.
 */
data class HabitSnapshot(
    val dayKey: String,
    val completedCount: Int,
    val urgentCompletedCount: Int,
    val postponedCount: Int,
    val completedBeforeNoonCount: Int,
)
