package com.blindtask.presentation.arena

sealed class ArenaIntent {
    data object DrawTask : ArenaIntent()
    data object CompleteTask : ArenaIntent()
    data class PostponeTask(val reason: String) : ArenaIntent()
    data object DismissPostponeDialog : ArenaIntent()
    data object ShowPostponeDialog : ArenaIntent()
    data object TickCooldown : ArenaIntent()   // disparado por ticker interno

    // Progression & Focus Economy actions
    data object BreakCooldown : ArenaIntent()
    data object PaidReroll : ArenaIntent()
    data class PurchasePaidReroll(val reason: String) : ArenaIntent()
    data object DismissPaidRerollDialog : ArenaIntent()
    data class AbandonTask(val reason: String) : ArenaIntent()
    data object ShowAbandonDialog : ArenaIntent()
    data object DismissAbandonDialog : ArenaIntent()
}
