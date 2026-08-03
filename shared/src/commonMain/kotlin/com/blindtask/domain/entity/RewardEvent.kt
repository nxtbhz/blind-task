package com.blindtask.domain.entity

import com.benasher44.uuid.Uuid
import com.blindtask.domain.entity.enums.RewardType
import kotlinx.datetime.Instant

/**
 * Trilha de auditoria imutável de cada transação de XP/energy.
 * xpDelta positivo = ganho, negativo = custo.
 */
data class RewardEvent(
    val id: Uuid,
    val taskId: Uuid?,          // null para eventos não ligados a task (cooldown break, etc.)
    val type: RewardType,
    val xpDelta: Int,
    val energyDelta: Int,
    val createdAt: Instant,
    val metadataJson: String?,
)
