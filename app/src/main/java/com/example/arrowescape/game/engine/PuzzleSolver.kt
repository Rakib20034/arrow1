package com.example.arrowescape.game.engine

import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GridPoint
import com.example.arrowescape.game.models.LevelData
import kotlin.math.max

data class HintResult(
    val arrowId: Int,
    val direction: Direction,
    val rayCells: List<GridPoint>,
    val unblocksCount: Int
)

data class SolverResult(
    val isSolvable: Boolean,
    val solutionOrder: List<Int>,
    val initialRemovableIds: List<Int>,
    val waveCount: Int,
    val maxChainDepth: Int,
    val averageBranchingFactor: Float,
    val hasCycles: Boolean,
    val statesExplored: Int
)

object PuzzleSolver {

    /**
     * Validates and analyzes [level] using dependency graph construction + memoized state-hashed
     * DFS search. Must be called off the main thread for large batches of generated boards.
     */
    fun solve(level: LevelData): SolverResult {
        val arrows = level.arrows.map { Arrow.fromData(it) }
        if (arrows.isEmpty()) {
            return SolverResult(
                isSolvable = true,
                solutionOrder = emptyList(),
                initialRemovableIds = emptyList(),
                waveCount = 0,
                maxChainDepth = 0,
                averageBranchingFactor = 0f,
                hasCycles = false,
                statesExplored = 1
            )
        }

        // Check duplicate cell occupancy across arrows
        val seenCells = HashSet<GridPoint>()
        for (arrow in arrows) {
            for (cell in arrow.cells) {
                if (!seenCells.add(cell)) {
                    return SolverResult(
                        isSolvable = false,
                        solutionOrder = emptyList(),
                        initialRemovableIds = emptyList(),
                        waveCount = 0,
                        maxChainDepth = 0,
                        averageBranchingFactor = 0f,
                        hasCycles = true,
                        statesExplored = 0
                    )
                }
            }
        }

        // Build full blocking dependencies:
        // edge blockerId -> blockedId means blockerId sits on blockedId's exit ray.
        val arrowById = arrows.associateBy { it.id }
        val dependents = HashMap<Int, MutableSet<Int>>() // blocker -> set of arrows it blocks
        val blockersOf = HashMap<Int, MutableSet<Int>>() // arrow -> set of blockers on its ray
        for (a in arrows) {
            dependents[a.id] = LinkedHashSet()
            blockersOf[a.id] = LinkedHashSet()
        }

        val cellOwner = HashMap<GridPoint, Int>(seenCells.size * 2)
        for (a in arrows) {
            for (c in a.cells) cellOwner[c] = a.id
        }

        var selfBlocked = false
        for (arrow in arrows) {
            var step = 1
            while (true) {
                val probe = GridPoint(
                    arrow.head.x + arrow.direction.dx * step,
                    arrow.head.y + arrow.direction.dy * step
                )
                if (probe.x !in 0 until level.width || probe.y !in 0 until level.height) break
                if (probe in level.blockedCells) {
                    selfBlocked = true
                    break
                }
                val ownerId = cellOwner[probe]
                if (ownerId == arrow.id) {
                    val selfIndex = arrow.cells.indexOf(probe)
                    if (selfIndex >= step) {
                        selfBlocked = true
                        break
                    }
                } else if (ownerId != null) {
                    blockersOf.getValue(arrow.id).add(ownerId)
                    dependents.getValue(ownerId).add(arrow.id)
                }
                step++
            }
            if (selfBlocked) break
        }

        if (selfBlocked) {
            return SolverResult(
                isSolvable = false,
                solutionOrder = emptyList(),
                initialRemovableIds = emptyList(),
                waveCount = 0,
                maxChainDepth = 0,
                averageBranchingFactor = 0f,
                hasCycles = true,
                statesExplored = 1
            )
        }

        // Kahn's topological wave analysis
        val inDegree = HashMap<Int, Int>(arrows.size * 2)
        for (a in arrows) {
            inDegree[a.id] = blockersOf.getValue(a.id).size
        }

        val initialRemovable = arrows.filter { inDegree.getValue(it.id) == 0 }.map { it.id }
        var currentWave = initialRemovable
        var waves = 0
        var removedCount = 0
        val depthMap = HashMap<Int, Int>(arrows.size * 2)
        for (id in currentWave) depthMap[id] = 1

        while (currentWave.isNotEmpty()) {
            waves++
            val nextWave = ArrayList<Int>()
            for (id in currentWave) {
                removedCount++
                val myDepth = depthMap.getValue(id)
                for (depId in dependents.getValue(id)) {
                    val deg = inDegree.getValue(depId) - 1
                    inDegree[depId] = deg
                    depthMap[depId] = max(depthMap[depId] ?: 1, myDepth + 1)
                    if (deg == 0) {
                        nextWave.add(depId)
                    }
                }
            }
            currentWave = nextWave
        }

        val hasCycles = removedCount != arrows.size
        val maxChainDepth = depthMap.values.maxOrNull() ?: 0

        if (hasCycles) {
            return SolverResult(
                isSolvable = false,
                solutionOrder = emptyList(),
                initialRemovableIds = initialRemovable,
                waveCount = waves,
                maxChainDepth = maxChainDepth,
                averageBranchingFactor = 0f,
                hasCycles = true,
                statesExplored = 1
            )
        }

        // Memoized state-hashed DFS search to confirm full state-space solvability and
        // measure branching factor.
        val idToIndex = arrows.mapIndexed { idx, arrow -> arrow.id to idx }.toMap()
        val indexToId = arrows.map { it.id }
        val blockersByIndex = Array(arrows.size) { idx ->
            blockersOf.getValue(indexToId[idx]).map { idToIndex.getValue(it) }.toIntArray()
        }
        val dependentsCountByIndex = IntArray(arrows.size) { idx ->
            dependents.getValue(indexToId[idx]).size
        }

        val failedStates = HashSet<List<Boolean>>()
        val remaining = BooleanArray(arrows.size) { true }
        val solutionIndices = ArrayList<Int>(arrows.size)
        var statesExplored = 0
        var totalBranches = 0
        var branchDecisions = 0

        fun dfs(remainingCount: Int): Boolean {
            statesExplored++
            if (remainingCount == 0) return true

            val stateKey = remaining.toList()
            if (stateKey in failedStates) return false

            val candidates = ArrayList<Int>()
            for (i in remaining.indices) {
                if (!remaining[i]) continue
                var blocked = false
                for (bIdx in blockersByIndex[i]) {
                    if (remaining[bIdx]) {
                        blocked = true
                        break
                    }
                }
                if (!blocked) candidates.add(i)
            }

            if (candidates.isEmpty()) {
                failedStates.add(stateKey)
                return false
            }

            totalBranches += candidates.size
            branchDecisions++

            // Prioritize arrows that unblock the most other arrows
            candidates.sortWith(compareByDescending<Int> { dependentsCountByIndex[it] }.thenBy { indexToId[it] })

            for (cand in candidates) {
                remaining[cand] = false
                solutionIndices.add(cand)
                if (dfs(remainingCount - 1)) return true
                solutionIndices.removeAt(solutionIndices.lastIndex)
                remaining[cand] = true
            }

            failedStates.add(stateKey)
            return false
        }

        val solvable = dfs(arrows.size)
        val avgBranching = if (branchDecisions > 0) totalBranches.toFloat() / branchDecisions else 0f

        return SolverResult(
            isSolvable = solvable,
            solutionOrder = solutionIndices.map { indexToId[it] },
            initialRemovableIds = initialRemovable,
            waveCount = waves,
            maxChainDepth = maxChainDepth,
            averageBranchingFactor = avgBranching,
            hasCycles = false,
            statesExplored = statesExplored
        )
    }

    /**
     * Finds the best currently removable arrow using the actual collision engine.
     * Prioritizes the arrow that unblocks the largest number of blocked arrows.
     */
    fun findHint(
        arrows: List<Arrow>,
        boardWidth: Int,
        boardHeight: Int,
        blockedCells: Set<GridPoint> = emptySet()
    ): HintResult? {
        if (arrows.isEmpty()) return null

        val evaluations = arrows.associate { arrow ->
            arrow.id to CollisionDetector.evaluateExit(
                arrow = arrow,
                activeArrows = arrows,
                boardWidth = boardWidth,
                boardHeight = boardHeight,
                blockedCells = blockedCells
            )
        }

        val clearArrows = arrows.filter { evaluations[it.id] is ExitEvaluation.Clear }
        if (clearArrows.isEmpty()) return null

        val best = clearArrows.maxWithOrNull(
            compareBy<Arrow> { candidate ->
                arrows.count { other ->
                    other.id != candidate.id &&
                        other.id !in clearArrows.map { it.id } &&
                        candidate.cellSet.any { cell ->
                            val eval = evaluations[other.id]
                            eval is ExitEvaluation.Blocked && eval.rayCells.contains(cell) ||
                                (eval is ExitEvaluation.Blocked && eval.collisionCell == cell)
                        }
                }
            }.thenByDescending { -it.id }
        ) ?: clearArrows.first()

        val clearEval = evaluations[best.id] as ExitEvaluation.Clear
        val unblocks = arrows.count { other ->
            if (other.id == best.id) return@count false
            val afterRemoval = arrows.filter { it.id != best.id }
            val wasBlocked = evaluations[other.id] is ExitEvaluation.Blocked
            val nowClear = CollisionDetector.evaluateExit(
                other, afterRemoval, boardWidth, boardHeight, blockedCells
            ) is ExitEvaluation.Clear
            wasBlocked && nowClear
        }

        return HintResult(
            arrowId = best.id,
            direction = best.direction,
            rayCells = clearEval.rayCells,
            unblocksCount = unblocks
        )
    }

    /**
     * Returns all currently extractable arrows and their clear exit rays for X-Ray Scan.
     */
    fun findAllClearArrows(
        arrows: List<Arrow>,
        boardWidth: Int,
        boardHeight: Int,
        blockedCells: Set<GridPoint> = emptySet()
    ): List<HintResult> {
        if (arrows.isEmpty()) return emptyList()
        val results = ArrayList<HintResult>()
        for (arrow in arrows) {
            val eval = CollisionDetector.evaluateExit(
                arrow = arrow,
                activeArrows = arrows,
                boardWidth = boardWidth,
                boardHeight = boardHeight,
                blockedCells = blockedCells
            )
            if (eval is ExitEvaluation.Clear) {
                results.add(
                    HintResult(
                        arrowId = arrow.id,
                        direction = arrow.direction,
                        rayCells = eval.rayCells,
                        unblocksCount = 0
                    )
                )
            }
        }
        return results
    }
}
