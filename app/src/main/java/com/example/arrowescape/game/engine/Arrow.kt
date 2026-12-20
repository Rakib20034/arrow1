package com.example.arrowescape.game.engine

import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GridPoint

data class Arrow(
    val id: Int,
    val cells: List<GridPoint>,
    val direction: Direction
) {
    val tail: GridPoint = cells.first()
    val head: GridPoint = cells.last()
    val cellSet: Set<GridPoint> = cells.toHashSet()
    val pathSegmentCount: Int = cells.size - 1

    init {
        require(cells.size >= 2) { "Arrow $id must have at least 2 cells." }
        for (i in 0 until cells.lastIndex) {
            val dist = cells[i].manhattanDistance(cells[i + 1])
            require(dist == 1) {
                "Arrow $id has non-adjacent cells at index $i: ${cells[i]} -> ${cells[i + 1]}"
            }
        }
        require(cellSet.size == cells.size) { "Arrow $id contains duplicate self-intersecting cells." }
        val tailToHeadDir = Direction.fromDelta(
            head.x - cells[cells.lastIndex - 1].x,
            head.y - cells[cells.lastIndex - 1].y
        )
        require(tailToHeadDir == direction) {
            "Arrow $id direction $direction does not match final segment direction $tailToHeadDir"
        }
    }

    fun toData(): ArrowData = ArrowData(id = id, cells = cells, direction = direction)

    companion object {
        fun fromData(data: ArrowData): Arrow = Arrow(
            id = data.id,
            cells = data.cells,
            direction = data.direction
        )
    }
}
