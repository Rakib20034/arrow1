package com.example.arrowescape.game.generation

import com.example.arrowescape.game.engine.PuzzleSolver
import com.example.arrowescape.game.models.ArrowData
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.Direction
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GridPoint
import com.example.arrowescape.game.models.LevelData
import kotlin.math.max
import kotlin.random.Random

/**
 * Deterministic, solver-validated procedural level generator.
 *
 * Uses **Dense Path Partitioning + Dependency-Guided Peeling**:
 * 1. Packs the active board silhouette nearly edge-to-edge with disjoint winding bent paths.
 * 2. Peels paths in extraction order, prioritizing inward-facing orientations that pass through
 *    already-peeled paths so that initial free moves are kept ultra-scarce (typically 1-3 arrows)
 *    and dependency chains reach 7-18+ sequential steps right from Level 1.
 * 3. Independently verifies every candidate with [PuzzleSolver].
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
        val minChainDepth: Int,
        val maxInitialFree: Int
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
            width = 16 + pad,
            height = 16 + pad,
            shape = shape,
            minArrows = 38,
            minLen = 3,
            maxLen = 6,
            bendChance = 0.94f,
            minChainDepth = 12,
            maxInitialFree = 2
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
                val relaxedConfig = base.copy(
                    minChainDepth = (base.minChainDepth - 2).coerceAtLeast(8),
                    maxInitialFree = base.maxInitialFree + 1
                )
                generateValidatedLevel(
                    levelNumber = levelNumber,
                    config = relaxedConfig,
                    baseSeed = 0x13579BDF02468ACEL + levelNumber * 997L
                )
            }
            GameMode.CHALLENGE -> {
                val shape = shapeForLevel(levelNumber + 2)
                val pad = shapePadding(shape)
                val size = (16 + (levelNumber / 4)).coerceAtMost(20) + pad
                val challengeConfig = TierConfig(
                    width = size,
                    height = size,
                    shape = shape,
                    minArrows = (40 + levelNumber).coerceAtMost(68),
                    minLen = 3,
                    maxLen = 7,
                    bendChance = 0.95f,
                    minChainDepth = (13 + levelNumber / 3).coerceAtMost(18),
                    maxInitialFree = 1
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
            // Levels 1-10: Dense expert-master boards right from Level 1
            levelNumber <= 10 -> TierConfig(
                width = 14 + (levelNumber / 4) + pad,
                height = 14 + (levelNumber / 4) + pad,
                shape = shape,
                minArrows = 30 + levelNumber,
                minLen = 3,
                maxLen = 6,
                bendChance = 0.94f,
                minChainDepth = 10,
                maxInitialFree = 2
            )
            levelNumber <= 30 -> TierConfig(
                width = 15 + ((levelNumber - 11) / 8) + pad,
                height = 15 + ((levelNumber - 11) / 8) + pad,
                shape = shape,
                minArrows = 36 + ((levelNumber - 11) / 3),
                minLen = 3,
                maxLen = 6,
                bendChance = 0.95f,
                minChainDepth = 12,
                maxInitialFree = 2
            )
            levelNumber <= 60 -> TierConfig(
                width = 17 + ((levelNumber - 31) / 15) + pad,
                height = 17 + ((levelNumber - 31) / 15) + pad,
                shape = shape,
                minArrows = 44 + ((levelNumber - 31) / 5),
                minLen = 3,
                maxLen = 7,
                bendChance = 0.95f,
                minChainDepth = 14,
                maxInitialFree = 2
            )
            levelNumber <= 100 -> TierConfig(
                width = 18 + ((levelNumber - 61) / 20) + pad,
                height = 18 + ((levelNumber - 61) / 20) + pad,
                shape = shape,
                minArrows = 52 + ((levelNumber - 61) / 8),
                minLen = 3,
                maxLen = 7,
                bendChance = 0.96f,
                minChainDepth = 15,
                maxInitialFree = 1
            )
            else -> {
                val growth = ((levelNumber - 101) / 50).coerceAtMost(2)
                TierConfig(
                    width = 20 + growth + pad,
                    height = 20 + growth + pad,
                    shape = shape,
                    minArrows = (58 + (levelNumber - 101) / 15).coerceAtMost(75),
                    minLen = 3,
                    maxLen = 7,
                    bendChance = 0.96f,
                    minChainDepth = 16,
                    maxInitialFree = 1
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

        val maxAttempts = 32
        for (attempt in 0 until maxAttempts) {
            val attemptSeed = baseSeed + attempt * 7919L
            val candidate = constructPartitionAndPeel(levelNumber, config, attemptSeed)
            if (candidate.arrows.size < 12) continue

            val solved = PuzzleSolver.solve(candidate)
            if (!solved.isSolvable || solved.hasCycles) continue

            val metrics = DifficultyCalculator.evaluate(candidate, solved)
            val freeCount = solved.initialRemovableIds.size
            val enriched = candidate.copy(difficultyScore = metrics.compositeScore)

            val meetsTargets = candidate.arrows.size >= config.minArrows &&
                metrics.maxChainDepth >= config.minChainDepth &&
                freeCount <= config.maxInitialFree

            val scarcityBonus = when {
                freeCount == 1 -> 220
                freeCount == 2 -> 160
                freeCount == 3 -> 90
                freeCount == 4 -> 30
                else -> -freeCount * 35
            }
            val qualityRank = scarcityBonus +
                metrics.maxChainDepth * 18 +
                metrics.waveCount * 10 +
                candidate.arrows.size * 6 +
                metrics.totalBends

            if (qualityRank > bestScore) {
                bestScore = qualityRank
                bestCandidate = enriched
            }

            if (meetsTargets) {
                return enriched
            }
        }

        return bestCandidate ?: buildGuaranteedFallback(levelNumber, config, baseSeed)
    }

    private fun constructPartitionAndPeel(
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

        // Step 1: Partition activeCells into disjoint winding bent paths
        val unvisited = activeCells.toHashSet()
        val paths = ArrayList<MutableList<GridPoint>>()

        while (unvisited.isNotEmpty()) {
            // Warnsdorff-style start: pick cell with fewest unvisited neighbors
            val candidates = unvisited.toList()
            val start = candidates.minByOrNull { pt ->
                Direction.entries.count { (pt + it) in unvisited } * 10 + rng.nextInt(8)
            } ?: break

            unvisited.remove(start)
            val path = ArrayList<GridPoint>(config.maxLen)
            path.add(start)

            val targetLen = rng.nextInt(config.minLen, config.maxLen + 1)
            var current = start
            var prevDir: Direction? = null

            while (path.size < targetLen) {
                val nextMoves = Direction.entries.mapNotNull { dir ->
                    val next = current + dir
                    if (next in unvisited) {
                        val isBend = prevDir != null && dir != prevDir
                        val bendWeight = if (isBend) {
                            if (rng.nextFloat() < config.bendChance) 18 else 2
                        } else {
                            if (prevDir != null && rng.nextFloat() < config.bendChance) 2 else 14
                        }
                        val neighborFreedom = Direction.entries.count { (next + it) in unvisited }
                        // Prefer cells with fewer open neighbors to avoid stranding 1-cell islands
                        val warnsdorffWeight = (4 - neighborFreedom) * 5
                        Triple(next, dir, bendWeight + warnsdorffWeight + rng.nextInt(4))
                    } else null
                }

                if (nextMoves.isEmpty()) break
                val chosen = nextMoves.maxBy { it.third }
                unvisited.remove(chosen.first)
                path.add(chosen.first)
                current = chosen.first
                prevDir = chosen.second
            }

            if (path.size >= 2) {
                paths.add(path)
            } else {
                // Attach 1-cell orphan to an adjacent existing path if possible
                val orphan = path.first()
                var merged = false
                for (existing in paths) {
                    if (existing.first().manhattanDistance(orphan) == 1) {
                        existing.add(0, orphan)
                        merged = true
                        break
                    } else if (existing.last().manhattanDistance(orphan) == 1) {
                        existing.add(orphan)
                        merged = true
                        break
                    }
                }
                if (!merged) {
                    // Leave empty if truly isolated
                }
            }
        }

        // Step 2: Dependency-Guided Peeling to orient each path into a 100% solvable, deep-chain maze
        val pathMap = HashMap<Int, List<GridPoint>>(paths.size * 2)
        val cellOwner = HashMap<GridPoint, Int>(activeCells.size * 2)
        paths.forEachIndexed { idx, pts ->
            val id = idx + 1
            pathMap[id] = pts
            for (c in pts) cellOwner[c] = id
        }

        val remainingIds = pathMap.keys.toHashSet()
        // Track peeled paths and their dependency depth on the peeled DAG
        val peeledDepth = HashMap<Int, Int>(paths.size * 2)
        val peeledOrder = ArrayList<ArrowData>(paths.size)

        data class PeelOption(
            val pathId: Int,
            val orientedCells: List<GridPoint>,
            val dir: Direction,
            val peeledBlockersOnRay: Int,
            val maxBlockerDepth: Int,
            val bends: Int
        )

        fun evaluateOrientation(pathId: Int, rawCells: List<GridPoint>, reverse: Boolean): PeelOption? {
            val cells = if (reverse) rawCells.asReversed() else rawCells
            val head = cells.last()
            val neck = cells[cells.lastIndex - 1]
            val dir = Direction.fromDelta(head.x - neck.x, head.y - neck.y) ?: return null

            var step = 1
            var peeledHits = 0
            var maxDepth = 0
            val hitPeeled = HashSet<Int>()

            while (true) {
                val probe = GridPoint(head.x + dir.dx * step, head.y + dir.dy * step)
                if (probe.x !in 0 until config.width || probe.y !in 0 until config.height) break

                val owner = cellOwner[probe]
                if (owner == pathId) {
                    val selfIdx = cells.indexOf(probe)
                    if (selfIdx >= step) return null // Self-collision!
                } else if (owner != null) {
                    if (owner in remainingIds) {
                        return null // Currently blocked by a remaining path!
                    } else if (hitPeeled.add(owner)) {
                        peeledHits++
                        maxDepth = max(maxDepth, peeledDepth[owner] ?: 1)
                    }
                }
                step++
            }

            return PeelOption(
                pathId = pathId,
                orientedCells = cells,
                dir = dir,
                peeledBlockersOnRay = peeledHits,
                maxBlockerDepth = maxDepth,
                bends = DifficultyCalculator.countBends(ArrowData(pathId, cells, dir))
            )
        }

        while (remainingIds.isNotEmpty()) {
            val clearOptions = ArrayList<PeelOption>()
            for (id in remainingIds) {
                val pts = pathMap.getValue(id)
                evaluateOrientation(id, pts, reverse = false)?.let { clearOptions.add(it) }
                evaluateOrientation(id, pts, reverse = true)?.let { clearOptions.add(it) }
            }

            if (clearOptions.isEmpty()) break

            val chosen = if (peeledOrder.isEmpty()) {
                // First arrow out: prefer an interior/medium path with bends so peeling opens inward corridors
                clearOptions.maxBy { opt ->
                    opt.bends * 8 + opt.orientedCells.size * 3 + rng.nextInt(5)
                }
            } else {
                // Subsequent arrows: STRONGLY prefer arrows whose ray was previously blocked by
                // the deepest already-peeled arrows! That forces initialRemovableIds near 1-2!
                clearOptions.maxBy { opt ->
                    val blockedInitiallyBonus = if (opt.peeledBlockersOnRay > 0) 320 else 0
                    blockedInitiallyBonus +
                        opt.maxBlockerDepth * 60 +
                        opt.peeledBlockersOnRay * 35 +
                        opt.bends * 8 +
                        rng.nextInt(4)
                }
            }

            remainingIds.remove(chosen.pathId)
            val depth = if (chosen.peeledBlockersOnRay == 0) 1 else chosen.maxBlockerDepth + 1
            peeledDepth[chosen.pathId] = depth
            peeledOrder.add(
                ArrowData(
                    id = chosen.pathId,
                    cells = chosen.orientedCells,
                    direction = chosen.dir
                )
            )
        }

        // Re-index IDs cleanly after shuffling presentation order
        val finalArrows = peeledOrder.shuffled(rng).mapIndexed { idx, a ->
            a.copy(id = idx + 1)
        }

        return LevelData(
            levelNumber = levelNumber,
            width = config.width,
            height = config.height,
            shape = config.shape,
            arrows = finalArrows,
            difficultyScore = 80,
            seed = seed,
            isHandcrafted = false
        )
    }

    private fun buildGuaranteedFallback(
        levelNumber: Int,
        config: TierConfig,
        seed: Long
    ): LevelData {
        val candidate = constructPartitionAndPeel(
            levelNumber = levelNumber,
            config = config.copy(minArrows = 12, minLen = 2, maxLen = 6),
            seed = seed xor 0x55555555L
        )
        if (candidate.arrows.isNotEmpty() && PuzzleSolver.solve(candidate).isSolvable) {
            return candidate
        }
        return HandcraftedLevels.levels.last().copy(levelNumber = levelNumber, isHandcrafted = false)
    }
}
