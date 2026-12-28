package com.rexx.agent.feature.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Pure-Kotlin PCM16 -> WAV encoder so recorded audio stays 100% in RAM
 * before uploading to the Cloudflare Worker cloud STT endpoint.
 */
object WavEncoder {
    const val DEFAULT_SAMPLE_RATE = 16_000

    fun pcm16ToWav(pcmData: ByteArray, sampleRate: Int = DEFAULT_SAMPLE_RATE, channels: Int = 1): ByteArray {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcmData.size)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // AudioFormat = PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((channels * 2).toShort())
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmData.size)
        val out = ByteArray(44 + pcmData.size)
        System.arraycopy(header.array(), 0, out, 0, 44)
        System.arraycopy(pcmData, 0, out, 44, pcmData.size)
        return out
    }

    fun computeNormalizedRms(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sum = 0.0
        for (i in 0 until count) {
            val norm = samples[i] / 32768.0
            sum += norm * norm
        }
        val rms = sqrt(sum / count).toFloat()
        // Boost typical speech levels into a lively 0..1 visual wave range.
        return (rms * 5.2f).coerceIn(0f, 1f)
    }
}

/**
 * Simple energy-based Voice Activity Detection (VAD) tracker:
 * - Waits up to initialSilenceTimeoutMs if the user never speaks.
 * - Once speech begins, stops automatically after endSilenceTimeoutMs of quiet.
 */
class VoiceVadDetector(
    private val speechThreshold: Float = 0.14f,
    private val endSilenceTimeoutMs: Long = 1_350L,
    private val initialSilenceTimeoutMs: Long = 5_500L,
    private val maxRecordMs: Long = 15_000L
) {
    enum class Decision { CONTINUE, STOP_WITH_SPEECH, STOP_NO_SPEECH }

    private var startMs: Long = -1L
    private var lastSpeechMs: Long = -1L
    var heardSpeech: Boolean = false
        private set

    fun onFrame(amplitude: Float, nowMs: Long): Decision {
        if (startMs < 0L) startMs = nowMs
        if (amplitude >= speechThreshold) {
            heardSpeech = true
            lastSpeechMs = nowMs
        }
        val elapsed = nowMs - startMs
        if (elapsed >= maxRecordMs) {
            return if (heardSpeech) Decision.STOP_WITH_SPEECH else Decision.STOP_NO_SPEECH
        }
        if (heardSpeech && (nowMs - lastSpeechMs) >= endSilenceTimeoutMs) {
            return Decision.STOP_WITH_SPEECH
        }
        if (!heardSpeech && elapsed >= initialSilenceTimeoutMs) {
            return Decision.STOP_NO_SPEECH
        }
        return Decision.CONTINUE
    }
}

sealed interface CloudRecordResult {
    data class Captured(val wavBytes: ByteArray) : CloudRecordResult
    data object NoSpeechDetected : CloudRecordResult
    data object Cancelled : CloudRecordResult
    data class Error(val message: String) : CloudRecordResult
}

/**
 * Captures 16 kHz mono PCM16 audio strictly in memory (never written to disk),
 * emits live voice amplitude for orb/circle waves, and stops automatically on silence.
 */
class CloudVoiceRecorder {
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    @Volatile private var cancelled = false
    @Volatile private var activeRecord: AudioRecord? = null

    fun cancel() {
        cancelled = true
        try {
            activeRecord?.stop()
        } catch (_: Exception) {
            // Safe cleanup
        }
        _amplitude.value = 0f
    }

    @SuppressLint("MissingPermission")
    suspend fun recordUtterance(
        initialSilenceTimeoutMs: Long = 5_500L,
        endSilenceTimeoutMs: Long = 1_350L,
        maxRecordMs: Long = 15_000L
    ): CloudRecordResult = withContext(Dispatchers.IO) {
        cancelled = false
        val sampleRate = WavEncoder.DEFAULT_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            return@withContext CloudRecordResult.Error("Microphone buffer unavailable on this device.")
        }
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (_: Exception) {
            return@withContext CloudRecordResult.Error("Microphone permission is required or mic is busy.")
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext CloudRecordResult.Error("Could not initialize microphone.")
        }

        activeRecord = recorder
        val vad = VoiceVadDetector(
            endSilenceTimeoutMs = endSilenceTimeoutMs,
            initialSilenceTimeoutMs = initialSilenceTimeoutMs,
            maxRecordMs = maxRecordMs
        )
        val buffer = ShortArray(1024)
        val pcmStream = ByteArrayOutputStream(sampleRate * 4)

        try {
            recorder.startRecording()
            while (!cancelled) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val amp = WavEncoder.computeNormalizedRms(buffer, read)
                    _amplitude.value = amp
                    for (i in 0 until read) {
                        val s = buffer[i].toInt()
                        pcmStream.write(s and 0xFF)
                        pcmStream.write((s shr 8) and 0xFF)
                    }
                    when (vad.onFrame(amp, System.currentTimeMillis())) {
                        VoiceVadDetector.Decision.CONTINUE -> Unit
                        VoiceVadDetector.Decision.STOP_WITH_SPEECH -> {
                            return@withContext CloudRecordResult.Captured(
                                WavEncoder.pcm16ToWav(pcmStream.toByteArray(), sampleRate)
                            )
                        }
                        VoiceVadDetector.Decision.STOP_NO_SPEECH -> {
                            return@withContext CloudRecordResult.NoSpeechDetected
                        }
                    }
                } else if (read < 0) {
                    return@withContext CloudRecordResult.Error("Microphone read failed (another app may be recording).")
                }
            }
            CloudRecordResult.Cancelled
        } catch (_: CancellationException) {
            CloudRecordResult.Cancelled
        } catch (_: Exception) {
            CloudRecordResult.Error("Audio recording interrupted.")
        } finally {
            _amplitude.value = 0f
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
            activeRecord = null
        }
    }
}
