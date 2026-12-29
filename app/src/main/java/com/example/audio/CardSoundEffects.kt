package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class CardSound {
    SELECT,
    DRAW,
    DISCARD,
    DROP_MELD,
    SAPAW_FIRE,
    FIGHT_HIT,
    GROUP_RIFFLE,
    WIN_FANFARE,
    ERROR_BUZZ,
}

/**
 * Lightweight zero-asset PCM audio synthesizer for crisp low-latency card sound effects.
 * Plays offline with no media files or network requirements.
 */
object CardSoundEffects {

    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var enabled: Boolean = true

    fun play(sound: CardSound) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val samples = when (sound) {
                    CardSound.SELECT -> generateClick(freqHz = 920.0, durationMs = 38, gain = 0.22)
                    CardSound.DRAW -> generateCardSwipe(startFreq = 320.0, endFreq = 980.0, durationMs = 110, gain = 0.30)
                    CardSound.DISCARD -> generateCardSnap(freqHz = 210.0, durationMs = 95, gain = 0.36)
                    CardSound.DROP_MELD -> generateChord(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), durationMs = 320, staggerMs = 45, gain = 0.28)
                    CardSound.SAPAW_FIRE -> generateFireBurst(durationMs = 420, gain = 0.42)
                    CardSound.FIGHT_HIT -> generateFightImpact(durationMs = 380, gain = 0.48)
                    CardSound.GROUP_RIFFLE -> generateRiffle(count = 5, stepMs = 32, gain = 0.24)
                    CardSound.WIN_FANFARE -> generateChord(doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5), durationMs = 760, staggerMs = 80, gain = 0.34)
                    CardSound.ERROR_BUZZ -> generateClick(freqHz = 165.0, durationMs = 140, gain = 0.26)
                }
                playPcm(samples)
            }
        }
    }

    private fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteSize = samples.size * 2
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
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteSize.coerceAtLeast(AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        // Sleep briefly to allow playback before releasing static track
        val waitMs = ((samples.size * 1000L) / SAMPLE_RATE) + 60L
        Thread.sleep(waitMs)
        track.stop()
        track.release()
    }

    private fun generateClick(freqHz: Double, durationMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 55.0)
            val wave = sin(2.0 * PI * freqHz * t) * env * gain
            toPcm(wave)
        }
    }

    private fun generateCardSwipe(startFreq: Double, endFreq: Double, durationMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        val rand = Random(42)
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            val freq = startFreq + (endFreq - startFreq) * p
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * p) * (1.0 - p * 0.25)
            val noise = (rand.nextDouble() * 2.0 - 1.0) * 0.42
            val wave = (sin(phase) * 0.35 + noise) * env * gain
            toPcm(wave)
        }
    }

    private fun generateCardSnap(freqHz: Double, durationMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        val rand = Random(11)
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 36.0)
            val thud = sin(2.0 * PI * (freqHz * (1.0 - t * 3.0).coerceAtLeast(0.4)) * t)
            val crisp = (rand.nextDouble() * 2.0 - 1.0) * exp(-t * 95.0) * 0.6
            toPcm((thud * 0.75 + crisp) * env * gain)
        }
    }

    private fun generateFireBurst(durationMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        val rand = Random(77)
        var last = 0.0
        var phase = 0.0
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            val t = i.toDouble() / SAMPLE_RATE
            // Warm crackling flame envelope + rising spark chime
            val flameEnv = (sin(PI * p) * 0.9 + exp(-t * 6.0) * 0.5).coerceAtMost(1.0)
            val rawNoise = rand.nextDouble() * 2.0 - 1.0
            last = last * 0.78 + rawNoise * 0.22 // Low-pass whoosh
            val freq = 340.0 + 980.0 * p * p
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val shimmer = sin(phase) * exp(-((p - 0.35) * 4.5).let { it * it }) * 0.45
            toPcm((last * 1.1 + shimmer) * flameEnv * gain)
        }
    }

    private fun generateFightImpact(durationMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        val rand = Random(99)
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val hit1 = if (t >= 0.0) {
                val env = exp(-t * 14.0)
                (sin(2.0 * PI * (120.0 - t * 90.0).coerceAtLeast(45.0) * t) + (rand.nextDouble() * 2.0 - 1.0) * 0.3) * env
            } else 0.0
            val hit2 = if (t >= 0.14) {
                val dt = t - 0.14
                val env = exp(-dt * 9.0)
                (sin(2.0 * PI * 220.0 * dt) * 0.65 + sin(2.0 * PI * 330.0 * dt) * 0.45) * env
            } else 0.0
            toPcm((hit1 + hit2) * 0.6 * gain)
        }
    }

    private fun generateRiffle(count: Int, stepMs: Int, gain: Double): ShortArray {
        val stepSamples = (SAMPLE_RATE * stepMs) / 1000
        val total = stepSamples * count + stepSamples
        val rand = Random(5)
        val out = ShortArray(total)
        for (c in 0 until count) {
            val offset = c * stepSamples
            val freq = 420.0 + c * 95.0
            for (i in 0 until stepSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = exp(-t * 60.0)
                val v = (sin(2.0 * PI * freq * t) * 0.45 + (rand.nextDouble() * 2.0 - 1.0) * 0.45) * env * gain
                val idx = offset + i
                if (idx < total) {
                    val mixed = (out[idx] / 32767.0) + v
                    out[idx] = toPcm(mixed)
                }
            }
        }
        return out
    }

    private fun generateChord(freqs: DoubleArray, durationMs: Int, staggerMs: Int, gain: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs) / 1000
        val out = DoubleArray(n)
        freqs.forEachIndexed { idx, freq ->
            val start = (SAMPLE_RATE * staggerMs * idx) / 1000
            for (i in start until n) {
                val dt = (i - start).toDouble() / SAMPLE_RATE
                val env = exp(-dt * 3.8)
                out[i] += (sin(2.0 * PI * freq * dt) * 0.72 + sin(4.0 * PI * freq * dt) * 0.20) * env
            }
        }
        val norm = gain / freqs.size.coerceAtLeast(1) * 2.1
        return ShortArray(n) { i -> toPcm(out[i] * norm) }
    }

    private fun toPcm(value: Double): Short =
        (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
}
