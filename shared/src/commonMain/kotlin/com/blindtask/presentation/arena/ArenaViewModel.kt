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
    private var observersJob: Job? = null
    private var drawInProgress = false

    /** Starts only while the Arena route is visible. */
    fun start() {
        if (observersJob != null) return
        observersJob = scope.launch {
            supervisorScope {
        // Initialize user progress on startup (creates default if absent)
                launch { getUserProgress() }

        // Observe Arena State (session + pending counts)
                observeArenaState()
                    .onEach { arenaState -> applyArenaState(arenaState) }
                    .launchIn(this)

        // Observe User Progress in real-time
                progressRepository.observeUserProgress()
                    .onEach { progress ->
                        _uiState.update { it.copy(userProgress = progress) }
                    }
                    .launchIn(this)

        // Observe badges in real-time
                badgeRepository.observeAll()
                    .onEach { badges ->
                        _uiState.update { it.copy(badges = badges) }
                    }
                    .launchIn(this)
            }
        }
    }

    fun stop() {
        observersJob?.cancel()
        observersJob = null
        cooldownJob?.cancel()
        cooldownJob = null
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
            is ArenaIntent.PurchasePaidReroll -> handlePaidReroll(intent.reason)
            is ArenaIntent.DismissPaidRerollDialog ->
                _uiState.update { it.copy(showPaidRerollDialog = false, abandonError = null) }
            is ArenaIntent.ShowAbandonDialog ->
                _uiState.update { it.copy(showAbandonDialog = true, abandonError = null) }
            is ArenaIntent.DismissAbandonDialog ->
                _uiState.update { it.copy(showAbandonDialog = false, abandonReason = "") }
            is ArenaIntent.AbandonTask -> handleAbandon(intent.reason)
        }
    }

    private fun launchAction(
        mode: ArenaMode? = null,
        block: suspend () -> Unit,
    ) {
        // State is updated before launching so two taps in the same frame still
        // result in a single domain operation.
        if (_uiState.value.isLoading) return
        _uiState.update { state ->
            if (mode == null) state.copy(isLoading = true)
            else state.copy(isLoading = true, mode = mode)
        }
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mode = if (it.mode is ArenaMode.Drawing) ArenaMode.Idle else it.mode,
                        snackMessage = "Não foi possível concluir a ação. Tente novamente.",
                    )
                }
            }
        }
    }

    private fun handleDraw() {
        if (_uiState.value.isLoading) return
        // The database observer receives the persisted task very quickly. Keep
        // it from replacing the transient drawing state before the user sees it.
        drawInProgress = true
        launchAction(mode = ArenaMode.Drawing) {
            try {
                coroutineScope {
                    val draw = async { drawNextTask() }
                    delay(DRAW_ANIMATION_MIN_DURATION_MS)
                    when (val result = draw.await()) {
                        is DrawResult.TaskAssigned ->
                            _uiState.update { it.copy(isLoading = false, mode = ArenaMode.TaskActive(result.task)) }
                        is DrawResult.BacklogEmpty ->
                            _uiState.update { it.copy(isLoading = false, mode = ArenaMode.BacklogEmpty) }
                        is DrawResult.CooldownActive ->
                            activateCooldown(result.until)
                        is DrawResult.AlreadyHasActiveTask ->
                            _uiState.update { it.copy(isLoading = false, mode = ArenaMode.TaskActive(result.task)) }
                    }
                }
            } finally {
                drawInProgress = false
            }
        }
    }

    private fun handleComplete() {
        launchAction {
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
        launchAction {
            when (val result = postponeTask(reason)) {
                is PostponeResult.ReasonTooShort ->
                    _uiState.update {
                        it.copy(isLoading = false, postponeError = "Explique melhor — mínimo 30 caracteres (${reason.trim().length}/30)")
                    }
                is PostponeResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, showPostponeDialog = false, postponeReason = "")
                    }
                    evaluateBadges()
                    activateCooldown(result.cooldownUntil)
                }
                is PostponeResult.NoActiveTask ->
                    _uiState.update { it.copy(isLoading = false, showPostponeDialog = false, snackMessage = "Nenhuma missão ativa.") }
            }
        }
    }

    private fun handleBreakCooldown() {
        launchAction {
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
        _uiState.update { it.copy(showPaidRerollDialog = true, abandonError = null) }
    }

    private fun handlePaidReroll(reason: String) {
        launchAction {
            when (purchasePaidReroll(reason)) {
                PaidRerollResult.Success -> {
                    updateHabitSnapshot.onTaskPostponed()
                    evaluateBadges()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            showPaidRerollDialog = false,
                            abandonReason = "",
                            mode = ArenaMode.Idle,
                            snackMessage = "🎲 Reroll executado! -50 XP",
                        )
                    }
                }
                PaidRerollResult.NoActiveTask ->
                    _uiState.update { it.copy(isLoading = false, showPaidRerollDialog = false, snackMessage = "Nenhuma missão ativa.") }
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
        launchAction {
            when (val result = abandonTask(reason)) {
                AbandonTaskResult.ReasonTooShort ->
                    _uiState.update {
                        it.copy(isLoading = false, abandonError = "Descreva melhor o motivo — mínimo 30 caracteres (${reason.trim().length}/30)")
                    }
                AbandonTaskResult.Success -> {
                    updateHabitSnapshot.onTaskPostponed() // counts as postpone in habit tracking
                    evaluateBadges()
                    _uiState.update {
                        it.copy(
                            showAbandonDialog = false,
                            isLoading = false,
                            abandonReason = "",
                            mode = ArenaMode.Idle,
                            snackMessage = "⚠️ Missão abandonada. -10 XP",
                        )
                    }
                }
                AbandonTaskResult.NoActiveTask ->
                    _uiState.update { it.copy(isLoading = false, showAbandonDialog = false, snackMessage = "Nenhuma missão ativa.") }
            }
        }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    private fun applyArenaState(state: ArenaState) {
        if (drawInProgress) return

        when (state) {
            is ArenaState.TaskActive ->
                _uiState.update { it.copy(mode = ArenaMode.TaskActive(state.task), isLoading = false) }
            is ArenaState.Cooldown -> {
                activateCooldown(state.until)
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

    private fun activateCooldown(until: Instant) {
        _uiState.update {
            it.copy(
                isLoading = false,
                mode = ArenaMode.Cooldown(until = until),
                showPostponeDialog = false,
                postponeReason = "",
            )
        }
        startCooldownExpiryTimer(until)
    }

    private fun startCooldownExpiryTimer(until: Instant) {
        cooldownJob?.cancel()
        cooldownJob = scope.launch {
            val remainingMilliseconds =
                ((until.epochSeconds - clock.now().epochSeconds).coerceAtLeast(0L)) * 1_000L
            delay(remainingMilliseconds)
            if (_uiState.value.mode is ArenaMode.Cooldown) {
                _uiState.update { it.copy(isLoading = false, mode = ArenaMode.Idle) }
            }
        }
    }

    private fun updateCooldownTick() {
        val current = _uiState.value.mode
        if (current is ArenaMode.Cooldown) {
            startCooldownExpiryTimer(current.until)
        }
    }

    private companion object {
        const val DRAW_ANIMATION_MIN_DURATION_MS = 1_200L
    }
}
