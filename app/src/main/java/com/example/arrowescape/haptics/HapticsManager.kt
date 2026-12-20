package com.example.arrowescape.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

class HapticsManager(private val context: Context) {

    @Volatile
    var enabled: Boolean = true

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun canVibrate(): Boolean {
        if (!enabled) return false
        val vib = vibrator ?: return false
        if (!vib.hasVibrator()) return false
        val systemEnabled = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        }.getOrDefault(1)
        return systemEnabled == 1
    }

    fun tapLight() {
        if (!canVibrate()) return
        trigger(durationMs = 14L, amplitude = 70)
    }

    fun extractSuccess() {
        if (!canVibrate()) return
        trigger(durationMs = 20L, amplitude = 110)
    }

    fun errorBump() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0L, 28L, 35L, 38L)
            val amplitudes = intArrayOf(0, 150, 0, 180)
            runCatching {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            }
        } else {
            trigger(durationMs = 60L, amplitude = 160)
        }
    }

    fun levelCompleted() {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0L, 20L, 45L, 24L, 55L, 42L)
            val amplitudes = intArrayOf(0, 100, 0, 140, 0, 190)
            runCatching {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            }
        } else {
            trigger(durationMs = 80L, amplitude = 180)
        }
    }

    private fun trigger(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }
}
