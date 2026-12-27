package com.jchuang1977.numbertrail.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SynthesizedSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    // Pentatonic frequencies (C5, D5, E5, G5, A5, C6, D6, E6, G6, A6, C7)
    private val scale = doubleArrayOf(
        523.25, 587.33, 659.25, 783.99, 880.00,
        1046.50, 1174.66, 1318.51, 1567.98, 1760.00, 2093.00
    )

    fun playStep(enabled: Boolean) {
        if (!enabled) return
        playToneAsync(frequency = 392.0, durationMs = 45, volume = 0.14)
    }

    fun playCheckpoint(checkpointNumber: Int, enabled: Boolean) {
        if (!enabled) return
        val freq = scale[(checkpointNumber - 1).coerceIn(0, scale.lastIndex)]
        playToneAsync(frequency = freq, durationMs = 110, volume = 0.24, overtone = 0.2)
    }

    fun playPortalWarp(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                playChirp(startFreq = 440.0, endFreq = 880.0, durationMs = 130, volume = 0.22)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun playReject(enabled: Boolean) {
        if (!enabled) return
        playToneAsync(frequency = 155.0, durationMs = 85, volume = 0.22)
    }

    fun playVictory(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                val samplesPerNote = (sampleRate * 0.085).toInt()
                val totalSamples = samplesPerNote * notes.size + (sampleRate * 0.18).toInt()
                val buffer = ShortArray(totalSamples)
                for ((nIdx, freq) in notes.withIndex()) {
                    val start = nIdx * samplesPerNote
                    val length = (sampleRate * 0.22).toInt()
                    for (i in 0 until length) {
                        val pos = start + i
                        if (pos >= totalSamples) break
                        val t = i.toDouble() / sampleRate
                        val env = exp(-t * 14.0) * (1.0 - exp(-t * 220.0))
                        val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
                        val sample = (buffer[pos] + (wave * env * 0.24 * Short.MAX_VALUE)).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[pos] = sample.toShort()
                    }
                }
                writeAudioBuffer(buffer)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun playToneAsync(frequency: Double, durationMs: Int, volume: Double, overtone: Double = 0.1) {
        scope.launch {
            try {
                val numSamples = (sampleRate * durationMs / 1000.0).toInt().coerceAtLeast(1)
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 32.0) * (1.0 - exp(-t * 400.0))
                    val wave = sin(2.0 * PI * frequency * t) + overtone * sin(4.0 * PI * frequency * t)
                    buffer[i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writeAudioBuffer(buffer)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun playChirp(startFreq: Double, endFreq: Double, durationMs: Int, volume: Double) {
        val numSamples = (sampleRate * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val buffer = ShortArray(numSamples)
        var phase = 0.0
        for (i in 0 until numSamples) {
            val frac = i.toDouble() / numSamples
            val freq = startFreq + (endFreq - startFreq) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * frac)
            buffer[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeAudioBuffer(buffer)
    }

    private fun writeAudioBuffer(buffer: ShortArray) {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(buffer.size * 2)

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
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep((buffer.size * 1000L / sampleRate) + 40L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
