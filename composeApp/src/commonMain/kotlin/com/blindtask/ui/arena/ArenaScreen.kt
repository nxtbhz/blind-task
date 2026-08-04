package com.blindtask.ui.arena

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blindtask.domain.entity.Task
import com.blindtask.domain.entity.UserProgress
import com.blindtask.domain.entity.enums.UrgencyLevel
import com.blindtask.presentation.arena.ArenaIntent
import com.blindtask.presentation.arena.ArenaMode
import com.blindtask.presentation.arena.ArenaUiState
import com.blindtask.ui.theme.glassmorphic
import kotlinx.datetime.Clock

@Composable
fun ArenaScreen(
    uiState: ArenaUiState,
    onIntent: (ArenaIntent) -> Unit,
    onSnackConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0x338B5CF6), // Subtle purple glow center
                        Color(0xFF0A0A0E)  // Dark background edges
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Top Progress Header/Overlay
        uiState.userProgress?.let { progress ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .glassmorphic(RoundedCornerShape(28.dp))
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🏆 Nível ${progress.level}",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF59E0B)
                    )
                    Text(
                        text = "⭐ ${progress.availableXp} XP",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF59E0B)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF06B6D4)
                        )
                        Text(
                            text = "${progress.currentEnergy}/${progress.maxEnergy}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = uiState.mode,
            transitionSpec = {
                (fadeIn(animationSpec = tween(400)) + slideInVertically(animationSpec = tween(400)) { it / 2 })
                    .togetherWith(fadeOut(animationSpec = tween(300)))
            },
            label = "ArenaContentAnimation"
        ) { mode ->
            Box(
                modifier = Modifier
                    .padding(top = 80.dp, bottom = 24.dp)
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 480.dp)
            ) {
                when (mode) {
                    is ArenaMode.Idle -> IdleContent(
                        isLoading = uiState.isLoading,
                        onDraw = { onIntent(ArenaIntent.DrawTask) },
                    )
                    is ArenaMode.Drawing -> DrawingContent()
                    is ArenaMode.TaskActive -> ActiveTaskContent(
                        task = mode.task,
                        userProgress = uiState.userProgress,
                        isLoading = uiState.isLoading,
                        onComplete = { onIntent(ArenaIntent.CompleteTask) },
                        onPostpone = { onIntent(ArenaIntent.ShowPostponeDialog) },
                        onReroll = { onIntent(ArenaIntent.PaidReroll) },
                        onAbandon = { onIntent(ArenaIntent.ShowAbandonDialog) }
                    )
                    is ArenaMode.Cooldown -> CooldownContent(
                        until = mode.until,
                        userProgress = uiState.userProgress,
                        isLoading = uiState.isLoading,
                        onBreakCooldown = { onIntent(ArenaIntent.BreakCooldown) }
                    )
                    is ArenaMode.BacklogEmpty -> EmptyBacklogContent()
                }
            }
        }

        // Postpone Dialog
        if (uiState.showPostponeDialog) {
            PostponeDialog(
                reason = uiState.postponeReason,
                error = uiState.postponeError,
                onConfirm = { reason -> onIntent(ArenaIntent.PostponeTask(reason)) },
                onDismiss = { onIntent(ArenaIntent.DismissPostponeDialog) },
                isLoading = uiState.isLoading,
            )
        }

        // Abandon Dialog
        if (uiState.showAbandonDialog) {
            ReasonDialog(
                reason = uiState.abandonReason,
                error = uiState.abandonError,
                title = "Abandonar Missão?",
                message = "⚠️ AVISO: Abandonar uma missão ativa penaliza você com -10 XP, sem alteração de energia!\n\nDescreva o motivo real de desistir desta missão (mínimo 30 caracteres).",
                confirmLabel = "Abandonar (-10 XP)",
                confirmColor = MaterialTheme.colorScheme.error,
                onConfirm = { reason -> onIntent(ArenaIntent.AbandonTask(reason)) },
                onDismiss = { onIntent(ArenaIntent.DismissAbandonDialog) },
                isLoading = uiState.isLoading,
            )
        }

        if (uiState.showPaidRerollDialog) {
            ReasonDialog(
                reason = "",
                error = uiState.abandonError,
                title = "Trocar missão por reroll?",
                message = "A missão volta para a caixa e esta troca custa 50 XP. Descreva o motivo real para trocar esta missão (mínimo 30 caracteres).",
                confirmLabel = "Trocar missão (-50 XP)",
                confirmColor = Color(0xFFF59E0B),
                onConfirm = { reason -> onIntent(ArenaIntent.PurchasePaidReroll(reason)) },
                onDismiss = { onIntent(ArenaIntent.DismissPaidRerollDialog) },
                isLoading = uiState.isLoading,
            )
        }

        val snackbarHostState = remember { SnackbarHostState() }
        uiState.snackMessage?.let { message ->
            LaunchedEffect(message) {
                snackbarHostState.showSnackbar(message)
                onSnackConsumed()
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }
}

@Composable
private fun IdleContent(isLoading: Boolean, onDraw: () -> Unit) {
    Column(
        modifier = Modifier
            .glassmorphic(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .glassmorphic(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("🎲", fontSize = 36.sp)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Arena",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "Pronto para a próxima missão?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = onDraw,
            enabled = !isLoading,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Sortear Missão", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DrawingContent() {
    val mockMissions = listOf(
        "Refatorar Controller Crítico ⚙️",
        "Resolver Bug de Concorrência 🕷️",
        "Escrever Testes de Integração 🧪",
        "Revisar PR de Segurança 🔒",
        "Limpar Logs de Depuração 📂",
        "Ajustar Layout Responsivo 📱",
        "Melhorar Tempos de Resposta ⚡"
    )

    var currentNameIndex by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        var delayTime = 50L
        while (true) {
            kotlinx.coroutines.delay(delayTime)
            currentNameIndex = (currentNameIndex + 1) % mockMissions.size
            if (delayTime < 300L) {
                delayTime = (delayTime * 1.15).toLong()
            }
        }
    }

    Column(
        modifier = Modifier
            .glassmorphic(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 4.dp,
            modifier = Modifier.size(48.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "SORTEANDO SUA MISSÃO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .glassmorphic(RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mockMissions[currentNameIndex],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ActiveTaskContent(
    task: Task,
    userProgress: UserProgress?,
    isLoading: Boolean,
    onComplete: () -> Unit,
    onPostpone: () -> Unit,
    onReroll: () -> Unit,
    onAbandon: () -> Unit,
) {
    Column(
        modifier = Modifier
            .glassmorphic(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "MISSÃO ATIVA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            if (task.urgency == UrgencyLevel.URGENT) {
                Surface(
                    color = Color(0x33EF4444),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444))
                ) {
                    Text(
                        "🔥 URGENTE",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444)
                    )
                }
            } else {
                Surface(
                    color = Color(0x229CA3AF),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "🌿 NORMAL",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp)
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Start,
                lineHeight = 34.sp
            )
        }

        if (task.postponeCount > 0) {
            Surface(
                color = Color(0x11FFC107),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Já adiada ${task.postponeCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFC107),
                        fontWeight = FontWeight.Bold
                    )
                    task.lastPostponeReason?.let {
                        Text(
                            text = "\"$it\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onComplete,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Missão Cumprida ✅", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onPostpone,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                ),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Não consigo agora ⏳", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }

            // Reroll and Abandon actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasEnoughRerollXp = (userProgress?.availableXp ?: 0) >= 50
                OutlinedButton(
                    onClick = onReroll,
                    enabled = hasEnoughRerollXp && !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFF59E0B)
                    ),
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Text(
                        text = if (hasEnoughRerollXp) "Reroll (50 XP) 🎲" else "Sem XP (50)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onAbandon,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Text(
                        text = "Abandonar ⚠️",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CooldownContent(
    until: kotlinx.datetime.Instant,
    userProgress: UserProgress?,
    isLoading: Boolean,
    onBreakCooldown: () -> Unit,
) {
    // This state belongs to the timer only. It avoids re-running the arena's
    // AnimatedContent transition once per second.
    var nowSeconds by remember(until) { mutableLongStateOf(Clock.System.now().epochSeconds) }
    LaunchedEffect(until) {
        while (true) {
            nowSeconds = Clock.System.now().epochSeconds
            if (nowSeconds >= until.epochSeconds) break
            kotlinx.coroutines.delay(1_000L)
        }
    }
    val remaining = (until.epochSeconds - nowSeconds).coerceAtLeast(0L)
    val minutes = remaining / 60
    val seconds = remaining % 60
    val hasEnoughXp = (userProgress?.availableXp ?: 0) >= 30

    Column(
        modifier = Modifier
            .glassmorphic(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .glassmorphic(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("⏳", fontSize = 32.sp)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Cooldown Ativo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Aguarde o temporizador expirar antes de sortear novamente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
        }

        Text(
            text = "%02d:%02d".format(minutes, seconds),
            fontSize = 54.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.error,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onBreakCooldown,
            enabled = hasEnoughXp && !isLoading,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFF59E0B),
                contentColor = Color.Black
            ),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text(
                text = if (hasEnoughXp) "Quebrar Cooldown (30 XP) ⚡" else "XP Insuficiente (30 XP necessários)",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyBacklogContent() {
    Column(
        modifier = Modifier
            .glassmorphic(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .glassmorphic(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("🏖️", fontSize = 36.sp)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Caixa Vazia!",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Não há tarefas no seu backlog. Aproveite para descansar ou adicione novas tarefas no Inbox.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PostponeDialog(
    reason: String,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean,
) {
    var localReason by remember(reason) { mutableStateOf(reason) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Por que adiar?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Descreva o motivo real pelo qual você não pode realizar esta missão agora (mínimo 30 caracteres).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )

                OutlinedTextField(
                    value = localReason,
                    onValueChange = { localReason = it },
                    label = { Text("Motivo do adiamento") },
                    placeholder = { Text("Ex: Estou aguardando a resposta do cliente sobre a especificação X...") },
                    minLines = 3,
                    isError = error != null,
                    supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val count = localReason.trim().length
                    Text(
                        text = "$count / 30",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (count >= 30) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(localReason) },
                enabled = localReason.trim().length >= 30 && !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Confirmar Adiamento", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun ReasonDialog(
    reason: String,
    error: String?,
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean,
) {
    var localReason by remember(reason) { mutableStateOf(reason) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = confirmColor
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )

                OutlinedTextField(
                    value = localReason,
                    onValueChange = { localReason = it },
                    label = { Text("Motivo") },
                    placeholder = { Text("Ex: A tarefa requer uma ferramenta que não está configurada...") },
                    minLines = 3,
                    isError = error != null,
                    supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = confirmColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val count = localReason.trim().length
                    Text(
                        text = "$count / 30",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (count >= 30) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(localReason) },
                enabled = localReason.trim().length >= 30 && !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = confirmColor,
                    contentColor = if (confirmColor == Color(0xFFF59E0B)) Color.Black else MaterialTheme.colorScheme.onError
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Voltar", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}
