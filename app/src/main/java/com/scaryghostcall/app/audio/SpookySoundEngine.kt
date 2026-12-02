package com.scaryghostcall.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates all supernatural phone sound effects & dark ambient wind programmatically
 * using PCM synthesis (zero external copyrighted audio files).
 */
class SpookySoundEngine {

    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ambienceJob: Job? = null
    private var activeSfxTrack: AudioTrack? = null

    fun playDialingTone() {
        playGeneratedSamples(durationSec = 2.2f, volume = 0.42f) { t ->
            // Classic Egyptian/international dual-tone ring modulated with eerie wobble
            val ringGate = if ((t % 1.1f) < 0.55f) 1.0 else 0.0
            val wobble = 1.0 + 0.012 * sin(2.0 * PI * 5.0 * t)
            val toneA = sin(2.0 * PI * 425.0 * wobble * t)
            val toneB = sin(2.0 * PI * 452.0 * t)
            val ghostHarmonic = 0.25 * sin(2.0 * PI * 850.0 * t)
            ringGate * (0.5 * toneA + 0.35 * toneB + ghostHarmonic)
        }
    }

    fun playAnswerClick() {
        playGeneratedSamples(durationSec = 0.55f, volume = 0.55f) { t ->
            if (t < 0.04f) {
                // Receiver mechanical click
                val env = exp(-t * 90.0)
                env * (sin(2.0 * PI * 180.0 * t) + 0.6 * sin(2.0 * PI * 920.0 * t))
            } else {
                // Ghostly answering shimmer
                val dt = t - 0.04f
                val env = exp(-dt * 5.5)
                val freq = 320.0 + 260.0 * dt
                env * (0.65 * sin(2.0 * PI * freq * dt) + 0.35 * sin(2.0 * PI * (freq * 1.498) * dt))
            }
        }
    }

    fun playGhostLaugh() {
        playGeneratedSamples(durationSec = 1.05f, volume = 0.45f) { t ->
            // 5 playful cackle pulses ("ha-ha-ha-ha-ha")
            val pulsePeriod = 0.19f
            val localT = (t % pulsePeriod)
            val pulseIndex = (t / pulsePeriod).toInt()
            val pulseEnv = exp(-localT * 16.0) * (1.0 - exp(-localT * 120.0))
            val baseFreq = 390.0 - pulseIndex * 34.0
            val vibrato = sin(2.0 * PI * 18.0 * t) * 14.0
            val f = (baseFreq + vibrato).coerceAtLeast(160.0)
            pulseEnv * (0.7 * sin(2.0 * PI * f * t) + 0.3 * sin(2.0 * PI * f * 2.02 * t))
        }
    }

    fun playHangupSound() {
        playGeneratedSamples(durationSec = 0.65f, volume = 0.5f) { t ->
            val env = exp(-t * 4.5)
            val descendingFreq = (520.0 - t * 480.0).coerceAtLeast(110.0)
            env * (0.7 * sin(2.0 * PI * descendingFreq * t) + 0.3 * sin(2.0 * PI * 140.0 * t))
        }
    }

    fun startAmbience() {
        if (ambienceJob?.isActive == true) return
        ambienceJob = scope.launch {
            val chunkSamples = sampleRate / 2
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            val track = createTrack(AudioTrack.MODE_STREAM, minBuffer) ?: return@launch
            val pcm = ShortArray(chunkSamples)
            var phase = 0L

            try {
                track.play()
                while (isActive) {
                    for (i in pcm.indices) {
                        val t = (phase + i).toDouble() / sampleRate
                        val swell = 0.5 + 0.5 * sin(2.0 * PI * 0.22 * t)
                        val subDrone = sin(2.0 * PI * 58.0 * t)
                        val eerieFifth = sin(2.0 * PI * 87.3 * t + 0.8 * sin(2.0 * PI * 0.35 * t))
                        val wind = sin(2.0 * PI * 210.0 * t + 1.4 * sin(2.0 * PI * 0.7 * t)) * 0.25
                        val sample = (0.045 * swell * (0.6 * subDrone + 0.4 * eerieFifth + wind))
                            .coerceIn(-1.0, 1.0)
                        pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                    }
                    phase += chunkSamples
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {
                // Ignore audio teardown interruptions
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stopAmbience() {
        ambienceJob?.cancel()
        ambienceJob = null
    }

    fun stopAll() {
        stopAmbience()
        runCatching {
            activeSfxTrack?.stop()
            activeSfxTrack?.release()
        }
        activeSfxTrack = null
    }

    fun release() {
        stopAll()
        scope.cancel()
    }

    private fun playGeneratedSamples(
        durationSec: Float,
        volume: Float,
        generator: (t: Float) -> Double
    ) {
        scope.launch {
            val totalSamples = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val t = i.toFloat() / sampleRate
                val fadeIn = (i / 220f).coerceAtMost(1f)
                val fadeOut = ((totalSamples - i) / 440f).coerceAtMost(1f)
                val value = (generator(t) * volume * fadeIn * fadeOut).coerceIn(-1.0, 1.0)
                pcm[i] = (value * Short.MAX_VALUE).toInt().toShort()
            }

            runCatching {
                activeSfxTrack?.stop()
                activeSfxTrack?.release()
            }

            val track = createTrack(AudioTrack.MODE_STATIC, pcm.size * 2) ?: return@launch
            activeSfxTrack = track
            runCatching {
                track.write(pcm, 0, pcm.size)
                track.play()
            }
        }
    }

    private fun createTrack(mode: Int, bufferBytes: Int): AudioTrack? {
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(mode)
                .build()
        }.getOrNull()
    }
}
