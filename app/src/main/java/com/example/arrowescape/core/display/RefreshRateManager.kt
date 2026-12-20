package com.example.arrowescape.core.display

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import com.example.arrowescape.game.models.FrameRatePreference
import kotlin.math.abs

data class DisplayRefreshCapabilities(
    val currentRefreshRateHz: Float,
    val supportedRatesHz: List<Int>,
    val maxSupportedHz: Int,
    val isPowerSaveMode: Boolean,
    val thermalStatusLabel: String,
    val isThermallyThrottled: Boolean
)

/**
 * Manages high-refresh-rate display mode selection (30 / 60 / 90 / 120 Hz) cleanly
 * without calling refresh-rate APIs per frame, while respecting Android 15+ restrictions,
 * thermal status, and battery saver settings.
 */
object RefreshRateManager {

    private var lastAppliedModeId: Int? = null
    private var lastAppliedRate: Float? = null

    fun queryCapabilities(context: Context, activity: Activity?): DisplayRefreshCapabilities {
        val display = getDisplay(context, activity)
        val currentHz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes?.toList().orEmpty()
        val rates = modes
            .map { kotlin.math.round(it.refreshRate).toInt() }
            .distinct()
            .sortedDescending()
            .ifEmpty { listOf(60) }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true

        val (thermalLabel, throttled) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE,
                PowerManager.THERMAL_STATUS_LIGHT -> "Nominal" to false
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate" to false
                PowerManager.THERMAL_STATUS_SEVERE,
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Throttled" to true
                else -> "Nominal" to false
            }
        } else {
            "Nominal" to false
        }

        return DisplayRefreshCapabilities(
            currentRefreshRateHz = currentHz,
            supportedRatesHz = rates,
            maxSupportedHz = rates.maxOrNull() ?: 60,
            isPowerSaveMode = isPowerSave,
            thermalStatusLabel = thermalLabel,
            isThermallyThrottled = throttled
        )
    }

    /**
     * Applies the requested refresh rate on [activity]'s Window when entering or configuring
     * gameplay. Avoids redundant Window attribute updates when mode/rate hasn't changed.
     */
    fun applyGameplayRefreshRate(
        activity: Activity?,
        preference: FrameRatePreference
    ) {
        if (activity == null) return
        val window = activity.window ?: return
        val display = getDisplay(activity, activity) ?: return
        val caps = queryCapabilities(activity, activity)

        val effectiveTargetHz = resolveEffectiveTargetHz(preference, caps)
        val currentMode = display.mode
        val matchingMode = display.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .minByOrNull { mode ->
                val hz = mode.refreshRate
                if (effectiveTargetHz == 0) {
                    // Auto: prefer highest supported
                    -hz
                } else {
                    val diff = abs(hz - effectiveTargetHz.toFloat())
                    if (hz > effectiveTargetHz + 2f) diff + 100f else diff
                }
            }

        val targetModeId = matchingMode?.modeId ?: 0
        val targetRate = matchingMode?.refreshRate ?: effectiveTargetHz.toFloat()

        if (lastAppliedModeId == targetModeId && lastAppliedRate == targetRate) {
            return
        }

        val lp: WindowManager.LayoutParams = window.attributes
        lp.preferredDisplayModeId = targetModeId
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.preferredRefreshRate = targetRate
        }
        window.attributes = lp
        lastAppliedModeId = targetModeId
        lastAppliedRate = targetRate
    }

    /**
     * Restores default OS refresh-rate behavior when leaving gameplay screens so menus
     * conserve battery on LTPO/VRR panels.
     */
    fun restoreMenuRefreshRate(activity: Activity?) {
        if (activity == null) return
        val window = activity.window ?: return
        if (lastAppliedModeId == 0 && lastAppliedRate == 0f) return

        val lp = window.attributes
        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = 0f
        window.attributes = lp
        lastAppliedModeId = 0
        lastAppliedRate = 0f
    }

    private fun resolveEffectiveTargetHz(
        preference: FrameRatePreference,
        caps: DisplayRefreshCapabilities
    ): Int {
        if (caps.isPowerSaveMode || caps.isThermallyThrottled) {
            return minOf(
                if (preference == FrameRatePreference.AUTO) 60 else preference.targetHz,
                60
            )
        }
        return when (preference) {
            FrameRatePreference.AUTO -> caps.maxSupportedHz
            else -> preference.targetHz.coerceAtMost(caps.maxSupportedHz)
        }
    }

    private fun getDisplay(context: Context, activity: Activity?): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity?.display?.let { return it }
        }
        @Suppress("DEPRECATION")
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        @Suppress("DEPRECATION")
        return wm?.defaultDisplay
    }
}
