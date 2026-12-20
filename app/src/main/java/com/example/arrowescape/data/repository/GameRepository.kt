package com.example.arrowescape.data.repository

import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.data.database.ActiveSnapshotEntity
import com.example.arrowescape.data.database.ArrowEscapeDao
import com.example.arrowescape.data.database.DailyCompletionEntity
import com.example.arrowescape.data.database.LevelRecordEntity
import com.example.arrowescape.data.database.PlayerProfileEntity
import com.example.arrowescape.data.preferences.SettingsRepository
import com.example.arrowescape.game.models.Achievement
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GameSettings
import com.example.arrowescape.game.models.LevelCompletionRecord
import com.example.arrowescape.game.models.PlayerProgress
import com.example.arrowescape.game.models.PowerUpType
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GameRepository(
    private val dao: ArrowEscapeDao,
    private val settingsRepository: SettingsRepository
) {
    val settingsFlow: Flow<GameSettings> = settingsRepository.settingsFlow

    val progressFlow: Flow<PlayerProgress> = combine(
        dao.observeProfile(),
        dao.observeLevelRecords()
    ) { profileEntity, records ->
        val profile = profileEntity ?: PlayerProfileEntity()
        val recordMap = records.associate { rec ->
            rec.levelNumber to LevelCompletionRecord(
                levelNumber = rec.levelNumber,
                stars = rec.stars,
                bestMoves = rec.bestMoves,
                bestMistakes = rec.bestMistakes,
                completedAtEpochMs = rec.completedAtEpochMs
            )
        }
        val totalStars = records.sumOf { it.stars }
        val perfectCount = records.count { it.stars >= 3 }

        PlayerProgress(
            currentCampaignLevel = profile.currentCampaignLevel,
            highestUnlockedLevel = profile.highestUnlockedLevel,
            completedLevels = recordMap,
            totalStars = totalStars,
            totalExtractions = profile.totalExtractions,
            totalMistakes = profile.totalMistakes,
            perfectLevelsCount = perfectCount,
            dailyStreak = profile.dailyStreak,
            lastDailyCompletedDate = profile.lastDailyCompletedDate,
            hintsRemaining = profile.hintsRemaining,
            autoClearsRemaining = profile.autoClearsRemaining,
            xRaysRemaining = profile.xRaysRemaining,
            heartRefillsRemaining = profile.heartRefillsRemaining,
            relaxedCompletedCount = profile.relaxedCompletedCount,
            challengeCompletedCount = profile.challengeCompletedCount
        )
    }

    val activeSnapshotFlow: Flow<SavedGameplaySnapshot?> = dao.observeActiveSnapshot().map { entity ->
        entity?.toDomain()
    }

    val dailyCompletionsFlow: Flow<List<DailyCompletionEntity>> = dao.observeDailyCompletions()

    suspend fun ensureInitialized() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        settingsRepository.updateSettings(transform)
    }

    suspend fun consumeHint(): Boolean = consumePowerUp(PowerUpType.HINT)

    suspend fun consumePowerUp(type: PowerUpType): Boolean {
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val updated = when (type) {
            PowerUpType.HINT -> {
                if (profile.hintsRemaining <= 0) return false
                profile.copy(hintsRemaining = profile.hintsRemaining - 1)
            }
            PowerUpType.AUTO_CLEAR -> {
                if (profile.autoClearsRemaining <= 0) return false
                profile.copy(autoClearsRemaining = profile.autoClearsRemaining - 1)
            }
            PowerUpType.X_RAY -> {
                if (profile.xRaysRemaining <= 0) return false
                profile.copy(xRaysRemaining = profile.xRaysRemaining - 1)
            }
            PowerUpType.HEART_REFILL -> {
                if (profile.heartRefillsRemaining <= 0) return false
                profile.copy(heartRefillsRemaining = profile.heartRefillsRemaining - 1)
            }
            PowerUpType.SUPER_SOLVE -> return true
        }
        dao.upsertProfile(updated)
        return true
    }

    suspend fun saveActiveSnapshot(snapshot: SavedGameplaySnapshot) {
        dao.upsertActiveSnapshot(
            ActiveSnapshotEntity(
                id = 1,
                modeName = snapshot.mode.name,
                levelNumber = snapshot.levelNumber,
                remainingArrowIdsCsv = snapshot.remainingArrowIds.joinToString(","),
                heartsRemaining = snapshot.heartsRemaining,
                maxHearts = snapshot.maxHearts,
                mistakesMade = snapshot.mistakesMade,
                movesCount = snapshot.movesCount,
                hintsUsed = snapshot.hintsUsed,
                dailyDateKey = snapshot.dailyDateKey
            )
        )
    }

    suspend fun getActiveSnapshotOnce(): SavedGameplaySnapshot? =
        dao.getActiveSnapshotOnce()?.toDomain()

    suspend fun clearActiveSnapshot() {
        dao.clearActiveSnapshot()
    }

    suspend fun recordArrowStats(extractedDelta: Int, mistakesDelta: Int) {
        if (extractedDelta == 0 && mistakesDelta == 0) return
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            profile.copy(
                totalExtractions = profile.totalExtractions + extractedDelta,
                totalMistakes = profile.totalMistakes + mistakesDelta
            )
        )
    }

    suspend fun recordLevelCompleted(
        mode: GameMode,
        levelNumber: Int,
        stars: Int,
        moves: Int,
        mistakes: Int,
        dailyDateKey: String?
    ) {
        val now = System.currentTimeMillis()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.clearActiveSnapshot()

        when (mode) {
            GameMode.CAMPAIGN -> {
                val existing = dao.getLevelRecord(levelNumber)
                val updatedRecord = LevelRecordEntity(
                    levelNumber = levelNumber,
                    stars = maxOf(existing?.stars ?: 0, stars),
                    bestMoves = if (existing == null) moves else minOf(existing.bestMoves, moves),
                    bestMistakes = if (existing == null) mistakes else minOf(existing.bestMistakes, mistakes),
                    completedAtEpochMs = now
                )
                dao.upsertLevelRecord(updatedRecord)

                val nextUnlocked = maxOf(
                    profile.highestUnlockedLevel,
                    (levelNumber + 1).coerceAtMost(GameConstants.TOTAL_CAMPAIGN_LEVELS)
                )
                val nextCurrent = if (levelNumber >= profile.currentCampaignLevel) {
                    (levelNumber + 1).coerceAtMost(GameConstants.TOTAL_CAMPAIGN_LEVELS)
                } else {
                    profile.currentCampaignLevel
                }
                val bonusUtility = if (existing == null && levelNumber % GameConstants.CAMPAIGN_BONUS_HINT_INTERVAL == 0) 1 else 0
                val bonusHeart = if (existing == null && levelNumber % GameConstants.CAMPAIGN_BONUS_HEART_INTERVAL == 0) 1 else 0

                dao.upsertProfile(
                    profile.copy(
                        currentCampaignLevel = nextCurrent,
                        highestUnlockedLevel = nextUnlocked,
                        hintsRemaining = profile.hintsRemaining + bonusUtility,
                        autoClearsRemaining = profile.autoClearsRemaining + bonusUtility,
                        xRaysRemaining = profile.xRaysRemaining + bonusUtility,
                        heartRefillsRemaining = profile.heartRefillsRemaining + bonusHeart
                    )
                )
            }

            GameMode.DAILY -> {
                val dateStr = dailyDateKey ?: todayDateKey()
                val existingDaily = dao.getDailyCompletion(dateStr)
                dao.upsertDailyCompletion(
                    DailyCompletionEntity(
                        dateKey = dateStr,
                        stars = maxOf(existingDaily?.stars ?: 0, stars),
                        moves = if (existingDaily == null) moves else minOf(existingDaily.moves, moves),
                        mistakes = if (existingDaily == null) mistakes else minOf(existingDaily.mistakes, mistakes),
                        completedAtEpochMs = now
                    )
                )
                if (existingDaily == null) {
                    val newStreak = computeNextDailyStreak(profile.lastDailyCompletedDate, dateStr, profile.dailyStreak)
                    val bonusHeart = if (newStreak % GameConstants.DAILY_BONUS_HEART_STREAK_INTERVAL == 0) 1 else 0
                    dao.upsertProfile(
                        profile.copy(
                            dailyStreak = newStreak,
                            lastDailyCompletedDate = dateStr,
                            hintsRemaining = profile.hintsRemaining + GameConstants.DAILY_COMPLETION_BONUS_HINTS,
                            autoClearsRemaining = profile.autoClearsRemaining + GameConstants.DAILY_COMPLETION_BONUS_HINTS,
                            xRaysRemaining = profile.xRaysRemaining + GameConstants.DAILY_COMPLETION_BONUS_HINTS,
                            heartRefillsRemaining = profile.heartRefillsRemaining + bonusHeart
                        )
                    )
                }
            }

            GameMode.RELAXED -> {
                dao.upsertProfile(
                    profile.copy(relaxedCompletedCount = profile.relaxedCompletedCount + 1)
                )
            }

            GameMode.CHALLENGE -> {
                dao.upsertProfile(
                    profile.copy(challengeCompletedCount = profile.challengeCompletedCount + 1)
                )
            }
        }
    }

    suspend fun resetAllProgress() {
        dao.resetAllProgress()
    }

    fun buildAchievements(progress: PlayerProgress): List<Achievement> {
        val completedCount = progress.completedLevels.size
        return listOf(
            Achievement(
                id = "first_escape",
                title = "First Escape",
                description = "Complete your first campaign puzzle.",
                unlocked = completedCount >= 1,
                progress = completedCount.coerceAtMost(1),
                target = 1
            ),
            Achievement(
                id = "flawless_five",
                title = "Flawless Focus",
                description = "Earn 3 stars on 5 different levels.",
                unlocked = progress.perfectLevelsCount >= 5,
                progress = progress.perfectLevelsCount.coerceAtMost(5),
                target = 5
            ),
            Achievement(
                id = "maze_weaver",
                title = "Maze Weaver",
                description = "Complete 25 campaign levels.",
                unlocked = completedCount >= 25,
                progress = completedCount.coerceAtMost(25),
                target = 25
            ),
            Achievement(
                id = "daily_streak_3",
                title = "Daily Habit",
                description = "Reach a 3-day Daily Challenge streak.",
                unlocked = progress.dailyStreak >= 3,
                progress = progress.dailyStreak.coerceAtMost(3),
                target = 3
            ),
            Achievement(
                id = "extractor_250",
                title = "Flow Master",
                description = "Extract 250 arrows across all modes.",
                unlocked = progress.totalExtractions >= 250,
                progress = progress.totalExtractions.coerceAtMost(250),
                target = 250
            ),
            Achievement(
                id = "challenge_victor",
                title = "Precision Tactician",
                description = "Beat 3 Challenge Mode boards.",
                unlocked = progress.challengeCompletedCount >= 3,
                progress = progress.challengeCompletedCount.coerceAtMost(3),
                target = 3
            ),
            Achievement(
                id = "relaxed_explorer",
                title = "Zen Explorer",
                description = "Clear 5 boards in Relaxed Mode.",
                unlocked = progress.relaxedCompletedCount >= 5,
                progress = progress.relaxedCompletedCount.coerceAtMost(5),
                target = 5
            )
        )
    }

    private fun ActiveSnapshotEntity.toDomain(): SavedGameplaySnapshot? {
        val mode = GameMode.entries.firstOrNull { it.name == modeName } ?: return null
        val ids = remainingArrowIdsCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        if (ids.isEmpty()) return null
        return SavedGameplaySnapshot(
            mode = mode,
            levelNumber = levelNumber,
            remainingArrowIds = ids,
            heartsRemaining = heartsRemaining,
            maxHearts = maxHearts,
            mistakesMade = mistakesMade,
            movesCount = movesCount,
            hintsUsed = hintsUsed,
            dailyDateKey = dailyDateKey
        )
    }

    companion object {
        fun todayDateKey(timeMs: Long = System.currentTimeMillis()): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Date(timeMs))
        }

        fun dayIndexForDateKey(dateKey: String): Int {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = runCatching { fmt.parse(dateKey) }.getOrNull() ?: return 1
            return ((date.time / 86_400_000L).toInt()).coerceAtLeast(1)
        }

        private fun computeNextDailyStreak(
            lastDate: String?,
            currentDate: String,
            currentStreak: Int
        ): Int {
            if (lastDate == null) return 1
            if (lastDate == currentDate) return currentStreak.coerceAtLeast(1)
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val prev = runCatching { fmt.parse(lastDate) }.getOrNull() ?: return 1
            val curr = runCatching { fmt.parse(currentDate) }.getOrNull() ?: return 1
            val calPrev = Calendar.getInstance().apply { time = prev }
            calPrev.add(Calendar.DAY_OF_YEAR, 1)
            val expectedNext = fmt.format(calPrev.time)
            return if (expectedNext == fmt.format(curr)) currentStreak + 1 else 1
        }
    }
}
