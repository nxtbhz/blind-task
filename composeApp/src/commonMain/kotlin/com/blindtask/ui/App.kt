package com.blindtask.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cash.sqldelight.db.SqlDriver
import com.blindtask.di.commonModule
import com.blindtask.presentation.arena.ArenaViewModel
import com.blindtask.presentation.inbox.InboxViewModel
import com.blindtask.presentation.inbox.InboxIntent
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.ui.arena.ArenaScreen
import com.blindtask.ui.inbox.InboxScreen
import com.blindtask.ui.theme.BlindTaskTheme
import com.blindtask.ui.theme.glassmorphic
import com.blindtask.ui.progresso.ProgressoScreen
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

enum class ScreenTab {
    Inbox, Arena, Progresso
}

@Composable
fun App(
    sqlDriver: SqlDriver,
    isForeground: Boolean = true,
) {
    KoinApplication(application = {
        modules(commonModule(sqlDriver))
    }) {
        BlindTaskTheme {
            var currentTabName by rememberSaveable { mutableStateOf(ScreenTab.Arena.name) }
            var savedInboxTitle by rememberSaveable { mutableStateOf("") }
            var savedInboxUrgency by rememberSaveable { mutableStateOf(UrgencyLevel.NORMAL.name) }
            val currentTab = ScreenTab.valueOf(currentTabName)
            val scope = rememberCoroutineScope()

            // Inject ViewModels with parameter passing for CoroutineScope
            val arenaViewModel = koinInject<ArenaViewModel> { parametersOf(scope) }
            val inboxViewModel = koinInject<InboxViewModel> { parametersOf(scope) }

            Scaffold(
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 340.dp)
                                .height(56.dp)
                                .glassmorphic(RoundedCornerShape(28.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Inbox",
                                selected = currentTab == ScreenTab.Inbox,
                                onClick = { currentTabName = ScreenTab.Inbox.name }
                            )
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Arena",
                                selected = currentTab == ScreenTab.Arena,
                                onClick = { currentTabName = ScreenTab.Arena.name }
                            )
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Progresso",
                                selected = currentTab == ScreenTab.Progresso,
                                onClick = { currentTabName = ScreenTab.Progresso.name }
                            )
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    when (currentTab) {
                        ScreenTab.Inbox -> {
                            DisposableEffect(inboxViewModel, isForeground) {
                                if (isForeground) inboxViewModel.start()
                                onDispose { inboxViewModel.stop() }
                            }
                            val inboxState by inboxViewModel.uiState.collectAsState()
                            LaunchedEffect(inboxViewModel) {
                                inboxViewModel.restoreDraft(
                                    title = savedInboxTitle,
                                    urgency = UrgencyLevel.valueOf(savedInboxUrgency),
                                )
                            }
                            LaunchedEffect(inboxState.savedFeedback) {
                                if (inboxState.savedFeedback) savedInboxTitle = ""
                            }
                            InboxScreen(
                                uiState = inboxState,
                                onIntent = { intent ->
                                    when (intent) {
                                        is InboxIntent.TitleChanged -> savedInboxTitle = intent.value
                                        is InboxIntent.UrgencyChanged -> savedInboxUrgency = intent.urgency.name
                                        else -> Unit
                                    }
                                    inboxViewModel.onIntent(intent)
                                },
                            )
                        }
                        ScreenTab.Arena -> {
                            DisposableEffect(arenaViewModel, isForeground) {
                                if (isForeground) arenaViewModel.start()
                                onDispose { arenaViewModel.stop() }
                            }
                            val arenaState by arenaViewModel.uiState.collectAsState()
                            ArenaScreen(
                                uiState = arenaState,
                                onIntent = arenaViewModel::onIntent,
                                onSnackConsumed = arenaViewModel::clearSnackMessage,
                            )
                        }
                        ScreenTab.Progresso -> {
                            DisposableEffect(inboxViewModel, isForeground) {
                                if (isForeground) inboxViewModel.start()
                                onDispose { inboxViewModel.stop() }
                            }
                            val inboxState by inboxViewModel.uiState.collectAsState()
                            ProgressoScreen(
                                userProgress = inboxState.userProgress,
                                badges = inboxState.badges,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabButton(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isSelected = selected
    val containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val textColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = textColor
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxHeight()
            .semantics { this.selected = isSelected },
        elevation = null,
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}
