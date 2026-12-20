package com.example.arrowescape.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val currentCampaignLevel: Int = 1,
    val highestUnlockedLevel: Int = 1,
    val totalExtractions: Int = 0,
    val totalMistakes: Int = 0,
    val dailyStreak: Int = 0,
    val lastDailyCompletedDate: String? = null,
    val hintsRemaining: Int = 100,
    val autoClearsRemaining: Int = 100,
    val xRaysRemaining: Int = 100,
    val heartRefillsRemaining: Int = 100,
    val relaxedCompletedCount: Int = 0,
    val challengeCompletedCount: Int = 0
)

@Entity(tableName = "level_records")
data class LevelRecordEntity(
    @PrimaryKey val levelNumber: Int,
    val stars: Int,
    val bestMoves: Int,
    val bestMistakes: Int,
    val completedAtEpochMs: Long
)

@Entity(tableName = "daily_completions")
data class DailyCompletionEntity(
    @PrimaryKey val dateKey: String,
    val stars: Int,
    val moves: Int,
    val mistakes: Int,
    val completedAtEpochMs: Long
)

@Entity(tableName = "active_snapshot")
data class ActiveSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val modeName: String,
    val levelNumber: Int,
    val remainingArrowIdsCsv: String,
    val heartsRemaining: Int,
    val maxHearts: Int,
    val mistakesMade: Int,
    val movesCount: Int,
    val hintsUsed: Int,
    val dailyDateKey: String? = null
)
