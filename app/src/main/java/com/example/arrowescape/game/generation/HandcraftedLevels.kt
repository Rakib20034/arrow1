package com.example.arrowescape.game.generation

import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GridPoint
import com.example.arrowescape.game.models.LevelData

/**
 * Curated handcrafted opening levels (1..12) that progressively teach straight paths,
 * L-bends, U-bends, S-bends, dependency chains, and shaped boards.
 */
object HandcraftedLevels {

    private fun pt(x: Int, y: Int) = GridPoint(x, y)

    private fun arrow(id: Int, vararg points: GridPoint): ArrowData {
        val list = points.toList()
        val last = list.last()
        val prev = list[list.lastIndex - 1]
        val dir = Direction.fromDelta(last.x - prev.x, last.y - prev.y)
            ?: error("Invalid direction for handcrafted arrow $id")
        return ArrowData(id = id, cells = list, direction = dir)
    }

    val levels: List<LevelData> = listOf(
        // Level 1: 4x4 Gentle Intro — 3 arrows, 1 simple dependency
        LevelData(
            levelNumber = 1,
            width = 4,
            height = 4,
            arrows = listOf(
                arrow(1, pt(1, 0), pt(2, 0), pt(3, 0)),
                arrow(2, pt(1, 2), pt(1, 1)),
                arrow(3, pt(0, 3), pt(1, 3), pt(2, 3), pt(2, 2))
            ),
            difficultyScore = 5,
            isHandcrafted = true
        ),

        // Level 2: 5x5 L-Shape Cascade — 4 arrows
        LevelData(
            levelNumber = 2,
            width = 5,
            height = 5,
            arrows = listOf(
                arrow(1, pt(2, 1), pt(3, 1), pt(4, 1)),
                arrow(2, pt(1, 3), pt(1, 2), pt(2, 2)),
                arrow(3, pt(3, 4), pt(3, 3), pt(3, 2)),
                arrow(4, pt(0, 0), pt(0, 1), pt(0, 2), pt(0, 3), pt(0, 4))
            ),
            difficultyScore = 8,
            isHandcrafted = true
        ),

        // Level 3: 5x5 U-Turn Showcase — 5 arrows
        LevelData(
            levelNumber = 3,
            width = 5,
            height = 5,
            arrows = listOf(
                arrow(1, pt(1, 0), pt(2, 0), pt(3, 0), pt(3, 1)),
                arrow(2, pt(1, 1), pt(1, 2), pt(1, 3), pt(2, 3), pt(2, 2)),
                arrow(3, pt(4, 1), pt(4, 2), pt(4, 3)),
                arrow(4, pt(0, 4), pt(1, 4), pt(2, 4), pt(3, 4)),
                arrow(5, pt(0, 0), pt(0, 1), pt(0, 2))
            ),
            difficultyScore = 11,
            isHandcrafted = true
        ),

        // Level 4: 6x6 S-Bend & Interlock — 6 arrows
        LevelData(
            levelNumber = 4,
            width = 6,
            height = 6,
            arrows = listOf(
                arrow(1, pt(4, 0), pt(5, 0)),
                arrow(2, pt(2, 1), pt(3, 1), pt(3, 0)),
                arrow(3, pt(1, 3), pt(1, 2), pt(2, 2), pt(2, 3), pt(3, 3)),
                arrow(4, pt(4, 4), pt(4, 3), pt(4, 2), pt(4, 1)),
                arrow(5, pt(0, 5), pt(1, 5), pt(2, 5), pt(2, 4)),
                arrow(6, pt(0, 0), pt(0, 1), pt(0, 2), pt(0, 3))
            ),
            difficultyScore = 15,
            isHandcrafted = true
        ),

        // Level 5: 6x6 Spiral Lock — 7 arrows
        LevelData(
            levelNumber = 5,
            width = 6,
            height = 6,
            arrows = listOf(
                arrow(1, pt(2, 0), pt(3, 0), pt(4, 0), pt(5, 0)),
                arrow(2, pt(1, 1), pt(1, 0)),
                arrow(3, pt(2, 2), pt(2, 1), pt(3, 1), pt(4, 1)),
                arrow(4, pt(0, 3), pt(1, 3), pt(1, 2)),
                arrow(5, pt(3, 4), pt(3, 3), pt(3, 2)),
                arrow(6, pt(5, 2), pt(5, 3), pt(5, 4), pt(4, 4)),
                arrow(7, pt(1, 5), pt(2, 5), pt(3, 5), pt(4, 5), pt(5, 5))
            ),
            difficultyScore = 19,
            isHandcrafted = true
        ),

        // Level 6: 6x6 Octagon Chamber — 7 arrows
        LevelData(
            levelNumber = 6,
            width = 6,
            height = 6,
            shape = BoardShape.OCTAGON,
            arrows = listOf(
                arrow(1, pt(2, 0), pt(3, 0), pt(4, 0)),
                arrow(2, pt(1, 2), pt(1, 1), pt(2, 1)),
                arrow(3, pt(3, 2), pt(3, 1), pt(4, 1)),
                arrow(4, pt(2, 4), pt(2, 3), pt(2, 2)),
                arrow(5, pt(4, 4), pt(4, 3), pt(4, 2)),
                arrow(6, pt(0, 3), pt(1, 3), pt(1, 4)),
                arrow(7, pt(3, 5), pt(3, 4), pt(3, 3))
            ),
            difficultyScore = 22,
            isHandcrafted = true
        ),

        // Level 7: 7x7 Weaver — 8 arrows
        LevelData(
            levelNumber = 7,
            width = 7,
            height = 7,
            arrows = listOf(
                arrow(1, pt(4, 0), pt(5, 0), pt(6, 0)),
                arrow(2, pt(2, 1), pt(2, 0), pt(3, 0)),
                arrow(3, pt(0, 2), pt(1, 2), pt(1, 1), pt(1, 0)),
                arrow(4, pt(3, 3), pt(3, 2), pt(3, 1), pt(4, 1), pt(5, 1)),
                arrow(5, pt(6, 3), pt(6, 2), pt(6, 1)),
                arrow(6, pt(2, 5), pt(2, 4), pt(2, 3), pt(2, 2)),
                arrow(7, pt(4, 5), pt(4, 4), pt(4, 3), pt(5, 3), pt(5, 4)),
                arrow(8, pt(0, 6), pt(1, 6), pt(2, 6), pt(3, 6), pt(4, 6))
            ),
            difficultyScore = 26,
            isHandcrafted = true
        ),

        // Level 8: 7x7 Crossroad — 8 arrows
        LevelData(
            levelNumber = 8,
            width = 7,
            height = 7,
            shape = BoardShape.CROSS,
            arrows = listOf(
                arrow(1, pt(3, 1), pt(3, 0)),
                arrow(2, pt(2, 2), pt(2, 1), pt(2, 0)),
                arrow(3, pt(4, 2), pt(4, 1), pt(4, 0)),
                arrow(4, pt(1, 3), pt(2, 3), pt(3, 3)),
                arrow(5, pt(5, 3), pt(4, 3), pt(4, 4)),
                arrow(6, pt(0, 4), pt(1, 4), pt(2, 4), pt(2, 5)),
                arrow(7, pt(3, 6), pt(3, 5), pt(3, 4)),
                arrow(8, pt(6, 4), pt(5, 4), pt(5, 5))
            ),
            difficultyScore = 30,
            isHandcrafted = true
        )
    )

    fun getOrNull(levelNumber: Int): LevelData? =
        levels.firstOrNull { it.levelNumber == levelNumber }
}
