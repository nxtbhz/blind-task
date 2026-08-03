package com.blindtask.presentation.arena

import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.BadgeUnlock
import kotlinx.datetime.Instant

data class ArenaUiState(
    val mode: ArenaMode = ArenaMode.Idle,
    val isLoading: Boolean = false,
    val showPostponeDialog: Boolean = false,
    val postponeReason: String = "",
    val postponeError: String? = null,
    val showAbandonDialog: Boolean = false,
    val abandonReason: String = "",
    val abandonError: String? = null,
    val snackMessage: String? = null,
    val userProgress: UserProgress? = null,
    val badges: List<BadgeUnlock> = emptyList(),
)

sealed class ArenaMode {
    data object Idle : ArenaMode()
    data object BacklogEmpty : ArenaMode()
    data class TaskActive(val task: Task) : ArenaMode()
    data class Cooldown(val remainingSeconds: Long, val until: Instant) : ArenaMode()
    data object Drawing : ArenaMode()   // animação de sorteio
}
