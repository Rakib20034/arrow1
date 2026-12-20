package com.example.arrowescape.game.engine

import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.LevelData
import com.example.arrowescape.game.models.PowerUpType
import com.example.arrowescape.game.models.SavedGameplaySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure Kotlin puzzle state machine independent of Android UI/Canvas components.
 * Enforces single-selection guards, prevents double extraction or duplicate heart
 * deductions during animations, and serves as the single source of truth.
 */
class GameEngine {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var currentLevelData: LevelData? = null

    fun loadLevel(
        level: LevelData,
        mode: GameMode,
        dailyDateKey: String? = null,
        startImmediately: Boolean = true
    ) {
        currentLevelData = level
        val arrows = level.arrows.map { Arrow.fromData(it) }
        val unlimited = mode == GameMode.RELAXED
        val maxHearts = when (mode) {
            GameMode.CHALLENGE -> GameConstants.CHALLENGE_MAX_HEARTS
            GameMode.RELAXED -> GameConstants.DEFAULT_MAX_HEARTS
            GameMode.CAMPAIGN, GameMode.DAILY -> GameConstants.DEFAULT_MAX_HEARTS
        }

        _state.value = GameState(
            phase = if (startImmediately) GamePhase.PLAYING else GamePhase.LEVEL_INTRODUCTION,
            mode = mode,
            levelNumber = level.levelNumber,
            boardWidth = level.width,
            boardHeight = level.height,
            boardShape = level.shape,
            blockedCells = level.blockedCells,
            initialArrows = arrows,
            remainingArrows = arrows,
            heartsRemaining = maxHearts,
            maxHearts = maxHearts,
            unlimitedHearts = unlimited,
            mistakesMade = 0,
            movesCount = 0,
            hintsUsed = 0,
            hintsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            autoClearsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            xRaysRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            heartRefillsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            activeHint = null,
            xrayHints = emptyList(),
            activeAnimation = null,
            earnedStars = 0,
            dailyDateKey = dailyDateKey
        )
    }

    fun restoreFromSnapshot(level: LevelData, snapshot: SavedGameplaySnapshot) {
        currentLevelData = level
        val allArrows = level.arrows.map { Arrow.fromData(it) }
        val remainingSet = snapshot.remainingArrowIds.toSet()
        val remaining = allArrows.filter { it.id in remainingSet }
        val unlimited = snapshot.mode == GameMode.RELAXED

        _state.value = GameState(
            phase = GamePhase.PLAYING,
            mode = snapshot.mode,
            levelNumber = level.levelNumber,
            boardWidth = level.width,
            boardHeight = level.height,
            boardShape = level.shape,
            blockedCells = level.blockedCells,
            initialArrows = allArrows,
            remainingArrows = if (remaining.isEmpty()) allArrows else remaining,
            heartsRemaining = snapshot.heartsRemaining.coerceIn(1, snapshot.maxHearts),
            maxHearts = snapshot.maxHearts,
            unlimitedHearts = unlimited,
            mistakesMade = snapshot.mistakesMade,
            movesCount = snapshot.movesCount,
            hintsUsed = snapshot.hintsUsed,
            hintsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            autoClearsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            xRaysRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            heartRefillsRemaining = GameConstants.LEVEL_POWERUP_CHARGES,
            activeHint = null,
            xrayHints = emptyList(),
            activeAnimation = null,
            earnedStars = 0,
            dailyDateKey = snapshot.dailyDateKey
        )
    }

    fun beginPlayingFromIntro() {
        val current = _state.value
        if (current.phase == GamePhase.LEVEL_INTRODUCTION) {
            _state.value = current.copy(phase = GamePhase.PLAYING)
        }
    }

    fun tapArrow(arrowId: Int): TapOutcome {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return TapOutcome.Ignored

        val tappedArrow = current.remainingArrows.firstOrNull { it.id == arrowId }
            ?: return TapOutcome.Ignored

        val evaluation = CollisionDetector.evaluateExit(
            arrow = tappedArrow,
            activeArrows = current.remainingArrows,
            boardWidth = current.boardWidth,
            boardHeight = current.boardHeight,
            blockedCells = current.blockedCells
        )

        return when (evaluation) {
            is ExitEvaluation.Clear -> {
                _state.value = current.copy(
                    phase = GamePhase.ARROW_MOVING,
                    movesCount = current.movesCount + 1,
                    activeHint = null,
                    xrayHints = emptyList(),
                    activeAnimation = ActiveAnimationState(
                        arrowId = tappedArrow.id,
                        isExtraction = true,
                        exitSteps = evaluation.exitSteps
                    )
                )
                TapOutcome.Extracted(
                    arrowId = tappedArrow.id,
                    exitSteps = evaluation.exitSteps
                )
            }

            is ExitEvaluation.Blocked -> {
                val nextHearts = if (current.unlimitedHearts) {
                    current.heartsRemaining
                } else {
                    (current.heartsRemaining - 1).coerceAtLeast(0)
                }

                _state.value = current.copy(
                    phase = GamePhase.MISTAKE_FEEDBACK,
                    heartsRemaining = nextHearts,
                    mistakesMade = current.mistakesMade + 1,
                    movesCount = current.movesCount + 1,
                    activeHint = null,
                    xrayHints = emptyList(),
                    activeAnimation = ActiveAnimationState(
                        arrowId = tappedArrow.id,
                        isExtraction = false,
                        freeStepsBeforeCollision = evaluation.freeStepsBeforeCollision,
                        collisionCell = evaluation.collisionCell,
                        blockingArrowId = evaluation.blockingArrowId
                    )
                )
                TapOutcome.Blocked(
                    arrowId = tappedArrow.id,
                    blockingArrowId = evaluation.blockingArrowId,
                    collisionCell = evaluation.collisionCell,
                    heartsRemaining = nextHearts,
                    gameOverPending = !current.unlimitedHearts && nextHearts <= 0
                )
            }
        }
    }

    fun onExtractionAnimationFinished() {
        val current = _state.value
        if (current.phase != GamePhase.ARROW_MOVING) return
        val anim = current.activeAnimation ?: return

        val nextRemaining = current.remainingArrows.filterNot { it.id == anim.arrowId }
        if (nextRemaining.isEmpty()) {
            val stars = calculateStars(current)
            _state.value = current.copy(
                phase = GamePhase.LEVEL_COMPLETED,
                remainingArrows = emptyList(),
                activeAnimation = null,
                earnedStars = stars
            )
        } else {
            _state.value = current.copy(
                phase = GamePhase.PLAYING,
                remainingArrows = nextRemaining,
                activeAnimation = null
            )
        }
    }

    fun onMistakeAnimationFinished() {
        val current = _state.value
        if (current.phase != GamePhase.MISTAKE_FEEDBACK) return

        if (!current.unlimitedHearts && current.heartsRemaining <= 0) {
            _state.value = current.copy(
                phase = GamePhase.GAME_OVER,
                activeAnimation = null
            )
        } else {
            _state.value = current.copy(
                phase = GamePhase.PLAYING,
                activeAnimation = null
            )
        }
    }

    fun requestHint(): HintResult? {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return null

        val hint = PuzzleSolver.findHint(
            arrows = current.remainingArrows,
            boardWidth = current.boardWidth,
            boardHeight = current.boardHeight,
            blockedCells = current.blockedCells
        ) ?: return null

        _state.value = current.copy(
            activeHint = hint,
            xrayHints = emptyList(),
            hintsUsed = current.hintsUsed + 1
        )
        return hint
    }

    fun clearHint() {
        val current = _state.value
        if (current.activeHint != null) {
            _state.value = current.copy(activeHint = null)
        }
    }

    fun triggerAutoClear(): TapOutcome {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return TapOutcome.Ignored
        val hint = PuzzleSolver.findHint(
            arrows = current.remainingArrows,
            boardWidth = current.boardWidth,
            boardHeight = current.boardHeight,
            blockedCells = current.blockedCells
        ) ?: return TapOutcome.Ignored
        return tapArrow(hint.arrowId)
    }

    fun activateXRay(): List<HintResult> {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return emptyList()
        val clearHints = PuzzleSolver.findAllClearArrows(
            arrows = current.remainingArrows,
            boardWidth = current.boardWidth,
            boardHeight = current.boardHeight,
            blockedCells = current.blockedCells
        )
        if (clearHints.isNotEmpty()) {
            _state.value = current.copy(
                activeHint = null,
                xrayHints = clearHints
            )
        }
        return clearHints
    }

    fun clearXRay() {
        val current = _state.value
        if (current.xrayHints.isNotEmpty()) {
            _state.value = current.copy(xrayHints = emptyList())
        }
    }

    fun consumePowerUp(type: PowerUpType): Boolean {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return false
        val updated = when (type) {
            PowerUpType.HINT -> {
                if (current.hintsRemaining <= 0) return false
                current.copy(hintsRemaining = current.hintsRemaining - 1)
            }
            PowerUpType.AUTO_CLEAR -> {
                if (current.autoClearsRemaining <= 0) return false
                current.copy(autoClearsRemaining = current.autoClearsRemaining - 1)
            }
            PowerUpType.X_RAY -> {
                if (current.xRaysRemaining <= 0) return false
                current.copy(xRaysRemaining = current.xRaysRemaining - 1)
            }
            PowerUpType.HEART_REFILL -> {
                if (current.heartRefillsRemaining <= 0) return false
                current.copy(heartRefillsRemaining = current.heartRefillsRemaining - 1)
            }
            PowerUpType.SUPER_SOLVE -> current
        }
        _state.value = updated
        return true
    }

    fun restoreOneHeart(): Boolean {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING) return false
        if (current.unlimitedHearts || current.heartsRemaining >= current.maxHearts) return false
        _state.value = current.copy(heartsRemaining = current.heartsRemaining + 1)
        return true
    }

    fun restartLevel() {
        val level = currentLevelData ?: return
        val current = _state.value
        loadLevel(
            level = level,
            mode = current.mode,
            dailyDateKey = current.dailyDateKey,
            startImmediately = true
        )
    }

    fun pause() {
        val current = _state.value
        if (current.phase == GamePhase.PLAYING) {
            _state.value = current.copy(phase = GamePhase.PAUSED)
        }
    }

    fun resume() {
        val current = _state.value
        if (current.phase == GamePhase.PAUSED) {
            _state.value = current.copy(phase = GamePhase.PLAYING)
        }
    }

    fun toSnapshot(): SavedGameplaySnapshot? {
        val current = _state.value
        if (current.phase != GamePhase.PLAYING &&
            current.phase != GamePhase.PAUSED &&
            current.phase != GamePhase.ARROW_MOVING &&
            current.phase != GamePhase.MISTAKE_FEEDBACK
        ) {
            return null
        }
        return SavedGameplaySnapshot(
            mode = current.mode,
            levelNumber = current.levelNumber,
            remainingArrowIds = current.remainingArrows.map { it.id },
            heartsRemaining = current.heartsRemaining,
            maxHearts = current.maxHearts,
            mistakesMade = current.mistakesMade,
            movesCount = current.movesCount,
            hintsUsed = current.hintsUsed,
            dailyDateKey = current.dailyDateKey
        )
    }

    private fun calculateStars(state: GameState): Int {
        if (state.unlimitedHearts) return 3
        return when (state.mode) {
            GameMode.CHALLENGE -> if (state.heartsRemaining >= state.maxHearts) 3 else 2
            else -> state.heartsRemaining.coerceIn(1, 3)
        }
    }
}
