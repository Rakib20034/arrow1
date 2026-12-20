package com.example.arrowescape.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.arrowescape.audio.SoundManager
import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.core.display.FrameMetricsMonitor
import com.example.arrowescape.core.display.PerfTelemetry
import com.example.arrowescape.data.database.ArrowEscapeDatabase
import com.example.arrowescape.data.preferences.SettingsRepository
import com.example.arrowescape.data.repository.GameRepository
import com.example.arrowescape.game.engine.GameEngine
import com.example.arrowescape.game.engine.GamePhase
import com.example.arrowescape.game.engine.GameState
import com.example.arrowescape.game.engine.TapOutcome
import com.example.arrowescape.game.generation.LevelGenerator
import com.example.arrowescape.game.models.Achievement
import com.example.arrowescape.game.models.AnimationSpeed
import com.example.arrowescape.game.models.AppThemeMode
import com.example.arrowescape.game.models.FrameRatePreference
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GameSettings
import com.example.arrowescape.game.models.PlayerProgress
import com.example.arrowescape.game.models.PowerUpType
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import com.example.arrowescape.haptics.HapticsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ArrowEscapeDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val repository = GameRepository(database.arrowEscapeDao(), settingsRepo)

    val engine = GameEngine()
    val soundManager = SoundManager()
    val hapticsManager = HapticsManager(application)
    val frameMetricsMonitor = FrameMetricsMonitor()

    val gameState: StateFlow<GameState> = engine.state
    val perfTelemetry: StateFlow<PerfTelemetry> = frameMetricsMonitor.telemetry

    val progress: StateFlow<PlayerProgress> = repository.progressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProgress())

    val settings: StateFlow<GameSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val activeSnapshot: StateFlow<SavedGameplaySnapshot?> = repository.activeSnapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val todayDateKey: String
        get() = GameRepository.todayDateKey()

    val isTodayDailyCompleted: StateFlow<Boolean> = repository.dailyCompletionsFlow
        .map { list -> list.any { it.dateKey == GameRepository.todayDateKey() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val achievements: StateFlow<List<Achievement>> = progress
        .map { repository.buildAchievements(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isGeneratingLevel = MutableStateFlow(false)
    val isGeneratingLevel: StateFlow<Boolean> = _isGeneratingLevel.asStateFlow()

    private val _hintEmptyMessage = MutableStateFlow(false)
    val hintEmptyMessage: StateFlow<Boolean> = _hintEmptyMessage.asStateFlow()

    private val _powerUpMessage = MutableStateFlow<String?>(null)
    val powerUpMessage: StateFlow<String?> = _powerUpMessage.asStateFlow()

    private val _isSuperSolving = MutableStateFlow(false)
    val isSuperSolving: StateFlow<Boolean> = _isSuperSolving.asStateFlow()

    private var xrayJob: Job? = null
    private var superSolveJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            settings.collect { s ->
                soundManager.enabled = s.soundEnabled
                soundManager.musicEnabled = s.musicEnabled
                hapticsManager.enabled = s.hapticsEnabled
            }
        }
    }

    fun startCampaignLevel(levelNumber: Int, preferResumeSnapshot: Boolean = false) {
        stopSuperPowerUp(showMessage = false)
        viewModelScope.launch {
            _isGeneratingLevel.value = true
            val snapshot = if (preferResumeSnapshot) repository.getActiveSnapshotOnce() else null
            val level = withContext(Dispatchers.Default) {
                LevelGenerator.generateCampaignLevel(levelNumber)
            }
            if (snapshot != null && snapshot.mode == GameMode.CAMPAIGN && snapshot.levelNumber == levelNumber) {
                engine.restoreFromSnapshot(level, snapshot)
            } else {
                engine.loadLevel(level, GameMode.CAMPAIGN, startImmediately = true)
                persistSnapshot()
            }
            _isGeneratingLevel.value = false
        }
    }

    fun startDailyChallenge() {
        stopSuperPowerUp(showMessage = false)
        viewModelScope.launch {
            _isGeneratingLevel.value = true
            val dateKey = GameRepository.todayDateKey()
            val dayIdx = GameRepository.dayIndexForDateKey(dateKey)
            val snapshot = repository.getActiveSnapshotOnce()
            val level = withContext(Dispatchers.Default) {
                LevelGenerator.generateDailyChallenge(dateKey, dayIdx)
            }
            if (snapshot != null && snapshot.mode == GameMode.DAILY && snapshot.dailyDateKey == dateKey) {
                engine.restoreFromSnapshot(level, snapshot)
            } else {
                engine.loadLevel(level, GameMode.DAILY, dailyDateKey = dateKey, startImmediately = true)
                persistSnapshot()
            }
            _isGeneratingLevel.value = false
        }
    }

    fun startModeLevel(mode: GameMode, levelNumber: Int) {
        stopSuperPowerUp(showMessage = false)
        viewModelScope.launch {
            _isGeneratingLevel.value = true
            val level = withContext(Dispatchers.Default) {
                LevelGenerator.generateModeLevel(levelNumber, mode)
            }
            engine.loadLevel(level, mode, startImmediately = true)
            persistSnapshot()
            _isGeneratingLevel.value = false
        }
    }

    fun resumeSavedSnapshotIfAny(): Boolean {
        val snap = activeSnapshot.value ?: return false
        stopSuperPowerUp(showMessage = false)
        viewModelScope.launch {
            _isGeneratingLevel.value = true
            val level = withContext(Dispatchers.Default) {
                when (snap.mode) {
                    GameMode.DAILY -> {
                        val dateKey = snap.dailyDateKey ?: GameRepository.todayDateKey()
                        LevelGenerator.generateDailyChallenge(dateKey, GameRepository.dayIndexForDateKey(dateKey))
                    }
                    else -> LevelGenerator.generateModeLevel(snap.levelNumber, snap.mode)
                }
            }
            engine.restoreFromSnapshot(level, snap)
            _isGeneratingLevel.value = false
        }
        return true
    }

    fun onArrowTapped(arrowId: Int) {
        if (_isSuperSolving.value) return
        cancelXRayJob()
        soundManager.playSelect()
        when (val outcome = engine.tapArrow(arrowId)) {
            is TapOutcome.Extracted -> {
                soundManager.playExtract()
                hapticsManager.extractSuccess()
            }
            is TapOutcome.Blocked -> {
                soundManager.playBlocked()
                if (!engine.state.value.unlimitedHearts) {
                    soundManager.playHeartLost()
                }
                hapticsManager.errorBump()
                viewModelScope.launch {
                    repository.recordArrowStats(extractedDelta = 0, mistakesDelta = 1)
                    persistSnapshot()
                }
            }
            TapOutcome.Ignored -> Unit
        }
    }

    fun onExtractionAnimationFinished() {
        cancelXRayJob()
        val prevCount = engine.state.value.remainingArrows.size
        engine.onExtractionAnimationFinished()
        val after = engine.state.value

        viewModelScope.launch {
            if (prevCount > after.remainingArrows.size) {
                repository.recordArrowStats(extractedDelta = 1, mistakesDelta = 0)
            }
            if (after.phase == GamePhase.LEVEL_COMPLETED) {
                stopSuperPowerUp(showMessage = false)
                soundManager.playLevelComplete()
                hapticsManager.levelCompleted()
                repository.recordLevelCompleted(
                    mode = after.mode,
                    levelNumber = after.levelNumber,
                    stars = after.earnedStars,
                    moves = after.movesCount,
                    mistakes = after.mistakesMade,
                    dailyDateKey = after.dailyDateKey
                )
            } else {
                persistSnapshot()
                if (_isSuperSolving.value && after.phase == GamePhase.PLAYING && after.remainingArrows.isNotEmpty()) {
                    superSolveJob?.cancel()
                    superSolveJob = viewModelScope.launch {
                        delay(GameConstants.SUPER_SOLVE_STEP_DELAY_MS)
                        launchNextSuperArrow()
                    }
                }
            }
        }
    }

    fun onMistakeAnimationFinished() {
        engine.onMistakeAnimationFinished()
        if (engine.state.value.phase == GamePhase.GAME_OVER) {
            viewModelScope.launch {
                repository.clearActiveSnapshot()
            }
        }
    }

    fun requestHint() {
        if (_isSuperSolving.value) return
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING) return
        if (currentState.activeHint != null) {
            // Already highlighting a valid arrow; don't charge another hint
            return
        }

        val allowed = currentState.mode == GameMode.RELAXED || engine.consumePowerUp(PowerUpType.HINT)
        if (!allowed) {
            _hintEmptyMessage.value = true
            _powerUpMessage.value = "No hints left on this level!"
            soundManager.playBlocked()
            hapticsManager.errorBump()
            return
        }
        cancelXRayJob()
        val hint = engine.requestHint()
        if (hint != null) {
            soundManager.playButtonClick()
            hapticsManager.tapLight()
            viewModelScope.launch { persistSnapshot() }
        }
    }

    fun useAutoClear() {
        if (_isSuperSolving.value) return
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING || currentState.remainingArrows.isEmpty()) return

        val allowed = currentState.mode == GameMode.RELAXED || engine.consumePowerUp(PowerUpType.AUTO_CLEAR)
        if (!allowed) {
            _powerUpMessage.value = "No Auto-Clear charges left on this level!"
            soundManager.playBlocked()
            hapticsManager.errorBump()
            return
        }
        cancelXRayJob()
        when (engine.triggerAutoClear()) {
            is TapOutcome.Extracted -> {
                soundManager.playPowerUp()
                soundManager.playExtract()
                hapticsManager.extractSuccess()
                viewModelScope.launch { persistSnapshot() }
            }
            else -> Unit
        }
    }

    fun useXRay() {
        if (_isSuperSolving.value) return
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING) return
        if (currentState.xrayHints.isNotEmpty()) {
            return
        }

        val allowed = currentState.mode == GameMode.RELAXED || engine.consumePowerUp(PowerUpType.X_RAY)
        if (!allowed) {
            _powerUpMessage.value = "No X-Ray scans left on this level!"
            soundManager.playBlocked()
            hapticsManager.errorBump()
            return
        }
        val hints = engine.activateXRay()
        if (hints.isNotEmpty()) {
            soundManager.playPowerUp()
            hapticsManager.tapLight()
            _powerUpMessage.value = "X-Ray active: ${hints.size} clear ${if (hints.size == 1) "arrow" else "arrows"} found"
            cancelXRayJob()
            xrayJob = viewModelScope.launch {
                delay(GameConstants.ANIM_XRAY_DURATION_MS)
                engine.clearXRay()
            }
        }
    }

    fun useHeartRefill() {
        if (_isSuperSolving.value) return
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING) return
        if (currentState.unlimitedHearts) {
            _powerUpMessage.value = "Hearts are unlimited in Relaxed Mode"
            soundManager.playButtonClick()
            return
        }
        if (currentState.heartsRemaining >= currentState.maxHearts) {
            _powerUpMessage.value = "Hearts are already full"
            soundManager.playButtonClick()
            return
        }

        val allowed = engine.consumePowerUp(PowerUpType.HEART_REFILL)
        if (!allowed) {
            _powerUpMessage.value = "No Heart Refills left on this level!"
            soundManager.playBlocked()
            hapticsManager.errorBump()
            return
        }
        if (engine.restoreOneHeart()) {
            soundManager.playHeartRestored()
            hapticsManager.extractSuccess()
            _powerUpMessage.value = "+1 heart restored!"
            viewModelScope.launch { persistSnapshot() }
        }
    }

    fun activateSuperPowerUp(password: String): Boolean {
        if (!GameConstants.isSuperPowerUpPasswordValid(password)) {
            soundManager.playBlocked()
            hapticsManager.errorBump()
            return false
        }
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING || currentState.remainingArrows.isEmpty()) {
            return true
        }
        cancelXRayJob()
        engine.clearHint()
        _isSuperSolving.value = true
        soundManager.playPowerUp()
        hapticsManager.extractSuccess()
        _powerUpMessage.value = "Super Power-Up active! Clearing board..."
        launchNextSuperArrow()
        return true
    }

    fun stopSuperPowerUp(showMessage: Boolean = true) {
        superSolveJob?.cancel()
        superSolveJob = null
        if (_isSuperSolving.value) {
            _isSuperSolving.value = false
            if (showMessage) {
                _powerUpMessage.value = "Super Power-Up stopped"
            }
        }
    }

    private fun launchNextSuperArrow() {
        if (!_isSuperSolving.value) return
        val currentState = engine.state.value
        if (currentState.phase != GamePhase.PLAYING || currentState.remainingArrows.isEmpty()) {
            if (currentState.remainingArrows.isEmpty() || currentState.phase != GamePhase.ARROW_MOVING) {
                stopSuperPowerUp(showMessage = false)
            }
            return
        }
        when (engine.triggerAutoClear()) {
            is TapOutcome.Extracted -> {
                soundManager.playExtract()
                hapticsManager.tapLight()
            }
            else -> stopSuperPowerUp(showMessage = false)
        }
    }

    fun dismissHintMessage() {
        _hintEmptyMessage.value = false
    }

    fun dismissPowerUpMessage() {
        _powerUpMessage.value = null
        _hintEmptyMessage.value = false
    }

    fun restartCurrentLevel() {
        stopSuperPowerUp(showMessage = false)
        cancelXRayJob()
        soundManager.playButtonClick()
        hapticsManager.tapLight()
        engine.restartLevel()
        viewModelScope.launch {
            persistSnapshot()
        }
    }

    fun pauseGame() {
        stopSuperPowerUp(showMessage = false)
        engine.pause()
        viewModelScope.launch { persistSnapshot() }
    }

    fun resumeGame() {
        engine.resume()
    }

    fun advanceToNextLevel() {
        val current = engine.state.value
        when (current.mode) {
            GameMode.CAMPAIGN -> startCampaignLevel(current.levelNumber + 1)
            GameMode.RELAXED -> startModeLevel(GameMode.RELAXED, current.levelNumber + 1)
            GameMode.CHALLENGE -> startModeLevel(GameMode.CHALLENGE, current.levelNumber + 1)
            GameMode.DAILY -> startCampaignLevel(progress.value.currentCampaignLevel)
        }
    }

    fun toggleSound(enabled: Boolean) = updateSettings { it.copy(soundEnabled = enabled) }
    fun toggleMusic(enabled: Boolean) = updateSettings { it.copy(musicEnabled = enabled) }
    fun toggleHaptics(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }
    fun setAnimationSpeed(speed: AnimationSpeed) = updateSettings { it.copy(animationSpeed = speed) }
    fun setFrameRatePreference(pref: FrameRatePreference) = updateSettings { it.copy(frameRatePreference = pref) }
    fun setThemeMode(mode: AppThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun toggleReducedMotion(enabled: Boolean) = updateSettings { it.copy(reducedMotion = enabled) }
    fun toggleGridGuides(enabled: Boolean) = updateSettings { it.copy(showGridGuides = enabled) }
    fun togglePerfOverlay(enabled: Boolean) = updateSettings { it.copy(showPerfOverlay = enabled) }
    fun setLanguageCode(code: String) = updateSettings { it.copy(languageCode = code) }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
        }
    }

    private fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    private suspend fun persistSnapshot() {
        val snap = engine.toSnapshot()
        if (snap != null) {
            repository.saveActiveSnapshot(snap)
        }
    }

    private fun cancelXRayJob() {
        xrayJob?.cancel()
        xrayJob = null
    }

    override fun onCleared() {
        stopSuperPowerUp(showMessage = false)
        cancelXRayJob()
        frameMetricsMonitor.stop()
        soundManager.release()
        super.onCleared()
    }
}
