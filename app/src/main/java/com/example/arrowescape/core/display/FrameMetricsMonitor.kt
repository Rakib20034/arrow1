package com.example.arrowescape.core.display

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class PerfTelemetry(
    val measuredFps: Int = 0,
    val displayRefreshHz: Int = 60,
    val avgFrameTimeMs: Float = 0f,
    val p95FrameTimeMs: Float = 0f,
    val droppedFrames: Int = 0,
    val thermalStatus: String = "Nominal",
    val isPowerSave: Boolean = false
)

/**
 * Collects real frame timing from Android's hardware [Window.OnFrameMetricsAvailableListener]
 * (API 24+) and active Canvas animation frame deltas for the developer performance overlay.
 */
class FrameMetricsMonitor {

    private val _telemetry = MutableStateFlow(PerfTelemetry())
    val telemetry: StateFlow<PerfTelemetry> = _telemetry.asStateFlow()

    private val recentFrameDurationsMs = ArrayDeque<Float>(90)
    private var droppedCount = 0
    private var lastAnimationFrameNs = 0L
    private var animationFpsEstimate = 0
    private var isRegistered = false
    private var targetBudgetMs = 16.67f
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeWindow: Window? = null

    private val frameListener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, dropCountSinceLastInvocation ->
        val totalNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val totalMs = totalNs / 1_000_000f
        if (totalMs > 0f && totalMs < 200f) {
            if (recentFrameDurationsMs.size >= 90) {
                recentFrameDurationsMs.removeFirst()
            }
            recentFrameDurationsMs.addLast(totalMs)
        }
        droppedCount += dropCountSinceLastInvocation
        if (totalMs > targetBudgetMs * 1.5f) {
            droppedCount++
        }
        publishTelemetry()
    }

    fun start(activity: Activity?) {
        if (activity == null || isRegistered) return
        val window = activity.window ?: return
        val caps = RefreshRateManager.queryCapabilities(activity, activity)
        targetBudgetMs = 1000f / caps.currentRefreshRateHz.coerceAtLeast(30f)

        activeWindow = window
        window.addOnFrameMetricsAvailableListener(frameListener, mainHandler)
        isRegistered = true
        _telemetry.value = _telemetry.value.copy(
            displayRefreshHz = caps.currentRefreshRateHz.roundToInt(),
            thermalStatus = caps.thermalStatusLabel,
            isPowerSave = caps.isPowerSaveMode
        )
    }

    fun stop() {
        if (!isRegistered) return
        runCatching {
            activeWindow?.removeOnFrameMetricsAvailableListener(frameListener)
        }
        activeWindow = null
        isRegistered = false
    }

    fun recordAnimationFrame(frameTimeNanos: Long) {
        if (!isRegistered) return
        if (lastAnimationFrameNs != 0L) {
            val deltaNs = frameTimeNanos - lastAnimationFrameNs
            if (deltaNs in 2_000_000L..250_000_000L) {
                val instantFps = (1_000_000_000.0 / deltaNs.toDouble()).roundToInt()
                animationFpsEstimate = if (animationFpsEstimate == 0) {
                    instantFps
                } else {
                    ((animationFpsEstimate * 0.8f) + (instantFps * 0.2f)).roundToInt()
                }
            }
        }
        lastAnimationFrameNs = frameTimeNanos
    }

    fun resetAnimationClock() {
        lastAnimationFrameNs = 0L
    }

    private fun publishTelemetry() {
        val list = recentFrameDurationsMs.toList()
        if (list.isEmpty()) return
        val avg = list.average().toFloat()
        val sorted = list.sorted()
        val p95Index = ((sorted.size - 1) * 0.95f).toInt().coerceIn(0, sorted.lastIndex)
        val p95 = sorted[p95Index]
        val current = _telemetry.value
        val displayHz = current.displayRefreshHz.coerceAtLeast(30)
        val derivedFps = if (animationFpsEstimate > 0) {
            animationFpsEstimate.coerceAtMost(displayHz)
        } else {
            (1000f / avg.coerceAtLeast(1000f / displayHz)).roundToInt().coerceAtMost(displayHz)
        }

        _telemetry.value = current.copy(
            measuredFps = derivedFps,
            avgFrameTimeMs = avg,
            p95FrameTimeMs = p95,
            droppedFrames = droppedCount
        )
    }
}
