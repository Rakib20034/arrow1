package com.example.arrowescape

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.arrowescape.core.theme.ArrowEscapeTheme
import com.example.arrowescape.data.database.ArrowEscapeDatabase
import com.example.arrowescape.data.preferences.SettingsRepository
import com.example.arrowescape.data.repository.GameRepository
import com.example.arrowescape.game.engine.GamePhase
import com.example.arrowescape.game.engine.GameState
import com.example.arrowescape.game.models.AppThemeMode
import com.example.arrowescape.game.models.FrameRatePreference
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GameSettings
import com.example.arrowescape.game.models.PlayerProgress
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import com.example.arrowescape.core.display.FrameMetricsMonitor
import com.example.arrowescape.core.display.PerfTelemetry
import com.example.arrowescape.ui.gameplay.GameplayScreen
import com.example.arrowescape.ui.home.HomeScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersistenceAndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ArrowEscapeDatabase
    private lateinit var repository: GameRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ArrowEscapeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val settingsRepo = SettingsRepository(context)
        repository = GameRepository(db.arrowEscapeDao(), settingsRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `progress, star ratings, daily streak, and interrupted snapshot persist and restore`() = runBlocking {
        repository.ensureInitialized()

        val snap = SavedGameplaySnapshot(
            mode = GameMode.CAMPAIGN,
            levelNumber = 1,
            remainingArrowIds = listOf(2, 3),
            heartsRemaining = 2,
            maxHearts = 3,
            mistakesMade = 1,
            movesCount = 2,
            hintsUsed = 0
        )
        repository.saveActiveSnapshot(snap)
        val restoredSnap = repository.getActiveSnapshotOnce()
        assertNotNull(restoredSnap)
        assertEquals(listOf(2, 3), restoredSnap?.remainingArrowIds)
        assertEquals(2, restoredSnap?.heartsRemaining)

        repository.recordLevelCompleted(
            mode = GameMode.CAMPAIGN,
            levelNumber = 1,
            stars = 3,
            moves = 3,
            mistakes = 0,
            dailyDateKey = null
        )

        val progress = repository.progressFlow.first()
        assertEquals(2, progress.currentCampaignLevel)
        assertEquals(2, progress.highestUnlockedLevel)
        assertEquals(3, progress.totalStars)
        assertEquals(3, progress.completedLevels[1]?.stars)
        assertNull(repository.getActiveSnapshotOnce())

        repository.recordLevelCompleted(
            mode = GameMode.DAILY,
            levelNumber = 1,
            stars = 3,
            moves = 10,
            mistakes = 0,
            dailyDateKey = "2026-12-10"
        )
        val afterDaily = repository.progressFlow.first()
        assertEquals(1, afterDaily.dailyStreak)
        assertEquals("2026-12-10", afterDaily.lastDailyCompletedDate)
    }

    @Test
    fun `settings persist frame rate, theme, and toggles`() = runBlocking {
        repository.updateSettings {
            it.copy(
                soundEnabled = false,
                hapticsEnabled = false,
                frameRatePreference = FrameRatePreference.HZ_120,
                themeMode = AppThemeMode.HIGH_CONTRAST
            )
        }
        val restored = repository.settingsFlow.first()
        assertEquals(false, restored.soundEnabled)
        assertEquals(false, restored.hapticsEnabled)
        assertEquals(FrameRatePreference.HZ_120, restored.frameRatePreference)
        assertEquals(AppThemeMode.HIGH_CONTRAST, restored.themeMode)
    }

    @Test
    fun `home screen renders current level and triggers continue callback`() {
        var continued = false
        composeRule.setContent {
            ArrowEscapeTheme {
                HomeScreen(
                    progress = PlayerProgress(currentCampaignLevel = 7, totalStars = 18, hintsRemaining = 4),
                    activeSnapshot = null,
                    isTodayDailyCompleted = false,
                    todayDateKey = "2026-12-10",
                    onContinueCampaign = { continued = true },
                    onResumeSaved = {},
                    onStartDaily = {},
                    onStartMode = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Level 7").assertIsDisplayed()
        composeRule.onNodeWithTag("continue_button").performClick()
        assertEquals(true, continued)
    }

    @Test
    fun `gameplay screen shows hearts, progress, and completion modal`() {
        var nextClicked = false
        composeRule.setContent {
            ArrowEscapeTheme {
                GameplayScreen(
                    gameState = GameState(
                        phase = GamePhase.LEVEL_COMPLETED,
                        mode = GameMode.CAMPAIGN,
                        levelNumber = 3,
                        heartsRemaining = 3,
                        maxHearts = 3,
                        earnedStars = 3,
                        movesCount = 5,
                        mistakesMade = 0
                    ),
                    settings = GameSettings(),
                    hintsRemaining = 5,
                    isGeneratingLevel = false,
                    hintEmptyMessage = false,
                    perfTelemetry = PerfTelemetry(),
                    frameMetricsMonitor = FrameMetricsMonitor(),
                    onArrowTapped = {},
                    onExtractionFinished = {},
                    onMistakeFinished = {},
                    onRequestHint = {},
                    onDismissHintMessage = {},
                    onToggleGridGuides = {},
                    onRestart = {},
                    onPause = {},
                    onResume = {},
                    onNextLevel = { nextClicked = true },
                    onBackToMenu = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Stage Cleared!").assertIsDisplayed()
        composeRule.onNodeWithTag("next_level_button").performClick()
        assertEquals(true, nextClicked)
    }
}
