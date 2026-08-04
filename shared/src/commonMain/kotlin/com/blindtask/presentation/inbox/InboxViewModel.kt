package com.blindtask.presentation.inbox

import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.usecase.AddTaskUseCase
import com.blindtask.domain.usecase.ObserveInboxStatsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class InboxViewModel(
    private val addTask: AddTaskUseCase,
    private val observeStats: ObserveInboxStatsUseCase,
    private val progressRepository: ProgressRepository,
    private val badgeRepository: BadgeRepository,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()
    private var observersJob: Job? = null

    fun start() {
        if (observersJob != null) return
        observersJob = SupervisorJob(scope.coroutineContext[Job]).also { job ->
            val observerScope = CoroutineScope(scope.coroutineContext + job)
            observeStats()
                .onEach { stats -> _uiState.update { it.copy(stats = stats) } }
                .launchIn(observerScope)

            progressRepository.observeUserProgress()
                .onEach { progress -> _uiState.update { it.copy(userProgress = progress) } }
                .launchIn(observerScope)

            badgeRepository.observeAll()
                .onEach { list -> _uiState.update { it.copy(badges = list) } }
                .launchIn(observerScope)
        }
    }

    fun stop() {
        observersJob?.cancel()
        observersJob = null
    }

    fun restoreDraft(title: String, urgency: UrgencyLevel) {
        if (_uiState.value.titleInput.isBlank() && title.isNotBlank()) {
            _uiState.update { it.copy(titleInput = title, urgency = urgency) }
        }
    }

    fun onIntent(intent: InboxIntent) {
        when (intent) {
            is InboxIntent.TitleChanged ->
                _uiState.update { it.copy(titleInput = intent.value, saveError = null) }
            is InboxIntent.UrgencyChanged ->
                _uiState.update { it.copy(urgency = intent.urgency) }
            is InboxIntent.SaveTask -> handleSave()
            is InboxIntent.FeedbackConsumed ->
                _uiState.update { it.copy(savedFeedback = false) }
        }
    }

    private fun handleSave() {
        val state = _uiState.value
        if (state.titleInput.isBlank() || state.isSaving) return
        if (state.titleInput.trim().length > 200) {
            _uiState.update { it.copy(saveError = "O título pode ter no máximo 200 caracteres.") }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        scope.launch {
            try {
                when (addTask(state.titleInput, state.urgency)) {
                    AddTaskUseCase.Result.Success ->
                        _uiState.update { it.copy(isSaving = false, titleInput = "", savedFeedback = true) }
                    AddTaskUseCase.Result.TitleBlank ->
                        _uiState.update { it.copy(isSaving = false, saveError = "Informe o título da tarefa.") }
                    AddTaskUseCase.Result.TitleTooLong ->
                        _uiState.update { it.copy(isSaving = false, saveError = "O título pode ter no máximo 200 caracteres.") }
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isSaving = false, saveError = "Não foi possível salvar a tarefa. Tente novamente.") }
            }
        }
    }
}
