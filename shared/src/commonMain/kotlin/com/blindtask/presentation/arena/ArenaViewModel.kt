package com.blindtask.presentation.arena

import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.datetime.Instant

class ArenaViewModel(
    private val drawNextTask: DrawNextTaskUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val postponeTask: PostponeTaskUseCase,
    private val observeArenaState: ObserveArenaStateUseCase,
    private val getUserProgress: GetUserProgressUseCase,
    private val updateHabitSnapshot: UpdateHabitSnapshotUseCase,
    private val breakCooldown: BreakCooldownWithXpUseCase,
    private val purchasePaidReroll: PurchasePaidRerollUseCase,
    private val abandonTask: AbandonActiveTaskWithPenaltyUseCase,
    private val evaluateBadges: EvaluateBadgesUseCase,
    private val progressRepository: ProgressRepository,
    private val badgeRepository: BadgeRepository,
    private val clock: ClockProvider,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(ArenaUiState())
    val uiState: StateFlow<ArenaUiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    init {
        // Initialize user progress on startup (creates default if absent)
        scope.launch { getUserProgress() }

        // Observe Arena State (session + pending counts)
        observeArenaState()
            .onEach { arenaState -> applyArenaState(arenaState) }
            .launchIn(scope)

        // Observe User Progress in real-time
        progressRepository.observeUserProgress()
            .onEach { progress ->
                _uiState.update { it.copy(userProgress = progress) }
            }
            .launchIn(scope)

        // Observe badges in real-time
        badgeRepository.observeAll()
            .onEach { badges ->
                _uiState.update { it.copy(badges = badges) }
            }
            .launchIn(scope)
    }

    fun onIntent(intent: ArenaIntent) {
        when (intent) {
            is ArenaIntent.DrawTask -> handleDraw()
            is ArenaIntent.CompleteTask -> handleComplete()
            is ArenaIntent.PostponeTask -> handlePostpone(intent.reason)
            is ArenaIntent.ShowPostponeDialog ->
                _uiState.update { it.copy(showPostponeDialog = true, postponeError = null) }
            is ArenaIntent.DismissPostponeDialog ->
                _uiState.update { it.copy(showPostponeDialog = false, postponeReason = "") }
            is ArenaIntent.TickCooldown -> updateCooldownTick()
            is ArenaIntent.BreakCooldown -> handleBreakCooldown()
            is ArenaIntent.PaidReroll -> showPaidRerollDialog()
            is ArenaIntent.PurchasePaidReroll -> handlePaidReroll()
            is ArenaIntent.ShowAbandonDialog ->
                _uiState.update { it.copy(showAbandonDialog = true, abandonError = null) }
            is ArenaIntent.DismissAbandonDialog ->
                _uiState.update { it.copy(showAbandonDialog = false, abandonReason = "") }
            is ArenaIntent.AbandonTask -> handleAbandon(intent.reason)
        }
    }

    private fun handleDraw() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, mode = ArenaMode.Drawing) }
            delay(800L) // draw animation duration
            when (val result = drawNextTask()) {
                is DrawResult.TaskAssigned ->
                    _uiState.update { it.copy(isLoading = false, mode = ArenaMode.TaskActive(result.task)) }
                is DrawResult.BacklogEmpty ->
                    _uiState.update { it.copy(isLoading = false, mode = ArenaMode.BacklogEmpty) }
                is DrawResult.CooldownActive ->
                    startCooldownTicker(result.until)
                is DrawResult.AlreadyHasActiveTask ->
                    _uiState.update { it.copy(isLoading = false, mode = ArenaMode.TaskActive(result.task)) }
            }
        }
    }

    private fun handleComplete() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }

            // Get task id before completing (session will be cleared)
            val activeMode = _uiState.value.mode
            val completedTask = if (activeMode is ArenaMode.TaskActive) activeMode.task else null

            val result = completeTask()

            if (result is CompleteResult.Success && completedTask != null) {
                // Build feedback message
                val xpMsg = if (result.xpGained > 0) {
                    "✅ Missão cumprida! +${result.xpGained} XP" +
                            if (result.energyGained > 0) " +⚡ Energia!" else ""
                } else {
                    "✅ Missão cumprida!"
                }
                val badgeMsg = if (result.newlyUnlockedBadges.isNotEmpty()) {
                    "\n🏅 Badge desbloqueada: ${result.newlyUnlockedBadges.first().name}"
                } else ""

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mode = ArenaMode.Idle,
                        snackMessage = xpMsg + badgeMsg,
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false, mode = ArenaMode.Idle) }
            }
        }
    }

    private fun handlePostpone(reason: String) {
        scope.launch {
            when (val result = postponeTask(reason)) {
                is PostponeResult.ReasonTooShort ->
                    _uiState.update {
                        it.copy(postponeError = "Explique melhor — mínimo 30 caracteres (${reason.trim().length}/30)")
                    }
                is PostponeResult.Success -> {
                    _uiState.update {
                        it.copy(showPostponeDialog = false, postponeReason = "")
                    }
                    evaluateBadges()
                    startCooldownTicker(result.cooldownUntil)
                }
                is PostponeResult.NoActiveTask ->
                    _uiState.update { it.copy(showPostponeDialog = false) }
            }
        }
    }

    private fun handleBreakCooldown() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (breakCooldown()) {
                BreakCooldownResult.Success -> {
                    cooldownJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            mode = ArenaMode.Idle,
                            snackMessage = "⚡ Cooldown quebrado! -30 XP",
                        )
                    }
                }
                BreakCooldownResult.NotInCooldown ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "Não está em cooldown.") }
                BreakCooldownResult.InsufficientXp ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "XP insuficiente — precisa de 30 XP.") }
                BreakCooldownResult.DailyLimitReached ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "Limite diário de quebra de cooldown atingido.") }
            }
        }
    }

    private fun showPaidRerollDialog() {
        // Paid reroll is shown inside AbandonDialog with a special mode — reuse the abandon dialog
        _uiState.update { it.copy(showAbandonDialog = true, abandonError = null) }
    }

    private fun handlePaidReroll() {
        scope.launch {
            val reason = _uiState.value.abandonReason
            _uiState.update { it.copy(isLoading = true) }
            when (purchasePaidReroll(reason)) {
                PaidRerollResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            showAbandonDialog = false,
                            abandonReason = "",
                            mode = ArenaMode.Idle,
                            snackMessage = "🎲 Reroll executado! -50 XP",
                        )
                    }
                }
                PaidRerollResult.NoActiveTask ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "Nenhuma missão ativa.") }
                PaidRerollResult.InsufficientXp ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "XP insuficiente — precisa de 50 XP.") }
                PaidRerollResult.DailyLimitReached ->
                    _uiState.update { it.copy(isLoading = false, snackMessage = "Limite diário de reroll atingido.") }
                PaidRerollResult.ReasonTooShort ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            abandonError = "Explique melhor — mínimo 30 caracteres (${reason.trim().length}/30)",
                        )
                    }
            }
        }
    }

    private fun handleAbandon(reason: String) {
        scope.launch {
            when (val result = abandonTask(reason)) {
                AbandonTaskResult.ReasonTooShort ->
                    _uiState.update {
                        it.copy(abandonError = "Descreva melhor o motivo — mínimo 30 caracteres (${reason.trim().length}/30)")
                    }
                AbandonTaskResult.Success -> {
                    updateHabitSnapshot.onTaskPostponed() // counts as postpone in habit tracking
                    evaluateBadges()
                    _uiState.update {
                        it.copy(
                            showAbandonDialog = false,
                            abandonReason = "",
                            mode = ArenaMode.Idle,
                            snackMessage = "⚠️ Missão abandonada. -10 XP",
                        )
                    }
                }
                AbandonTaskResult.NoActiveTask ->
                    _uiState.update { it.copy(showAbandonDialog = false) }
            }
        }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    private fun applyArenaState(state: ArenaState) {
        when (state) {
            is ArenaState.TaskActive ->
                _uiState.update { it.copy(mode = ArenaMode.TaskActive(state.task), isLoading = false) }
            is ArenaState.Cooldown -> {
                _uiState.update { it.copy(showPostponeDialog = false, postponeReason = "") }
                startCooldownTicker(state.until)
            }
            is ArenaState.BacklogEmpty ->
                _uiState.update {
                    it.copy(
                        mode = ArenaMode.BacklogEmpty,
                        showPostponeDialog = false,
                        postponeReason = "",
                        isLoading = false,
                    )
                }
            is ArenaState.Idle ->
                _uiState.update {
                    it.copy(
                        mode = ArenaMode.Idle,
                        showPostponeDialog = false,
                        postponeReason = "",
                        isLoading = false,
                    )
                }
        }
    }

    private fun startCooldownTicker(until: Instant) {
        cooldownJob?.cancel()
        cooldownJob = scope.launch {
            while (true) {
                val remaining = until.epochSeconds - clock.now().epochSeconds
                if (remaining <= 0) {
                    _uiState.update { it.copy(mode = ArenaMode.Idle) }
                    break
                }
                _uiState.update { it.copy(mode = ArenaMode.Cooldown(remainingSeconds = remaining, until = until)) }
                delay(1000L)
            }
        }
    }

    private fun updateCooldownTick() {
        val current = _uiState.value.mode
        if (current is ArenaMode.Cooldown) {
            startCooldownTicker(current.until)
        }
    }
}
