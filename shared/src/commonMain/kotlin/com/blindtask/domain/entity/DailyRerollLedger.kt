package com.blindtask.domain.entity

import kotlinx.datetime.Instant

/**
 * Registro diário de uso das ações pagas. dayKey = "YYYY-MM-DD".
 * paidRerollUsed = 1 significa que o reroll pago do dia foi consumido.
 * cooldownBreakUsed = 1 significa que o break de cooldown do dia foi consumido.
 */
data class DailyRerollLedger(
    val dayKey: String,
    val paidRerollUsed: Boolean,
    val cooldownBreakUsed: Boolean,
    val updatedAt: Instant,
) {
    @Deprecated("Use paidRerollUsed instead", ReplaceWith("paidRerollUsed"))
    val freePaidRerollUsed: Boolean get() = paidRerollUsed

    @Deprecated("Use constructor with paidRerollUsed instead")
    constructor(
        dayKey: String,
        freePaidRerollUsed: Boolean,
        cooldownBreakUsed: Boolean,
        updatedAt: Instant,
        marker: DummyMarker = DummyMarker
    ) : this(
        dayKey = dayKey,
        paidRerollUsed = freePaidRerollUsed,
        cooldownBreakUsed = cooldownBreakUsed,
        updatedAt = updatedAt
    )
}

object DummyMarker
