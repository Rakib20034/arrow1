package com.example.arrowescape.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.PlayerProgress
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import com.example.arrowescape.ui.components.GeometricArrowLogo
import com.example.arrowescape.ui.components.ResourceIndicatorPill

@Composable
fun HomeScreen(
    progress: PlayerProgress,
    activeSnapshot: SavedGameplaySnapshot?,
    isTodayDailyCompleted: Boolean,
    todayDateKey: String,
    onContinueCampaign: () -> Unit,
    onResumeSaved: () -> Unit,
    onStartDaily: () -> Unit,
    onStartMode: (GameMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Centered top resource indicator pill (reference Screenshot 2)
            ResourceIndicatorPill(
                stars = progress.totalStars,
                hints = progress.hintsRemaining
            )

            Spacer(modifier = Modifier.height(36.dp))

            // Original geometric logo + title
            GeometricArrowLogo(size = 96.dp)

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayMedium,
                color = palette.primaryText
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Untangle the flow, one path at a time",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Current level readout
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.secondaryBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "CURRENT STAGE",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Level ${progress.currentCampaignLevel}",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primaryLavender,
                        modifier = Modifier.testTag("home_current_level_text")
                    )

                    if (activeSnapshot != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "In-progress ${activeSnapshot.mode.title} board saved (${activeSnapshot.remainingArrowIds.size} arrows left)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.accentBlue
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Large rounded blue Continue button (reference Screenshot 2)
                    Button(
                        onClick = {
                            if (activeSnapshot != null) {
                                onResumeSaved()
                            } else {
                                onContinueCampaign()
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentBlue,
                            contentColor = palette.primaryText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .testTag("continue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (activeSnapshot != null) "Resume Game" else "Continue",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Daily Challenge card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.secondaryBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onStartDaily)
                    .minimumInteractiveComponentSize()
                    .testTag("daily_challenge_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.controlBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isTodayDailyCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.CalendarToday,
                            contentDescription = "Daily Challenge",
                            tint = if (isTodayDailyCompleted) palette.successGreen else palette.primaryLavender,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Daily Challenge",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText
                            )
                            if (!isTodayDailyCompleted) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentBlue)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isTodayDailyCompleted) "Completed • $todayDateKey" else "Fresh daily puzzle • $todayDateKey",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText
                        )
                    }

                    if (progress.dailyStreak > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.background)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = palette.starGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${progress.dailyStreak}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Game Mode shortcuts (Relaxed & Challenge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeShortcutCard(
                    title = "Relaxed",
                    subtitle = "Unlimited hearts",
                    icon = Icons.Rounded.AllInclusive,
                    tint = palette.primaryLavender,
                    onClick = { onStartMode(GameMode.RELAXED) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("relaxed_mode_button")
                )
                ModeShortcutCard(
                    title = "Challenge",
                    subtitle = "Dense • 2 hearts",
                    icon = Icons.Rounded.Bolt,
                    tint = palette.starGold,
                    onClick = { onStartMode(GameMode.CHALLENGE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("challenge_mode_button")
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ModeShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBackground,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.controlBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )
        }
    }
}
