package com.example.arrowescape.game.engine

import com.example.arrowescape.game.models.GridPoint

sealed class ExitEvaluation {
    data class Clear(
        val rayCells: List<GridPoint>,
        val exitSteps: Int
    ) : ExitEvaluation()

    data class Blocked(
        val blockingArrowId: Int?,
        val collisionCell: GridPoint,
        val freeStepsBeforeCollision: Int,
        val rayCells: List<GridPoint>,
        val isSelfCollision: Boolean = false
    ) : ExitEvaluation()
}

object CollisionDetector {

    /**
     * Evaluates whether [arrow] can slide along its own path and exit cleanly past the board
     * boundary in [arrow.direction], distinguishing:
     * - the arrow's own path (vacated from tail forward as head advances)
     * - other active arrows
     * - empty board space
     * - permanent obstacles / board boundary
     * - the valid exit route
     */
    fun evaluateExit(
        arrow: Arrow,
        activeArrows: Collection<Arrow>,
        boardWidth: Int,
        boardHeight: Int,
        blockedCells: Set<GridPoint> = emptySet()
    ): ExitEvaluation {
        val rayCells = ArrayList<GridPoint>()
        var step = 1

        while (true) {
            val probe = GridPoint(
                arrow.head.x + arrow.direction.dx * step,
                arrow.head.y + arrow.direction.dy * step
            )

            // Exited the logical grid bounds completely
            if (probe.x !in 0 until boardWidth || probe.y !in 0 until boardHeight) {
                return ExitEvaluation.Clear(
                    rayCells = rayCells,
                    exitSteps = step
                )
            }

            // Permanent obstacle cell on board
            if (probe in blockedCells) {
                return ExitEvaluation.Blocked(
                    blockingArrowId = null,
                    collisionCell = probe,
                    freeStepsBeforeCollision = step - 1,
                    rayCells = rayCells,
                    isSelfCollision = false
                )
            }

            // Self-collision check: after moving `step` units, the tail vacates indices [0, step)
            val selfIndex = arrow.cells.indexOf(probe)
            if (selfIndex >= step) {
                return ExitEvaluation.Blocked(
                    blockingArrowId = arrow.id,
                    collisionCell = probe,
                    freeStepsBeforeCollision = step - 1,
                    rayCells = rayCells,
                    isSelfCollision = true
                )
            }

            // Check other active arrows
            for (other in activeArrows) {
                if (other.id == arrow.id) continue
                if (probe in other.cellSet) {
                    return ExitEvaluation.Blocked(
                        blockingArrowId = other.id,
                        collisionCell = probe,
                        freeStepsBeforeCollision = step - 1,
                        rayCells = rayCells,
                        isSelfCollision = false
                    )
                }
            }

            rayCells.add(probe)
            step++
        }
    }

    /**
     * Checks if [cell] is occupied by any arrow in [arrows].
     */
    fun findArrowAtCell(cell: GridPoint, arrows: Collection<Arrow>): Arrow? =
        arrows.firstOrNull { cell in it.cellSet }
}
