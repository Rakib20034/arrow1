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

    @Test
    fun `level 1 onwards is expert difficulty with themed shapes and deep chains`() {
        val level1 = LevelGenerator.generateCampaignLevel(1)
        val solver1 = PuzzleSolver.solve(level1)
        assertEquals(BoardShape.HEART, level1.shape)
        assertTrue("Level 1 should start ultra-hard with >= 28 arrows, got ${level1.arrows.size}", level1.arrows.size >= 28)
        assertTrue("Level 1 chain depth should be >= 8, got ${solver1.maxChainDepth}", solver1.maxChainDepth >= 8)
        assertTrue(
            "Level 1 initial free moves should be scarce (<= 4), got ${solver1.initialRemovableIds.size}",
            solver1.initialRemovableIds.size <= 4
        )
        assertTrue("Level 1 must be solvable", solver1.isSolvable)

        val level2 = LevelGenerator.generateCampaignLevel(2)
        assertEquals(BoardShape.CAT, level2.shape)
        assertTrue("Level 2 Cat should have >= 28 arrows, got ${level2.arrows.size}", level2.arrows.size >= 28)
        assertTrue(PuzzleSolver.solve(level2).isSolvable)

        val level3 = LevelGenerator.generateCampaignLevel(3)
        assertEquals(BoardShape.BUTTERFLY, level3.shape)
        assertTrue(PuzzleSolver.solve(level3).isSolvable)
    }

    @Test
    fun `all 12 themed board shapes produce spacious valid silhouettes and solvable levels`() {
        for (idx in 1..BoardShape.entries.size) {
            val level = LevelGenerator.generateCampaignLevel(idx)
            val activeCount = level.activeCells().size
            assertTrue(
                "Shape ${level.shape} should have >= 48 active cells, got $activeCount",
                activeCount >= 48
            )
            val solved = PuzzleSolver.solve(level)
            assertTrue("Level $idx (${level.shape}) must be solvable", solved.isSolvable)
            assertEquals(level.arrows.size, solved.solutionOrder.size)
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

            val solved = PuzzleSolver.solve(first)
            assertTrue("Generated level $lvlNum must be solvable", solved.isSolvable)
            assertEquals(first.arrows.size, solved.solutionOrder.size)
        }
    }

    @Test
    fun `difficulty scales up from early expert levels to late campaign levels`() {
        val early = LevelGenerator.generateCampaignLevel(1)
        val mid = LevelGenerator.generateCampaignLevel(45)
        val late = LevelGenerator.generateCampaignLevel(110)

        assertTrue("mid(${mid.arrows.size}) > early(${early.arrows.size})", mid.arrows.size > early.arrows.size)
        assertTrue("late.width(${late.width}) >= mid.width(${mid.width})", late.width >= mid.width)
        assertTrue("late(${late.arrows.size}) >= mid(${mid.arrows.size})", late.arrows.size >= mid.arrows.size)
    }

    @Test
    fun `daily challenge, relaxed, and challenge modes generate valid deterministic levels`() {
        val dailyA = LevelGenerator.generateDailyChallenge("2026-12-10", 20797)
        val dailyB = LevelGenerator.generateDailyChallenge("2026-12-10", 20797)
        assertEquals(dailyA, dailyB)
        assertTrue(PuzzleSolver.solve(dailyA).isSolvable)

        val relaxed = LevelGenerator.generateModeLevel(5, GameMode.RELAXED)
        assertTrue(PuzzleSolver.solve(relaxed).isSolvable)

        val challenge = LevelGenerator.generateModeLevel(3, GameMode.CHALLENGE)
        assertTrue(PuzzleSolver.solve(challenge).isSolvable)
    }
}
