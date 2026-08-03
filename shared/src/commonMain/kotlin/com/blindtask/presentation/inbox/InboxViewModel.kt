package com.blindtask.presentation.inbox

import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.usecase.AddTaskUseCase
import com.blindtask.domain.usecase.ObserveInboxStatsUseCase
import kotlinx.coroutines.CoroutineScope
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

    init {
        observeStats()
            .onEach { stats -> _uiState.update { it.copy(stats = stats) } }
            .launchIn(scope)

        progressRepository.observeUserProgress()
            .onEach { progress -> _uiState.update { it.copy(userProgress = progress) } }
            .launchIn(scope)

        badgeRepository.observeAll()
            .onEach { list -> _uiState.update { it.copy(badges = list) } }
            .launchIn(scope)
    }

    fun onIntent(intent: InboxIntent) {
        when (intent) {
            is InboxIntent.TitleChanged ->
                _uiState.update { it.copy(titleInput = intent.value) }
            is InboxIntent.UrgencyChanged ->
                _uiState.update { it.copy(urgency = intent.urgency) }
            is InboxIntent.SaveTask -> handleSave()
            is InboxIntent.FeedbackConsumed ->
                _uiState.update { it.copy(savedFeedback = false) }
        }
    }

    private fun handleSave() {
        scope.launch {
            val state = _uiState.value
            if (state.titleInput.isBlank()) return@launch
            _uiState.update { it.copy(isSaving = true) }
            val result = addTask(state.titleInput, state.urgency)
            if (result is AddTaskUseCase.Result.Success) {
                _uiState.update { it.copy(isSaving = false, titleInput = "", savedFeedback = true) }
            } else {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
