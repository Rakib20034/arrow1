package com.example.arrowescape.game.engine

import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GridPoint

enum class GamePhase {
    MAIN_MENU,
    LEVEL_INTRODUCTION,
    PLAYING,
    ARROW_MOVING,
    MISTAKE_FEEDBACK,
    PAUSED,
    LEVEL_COMPLETED,
    GAME_OVER
}

data class ActiveAnimationState(
    val arrowId: Int,
    val isExtraction: Boolean,
    val exitSteps: Int = 0,
    val freeStepsBeforeCollision: Int = 0,
    val collisionCell: GridPoint? = null,
    val blockingArrowId: Int? = null
)

data class GameState(
    val phase: GamePhase = GamePhase.MAIN_MENU,
    val mode: GameMode = GameMode.CAMPAIGN,
    val levelNumber: Int = 1,
    val boardWidth: Int = 5,
    val boardHeight: Int = 5,
    val boardShape: BoardShape = BoardShape.RECTANGLE,
    val blockedCells: Set<GridPoint> = emptySet(),
    val initialArrows: List<Arrow> = emptyList(),
    val remainingArrows: List<Arrow> = emptyList(),
    val heartsRemaining: Int = 3,
    val maxHearts: Int = 3,
    val unlimitedHearts: Boolean = false,
    val mistakesMade: Int = 0,
    val movesCount: Int = 0,
    val hintsUsed: Int = 0,
    val hintsRemaining: Int = GameConstants.LEVEL_POWERUP_CHARGES,
    val autoClearsRemaining: Int = GameConstants.LEVEL_POWERUP_CHARGES,
    val xRaysRemaining: Int = GameConstants.LEVEL_POWERUP_CHARGES,
    val heartRefillsRemaining: Int = GameConstants.LEVEL_POWERUP_CHARGES,
    val activeHint: HintResult? = null,
    val xrayHints: List<HintResult> = emptyList(),
    val activeAnimation: ActiveAnimationState? = null,
    val earnedStars: Int = 0,
    val dailyDateKey: String? = null
) {
    val totalArrows: Int get() = initialArrows.size
    val extractedCount: Int get() = (initialArrows.size - remainingArrows.size).coerceAtLeast(0)
    val progressFraction: Float
        get() = if (initialArrows.isEmpty()) 0f else extractedCount.toFloat() / initialArrows.size.toFloat()
}

sealed class TapOutcome {
    data class Extracted(val arrowId: Int, val exitSteps: Int) : TapOutcome()
    data class Blocked(
        val arrowId: Int,
        val blockingArrowId: Int?,
        val collisionCell: GridPoint,
        val heartsRemaining: Int,
        val gameOverPending: Boolean
    ) : TapOutcome()
    data object Ignored : TapOutcome()
}
