package com.example.arrowescape.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-asset procedural PCM synthesizer for subtle tactile puzzle audio.
 * Synthesizes clean sine-envelope tones on a background coroutine without blocking UI threads.
 */
class SoundManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = false

    fun playSelect() {
        if (!enabled) return
        playNotes(listOf(520f to 0.045f), volume = 0.16f)
    }

    fun playExtract() {
        if (!enabled) return
        playNotes(listOf(587.33f to 0.06f, 880f to 0.11f), volume = 0.22f)
    }

    fun playBlocked() {
        if (!enabled) return
        playNotes(listOf(210f to 0.07f, 165f to 0.09f), volume = 0.24f)
    }

    fun playHeartLost() {
        if (!enabled) return
        playNotes(listOf(311.13f to 0.09f, 233.08f to 0.14f), volume = 0.24f)
    }

    fun playLevelComplete() {
        if (!enabled) return
        playNotes(
            listOf(
                523.25f to 0.08f,
                659.25f to 0.08f,
                783.99f to 0.08f,
                1046.50f to 0.18f
            ),
            volume = 0.24f
        )
    }

    fun playButtonClick() {
        if (!enabled) return
        playNotes(listOf(440f to 0.03f), volume = 0.12f)
    }

    fun playPowerUp() {
        if (!enabled) return
        playNotes(listOf(523.25f to 0.055f, 783.99f to 0.095f), volume = 0.20f)
    }

    fun playHeartRestored() {
        if (!enabled) return
        playNotes(listOf(440f to 0.06f, 554.37f to 0.06f, 659.25f to 0.12f), volume = 0.22f)
    }

    private fun playNotes(notes: List<Pair<Float, Float>>, volume: Float) {
        scope.launch {
            runCatching {
                val totalSamples = notes.sumOf { (it.second * sampleRate).toInt() }.coerceAtLeast(1)
                val pcm = ShortArray(totalSamples)
                var offset = 0

                for ((freq, durationSec) in notes) {
                    val count = (durationSec * sampleRate).toInt().coerceAtLeast(1)
                    for (i in 0 until count) {
                        val t = i.toFloat() / sampleRate
                        val attack = (i / (sampleRate * 0.006f)).coerceAtMost(1f)
                        val decay = exp(-t * 14f)
                        val sample = sin(2.0 * PI * freq * t) * attack * decay * volume
                        if (offset + i < pcm.size) {
                            pcm[offset + i] = (sample * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                .toShort()
                        }
                    }
                    offset += count
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = ((totalSamples.toFloat() / sampleRate) * 1000L).toLong() + 60L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}
