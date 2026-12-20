package com.example.arrowescape.game.models

import kotlin.math.abs

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    RIGHT(1, 0),
    DOWN(0, 1),
    LEFT(-1, 0);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        RIGHT -> LEFT
        DOWN -> UP
        LEFT -> RIGHT
    }

    companion object {
        fun fromDelta(dx: Int, dy: Int): Direction? = entries.firstOrNull { it.dx == dx && it.dy == dy }
    }
}

data class GridPoint(val x: Int, val y: Int) {
    operator fun plus(dir: Direction): GridPoint = GridPoint(x + dir.dx, y + dir.dy)

    fun manhattanDistance(other: GridPoint): Int = abs(x - other.x) + abs(y - other.y)
}

enum class BoardShape(val displayName: String) {
    HEART("Love Heart"),
    CAT("Cat"),
    BUTTERFLY("Butterfly"),
    FISH("Fish"),
    BEAR("Bear"),
    STAR("Star"),
    CROWN("Crown"),
    HOURGLASS("Hourglass"),
    DIAMOND("Diamond"),
    CROSS("Cross"),
    OCTAGON("Octagon"),
    RECTANGLE("Classic");

    fun containsCell(x: Int, y: Int, width: Int, height: Int): Boolean {
        if (x !in 0 until width || y !in 0 until height) return false
        val u = (x + 0.5f) / width.toFloat()
        val v = (y + 0.5f) / height.toFloat()

        return when (this) {
            RECTANGLE -> true

            OCTAGON -> {
                val cornerX = if (width >= 7) 2 else 1
                val cornerY = if (height >= 7) 2 else 1
                val inTopLeft = x + y < cornerX
                val inTopRight = (width - 1 - x) + y < cornerX
                val inBottomLeft = x + (height - 1 - y) < cornerY
                val inBottomRight = (width - 1 - x) + (height - 1 - y) < cornerY
                !(inTopLeft || inTopRight || inBottomLeft || inBottomRight)
            }

            DIAMOND -> {
                val cx = (width - 1) / 2f
                val cy = (height - 1) / 2f
                val rx = (width / 2f).coerceAtLeast(1f)
                val ry = (height / 2f).coerceAtLeast(1f)
                (abs(x - cx) / rx) + (abs(y - cy) / ry) <= 1.15f
            }

            CROSS -> {
                val marginX = (width / 4).coerceAtLeast(1)
                val marginY = (height / 4).coerceAtLeast(1)
                val inHorizontalBar = y in marginY until (height - marginY)
                val inVerticalBar = x in marginX until (width - marginX)
                inHorizontalBar || inVerticalBar
            }

            HEART -> {
                val nx = (u - 0.5f) * 2.15f
                val ny = (0.46f - v) * 2.25f
                val a = nx * nx + ny * ny - 1f
                (a * a * a - nx * nx * ny * ny * ny) <= 0.12f
            }

            CAT -> {
                val dx = abs(u - 0.5f)
                // Round cat face in lower 72% + two pointed ears at the top
                val dyFace = (v - 0.58f) / 0.36f
                val dxFace = dx / 0.42f
                val inFace = (dxFace * dxFace + dyFace * dyFace) <= 1.0f
                // Pointed ears: x in 0.14..0.38 mirrored, narrowing upward from v=0.38 to v=0.06
                val earCenter = 0.25f
                val earHalfWidth = ((v - 0.05f) / 0.35f) * 0.15f
                val inEars = v in 0.05f..0.42f && abs(dx - earCenter) <= earHalfWidth
                // Whisker cheeks slightly wider at mid-face
                val inCheeks = v in 0.45f..0.68f && dx <= 0.46f
                inFace || inEars || inCheeks
            }

            BUTTERFLY -> {
                val dx = abs(u - 0.5f)
                // Slim thorax spine
                val inBody = dx <= 0.11f && v in 0.14f..0.86f
                // Large upper wings
                val uw = ((dx - 0.27f) / 0.22f)
                val uv = ((v - 0.32f) / 0.24f)
                val inUpperWing = dx >= 0.08f && (uw * uw + uv * uv) <= 1.05f
                // Rounded lower wings
                val lw = ((dx - 0.23f) / 0.18f)
                val lv = ((v - 0.69f) / 0.21f)
                val inLowerWing = dx >= 0.08f && (lw * lw + lv * lv) <= 1.05f
                inBody || inUpperWing || inLowerWing
            }

            FISH -> {
                // Oval body centered slightly left (u ~ 0.40) + forked/flared tail on right (u > 0.72)
                val bx = (u - 0.39f) / 0.35f
                val by = (v - 0.50f) / 0.33f
                val inBody = (bx * bx + by * by) <= 1.0f
                // Dorsal & ventral fins near u ~ 0.38
                val inTopFin = u in 0.30f..0.52f && v in 0.10f..0.24f
                // Flared tail triangle on the right
                val tailDist = u - 0.68f
                val tailHalfHeight = 0.08f + tailDist * 1.15f
                val inTail = u in 0.68f..0.95f && abs(v - 0.50f) <= tailHalfHeight
                inBody || inTopFin || inTail
            }

            BEAR -> {
                val dx = abs(u - 0.5f)
                // Large round head
                val fx = dx / 0.43f
                val fy = (v - 0.56f) / 0.37f
                val inHead = (fx * fx + fy * fy) <= 1.0f
                // Two round bear ears at top corners
                val ex = (dx - 0.30f) / 0.15f
                val ey = (v - 0.23f) / 0.15f
                val inEars = (ex * ex + ey * ey) <= 1.0f
                inHead || inEars
            }

            STAR -> {
                val dx = u - 0.5f
                val dy = v - 0.52f
                val r = kotlin.math.hypot(dx, dy)
                val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                // Bold 5-pointed star polar boundary rotated so top point is straight up (-PI/2)
                val sector = kotlin.math.cos(5.0 * (angle + kotlin.math.PI / 2.0)).toFloat()
                val maxR = 0.36f + 0.14f * sector
                r <= maxR
            }

            CROWN -> {
                // Solid base band + 3 tall crown peaks
                val inBase = v in 0.52f..0.88f && u in 0.08f..0.92f
                val leftPeak = u in 0.08f..0.34f && v >= (0.16f + abs(u - 0.16f) * 1.8f) && v <= 0.58f
                val midPeak = u in 0.33f..0.67f && v >= (0.10f + abs(u - 0.50f) * 2.1f) && v <= 0.58f
                val rightPeak = u in 0.66f..0.92f && v >= (0.16f + abs(u - 0.84f) * 1.8f) && v <= 0.58f
                inBase || leftPeak || midPeak || rightPeak
            }

            HOURGLASS -> {
                val dx = abs(u - 0.5f)
                val dy = abs(v - 0.5f) * 2f // 0 at waist, 1 at top/bottom
                val halfWidth = 0.15f + 0.33f * dy
                dx <= halfWidth && v in 0.05f..0.95f
            }
        }
    }
}

enum class GameMode(val title: String) {
    CAMPAIGN("Campaign"),
    DAILY("Daily Challenge"),
    RELAXED("Relaxed"),
    CHALLENGE("Challenge")
}

data class ArrowData(
    val id: Int,
    val cells: List<GridPoint>,
    val direction: Direction
)

data class LevelData(
    val levelNumber: Int,
    val width: Int,
    val height: Int,
    val shape: BoardShape = BoardShape.RECTANGLE,
    val arrows: List<ArrowData>,
    val blockedCells: Set<GridPoint> = emptySet(),
    val difficultyScore: Int = 1,
    val seed: Long = 0L,
    val isHandcrafted: Boolean = false
) {
    fun activeCells(): Set<GridPoint> {
        val result = HashSet<GridPoint>(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pt = GridPoint(x, y)
                if (shape.containsCell(x, y, width, height) && pt !in blockedCells) {
                    result.add(pt)
                }
            }
        }
        return result
    }
}

enum class FrameRatePreference(val label: String, val targetHz: Int) {
    AUTO("Auto (Max Supported)", 0),
    HZ_120("120 FPS", 120),
    HZ_90("90 FPS", 90),
    HZ_60("60 FPS", 60),
    HZ_30("30 FPS (Battery Saver)", 30)
}

enum class AnimationSpeed(val label: String, val multiplier: Float) {
    NORMAL("Normal", 1.0f),
    FAST("Fast", 0.68f),
    RELAXED("Gentle", 1.35f)
}

enum class AppThemeMode(val label: String) {
    CLASSIC_NAVY("Classic Navy"),
    HIGH_CONTRAST("High Contrast"),
    COLOR_BLIND_SAFE("Color-Blind Safe")
}

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val frameRatePreference: FrameRatePreference = FrameRatePreference.AUTO,
    val themeMode: AppThemeMode = AppThemeMode.CLASSIC_NAVY,
    val reducedMotion: Boolean = false,
    val showGridGuides: Boolean = false,
    val showPerfOverlay: Boolean = false,
    val languageCode: String = "en"
)

data class LevelCompletionRecord(
    val levelNumber: Int,
    val stars: Int,
    val bestMoves: Int,
    val bestMistakes: Int,
    val completedAtEpochMs: Long
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progress: Int,
    val target: Int
)

enum class PowerUpType(val label: String) {
    HINT("Hint"),
    AUTO_CLEAR("Auto-Clear"),
    X_RAY("X-Ray Scan"),
    HEART_REFILL("Heart Refill"),
    SUPER_SOLVE("Super Clear")
}

data class PlayerProgress(
    val currentCampaignLevel: Int = 1,
    val highestUnlockedLevel: Int = 1,
    val completedLevels: Map<Int, LevelCompletionRecord> = emptyMap(),
    val totalStars: Int = 0,
    val totalExtractions: Int = 0,
    val totalMistakes: Int = 0,
    val perfectLevelsCount: Int = 0,
    val dailyStreak: Int = 0,
    val lastDailyCompletedDate: String? = null,
    val hintsRemaining: Int = 100,
    val autoClearsRemaining: Int = 100,
    val xRaysRemaining: Int = 100,
    val heartRefillsRemaining: Int = 100,
    val relaxedCompletedCount: Int = 0,
    val challengeCompletedCount: Int = 0
)

data class SavedGameplaySnapshot(
    val mode: GameMode,
    val levelNumber: Int,
    val remainingArrowIds: List<Int>,
    val heartsRemaining: Int,
    val maxHearts: Int,
    val mistakesMade: Int,
    val movesCount: Int,
    val hintsUsed: Int,
    val dailyDateKey: String? = null
)
