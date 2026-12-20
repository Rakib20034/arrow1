package com.example.arrowescape

import com.example.arrowescape.game.engine.Arrow
import com.example.arrowescape.game.engine.CollisionDetector
import com.example.arrowescape.game.engine.ExitEvaluation
import com.example.arrowescape.game.engine.GameEngine
import com.example.arrowescape.game.engine.GamePhase
import com.example.arrowescape.game.engine.PuzzleSolver
import com.example.arrowescape.game.engine.TapOutcome
import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GridPoint
import com.example.arrowescape.game.models.LevelData
import com.example.arrowescape.game.models.PowerUpType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineAndSolverTest {

    private fun pt(x: Int, y: Int) = GridPoint(x, y)

    @Test
    fun `straight and bent arrow collision evaluation distinguishes own path vs other arrows`() {
        // U-shaped arrow whose tail does NOT block its own exit, plus a blocking arrow
        val uArrow = Arrow(
            id = 1,
            cells = listOf(pt(1, 0), pt(1, 1), pt(1, 2), pt(2, 2), pt(3, 2), pt(3, 1)),
            direction = Direction.UP
        )
        val blocker = Arrow(
            id = 2,
            cells = listOf(pt(2, 0), pt(3, 0), pt(4, 0)),
            direction = Direction.RIGHT
        )

        val blockedEval = CollisionDetector.evaluateExit(
            arrow = uArrow,
            activeArrows = listOf(uArrow, blocker),
            boardWidth = 5,
            boardHeight = 5
        )
        assertTrue(blockedEval is ExitEvaluation.Blocked)
        blockedEval as ExitEvaluation.Blocked
        assertEquals(2, blockedEval.blockingArrowId)
        assertEquals(pt(3, 0), blockedEval.collisionCell)

        // Blocker itself is clear to exit right
        val blockerEval = CollisionDetector.evaluateExit(
            arrow = blocker,
            activeArrows = listOf(uArrow, blocker),
            boardWidth = 5,
            boardHeight = 5
        )
        assertTrue(blockerEval is ExitEvaluation.Clear)

        // Once blocker is removed, U-arrow is clear
        val clearEval = CollisionDetector.evaluateExit(
            arrow = uArrow,
            activeArrows = listOf(uArrow),
            boardWidth = 5,
            boardHeight = 5
        )
        assertTrue(clearEval is ExitEvaluation.Clear)
    }

    @Test
    fun `game engine handles dependencies, animation lock, heart deduction, game over, and restart`() {
        val level = LevelData(
            levelNumber = 1,
            width = 4,
            height = 4,
            arrows = listOf(
                ArrowData(1, listOf(pt(1, 0), pt(2, 0), pt(3, 0)), Direction.RIGHT),
                ArrowData(2, listOf(pt(0, 2), pt(1, 2), pt(1, 1)), Direction.UP)
            )
        )
        val engine = GameEngine()
        engine.loadLevel(level, GameMode.CAMPAIGN)
        assertEquals(GamePhase.PLAYING, engine.state.value.phase)
        assertEquals(3, engine.state.value.heartsRemaining)

        // Tapping blocked arrow 2 costs 1 heart and locks phase during mistake animation
        val blockedOutcome = engine.tapArrow(2)
        assertTrue(blockedOutcome is TapOutcome.Blocked)
        assertEquals(GamePhase.MISTAKE_FEEDBACK, engine.state.value.phase)
        assertEquals(2, engine.state.value.heartsRemaining)

        // Double tap while in MISTAKE_FEEDBACK is ignored
        assertEquals(TapOutcome.Ignored, engine.tapArrow(1))
        engine.onMistakeAnimationFinished()
        assertEquals(GamePhase.PLAYING, engine.state.value.phase)

        // Hint identifies arrow 1
        val hint = engine.requestHint()
        assertNotNull(hint)
        assertEquals(1, hint?.arrowId)

        // Extract arrow 1
        val extract1 = engine.tapArrow(1)
        assertTrue(extract1 is TapOutcome.Extracted)
        assertEquals(GamePhase.ARROW_MOVING, engine.state.value.phase)
        engine.onExtractionAnimationFinished()
        assertEquals(1, engine.state.value.remainingArrows.size)

        // Extract arrow 2 -> Level Completed with 2 stars (2 hearts remaining)
        val extract2 = engine.tapArrow(2)
        assertTrue(extract2 is TapOutcome.Extracted)
        engine.onExtractionAnimationFinished()
        assertEquals(GamePhase.LEVEL_COMPLETED, engine.state.value.phase)
        assertEquals(2, engine.state.value.earnedStars)

        // Restart restores initial state
        engine.restartLevel()
        assertEquals(GamePhase.PLAYING, engine.state.value.phase)
        assertEquals(3, engine.state.value.heartsRemaining)
        assertEquals(2, engine.state.value.remainingArrows.size)

        // Lose all 3 hearts -> Game Over
        repeat(3) {
            engine.tapArrow(2)
            engine.onMistakeAnimationFinished()
        }
        assertEquals(0, engine.state.value.heartsRemaining)
        assertEquals(GamePhase.GAME_OVER, engine.state.value.phase)
    }

    @Test
    fun `relaxed mode allows unlimited mistakes without losing hearts`() {
        val level = LevelData(
            levelNumber = 1,
            width = 4,
            height = 4,
            arrows = listOf(
                ArrowData(1, listOf(pt(1, 0), pt(2, 0), pt(3, 0)), Direction.RIGHT),
                ArrowData(2, listOf(pt(1, 2), pt(1, 1)), Direction.UP)
            )
        )
        val engine = GameEngine()
        engine.loadLevel(level, GameMode.RELAXED)

        repeat(5) {
            engine.tapArrow(2)
            engine.onMistakeAnimationFinished()
        }
        assertEquals(GamePhase.PLAYING, engine.state.value.phase)
        assertEquals(3, engine.state.value.heartsRemaining)
    }

    @Test
    fun `puzzle solver detects cyclic deadlock and validates solvable chains`() {
        // Clean 2-cycle: arrow 1 points RIGHT at (2,1) owned by arrow 2; arrow 2 points LEFT at (1,1)
        val twoCycle = LevelData(
            levelNumber = 99,
            width = 4,
            height = 4,
            arrows = listOf(
                ArrowData(1, listOf(pt(0, 1), pt(1, 1)), Direction.RIGHT),
                ArrowData(2, listOf(pt(3, 1), pt(2, 1)), Direction.LEFT)
            )
        )
        val deadResult = PuzzleSolver.solve(twoCycle)
        assertFalse(deadResult.isSolvable)
        assertTrue(deadResult.hasCycles)

        val solvableLevel = LevelData(
            levelNumber = 1,
            width = 4,
            height = 4,
            arrows = listOf(
                ArrowData(1, listOf(pt(2, 0), pt(3, 0)), Direction.RIGHT),
                ArrowData(2, listOf(pt(2, 2), pt(2, 1)), Direction.UP)
            )
        )
        val okResult = PuzzleSolver.solve(solvableLevel)
        assertTrue(okResult.isSolvable)
        assertFalse(okResult.hasCycles)
        assertEquals(listOf(1, 2), okResult.solutionOrder)
    }

    @Test
    fun `power ups support auto clear, x-ray scan, and heart refill rules`() {
        // Arrows 1 and 3 are clear; arrow 2 is blocked by arrow 1
        val level = LevelData(
            levelNumber = 2,
            width = 5,
            height = 5,
            arrows = listOf(
                ArrowData(1, listOf(pt(1, 0), pt(2, 0), pt(3, 0)), Direction.RIGHT),
                ArrowData(2, listOf(pt(1, 2), pt(1, 1)), Direction.UP),
                ArrowData(3, listOf(pt(4, 3), pt(4, 4)), Direction.DOWN)
            )
        )
        val engine = GameEngine()
        engine.loadLevel(level, GameMode.CAMPAIGN)

        // findAllClearArrows returns arrows 1 and 3 only (not blocked arrow 2)
        val clearList = PuzzleSolver.findAllClearArrows(
            arrows = engine.state.value.remainingArrows,
            boardWidth = level.width,
            boardHeight = level.height
        )
        assertEquals(setOf(1, 3), clearList.map { it.arrowId }.toSet())

        // Heart refill fails when hearts are already full
        assertFalse(engine.restoreOneHeart())
        assertEquals(3, engine.state.value.heartsRemaining)

        // Lose one heart, then refill restores +1
        engine.tapArrow(2)
        engine.onMistakeAnimationFinished()
        assertEquals(2, engine.state.value.heartsRemaining)
        assertTrue(engine.restoreOneHeart())
        assertEquals(3, engine.state.value.heartsRemaining)

        // Activate X-Ray sets xrayHints and clears single hint
        val xrays = engine.activateXRay()
        assertEquals(2, xrays.size)
        assertEquals(2, engine.state.value.xrayHints.size)
        engine.clearXRay()
        assertTrue(engine.state.value.xrayHints.isEmpty())

        // Auto-Clear triggers extraction on a clear arrow and clears X-Ray
        engine.activateXRay()
        val autoOutcome = engine.triggerAutoClear()
        assertTrue(autoOutcome is TapOutcome.Extracted)
        assertTrue(engine.state.value.xrayHints.isEmpty())
        assertEquals(GamePhase.ARROW_MOVING, engine.state.value.phase)
        engine.onExtractionAnimationFinished()
        assertEquals(2, engine.state.value.remainingArrows.size)

        // Heart refill returns false in Relaxed Mode
        engine.loadLevel(level, GameMode.RELAXED)
        assertFalse(engine.restoreOneHeart())

        // Every level starts with 100 charges of each power-up and resets on restart
        engine.loadLevel(level, GameMode.CAMPAIGN)
        assertEquals(100, engine.state.value.hintsRemaining)
        assertEquals(100, engine.state.value.autoClearsRemaining)
        assertEquals(100, engine.state.value.xRaysRemaining)
        assertEquals(100, engine.state.value.heartRefillsRemaining)

        assertTrue(engine.consumePowerUp(PowerUpType.HINT))
        assertTrue(engine.consumePowerUp(PowerUpType.AUTO_CLEAR))
        assertTrue(engine.consumePowerUp(PowerUpType.X_RAY))
        assertTrue(engine.consumePowerUp(PowerUpType.HEART_REFILL))
        assertEquals(99, engine.state.value.hintsRemaining)
        assertEquals(99, engine.state.value.autoClearsRemaining)
        assertEquals(99, engine.state.value.xRaysRemaining)
        assertEquals(99, engine.state.value.heartRefillsRemaining)

        engine.restartLevel()
        assertEquals(100, engine.state.value.hintsRemaining)
        assertEquals(100, engine.state.value.autoClearsRemaining)
        assertEquals(100, engine.state.value.xRaysRemaining)
        assertEquals(100, engine.state.value.heartRefillsRemaining)
    }

    @Test
    fun `super power-up password accepts Chane or chane and clears entire level one by one`() {
        assertTrue(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid("Chane"))
        assertTrue(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid("chane"))
        assertTrue(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid("  Chane  "))
        assertFalse(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid("CHANE"))
        assertFalse(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid("wrong"))
        assertFalse(com.example.arrowescape.core.constants.GameConstants.isSuperPowerUpPasswordValid(""))

        val level = LevelData(
            levelNumber = 1,
            width = 4,
            height = 4,
            arrows = listOf(
                ArrowData(1, listOf(GridPoint(0, 0), GridPoint(1, 0)), Direction.RIGHT),
                ArrowData(2, listOf(GridPoint(2, 0), GridPoint(3, 0)), Direction.RIGHT),
                ArrowData(3, listOf(GridPoint(0, 2), GridPoint(0, 3)), Direction.DOWN)
            )
        )
        val engine = GameEngine()
        engine.loadLevel(level, GameMode.CAMPAIGN)

        // SUPER_SOLVE does not deduct normal power-up counts
        assertTrue(engine.consumePowerUp(PowerUpType.SUPER_SOLVE))
        assertEquals(100, engine.state.value.hintsRemaining)
        assertEquals(100, engine.state.value.autoClearsRemaining)

        // Sequential auto-clear extracts arrows one by one to LEVEL_COMPLETED
        var steps = 0
        while (engine.state.value.remainingArrows.isNotEmpty()) {
            val outcome = engine.triggerAutoClear()
            assertTrue("Step $steps must extract a clear arrow", outcome is TapOutcome.Extracted)
            engine.onExtractionAnimationFinished()
            steps++
        }
        assertEquals(3, steps)
        assertEquals(GamePhase.LEVEL_COMPLETED, engine.state.value.phase)
    }
}
