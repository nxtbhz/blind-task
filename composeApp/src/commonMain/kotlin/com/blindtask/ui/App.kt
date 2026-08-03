package com.blindtask.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cash.sqldelight.db.SqlDriver
import com.blindtask.di.commonModule
import com.blindtask.presentation.arena.ArenaViewModel
import com.blindtask.presentation.inbox.InboxViewModel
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
fun App(sqlDriver: SqlDriver) {
    KoinApplication(application = {
        modules(commonModule(sqlDriver))
    }) {
        BlindTaskTheme {
            var currentTab by remember { mutableStateOf(ScreenTab.Arena) }
            val scope = rememberCoroutineScope()

            // Inject ViewModels with parameter passing for CoroutineScope
            val arenaViewModel = koinInject<ArenaViewModel> { parametersOf(scope) }
            val inboxViewModel = koinInject<InboxViewModel> { parametersOf(scope) }

            val arenaState by arenaViewModel.uiState.collectAsState()
            val inboxState by inboxViewModel.uiState.collectAsState()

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
                                .width(340.dp)
                                .height(56.dp)
                                .glassmorphic(RoundedCornerShape(28.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Inbox 📥",
                                selected = currentTab == ScreenTab.Inbox,
                                onClick = { currentTab = ScreenTab.Inbox }
                            )
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Arena 🎲",
                                selected = currentTab == ScreenTab.Arena,
                                onClick = { currentTab = ScreenTab.Arena }
                            )
                            TabButton(
                                modifier = Modifier.weight(1f),
                                label = "Progresso 🏆",
                                selected = currentTab == ScreenTab.Progresso,
                                onClick = { currentTab = ScreenTab.Progresso }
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
                        ScreenTab.Inbox -> InboxScreen(
                            uiState = inboxState,
                            onIntent = { inboxViewModel.onIntent(it) }
                        )
                        ScreenTab.Arena -> ArenaScreen(
                            uiState = arenaState,
                            onIntent = { arenaViewModel.onIntent(it) }
                        )
                        ScreenTab.Progresso -> ProgressoScreen(
                            userProgress = inboxState.userProgress,
                            badges = inboxState.badges
                        )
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
    val containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val textColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = textColor
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxHeight(),
        elevation = null,
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}
