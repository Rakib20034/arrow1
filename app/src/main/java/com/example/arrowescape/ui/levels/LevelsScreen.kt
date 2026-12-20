package com.example.arrowescape.ui.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.models.PlayerProgress

private sealed interface LevelGridItem {
    data class ChapterHeader(val title: String, val subtitle: String) : LevelGridItem
    data class LevelTile(val levelNumber: Int) : LevelGridItem
}

@Composable
fun LevelsScreen(
    progress: PlayerProgress,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current

    val items = remember {
        buildList {
            add(LevelGridItem.ChapterHeader("Chapter I • Expert Foundations", "Levels 1–10 • Love, Animals & Expert Flow"))
            for (i in 1..10) add(LevelGridItem.LevelTile(i))

            add(LevelGridItem.ChapterHeader("Chapter II • Shaped Interlock", "Levels 11–30 • Dense themed silhouettes"))
            for (i in 11..30) add(LevelGridItem.LevelTile(i))

            add(LevelGridItem.ChapterHeader("Chapter III • Grand Labyrinth", "Levels 31–60 • Deep dependency chains"))
            for (i in 31..60) add(LevelGridItem.LevelTile(i))

            add(LevelGridItem.ChapterHeader("Chapter IV • Master Tactician", "Levels 61–100 • Multi-wing mazes"))
            for (i in 61..100) add(LevelGridItem.LevelTile(i))

            add(LevelGridItem.ChapterHeader("Chapter V • Endless Frontier", "Levels 101–${GameConstants.TOTAL_CAMPAIGN_LEVELS} • Ultimate expert boards"))
            for (i in 101..GameConstants.TOTAL_CAMPAIGN_LEVELS) add(LevelGridItem.LevelTile(i))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Campaign Levels",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.primaryText
                )
                Text(
                    text = "${progress.completedLevels.size} / ${GameConstants.TOTAL_CAMPAIGN_LEVELS} completed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.secondaryBackground)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Total Stars",
                    tint = palette.starGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${progress.totalStars}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryText
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 68.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                items = items,
                span = { item ->
                    when (item) {
                        is LevelGridItem.ChapterHeader -> GridItemSpan(maxLineSpan)
                        is LevelGridItem.LevelTile -> GridItemSpan(1)
                    }
                }
            ) { item ->
                when (item) {
                    is LevelGridItem.ChapterHeader -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryLavender
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryText
                            )
                        }
                    }

                    is LevelGridItem.LevelTile -> {
                        val lvl = item.levelNumber
                        val unlocked = lvl <= progress.highestUnlockedLevel
                        val isCurrent = lvl == progress.currentCampaignLevel
                        val record = progress.completedLevels[lvl]
                        val stars = record?.stars ?: 0

                        val bgColor = when {
                            isCurrent -> palette.controlBackground
                            unlocked -> palette.secondaryBackground
                            else -> palette.secondaryBackground.copy(alpha = 0.45f)
                        }

                        Box(
                            modifier = Modifier
                                .height(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(bgColor)
                                .then(
                                    if (isCurrent) {
                                        Modifier.border(2.dp, palette.accentBlue, RoundedCornerShape(16.dp))
                                    } else Modifier
                                )
                                .clickable(enabled = unlocked) { onSelectLevel(lvl) }
                                .minimumInteractiveComponentSize()
                                .testTag("level_tile_$lvl"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!unlocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked Level $lvl",
                                    tint = palette.disabledText,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$lvl",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isCurrent) palette.primaryText else palette.primaryLavender
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        for (s in 1..3) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = if (s <= stars) palette.starGold else palette.disabledText.copy(alpha = 0.4f),
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
