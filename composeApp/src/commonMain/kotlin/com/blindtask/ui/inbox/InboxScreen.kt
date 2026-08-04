package com.blindtask.ui.inbox

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.presentation.inbox.InboxIntent
import com.blindtask.presentation.inbox.InboxUiState
import com.blindtask.ui.Badges
import com.blindtask.ui.theme.glassmorphic

@Composable
fun InboxScreen(
    uiState: InboxUiState,
    onIntent: (InboxIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0x22EC4899), // Subtle pink glow center-right
                        Color(0xFF0A0A0E)  // Dark background edges
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // User Progress Overlay Bar
            uiState.userProgress?.let { progress ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassmorphic(RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🏆 Nível ${progress.level}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFFF59E0B)
                    )
                    Text(
                        text = "⭐ ${progress.totalXp} XP Total",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFFF59E0B)
                    )
                    Text(
                        text = "⚡ ${progress.currentEnergy}/${progress.maxEnergy} Energia",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF06B6D4)
                    )
                }
            }

            // Stats Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Urgentes",
                    count = uiState.stats.urgentCount,
                    accentColor = Color(0xFFEF4444)
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Normais",
                    count = uiState.stats.normalCount,
                    accentColor = Color(0xFF10B981)
                )
            }

            // Recent Badges
            val unlockedBadges = uiState.badges.filter { it.isUnlocked }
            if (unlockedBadges.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassmorphic(RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "CONQUISTAS RECENTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        unlockedBadges.take(3).forEach { badge ->
                            val info = Badges.getInfo(badge.badgeCode)
                            if (info != null) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .glassmorphic(CircleShape)
                                        .border(1.dp, Color(0xFFF59E0B), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = info.emoji,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Central glass container for input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassmorphic(RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Nova Tarefa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = uiState.titleInput,
                    onValueChange = { onIntent(InboxIntent.TitleChanged(it)) },
                    placeholder = {
                        Text(
                            "O que precisa ser feito?",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    isError = uiState.saveError != null || uiState.titleInput.trim().length > 200,
                    supportingText = {
                        val error = uiState.saveError
                        when {
                            error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                            else -> Text("${uiState.titleInput.trim().length}/200")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0x0CFFFFFF),
                        unfocusedContainerColor = Color(0x05FFFFFF),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (uiState.titleInput.isNotBlank() && uiState.titleInput.trim().length <= 200 && !uiState.isSaving) {
                            onIntent(InboxIntent.SaveTask)
                        }
                    }),
                )

                // Urgency level selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Prioridade",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UrgencySelectionChip(
                            modifier = Modifier.weight(1f),
                            label = "🔥 Urgente",
                            selected = uiState.urgency == UrgencyLevel.URGENT,
                            selectedColor = Color(0xFFEF4444),
                            onClick = { onIntent(InboxIntent.UrgencyChanged(UrgencyLevel.URGENT)) }
                        )

                        UrgencySelectionChip(
                            modifier = Modifier.weight(1f),
                            label = "🌿 Normal",
                            selected = uiState.urgency == UrgencyLevel.NORMAL,
                            selectedColor = Color(0xFF10B981),
                            onClick = { onIntent(InboxIntent.UrgencyChanged(UrgencyLevel.NORMAL)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action Button
                Button(
                    onClick = { onIntent(InboxIntent.SaveTask) },
                    enabled = uiState.titleInput.isNotBlank() && uiState.titleInput.trim().length <= 200 && !uiState.isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = "Adicionar à Caixa 📥",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Floating success toast-like message at the top center
        AnimatedVisibility(
            visible = uiState.savedFeedback,
            enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { -it },
            exit = fadeOut(tween(250)) + slideOutVertically(tween(250)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(16.dp)
                .widthIn(max = 520.dp)
        ) {
            LaunchedEffect(uiState.savedFeedback) {
                if (uiState.savedFeedback) {
                    kotlinx.coroutines.delay(2000)
                    onIntent(InboxIntent.FeedbackConsumed)
                }
            }

            Surface(
                color = Color(0xDD10B981), // semi-transparent high-contrast green
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF10B981)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        "✅ Tarefa adicionada com sucesso!",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    count: Int,
    accentColor: Color
) {
    Column(
        modifier = modifier
            .glassmorphic(RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Text(
            text = count.toString(),
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accentColor
        )
    }
}

@Composable
private fun UrgencySelectionChip(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit
) {
    val alpha = if (selected) 0.15f else 0.03f
    val borderColor = if (selected) selectedColor else Color.Transparent
    val textColor = if (selected) selectedColor else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)

    Surface(
        modifier = modifier.selectable(
            selected = selected,
            onClick = onClick,
            role = Role.RadioButton,
        ),
        color = selectedColor.copy(alpha = alpha),
        shape = RoundedCornerShape(12.dp),
        border = if (selected) BorderStroke(1.5.dp, borderColor) else BorderStroke(1.dp, Color(0x10FFFFFF))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )
        }
    }
}
