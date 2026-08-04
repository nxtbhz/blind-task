package com.blindtask.ui.progresso

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.UserProgress
import com.blindtask.ui.Badges
import com.blindtask.ui.theme.glassmorphic

@Composable
fun ProgressoScreen(
    userProgress: UserProgress?,
    badges: List<BadgeUnlock>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0x33F59E0B), // Subtle golden/amber glow center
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
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Header Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Seu Progresso",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Acompanhe seu nível de foco e badges conquistados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center
                )
            }

            // Stats Card (XP, level, progress bar, energy)
            if (userProgress != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassmorphic(RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Level and Energy
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "NÍVEL ${userProgress.level}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFF59E0B)
                            )
                            Text(
                                text = "${userProgress.availableXp} XP Disponíveis para usar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "ENERGIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            EnergyIndicator(
                                currentEnergy = userProgress.currentEnergy,
                                maxEnergy = userProgress.maxEnergy
                            )
                        }
                    }

                    // XP Progress
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val currentLevelXp = userProgress.xpProgressInCurrentLevel()
                        val neededXp = userProgress.xpNeededForNextLevel()
                        val progressFraction = if (neededXp > 0) currentLevelXp.toFloat() / neededXp else 0f

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = "Progresso do Nível",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "$currentLevelXp / $neededXp XP",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        CustomProgressBar(progress = progressFraction)
                    }

                    // Bottom info stats
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "XP Total Acumulado: ${userProgress.totalXp} 🏆",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            // Badges Collection
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .glassmorphic(RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Galeria de Conquistas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(Badges.ALL) { info ->
                        val unlock = badges.find { it.badgeCode == info.code }
                        val isUnlocked = unlock?.isUnlocked == true
                        val progress = unlock?.progressCurrent ?: 0
                        val target = unlock?.progressTarget ?: 1

                        BadgeCard(
                            emoji = info.emoji,
                            name = info.name,
                            description = info.description,
                            isUnlocked = isUnlocked,
                            progress = progress,
                            target = target
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "ProgressAnimation"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x11FFFFFF))
            .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(6.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFF59E0B), // Golden yellow
                            Color(0xFFEF4444)  // Sunset red
                        )
                    )
                )
        )
    }
}

@Composable
private fun EnergyIndicator(
    currentEnergy: Int,
    maxEnergy: Int,
    modifier: Modifier = Modifier
) {
    val (pulseScale, pulseAlpha) = if (currentEnergy == 1) {
        val infiniteTransition = rememberInfiniteTransition(label = "EnergyPulse")
        val scale by infiniteTransition.animateFloat(
            initialValue = 0.93f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "PulseScale"
        )
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.5f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "PulseAlpha"
        )
        scale to alpha
    } else {
        1f to 1f
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isCritical = currentEnergy == 1
        for (i in 1..maxEnergy) {
            val isActive = i <= currentEnergy
            val scale = if (isActive && isCritical) pulseScale else 1f
            val alpha = if (isActive) (if (isCritical) pulseAlpha else 1f) else 0.15f

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .alpha(alpha)
                    .glassmorphic(CircleShape)
                    .border(
                        1.dp,
                        if (isActive) Color(0xFF06B6D4) else Color(0x10FFFFFF),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⚡",
                    fontSize = 14.sp,
                    color = if (isActive) Color(0xFF06B6D4) else Color.White
                )
            }
        }
    }
}

@Composable
private fun BadgeCard(
    emoji: String,
    name: String,
    description: String,
    isUnlocked: Boolean,
    progress: Int,
    target: Int,
    modifier: Modifier = Modifier
) {
    val alpha = if (isUnlocked) 1f else 0.4f
    val borderColor = if (isUnlocked) Color(0xFFF59E0B).copy(alpha = 0.5f) else Color(0x05FFFFFF)
    val containerColor = if (isUnlocked) Color(0x0CFFFFFF) else Color(0x02FFFFFF)

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = modifier
            .alpha(alpha)
            .fillMaxWidth()
            .heightIn(min = 110.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .glassmorphic(CircleShape)
                        .border(1.dp, if (isUnlocked) Color(0xFFF59E0B) else Color(0x10FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 16.sp)
                }

                Column {
                    Text(
                        text = name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = description,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        lineHeight = 12.sp,
                        maxLines = 2
                    )
                }
            }

            // progress if locked
            if (!isUnlocked && target > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val progressFraction = progress.toFloat() / target
                    CustomProgressBar(progress = progressFraction)
                    Text(
                        text = "$progress / $target",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                }
            } else if (isUnlocked) {
                Text(
                    text = "Conquistado! 🎉",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF59E0B)
                )
            } else {
                Text(
                    text = "Bloqueado",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                )
            }
        }
    }
}
