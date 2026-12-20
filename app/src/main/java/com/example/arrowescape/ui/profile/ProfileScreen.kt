package com.example.arrowescape.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Moving
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.models.Achievement
import com.example.arrowescape.game.models.PlayerProgress

@Composable
fun ProfileScreen(
    progress: PlayerProgress,
    achievements: List<Achievement>,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current
    val accuracy = if (progress.totalExtractions + progress.totalMistakes == 0) {
        100
    } else {
        ((progress.totalExtractions.toFloat() / (progress.totalExtractions + progress.totalMistakes)) * 100f).toInt()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Text(
                text = "Player Profile",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryText
            )
            Text(
                text = "Offline career milestones & statistics",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 2x2 Stats Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Levels Cleared",
                    value = "${progress.completedLevels.size}",
                    icon = Icons.Rounded.CheckCircle,
                    tint = palette.primaryLavender,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Total Stars",
                    value = "${progress.totalStars}",
                    icon = Icons.Rounded.Star,
                    tint = palette.starGold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Daily Streak",
                    value = "${progress.dailyStreak}d",
                    icon = Icons.Rounded.LocalFireDepartment,
                    tint = palette.heartRed,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Accuracy",
                    value = "$accuracy%",
                    icon = Icons.Rounded.AutoAwesome,
                    tint = palette.accentBlue,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Arrows Extracted",
                    value = "${progress.totalExtractions}",
                    icon = Icons.Rounded.Moving,
                    tint = palette.successGreen,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Perfect 3★ Runs",
                    value = "${progress.perfectLevelsCount}",
                    icon = Icons.Rounded.EmojiEvents,
                    tint = palette.starGold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Achievements",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primaryText
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                achievements.forEach { item ->
                    AchievementCard(achievement = item)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBackground,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryText
            )
        }
    }
}

@Composable
private fun AchievementCard(achievement: Achievement) {
    val palette = LocalArrowPalette.current
    val pct = if (achievement.target > 0) {
        achievement.progress.toFloat() / achievement.target.toFloat()
    } else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (achievement.unlocked) palette.accentBlue else palette.controlBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = achievement.title,
                    tint = if (achievement.unlocked) palette.starGold else palette.disabledText,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = achievement.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (achievement.unlocked) palette.primaryText else palette.secondaryText
                    )
                    Text(
                        text = "${achievement.progress}/${achievement.target}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (achievement.unlocked) palette.successGreen else palette.secondaryText
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { pct.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (achievement.unlocked) palette.successGreen else palette.accentBlue,
                    trackColor = palette.background,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
