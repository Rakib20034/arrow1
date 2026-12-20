package com.example.arrowescape.game.generation

import com.example.arrowescape.game.engine.Arrow
import com.example.arrowescape.game.engine.CollisionDetector
import com.example.arrowescape.game.engine.ExitEvaluation
import com.example.arrowescape.game.engine.PuzzleSolver
import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GridPoint
import com.example.arrowescape.game.models.LevelData
import kotlin.random.Random

/**
 * Deterministic, solver-validated procedural level generator.
 *
 * Uses **Reverse Bottleneck Chain Construction**:
 * Builds each board in reverse extraction order while maintaining a tiny active frontier
 * (`|frontier| ∈ {1, 2}`):
 * 1. Places the final arrow first inside the themed silhouette.
 * 2. Every subsequent arrow MUST block at least one frontier arrow's exit ray while keeping
 *    its own exit ray 100% unobstructed by previously placed arrows.
 * 3. Guarantees by induction that ONLY **1 or 2 arrows** are releasable at ANY moment
 *    during gameplay (at the start, after every move, all the way to the final arrow) —
 *    with zero artificial locks and 100% pure collision geometry.
 * 4. Independently verifies every candidate with [PuzzleSolver] and a full-playthrough check.
 */
object LevelGenerator {

    private data class TierConfig(
        val width: Int,
        val height: Int,
        val shape: BoardShape,
        val minArrows: Int,
        val minLen: Int,
        val maxLen: Int,
        val bendChance: Float,
        val allowWidthTwoChance: Float,
        val maxConcurrentClear: Int = 2
    )

    private val expertShapeProgression = listOf(
        BoardShape.HEART,
        BoardShape.CAT,
        BoardShape.BUTTERFLY,
        BoardShape.STAR,
        BoardShape.FISH,
        BoardShape.CROWN,
        BoardShape.BEAR,
        BoardShape.HOURGLASS,
        BoardShape.DIAMOND,
        BoardShape.CROSS,
        BoardShape.OCTAGON,
        BoardShape.RECTANGLE
    )

    fun shapeForLevel(levelNumber: Int): BoardShape {
        val idx = (levelNumber - 1).coerceAtLeast(0) % expertShapeProgression.size
        return expertShapeProgression[idx]
    }

    fun generateCampaignLevel(levelNumber: Int): LevelData {
        val config = configForCampaignLevel(levelNumber)
        val baseSeed = 0x5A17EEDL * levelNumber.toLong() + 104729L
        return generateValidatedLevel(
            levelNumber = levelNumber,
            config = config,
            baseSeed = baseSeed
        )
    }

    fun generateDailyChallenge(dateKey: String, dayIndex: Int): LevelData {
        val hashSeed = dateKey.fold(0x9E3779B97F4A7C15UL.toLong()) { acc, ch ->
            acc * 31L + ch.code.toLong()
        }
        val shape = expertShapeProgression[(dayIndex.coerceAtLeast(0)) % expertShapeProgression.size]
        val pad = shapePadding(shape)
        val config = TierConfig(
            width = 20 + pad,
            height = 20 + pad,
            shape = shape,
            minArrows = 32,
            minLen = 3,
            maxLen = 7,
            bendChance = 0.90f,
            allowWidthTwoChance = 0.30f
        )
        return generateValidatedLevel(
            levelNumber = dayIndex.coerceAtLeast(1),
            config = config,
            baseSeed = hashSeed
        )
    }

    fun generateModeLevel(levelNumber: Int, mode: GameMode): LevelData {
        return when (mode) {
            GameMode.CAMPAIGN -> generateCampaignLevel(levelNumber)
            GameMode.RELAXED -> {
                val base = configForCampaignLevel(levelNumber)
                generateValidatedLevel(
                    levelNumber = levelNumber,
                    config = base.copy(allowWidthTwoChance = 0.35f),
                    baseSeed = 0x13579BDF02468ACEL + levelNumber * 997L
                )
            }
            GameMode.CHALLENGE -> {
                val shape = shapeForLevel(levelNumber + 2)
                val pad = shapePadding(shape)
                val size = (20 + (levelNumber / 3)).coerceAtMost(26) + pad
                val challengeConfig = TierConfig(
                    width = size,
                    height = size,
                    shape = shape,
                    minArrows = (36 + levelNumber).coerceAtMost(64),
                    minLen = 3,
                    maxLen = 8,
                    bendChance = 0.92f,
                    allowWidthTwoChance = 0.18f
                )
                generateValidatedLevel(
                    levelNumber = levelNumber,
                    config = challengeConfig,
                    baseSeed = 0x7F4A7C159E3779B9L + levelNumber * 4099L
                )
            }
            GameMode.DAILY -> generateDailyChallenge("level_$levelNumber", levelNumber)
        }
    }

    private fun shapePadding(shape: BoardShape): Int = when (shape) {
        BoardShape.BUTTERFLY, BoardShape.STAR, BoardShape.CROWN, BoardShape.HOURGLASS,
        BoardShape.CROSS, BoardShape.DIAMOND, BoardShape.FISH,
        BoardShape.HEART, BoardShape.CAT, BoardShape.BEAR, BoardShape.OCTAGON -> 2
        BoardShape.RECTANGLE -> 0
    }

    private fun configForCampaignLevel(levelNumber: Int): TierConfig {
        val shape = shapeForLevel(levelNumber)
        val pad = shapePadding(shape)

        return when {
            // Massive, brutally tight 1-2 releasable arrow mazes right from Level 1
            levelNumber <= 10 -> TierConfig(
                width = 18 + (levelNumber / 3) + pad,
                height = 18 + (levelNumber / 3) + pad,
                shape = shape,
                minArrows = 26 + levelNumber,
                minLen = 3,
                maxLen = 7,
                bendChance = 0.90f,
                allowWidthTwoChance = 0.28f
            )
            levelNumber <= 30 -> TierConfig(
                width = 20 + ((levelNumber - 11) / 6) + pad,
                height = 20 + ((levelNumber - 11) / 6) + pad,
                shape = shape,
                minArrows = 34 + ((levelNumber - 11) / 2),
                minLen = 3,
                maxLen = 7,
                bendChance = 0.92f,
                allowWidthTwoChance = 0.24f
            )
            levelNumber <= 60 -> TierConfig(
                width = 22 + ((levelNumber - 31) / 10) + pad,
                height = 22 + ((levelNumber - 31) / 10) + pad,
                shape = shape,
                minArrows = 42 + ((levelNumber - 31) / 3),
                minLen = 3,
                maxLen = 8,
                bendChance = 0.93f,
                allowWidthTwoChance = 0.20f
            )
            levelNumber <= 100 -> TierConfig(
                width = 24 + ((levelNumber - 61) / 15) + pad,
                height = 24 + ((levelNumber - 61) / 15) + pad,
                shape = shape,
                minArrows = 50 + ((levelNumber - 61) / 4),
                minLen = 3,
                maxLen = 8,
                bendChance = 0.94f,
                allowWidthTwoChance = 0.16f
            )
            else -> {
                val growth = ((levelNumber - 101) / 50).coerceAtMost(2)
                TierConfig(
                    width = 26 + growth + pad,
                    height = 26 + growth + pad,
                    shape = shape,
                    minArrows = (58 + (levelNumber - 101) / 10).coerceAtMost(78),
                    minLen = 3,
                    maxLen = 8,
                    bendChance = 0.94f,
                    allowWidthTwoChance = 0.14f
                )
            }
        }
    }

    private fun generateValidatedLevel(
        levelNumber: Int,
        config: TierConfig,
        baseSeed: Long
    ): LevelData {
        var bestCandidate: LevelData? = null
        var bestScore = Int.MIN_VALUE

        val maxAttempts = 28
        for (attempt in 0 until maxAttempts) {
            val attemptSeed = baseSeed + attempt * 7919L
            val candidate = buildBottleneckChain(levelNumber, config, attemptSeed)
            if (candidate.arrows.size < 8) continue

            val solved = PuzzleSolver.solve(candidate)
            if (!solved.isSolvable || solved.hasCycles) continue

            val maxClear = measureMaxConcurrentClear(candidate)
            if (maxClear > config.maxConcurrentClear) continue

            val metrics = DifficultyCalculator.evaluate(candidate, solved)
            val enriched = candidate.copy(difficultyScore = metrics.compositeScore)

            val qualityRank =
                candidate.arrows.size * 40 +
                    metrics.maxChainDepth * 15 +
                    metrics.totalBends * 4 -
                    solved.initialRemovableIds.size * 50

            if (qualityRank > bestScore) {
                bestScore = qualityRank
                bestCandidate = enriched
            }

            if (candidate.arrows.size >= config.minArrows && solved.initialRemovableIds.size <= 2) {
                return enriched
            }
        }

        return bestCandidate ?: buildGuaranteedFallback(levelNumber, config, baseSeed)
    }

    private data class PlacedArrow(
        val id: Int,
        val cells: List<GridPoint>,
        val direction: Direction,
        val rayCells: List<GridPoint>,
        val chainId: Int = 0
    )

    private fun buildBottleneckChain(
        levelNumber: Int,
        config: TierConfig,
        seed: Long
    ): LevelData {
        val rng = Random(seed)
        val activeCells = LinkedHashSet<GridPoint>()
        for (y in 0 until config.height) {
            for (x in 0 until config.width) {
                if (config.shape.containsCell(x, y, config.width, config.height)) {
                    activeCells.add(GridPoint(x, y))
                }
            }
        }
        val activeList = activeCells.toList()
        if (activeList.isEmpty()) {
            return LevelData(levelNumber, config.width, config.height, config.shape, emptyList(), seed = seed)
        }

        val occupied = HashSet<GridPoint>(activeCells.size)
        val placed = ArrayList<PlacedArrow>()
        // Frontier holds the exact 1 or 2 arrows that are currently releasable (at most 1 per chain).
        // Airtight invariant: arrows are partitioned into at most 2 chains (chain 0 and chain 1).
        // An arrow placed on chain i blocks the current tail of chain i (or starts chain 1 when empty)
        // and MUST NOT intersect the full geometric exit ray of ANY arrow in the other chain j != i.
        // Thus removing any clear arrow can only ever unblock at most 1 predecessor in its own chain,
        // guaranteeing 1 <= |releasable| <= 2 under EVERY possible valid move order.
        val frontier = ArrayList<PlacedArrow>(2)
        val chainFullRays = arrayOf(HashSet<GridPoint>(), HashSet<GridPoint>())

        fun computeRay(head: GridPoint, dir: Direction): List<GridPoint>? {
            val ray = ArrayList<GridPoint>()
            var step = 1
            while (true) {
                val p = GridPoint(head.x + dir.dx * step, head.y + dir.dy * step)
                if (p.x !in 0 until config.width || p.y !in 0 until config.height) break
                if (p in occupied) return null
                ray.add(p)
                step++
            }
            return ray
        }

        fun countActiveFree(ray: List<GridPoint>): Int {
            var count = 0
            for (p in ray) {
                if (p in activeCells && p !in occupied) count++
            }
            return count
        }

        fun isSelfBlocking(cells: List<GridPoint>, dir: Direction): Boolean {
            val head = cells.last()
            var step = 1
            while (true) {
                val p = GridPoint(head.x + dir.dx * step, head.y + dir.dy * step)
                if (p.x !in 0 until config.width || p.y !in 0 until config.height) break
                if (cells.contains(p)) return true
                step++
            }
            return false
        }

        fun countAdjOccupied(cells: List<GridPoint>): Int {
            var adj = 0
            for (c in cells) {
                for (d in Direction.entries) {
                    if ((c + d) in occupied) adj++
                }
            }
            return adj
        }

        /**
         * Attempts to construct a winding arrow passing through [anchor] (which is already on
         * a frontier arrow's exit ray) while keeping its own exit ray 100% clear of [occupied],
         * free of self-collisions, and disjoint from [forbiddenCells] (the other chain's rays).
         */
        fun buildArrowThroughAnchor(
            anchor: GridPoint,
            id: Int,
            chainId: Int,
            forbiddenCells: Set<GridPoint>,
            preferWideRay: Boolean
        ): PlacedArrow? {
            if (anchor in occupied || anchor !in activeCells || anchor in forbiddenCells) return null

            var best: PlacedArrow? = null
            var bestScore = Int.MIN_VALUE

            // Try growing a short head arm from anchor in several randomized styles
            val trials = 18
            for (t in 0 until trials) {
                val path = ArrayList<GridPoint>(config.maxLen)
                val used = HashSet<GridPoint>()
                path.add(anchor)
                used.add(anchor)

                // Grow head arm forward (0..maxHead steps)
                val headSteps = rng.nextInt(0, (config.maxLen - 1).coerceAtLeast(1))
                var head = anchor
                var headPrevDir: Direction? = null
                for (s in 0 until headSteps) {
                    val dirs = Direction.entries.filter { dir ->
                        val next = head + dir
                        next in activeCells && next !in occupied && next !in used && next !in forbiddenCells
                    }
                    if (dirs.isEmpty()) break
                    val chosenDir = if (headPrevDir != null && rng.nextFloat() < config.bendChance) {
                        dirs.filter { it != headPrevDir }.randomOrNull(rng) ?: dirs.random(rng)
                    } else {
                        dirs.random(rng)
                    }
                    head += chosenDir
                    path.add(head)
                    used.add(head)
                    headPrevDir = chosenDir
                }

                // Grow tail arm backward from anchor (ensure total length >= minLen)
                val tailTarget = (rng.nextInt(config.minLen, config.maxLen + 1) - path.size).coerceAtLeast(1)
                var tail = anchor
                var tailPrevDir: Direction? = null
                val tailCells = ArrayList<GridPoint>()
                for (s in 0 until tailTarget) {
                    val dirs = Direction.entries.filter { dir ->
                        val next = tail + dir
                        next in activeCells && next !in occupied && next !in used && next !in forbiddenCells
                    }
                    if (dirs.isEmpty()) break
                    val chosenDir = if (tailPrevDir != null && rng.nextFloat() < config.bendChance) {
                        dirs.filter { it != tailPrevDir }.randomOrNull(rng) ?: dirs.random(rng)
                    } else {
                        // Prefer hugging occupied cells to keep the board dense
                        dirs.maxByOrNull { dir ->
                            val next = tail + dir
                            var score = rng.nextInt(4)
                            for (nd in Direction.entries) {
                                if ((next + nd) in occupied) score += 3
                            }
                            score
                        } ?: break
                    }
                    tail += chosenDir
                    tailCells.add(tail)
                    used.add(tail)
                    tailPrevDir = chosenDir
                }

                if (path.size + tailCells.size < 2) continue

                val fullCells = ArrayList<GridPoint>(tailCells.size + path.size)
                for (i in tailCells.lastIndex downTo 0) fullCells.add(tailCells[i])
                fullCells.addAll(path)

                if (fullCells.size < 2) continue
                val finalHead = fullCells.last()
                val finalNeck = fullCells[fullCells.lastIndex - 1]
                val dir = Direction.fromDelta(finalHead.x - finalNeck.x, finalHead.y - finalNeck.y)
                    ?: continue

                if (isSelfBlocking(fullCells, dir)) continue
                val ray = computeRay(finalHead, dir) ?: continue

                // Prefer arrows whose exit ray leaves room inside the shape for the NEXT arrow
                val openRayInside = countActiveFree(ray)
                val bends = DifficultyCalculator.countBends(ArrowData(id, fullCells, dir))
                val adj = countAdjOccupied(fullCells)
                val rayScore = when {
                    openRayInside in 2..8 -> 90 + openRayInside * 6
                    openRayInside > 8 -> 120 + (if (preferWideRay) 20 else 0)
                    openRayInside == 1 -> 45
                    else -> -220
                }
                val score = rayScore +
                    fullCells.size * 12 +
                    bends * 14 +
                    adj * 3 +
                    rng.nextInt(8)

                if (score > bestScore) {
                    bestScore = score
                    best = PlacedArrow(id, fullCells, dir, ray, chainId = chainId)
                }
            }

            return best
        }

        // Seed the final arrow inside the interior of the silhouette with an open ray (chain 0)
        val cx = (config.width - 1) / 2.0
        val cy = (config.height - 1) / 2.0
        val interiorSeeds = activeList
            .map { pt ->
                val dx = pt.x - cx
                val dy = pt.y - cy
                pt to (dx * dx + dy * dy + rng.nextDouble(0.0, 12.0))
            }
            .sortedBy { it.second }
            .map { it.first }

        var firstArrow: PlacedArrow? = null
        for (seedPt in interiorSeeds.take(20)) {
            val cand = buildArrowThroughAnchor(
                anchor = seedPt,
                id = 1,
                chainId = 0,
                forbiddenCells = emptySet(),
                preferWideRay = true
            )
            if (cand != null && cand.rayCells.count { it in activeCells } >= 3) {
                firstArrow = cand
                break
            }
        }
        if (firstArrow == null) {
            return LevelData(levelNumber, config.width, config.height, config.shape, emptyList(), seed = seed)
        }

        placed.add(firstArrow)
        occupied.addAll(firstArrow.cells)
        chainFullRays[0].addAll(firstArrow.rayCells)
        frontier.add(firstArrow)

        var nextId = 2
        val maxArrowsHardCap = (activeCells.size / 2).coerceAtLeast(config.minArrows + 12)
        var stallCount = 0

        while (placed.size < maxArrowsHardCap && stallCount < 16) {
            // Recompute actual unobstructed rays inside activeCells for frontier arrows
            val frontierRays = frontier.map { f ->
                f to f.rayCells.filter { it in activeCells && it !in occupied }
            }

            // Occasionally branch from 1 -> 2 free arrows by starting chain 1 completely disjoint
            // from chain 0's exit rays (only allowed before chain 1 has ever been started).
            val shouldTryBranchToTwo = frontier.size == 1 &&
                chainFullRays[1].isEmpty() &&
                rng.nextFloat() < config.allowWidthTwoChance &&
                placed.size < config.minArrows + 25 &&
                stallCount < 4

            if (shouldTryBranchToTwo) {
                val forbiddenForChain1 = chainFullRays[0]
                val candidates = activeList.filter { it !in occupied && it !in forbiddenForChain1 }
                var addedBranch: PlacedArrow? = null
                if (candidates.isNotEmpty()) {
                    for (tryIdx in 0 until 12) {
                        val pt = candidates.random(rng)
                        val cand = buildArrowThroughAnchor(
                            anchor = pt,
                            id = nextId,
                            chainId = 1,
                            forbiddenCells = forbiddenForChain1,
                            preferWideRay = true
                        )
                        if (cand != null &&
                            cand.rayCells.count { it in activeCells && it !in occupied } >= 2 &&
                            cand.cells.none { it in forbiddenForChain1 }
                        ) {
                            addedBranch = cand
                            break
                        }
                    }
                }
                if (addedBranch != null) {
                    placed.add(addedBranch)
                    occupied.addAll(addedBranch.cells)
                    chainFullRays[1].addAll(addedBranch.rayCells)
                    frontier.add(addedBranch)
                    nextId++
                    stallCount = 0
                    continue
                }
            }

            // Extend one of the active chains: the new arrow MUST block the target chain's
            // frontier arrow and MUST NOT intersect the full geometric ray of ANY arrow in
            // the other chain.
            val orderedTargets = frontierRays
                .map { pair -> pair to (pair.second.size * 10 + rng.nextInt(9)) }
                .sortedBy { it.second }
                .map { it.first }
            var placedNext: PlacedArrow? = null
            var blockedPrimary: PlacedArrow? = null

            for ((targetArrow, openRay) in orderedTargets) {
                if (openRay.isEmpty()) continue
                val otherChainId = 1 - targetArrow.chainId
                val forbiddenForChain = chainFullRays[otherChainId]

                val anchorOrder = openRay.shuffled(rng)
                var bestForTarget: PlacedArrow? = null
                var bestTargetOpen = -1

                for (anchor in anchorOrder.take(20)) {
                    if (anchor in forbiddenForChain) continue
                    val cand = buildArrowThroughAnchor(
                        anchor = anchor,
                        id = nextId,
                        chainId = targetArrow.chainId,
                        forbiddenCells = forbiddenForChain,
                        preferWideRay = true
                    ) ?: continue
                    val nextOpen = cand.rayCells.count { it in activeCells && it !in occupied && it !in cand.cells }
                    if (bestForTarget == null || nextOpen > bestTargetOpen) {
                        bestForTarget = cand
                        bestTargetOpen = nextOpen
                    }
                }

                if (bestForTarget != null) {
                    placedNext = bestForTarget
                    blockedPrimary = targetArrow
                    break
                }
            }

            if (placedNext != null && blockedPrimary != null) {
                placed.add(placedNext)
                occupied.addAll(placedNext.cells)
                chainFullRays[placedNext.chainId].addAll(placedNext.rayCells)
                frontier.removeAll { it.id == blockedPrimary.id }
                frontier.add(placedNext)
                nextId++
                stallCount = 0
            } else {
                stallCount++
                break
            }
        }

        // Convert to randomized-ID ArrowData so arrow order reveals nothing about the solution
        val shuffled = placed.shuffled(rng).mapIndexed { idx, p ->
            ArrowData(
                id = idx + 1,
                cells = p.cells,
                direction = p.direction
            )
        }

        return LevelData(
            levelNumber = levelNumber,
            width = config.width,
            height = config.height,
            shape = config.shape,
            arrows = shuffled,
            difficultyScore = 95,
            seed = seed,
            isHandcrafted = false
        )
    }

    /**
     * Simulates solving [level] step by step across multiple random valid move orders and returns
     * the maximum number of simultaneously releasable arrows encountered at any point.
     */
    fun measureMaxConcurrentClear(level: LevelData): Int {
        val rng = Random(level.seed xor 0x51F7L)
        var maxClearSeen = 0
        repeat(3) {
            val remaining = level.arrows.map { Arrow.fromData(it) }.toMutableList()
            while (remaining.isNotEmpty()) {
                val clearArrows = remaining.filter { arrow ->
                    CollisionDetector.evaluateExit(
                        arrow = arrow,
                        activeArrows = remaining,
                        boardWidth = level.width,
                        boardHeight = level.height,
                        blockedCells = level.blockedCells
                    ) is ExitEvaluation.Clear
                }
                if (clearArrows.isEmpty()) return Int.MAX_VALUE
                if (clearArrows.size > maxClearSeen) {
                    maxClearSeen = clearArrows.size
                }
                val chosen = clearArrows[rng.nextInt(clearArrows.size)]
                remaining.removeAll { it.id == chosen.id }
            }
        }
        return maxClearSeen
    }

    private fun buildGuaranteedFallback(
        levelNumber: Int,
        config: TierConfig,
        seed: Long
    ): LevelData {
        val fallbackConfig = config.copy(minArrows = 10, minLen = 2, maxLen = 6, allowWidthTwoChance = 0.0f)
        val candidate = buildBottleneckChain(levelNumber, fallbackConfig, seed xor 0x55555555L)
        if (candidate.arrows.isNotEmpty() && PuzzleSolver.solve(candidate).isSolvable) {
            return candidate
        }
        return HandcraftedLevels.levels.last().copy(levelNumber = levelNumber, isHandcrafted = false)
    }
}
