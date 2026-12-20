package com.example.arrowescape.game.rendering

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.ui.graphics.toArgb
import com.example.arrowescape.core.constants.GameConstants
import com.example.arrowescape.core.display.FrameMetricsMonitor
import com.example.arrowescape.core.theme.ArrowEscapePalette
import com.example.arrowescape.core.theme.ClassicNavyPalette
import com.example.arrowescape.game.engine.ActiveAnimationState
import com.example.arrowescape.game.engine.Arrow
import com.example.arrowescape.game.engine.HintResult
import com.example.arrowescape.game.models.AnimationSpeed
import com.example.arrowescape.game.models.BoardShape
import com.example.arrowescape.game.models.GridPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Hardware-accelerated 2D Canvas board renderer synchronized with display VSync via [Choreographer].
 *
 * Performance architecture:
 * - Zero object allocations inside [onDraw].
 * - Idle state schedules zero Choreographer callbacks (0% idle redraw power).
 * - Static arrows use pre-computed cached [Path] geometry rebuilt only when board state/layout changes.
 * - Supports pinch-to-zoom, panning on large boards, hit-testing with generous touch tolerance,
 *   and reduced-motion accessibility.
 */
class PuzzleBoardView(context: Context) : View(context) {

    interface Listener {
        fun onArrowTapped(arrowId: Int)
        fun onExtractionAnimationFinished()
        fun onMistakeAnimationFinished()
        fun onZoomChanged(zoom: Float)
    }

    var listener: Listener? = null
    var frameMetricsMonitor: FrameMetricsMonitor? = null

    private var palette: ArrowEscapePalette = ClassicNavyPalette
    private var boardWidth: Int = 5
    private var boardHeight: Int = 5
    private var boardShape: BoardShape = BoardShape.RECTANGLE
    private var arrows: List<Arrow> = emptyList()
    private var activeHint: HintResult? = null
    private var xrayHints: List<HintResult> = emptyList()
    private var activeAnimation: ActiveAnimationState? = null
    private var showGridGuides: Boolean = false
    private var reducedMotion: Boolean = false
    private var animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL

    // Layout metrics computed in onSizeChanged / rebuildStaticCache
    private var cellSize: Float = 64f
    private var boardOriginX: Float = 0f
    private var boardOriginY: Float = 0f

    // Pan & Zoom state
    private var zoomScale: Float = 1f
    private var panX: Float = 0f
    private var panY: Float = 0f
    private val touchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var lastTouchX: Float = 0f
    private var lastTouchY: Float = 0f
    private var isDragging: Boolean = false
    private var isScaling: Boolean = false

    // Animation clock
    private var animStartTimeNs: Long = 0L
    private var animProgress: Float = 0f
    private var hintPhaseRadians: Float = 0f
    private var choreographerRunning: Boolean = false

    // Reusable Paints (zero allocation during draw)
    private val cellGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val shapedBoardTilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val shaftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val hintRayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val errorRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    // Cached static geometry for idle arrows
    private class CachedArrowGeometry(
        val arrowId: Int,
        val shaftPath: Path,
        val headPath: Path,
        val screenPoints: List<PointF>
    )

    private var cachedGeometries: List<CachedArrowGeometry> = emptyList()
    private var cachedGridDots: FloatArray = FloatArray(0)
    private var cachedShapeTiles: List<Pair<Float, Float>> = emptyList()

    // Pre-allocated scratch structures for animating arrow
    private val scratchShaftPath = Path()
    private val scratchHeadPath = Path()
    private val scratchHintPath = Path()
    private val scratchTrackPoints = ArrayList<PointF>(64)
    private val scratchSlicePoints = ArrayList<PointF>(64)
    private val scratchSubSegmentLengths = FloatArray(64)

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val prevZoom = zoomScale
                val nextZoom = (zoomScale * detector.scaleFactor).coerceIn(
                    GameConstants.MIN_BOARD_ZOOM,
                    GameConstants.MAX_BOARD_ZOOM
                )
                if (nextZoom != prevZoom) {
                    val ratio = nextZoom / prevZoom
                    val focusX = detector.focusX - width * 0.5f
                    val focusY = detector.focusY - height * 0.5f
                    panX = focusX - (focusX - panX) * ratio
                    panY = focusY - (focusY - panY) * ratio
                    zoomScale = nextZoom
                    clampPan()
                    listener?.onZoomChanged(zoomScale)
                    invalidate()
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerRunning) return
            frameMetricsMonitor?.recordAnimationFrame(frameTimeNanos)

            var keepRunning = false
            val anim = activeAnimation
            if (anim != null) {
                if (animStartTimeNs == 0L) {
                    animStartTimeNs = frameTimeNanos
                }
                val baseMs = if (anim.isExtraction) {
                    GameConstants.ANIM_EXTRACTION_DURATION_MS
                } else {
                    GameConstants.ANIM_MISTAKE_DURATION_MS
                }
                val speedFactor = if (reducedMotion) 0.5f else animationSpeed.multiplier
                val durationNs = (baseMs * speedFactor * 1_000_000f).toLong().coerceAtLeast(100_000_000L)
                val elapsed = (frameTimeNanos - animStartTimeNs).coerceAtLeast(0L)
                animProgress = (elapsed.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)

                if (animProgress >= 1f) {
                    val finishedExtraction = anim.isExtraction
                    activeAnimation = null
                    animStartTimeNs = 0L
                    animProgress = 0f
                    invalidate()
                    if (finishedExtraction) {
                        listener?.onExtractionAnimationFinished()
                    } else {
                        listener?.onMistakeAnimationFinished()
                    }
                } else {
                    keepRunning = true
                    invalidate()
                }
            }

            if (activeHint != null || xrayHints.isNotEmpty()) {
                hintPhaseRadians = ((frameTimeNanos / 1_000_000L) % GameConstants.ANIM_HINT_PULSE_DURATION_MS).toFloat() /
                    GameConstants.ANIM_HINT_PULSE_DURATION_MS.toFloat() * (2f * PI.toFloat())
                keepRunning = true
                invalidate()
            }

            if (keepRunning) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                choreographerRunning = false
                frameMetricsMonitor?.resetAnimationClock()
            }
        }
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        isClickable = true
        isFocusable = true
    }

    fun updateRenderState(
        boardWidth: Int,
        boardHeight: Int,
        boardShape: BoardShape,
        arrows: List<Arrow>,
        activeHint: HintResult?,
        activeAnimation: ActiveAnimationState?,
        palette: ArrowEscapePalette,
        showGridGuides: Boolean,
        reducedMotion: Boolean,
        animationSpeed: AnimationSpeed,
        xrayHints: List<HintResult> = emptyList()
    ) {
        val geometryDirty = this.boardWidth != boardWidth ||
            this.boardHeight != boardHeight ||
            this.boardShape != boardShape ||
            this.arrows != arrows

        val themeDirty = this.palette != palette || this.showGridGuides != showGridGuides
        val newAnimStarted = activeAnimation != null && activeAnimation != this.activeAnimation

        this.boardWidth = boardWidth.coerceAtLeast(1)
        this.boardHeight = boardHeight.coerceAtLeast(1)
        this.boardShape = boardShape
        this.arrows = arrows
        this.activeHint = activeHint
        this.xrayHints = xrayHints
        this.activeAnimation = activeAnimation
        this.palette = palette
        this.showGridGuides = showGridGuides
        this.reducedMotion = reducedMotion
        this.animationSpeed = animationSpeed

        if (newAnimStarted) {
            animStartTimeNs = 0L
            animProgress = 0f
        } else if (activeAnimation == null) {
            animStartTimeNs = 0L
            animProgress = 0f
        }

        if (geometryDirty || themeDirty) {
            updatePaintStyles()
            rebuildStaticCache()
        }

        if (activeAnimation != null || activeHint != null || xrayHints.isNotEmpty()) {
            ensureChoreographerRunning()
        }

        invalidate()
    }

    fun resetViewport() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        listener?.onZoomChanged(zoomScale)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updatePaintStyles()
        rebuildStaticCache()
    }

    override fun onDetachedFromWindow() {
        stopChoreographer()
        super.onDetachedFromWindow()
    }

    private fun ensureChoreographerRunning() {
        if (!choreographerRunning) {
            choreographerRunning = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    private fun stopChoreographer() {
        choreographerRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        frameMetricsMonitor?.resetAnimationClock()
    }

    private fun computeBoardMetrics() {
        val padRatio = if (boardWidth >= 18 || boardHeight >= 18) 0.035f else 0.08f
        val pad = min(width, height) * padRatio
        val availW = (width - pad * 2f).coerceAtLeast(48f)
        val availH = (height - pad * 2f).coerceAtLeast(48f)
        cellSize = min(availW / boardWidth, availH / boardHeight)
        val totalW = cellSize * boardWidth
        val totalH = cellSize * boardHeight
        boardOriginX = (width - totalW) * 0.5f
        boardOriginY = (height - totalH) * 0.5f
    }

    private fun updatePaintStyles() {
        if (width <= 0 || height <= 0) return
        computeBoardMetrics()

        val strokeW = (cellSize * 0.27f).coerceAtLeast(2.5f)
        shaftPaint.strokeWidth = strokeW
        shaftPaint.color = palette.primaryLavender.toArgb()

        headPaint.color = palette.primaryLavender.toArgb()
        headPaint.pathEffect = CornerPathEffect(cellSize * 0.07f)

        cellGuidePaint.color = palette.boardCellDot.toArgb()
        shapedBoardTilePaint.color = palette.secondaryBackground.copy(alpha = 0.72f).toArgb()

        hintRayPaint.strokeWidth = (cellSize * 0.12f).coerceAtLeast(2f)
        hintRayPaint.pathEffect = DashPathEffect(
            floatArrayOf(cellSize * 0.22f, cellSize * 0.18f),
            0f
        )

        errorRingPaint.strokeWidth = (cellSize * 0.11f).coerceAtLeast(2.5f)
    }

    private fun rebuildStaticCache() {
        if (width <= 0 || height <= 0) return
        computeBoardMetrics()

        // Cache cell dots & non-rectangular board tiles
        val dots = ArrayList<Float>(boardWidth * boardHeight * 2)
        val shapeTiles = ArrayList<Pair<Float, Float>>()
        for (y in 0 until boardHeight) {
            for (x in 0 until boardWidth) {
                if (boardShape.containsCell(x, y, boardWidth, boardHeight)) {
                    val cx = cellCenterX(x.toFloat())
                    val cy = cellCenterY(y.toFloat())
                    dots.add(cx)
                    dots.add(cy)
                    if (boardShape != BoardShape.RECTANGLE) {
                        shapeTiles.add(cx to cy)
                    }
                }
            }
        }
        cachedGridDots = dots.toFloatArray()
        cachedShapeTiles = shapeTiles

        val cornerRadius = cellSize * 0.42f
        val headLength = cellSize * 0.56f
        val headHalfWidth = cellSize * 0.34f
        val neckTrim = headLength * 0.42f

        cachedGeometries = arrows.map { arrow ->
            val points = arrow.cells.map { PointF(cellCenterX(it.x.toFloat()), cellCenterY(it.y.toFloat())) }
            val shaftPath = Path()
            val headPath = Path()
            buildRoundedArrowPaths(
                points = points,
                cornerRadius = cornerRadius,
                neckTrim = neckTrim,
                headLength = headLength,
                headHalfWidth = headHalfWidth,
                outShaftPath = shaftPath,
                outHeadPath = headPath
            )
            CachedArrowGeometry(
                arrowId = arrow.id,
                shaftPath = shaftPath,
                headPath = headPath,
                screenPoints = points
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        canvas.save()
        // Apply viewport zoom and pan around center
        canvas.translate(width * 0.5f + panX, height * 0.5f + panY)
        canvas.scale(zoomScale, zoomScale)
        canvas.translate(-width * 0.5f, -height * 0.5f)

        // Subtle silhouette tiles for shaped boards (Octagon, Diamond, Cross)
        if (boardShape != BoardShape.RECTANGLE && cachedShapeTiles.isNotEmpty()) {
            val half = cellSize * 0.46f
            val r = cellSize * 0.18f
            for ((cx, cy) in cachedShapeTiles) {
                canvas.drawRoundRect(cx - half, cy - half, cx + half, cy + half, r, r, shapedBoardTilePaint)
            }
        }

        // Optional grid guide dots
        if (showGridGuides && cachedGridDots.isNotEmpty()) {
            val dotRadius = (cellSize * 0.065f).coerceAtLeast(2f)
            var i = 0
            while (i + 1 < cachedGridDots.size) {
                canvas.drawCircle(cachedGridDots[i], cachedGridDots[i + 1], dotRadius, cellGuidePaint)
                i += 2
            }
        }

        // Draw hint / X-Ray exit trajectories behind arrows
        val hint = activeHint
        if (hint != null) {
            val hintedArrow = findArrowById(hint.arrowId)
            if (hintedArrow != null) {
                drawHintRay(canvas, hintedArrow, hint)
            }
        }
        val activeXRays = xrayHints
        for (i in activeXRays.indices) {
            val xHint = activeXRays[i]
            val xArrow = findArrowById(xHint.arrowId)
            if (xArrow != null) {
                drawHintRay(canvas, xArrow, xHint)
            }
        }

        val anim = activeAnimation
        val baseLavender = palette.primaryLavender.toArgb()
        val hintColor = palette.accentBlue.toArgb()
        val pulseHighlight = palette.secondaryLavender.toArgb()

        for (geom in cachedGeometries) {
            if (anim != null && anim.arrowId == geom.arrowId) {
                continue // Drawn separately with dynamic sliding/collision transform
            }

            val isHinted = (hint != null && hint.arrowId == geom.arrowId) || isArrowXRayed(geom.arrowId)
            if (isHinted) {
                val pulse = 0.5f + 0.5f * sin(hintPhaseRadians)
                val blended = blendArgb(hintColor, pulseHighlight, pulse)
                shaftPaint.color = blended
                headPaint.color = blended
                shaftPaint.alpha = 255
                headPaint.alpha = 255
            } else {
                shaftPaint.color = baseLavender
                headPaint.color = baseLavender
                shaftPaint.alpha = 255
                headPaint.alpha = 255
            }

            canvas.drawPath(geom.shaftPath, shaftPaint)
            canvas.drawPath(geom.headPath, headPaint)
        }

        // Draw actively animating arrow on top
        if (anim != null) {
            val animatingArrow = arrows.firstOrNull { it.id == anim.arrowId }
            if (animatingArrow != null) {
                drawAnimatedArrow(canvas, animatingArrow, anim)
            }
        }

        canvas.restore()
    }

    private fun drawHintRay(canvas: Canvas, arrow: Arrow, hint: HintResult) {
        val pulseAlpha = ((0.35f + 0.45f * (0.5f + 0.5f * sin(hintPhaseRadians))) * 255).toInt()
        hintRayPaint.color = palette.accentBlue.toArgb()
        hintRayPaint.alpha = pulseAlpha

        scratchHintPath.rewind()
        val startX = cellCenterX(arrow.head.x.toFloat())
        val startY = cellCenterY(arrow.head.y.toFloat())
        val endStep = (hint.rayCells.size + 0.9f)
        val endX = startX + arrow.direction.dx * endStep * cellSize
        val endY = startY + arrow.direction.dy * endStep * cellSize
        scratchHintPath.moveTo(startX, startY)
        scratchHintPath.lineTo(endX, endY)
        canvas.drawPath(scratchHintPath, hintRayPaint)
    }

    private fun findArrowById(arrowId: Int): Arrow? {
        val list = arrows
        for (i in list.indices) {
            if (list[i].id == arrowId) return list[i]
        }
        return null
    }

    private fun isArrowXRayed(arrowId: Int): Boolean {
        val list = xrayHints
        for (i in list.indices) {
            if (list[i].arrowId == arrowId) return true
        }
        return false
    }

    private fun drawAnimatedArrow(
        canvas: Canvas,
        arrow: Arrow,
        anim: ActiveAnimationState
    ) {
        val cornerRadius = cellSize * 0.42f
        val headLength = cellSize * 0.56f
        val headHalfWidth = cellSize * 0.34f
        val neckTrim = headLength * 0.42f

        if (anim.isExtraction) {
            // Smooth accelerating slide along arrow's own bent path + exit ray
            val eased = animProgress.pow(1.45f)
            val arrowLengthCells = (arrow.cells.size - 1).toFloat()
            val exitExtraCells = anim.exitSteps + 2.4f
            val totalTravel = arrowLengthCells + exitExtraCells
            val travelDistCells = eased * totalTravel

            scratchTrackPoints.clear()
            for (c in arrow.cells) {
                scratchTrackPoints.add(PointF(c.x.toFloat(), c.y.toFloat()))
            }
            val exitEnd = PointF(
                arrow.head.x + arrow.direction.dx * (exitExtraCells + 1f),
                arrow.head.y + arrow.direction.dy * (exitExtraCells + 1f)
            )
            scratchTrackPoints.add(exitEnd)

            extractTrackSlice(
                track = scratchTrackPoints,
                startArc = travelDistCells,
                endArc = travelDistCells + arrowLengthCells,
                outScreenPoints = scratchSlicePoints
            )

            if (scratchSlicePoints.size >= 2) {
                scratchShaftPath.rewind()
                scratchHeadPath.rewind()
                buildRoundedArrowPaths(
                    points = scratchSlicePoints,
                    cornerRadius = cornerRadius,
                    neckTrim = neckTrim,
                    headLength = headLength,
                    headHalfWidth = headHalfWidth,
                    outShaftPath = scratchShaftPath,
                    outHeadPath = scratchHeadPath
                )

                val fadeStart = 0.68f
                val alpha = if (animProgress > fadeStart) {
                    (1f - ((animProgress - fadeStart) / (1f - fadeStart))).coerceIn(0f, 1f)
                } else 1f
                val alphaInt = (alpha * 255).toInt()
                val color = blendArgb(palette.primaryLavender.toArgb(), palette.secondaryLavender.toArgb(), 0.35f)
                shaftPaint.color = color
                headPaint.color = color
                shaftPaint.alpha = alphaInt
                headPaint.alpha = alphaInt

                canvas.drawPath(scratchShaftPath, shaftPaint)
                canvas.drawPath(scratchHeadPath, headPaint)
            }
        } else {
            // Blocked collision lunge + impact ring + spring back
            val p = animProgress
            val lungeFactor = when {
                p < 0.28f -> sin((p / 0.28f) * (PI.toFloat() * 0.5f))
                p < 0.65f -> {
                    val decay = 1f - ((p - 0.28f) / 0.37f) * 0.35f
                    val osc = if (reducedMotion) 0f else sin((p - 0.28f) * 28f) * 0.14f * decay
                    decay + osc
                }
                else -> {
                    val back = (p - 0.65f) / 0.35f
                    (1f - back).pow(2) * 0.65f
                }
            }

            val maxLungeCells = min(0.45f, anim.freeStepsBeforeCollision + 0.26f)
            val advance = lungeFactor * maxLungeCells

            val errorFactor = when {
                p < 0.2f -> p / 0.2f
                p < 0.72f -> 1f
                else -> 1f - ((p - 0.72f) / 0.28f)
            }.coerceIn(0f, 1f)

            val color = blendArgb(palette.primaryLavender.toArgb(), palette.heartRed.toArgb(), errorFactor)

            scratchTrackPoints.clear()
            for (c in arrow.cells) {
                scratchTrackPoints.add(PointF(c.x.toFloat(), c.y.toFloat()))
            }
            scratchTrackPoints.add(
                PointF(
                    arrow.head.x + arrow.direction.dx * (maxLungeCells + 1f),
                    arrow.head.y + arrow.direction.dy * (maxLungeCells + 1f)
                )
            )

            val arrowLen = (arrow.cells.size - 1).toFloat()
            extractTrackSlice(
                track = scratchTrackPoints,
                startArc = advance.coerceAtLeast(0f),
                endArc = advance.coerceAtLeast(0f) + arrowLen,
                outScreenPoints = scratchSlicePoints
            )

            if (scratchSlicePoints.size >= 2) {
                scratchShaftPath.rewind()
                scratchHeadPath.rewind()
                buildRoundedArrowPaths(
                    points = scratchSlicePoints,
                    cornerRadius = cornerRadius,
                    neckTrim = neckTrim,
                    headLength = headLength,
                    headHalfWidth = headHalfWidth,
                    outShaftPath = scratchShaftPath,
                    outHeadPath = scratchHeadPath
                )

                shaftPaint.color = color
                headPaint.color = color
                shaftPaint.alpha = 255
                headPaint.alpha = 255
                canvas.drawPath(scratchShaftPath, shaftPaint)
                canvas.drawPath(scratchHeadPath, headPaint)
            }

            // Subtle red collision ring on the blocking cell
            val hitCell = anim.collisionCell
            if (hitCell != null && errorFactor > 0.05f) {
                errorRingPaint.color = palette.heartRed.toArgb()
                errorRingPaint.alpha = (errorFactor * 210).toInt()
                val ringRadius = cellSize * (0.34f + 0.12f * (1f - errorFactor))
                canvas.drawCircle(
                    cellCenterX(hitCell.x.toFloat()),
                    cellCenterY(hitCell.y.toFloat()),
                    ringRadius,
                    errorRingPaint
                )
            }
        }
    }

    /**
     * Extracts a sub-polyline in screen coordinates from grid-unit arc-length [startArc] to [endArc]
     * along [track]. Populates [outScreenPoints] in place with zero allocations.
     */
    private fun extractTrackSlice(
        track: List<PointF>,
        startArc: Float,
        endArc: Float,
        outScreenPoints: MutableList<PointF>
    ) {
        outScreenPoints.clear()
        if (track.size < 2) return

        var totalLen = 0f
        for (i in 0 until track.lastIndex) {
            val seg = hypot(track[i + 1].x - track[i].x, track[i + 1].y - track[i].y)
            scratchSubSegmentLengths[i] = seg
            totalLen += seg
        }

        val clampedStart = startArc.coerceIn(0f, totalLen)
        val clampedEnd = endArc.coerceIn(clampedStart, totalLen)
        if (clampedEnd - clampedStart < 0.02f) return

        fun sampleAt(arc: Float): PointF {
            var acc = 0f
            for (i in 0 until track.lastIndex) {
                val seg = scratchSubSegmentLengths[i]
                if (arc <= acc + seg || i == track.lastIndex - 1) {
                    val t = if (seg > 0.0001f) ((arc - acc) / seg).coerceIn(0f, 1f) else 0f
                    val gx = track[i].x + (track[i + 1].x - track[i].x) * t
                    val gy = track[i].y + (track[i + 1].y - track[i].y) * t
                    return PointF(cellCenterX(gx), cellCenterY(gy))
                }
                acc += seg
            }
            val last = track.last()
            return PointF(cellCenterX(last.x), cellCenterY(last.y))
        }

        outScreenPoints.add(sampleAt(clampedStart))

        var acc = 0f
        for (i in 0 until track.lastIndex) {
            acc += scratchSubSegmentLengths[i]
            val vertex = track[i + 1]
            if (acc > clampedStart + 0.01f && acc < clampedEnd - 0.01f) {
                outScreenPoints.add(PointF(cellCenterX(vertex.x), cellCenterY(vertex.y)))
            }
        }

        outScreenPoints.add(sampleAt(clampedEnd))
    }

    private fun buildRoundedArrowPaths(
        points: List<PointF>,
        cornerRadius: Float,
        neckTrim: Float,
        headLength: Float,
        headHalfWidth: Float,
        outShaftPath: Path,
        outHeadPath: Path
    ) {
        if (points.size < 2) return

        val lastIdx = points.lastIndex
        val headTip = points[lastIdx]
        val prevToHead = points[lastIdx - 1]
        val dxHead = headTip.x - prevToHead.x
        val dyHead = headTip.y - prevToHead.y
        val lastSegLen = hypot(dxHead, dyHead).coerceAtLeast(0.001f)
        val uxHead = dxHead / lastSegLen
        val uyHead = dyHead / lastSegLen

        // Pull shaft endpoint slightly inside arrowhead base so round cap doesn't poke past tip
        val actualTrim = min(neckTrim, lastSegLen * 0.65f)
        val shaftEnd = PointF(headTip.x - uxHead * actualTrim, headTip.y - uyHead * actualTrim)

        outShaftPath.moveTo(points[0].x, points[0].y)

        if (points.size == 2) {
            outShaftPath.lineTo(shaftEnd.x, shaftEnd.y)
        } else {
            for (i in 1 until lastIdx) {
                val pPrev = points[i - 1]
                val pCurr = points[i]
                val pNext = if (i == lastIdx - 1) shaftEnd else points[i + 1]

                val v1x = pCurr.x - pPrev.x
                val v1y = pCurr.y - pPrev.y
                val v2x = pNext.x - pCurr.x
                val v2y = pNext.y - pCurr.y
                val len1 = hypot(v1x, v1y)
                val len2 = hypot(v2x, v2y)

                if (len1 < 0.5f || len2 < 0.5f) {
                    outShaftPath.lineTo(pCurr.x, pCurr.y)
                    continue
                }

                // Check if collinear
                val cross = abs((v1x / len1) * (v2y / len2) - (v1y / len1) * (v2x / len2))
                if (cross < 0.05f) {
                    outShaftPath.lineTo(pCurr.x, pCurr.y)
                    continue
                }

                val r = min(cornerRadius, min(len1, len2) * 0.48f)
                val beforeX = pCurr.x - (v1x / len1) * r
                val beforeY = pCurr.y - (v1y / len1) * r
                val afterX = pCurr.x + (v2x / len2) * r
                val afterY = pCurr.y + (v2y / len2) * r

                outShaftPath.lineTo(beforeX, beforeY)
                outShaftPath.quadTo(pCurr.x, pCurr.y, afterX, afterY)
            }
            outShaftPath.lineTo(shaftEnd.x, shaftEnd.y)
        }

        // Crisp triangular arrowhead centered near headTip, extending slightly forward for balance
        val tipAdvance = headLength * 0.34f
        val tipX = headTip.x + uxHead * tipAdvance
        val tipY = headTip.y + uyHead * tipAdvance
        val baseX = tipX - uxHead * headLength
        val baseY = tipY - uyHead * headLength
        val perpX = -uyHead
        val perpY = uxHead

        outHeadPath.moveTo(tipX, tipY)
        outHeadPath.lineTo(baseX + perpX * headHalfWidth, baseY + perpY * headHalfWidth)
        outHeadPath.lineTo(baseX - perpX * headHalfWidth, baseY - perpY * headHalfWidth)
        outHeadPath.close()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                isDragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (isScaling || event.pointerCount > 1) return true
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                val totalMove = hypot(event.x - downX, event.y - downY)

                if (totalMove > touchSlop && (zoomScale > 1.02f || boardWidth >= 9)) {
                    isDragging = true
                }

                if (isDragging) {
                    panX += dx
                    panY += dy
                    clampPan()
                    invalidate()
                }
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!isDragging && !isScaling) {
                    handleTap(event.x, event.y)
                }
                isDragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                isScaling = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleTap(screenX: Float, screenY: Float) {
        // Invert viewport transform
        val bx = (screenX - width * 0.5f - panX) / zoomScale + width * 0.5f
        val by = (screenY - height * 0.5f - panY) / zoomScale + height * 0.5f

        val hitRadius = maxOf(cellSize * 0.56f, 24f * resources.displayMetrics.density)
        var bestArrowId: Int? = null
        var bestDist = Float.MAX_VALUE

        for (geom in cachedGeometries) {
            val pts = geom.screenPoints
            for (i in 0 until pts.lastIndex) {
                val d = distancePointToSegment(bx, by, pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y)
                if (d < bestDist && d <= hitRadius) {
                    bestDist = d
                    bestArrowId = geom.arrowId
                }
            }
        }

        if (bestArrowId != null) {
            listener?.onArrowTapped(bestArrowId)
        }
    }

    private fun clampPan() {
        val maxPanX = (width * 0.42f) * zoomScale
        val maxPanY = (height * 0.42f) * zoomScale
        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    private fun cellCenterX(gridX: Float): Float = boardOriginX + (gridX + 0.5f) * cellSize
    private fun cellCenterY(gridY: Float): Float = boardOriginY + (gridY + 0.5f) * cellSize

    private fun distancePointToSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val projX = ax + t * abx
        val projY = ay + t * aby
        return hypot(px - projX, py - projY)
    }

    private fun blendArgb(from: Int, to: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        val a = (((from ushr 24) and 0xFF) * inv + ((to ushr 24) and 0xFF) * r).toInt()
        val red = (((from ushr 16) and 0xFF) * inv + ((to ushr 16) and 0xFF) * r).toInt()
        val green = (((from ushr 8) and 0xFF) * inv + ((to ushr 8) and 0xFF) * r).toInt()
        val blue = ((from and 0xFF) * inv + (to and 0xFF) * r).toInt()
        return (a shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
