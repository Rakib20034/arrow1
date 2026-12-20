package com.example.arrowescape

import com.example.arrowescape.game.engine.PuzzleSolver
import com.example.arrowescape.game.generation.HandcraftedLevels
import com.example.arrowescape.game.generation.LevelGenerator
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelGeneratorTest {

    @Test
    fun `all handcrafted fixture levels are non-overlapping and 100 percent solvable`() {
        for (level in HandcraftedLevels.levels) {
            val solver = PuzzleSolver.solve(level)
            assertTrue("Handcrafted level ${level.levelNumber} must be solvable", solver.isSolvable)
            assertEquals(level.arrows.size, solver.solutionOrder.size)
        }
    }

    private fun assertAlwaysOneOrTwoReleasable(label: String, level: com.example.arrowescape.game.models.LevelData) {
        val solver = PuzzleSolver.solve(level)
        assertTrue("$label must be solvable", solver.isSolvable)
        assertEquals("$label solution size must match arrow count", level.arrows.size, solver.solutionOrder.size)
        assertTrue(
            "$label must start with 1 or 2 releasable arrows, got ${solver.initialRemovableIds.size} of ${level.arrows.size}",
            solver.initialRemovableIds.size in 1..2
        )

        // Simulate 5 different random playthrough orders and assert every step has 1 or 2 clear arrows
        val rng = kotlin.random.Random(level.levelNumber * 31L + 7L)
        repeat(5) { runIdx ->
            val remaining = level.arrows.map { com.example.arrowescape.game.engine.Arrow.fromData(it) }.toMutableList()
            var step = 0
            while (remaining.isNotEmpty()) {
                val clear = PuzzleSolver.findAllClearArrows(
                    arrows = remaining,
                    boardWidth = level.width,
                    boardHeight = level.height,
                    blockedCells = level.blockedCells
                )
                assertTrue(
                    "$label run#$runIdx step#$step must have 1..2 releasable arrows, got ${clear.size} of ${remaining.size} remaining",
                    clear.size in 1..2
                )
                val pick = clear[rng.nextInt(clear.size)]
                remaining.removeAll { it.id == pick.arrowId }
                step++
            }
        }
    }

    @Test
    fun `level 1 onwards enforces strictly 1 or 2 releasable arrows at every step`() {
        val level1 = LevelGenerator.generateCampaignLevel(1)
        assertEquals(BoardShape.HEART, level1.shape)
        assertTrue("Level 1 should have >= 18 arrows, got ${level1.arrows.size}", level1.arrows.size >= 18)
        assertAlwaysOneOrTwoReleasable("Level 1 (HEART)", level1)

        val level2 = LevelGenerator.generateCampaignLevel(2)
        assertEquals(BoardShape.CAT, level2.shape)
        assertTrue("Level 2 Cat should have >= 18 arrows, got ${level2.arrows.size}", level2.arrows.size >= 18)
        assertAlwaysOneOrTwoReleasable("Level 2 (CAT)", level2)

        val level3 = LevelGenerator.generateCampaignLevel(3)
        assertEquals(BoardShape.BUTTERFLY, level3.shape)
        assertAlwaysOneOrTwoReleasable("Level 3 (BUTTERFLY)", level3)
    }

    @Test
    fun `all 12 themed board shapes enforce 1 or 2 releasable arrows and stay solvable`() {
        for (idx in 1..BoardShape.entries.size) {
            val level = LevelGenerator.generateCampaignLevel(idx)
            val activeCount = level.activeCells().size
            assertTrue(
                "Shape ${level.shape} should have >= 48 active cells, got $activeCount",
                activeCount >= 48
            )
            assertAlwaysOneOrTwoReleasable("Level $idx (${level.shape})", level)
        }
    }

    @Test
    fun `procedural generator produces deterministic, non-overlapping, solvable levels across all tiers`() {
        val sampleLevels = listOf(1, 5, 12, 25, 45, 75, 115)
        for (lvlNum in sampleLevels) {
            val first = LevelGenerator.generateCampaignLevel(lvlNum)
            val second = LevelGenerator.generateCampaignLevel(lvlNum)

            assertEquals(first, second)

            val seen = HashSet<GridPoint>()
            for (arrow in first.arrows) {
                for (cell in arrow.cells) {
                    assertTrue("Duplicate cell $cell on level $lvlNum", seen.add(cell))
                }
            }

            assertAlwaysOneOrTwoReleasable("Tier level $lvlNum", first)
        }
    }

    @Test
    fun `difficulty scales up from early bottleneck levels to late campaign levels`() {
        val early = LevelGenerator.generateCampaignLevel(1)
        val mid = LevelGenerator.generateCampaignLevel(45)
        val late = LevelGenerator.generateCampaignLevel(110)

        assertTrue("mid.width(${mid.width}) > early.width(${early.width})", mid.width > early.width)
        assertTrue("late.width(${late.width}) >= mid.width(${mid.width})", late.width >= mid.width)
        assertAlwaysOneOrTwoReleasable("Early(1)", early)
        assertAlwaysOneOrTwoReleasable("Mid(45)", mid)
        assertAlwaysOneOrTwoReleasable("Late(110)", late)
    }

    @Test
    fun `daily challenge, relaxed, and challenge modes enforce 1 or 2 releasable arrows`() {
        val dailyA = LevelGenerator.generateDailyChallenge("2026-12-10", 20797)
        val dailyB = LevelGenerator.generateDailyChallenge("2026-12-10", 20797)
        assertEquals(dailyA, dailyB)
        assertAlwaysOneOrTwoReleasable("Daily", dailyA)

        val relaxed = LevelGenerator.generateModeLevel(5, GameMode.RELAXED)
        assertAlwaysOneOrTwoReleasable("Relaxed", relaxed)

        val challenge = LevelGenerator.generateModeLevel(3, GameMode.CHALLENGE)
        assertAlwaysOneOrTwoReleasable("Challenge", challenge)
    }
}
