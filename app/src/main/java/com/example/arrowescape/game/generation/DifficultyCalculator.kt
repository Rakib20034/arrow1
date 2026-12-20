package com.example.arrowescape.game.generation

import com.example.arrowescape.game.engine.SolverResult
import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.LevelData
import kotlin.math.roundToInt

data class DifficultyMetrics(
    val arrowCount: Int,
    val totalBends: Int,
    val waveCount: Int,
    val maxChainDepth: Int,
    val initialRemovableCount: Int,
    val averageBranchingFactor: Float,
    val compositeScore: Int
)

object DifficultyCalculator {

    fun countBends(arrow: ArrowData): Int {
        if (arrow.cells.size < 3) return 0
        var bends = 0
        var prevDir = Direction.fromDelta(
            arrow.cells[1].x - arrow.cells[0].x,
            arrow.cells[1].y - arrow.cells[0].y
        )
        for (i in 1 until arrow.cells.lastIndex) {
            val dir = Direction.fromDelta(
                arrow.cells[i + 1].x - arrow.cells[i].x,
                arrow.cells[i + 1].y - arrow.cells[i].y
            )
            if (dir != prevDir) {
                bends++
                prevDir = dir
            }
        }
        return bends
    }

    fun evaluate(level: LevelData, solver: SolverResult): DifficultyMetrics {
        val totalBends = level.arrows.sumOf { countBends(it) }
        val arrowCount = level.arrows.size
        val initialFree = solver.initialRemovableIds.size
        val initialRatio = if (arrowCount > 0) initialFree.toFloat() / arrowCount else 1f
        val tightnessBonus = ((1f - initialRatio) * 25f).roundToInt().coerceAtLeast(0)

        val rawScore = (arrowCount * 2) +
            (solver.maxChainDepth * 4) +
            (solver.waveCount * 2) +
            totalBends +
            tightnessBonus

        return DifficultyMetrics(
            arrowCount = arrowCount,
            totalBends = totalBends,
            waveCount = solver.waveCount,
            maxChainDepth = solver.maxChainDepth,
            initialRemovableCount = initialFree,
            averageBranchingFactor = solver.averageBranchingFactor,
            compositeScore = rawScore.coerceIn(1, 100)
        )
    }
}
