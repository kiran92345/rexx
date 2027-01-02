package com.rexx.agent.feature.activation

import android.annotation.SuppressLint
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

enum class WakeWordLicensingStatus {
    COMMERCIAL_CLEARED,
    DEV_ONLY_PENDING_MODEL_LICENSE,
    MODEL_MISSING
}

/**
 * Pluggable on-device keyword-spotting interface ("Hey Rex").
 * Audio frames must be processed strictly in RAM and discarded immediately.
 */
interface WakeWordEngine {
    val engineName: String
    val licensingStatus: WakeWordLicensingStatus
    val isModelAvailable: Boolean
    val missingAssetFiles: List<String> get() = emptyList()
    fun start(onWakeWordDetected: () -> Unit, onError: (String) -> Unit)
    fun stop()
}

/**
 * Checks assets/kws/ for the files required to activate sherpa-onnx KWS:
 * encoder.onnx, decoder.onnx, joiner.onnx, tokens.txt, keywords.txt.
 */
data class KwsAssetReport(
    val presentFiles: List<String>,
    val missingFiles: List<String>
) {
    val isComplete: Boolean get() = missingFiles.isEmpty()
}

object KwsAssetInspector {
    const val KWS_ASSET_DIR = "kws"
    val REQUIRED_FILES = listOf(
        "encoder.onnx",
        "decoder.onnx",
        "joiner.onnx",
        "tokens.txt",
        "keywords.txt"
    )

    fun evaluateFileList(existingFiles: Collection<String>): KwsAssetReport {
        val set = existingFiles.map { it.trim() }.toSet()
        val present = REQUIRED_FILES.filter { it in set }
        val missing = REQUIRED_FILES.filter { it !in set }
        return KwsAssetReport(presentFiles = present, missingFiles = missing)
    }

    fun inspectAssets(assetManager: AssetManager): KwsAssetReport {
        val listed = runCatching { assetManager.list(KWS_ASSET_DIR)?.toList().orEmpty() }.getOrDefault(emptyList())
        return evaluateFileList(listed)
    }
}

/**
 * Lightweight energy-based voice activity gate run strictly in RAM so silent frames
 * never hit the keyword spotter CPU path, saving battery on continuous listening.
 */
class EnergyVadGate(
    private val speechRmsThreshold: Float = 0.018f,
    private val hangoverFrames: Int = 6
) {
    private var remainingHangover = 0

    fun computeRms(pcm16: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val norm = pcm16[i] / 32768.0
            sumSq += norm * norm
        }
        return sqrt(sumSq / count).toFloat()
    }

    fun shouldPassToKws(pcm16: ShortArray, count: Int): Boolean {
        val rms = computeRms(pcm16, count)
        if (rms >= speechRmsThreshold) {
            remainingHangover = hangoverFrames
            return true
        }
        return if (remainingHangover > 0) {
            remainingHangover--
            true
        } else {
            false
        }
    }

    fun reset() {
        remainingHangover = 0
    }
}

/**
 * RAM-only 16 kHz mono PCM16 AudioRecord capture loop with energy VAD gating.
 * Frames are passed directly to [onSpeechFrame] and overwritten/discarded immediately.
 */
class WakeWordAudioLoop(
    private val energyVadGate: EnergyVadGate = EnergyVadGate()
) {
    private var loopJob: Job? = null
    @Volatile
    private var activeRecord: AudioRecord? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @SuppressLint("MissingPermission")
    fun start(
        onSpeechFrame: (FloatArray) -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        energyVadGate.reset()
        loopJob = scope.launch {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                onError("Unable to initialize 16 kHz audio buffer on this device.")
                return@launch
            }
            val bufferSize = maxOf(minBuf * 2, sampleRate / 5 * 2)
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrElse {
                onError(it.message ?: "Failed to open microphone for wake word.")
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                onError("Microphone hardware is busy or unavailable.")
                return@launch
            }

            activeRecord = recorder
            val pcm = ShortArray(1_024)
            val floats = FloatArray(pcm.size)
            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(pcm, 0, pcm.size)
                    if (read > 0 && energyVadGate.shouldPassToKws(pcm, read)) {
                        for (i in 0 until read) {
                            floats[i] = pcm[i] / 32768f
                        }
                        onSpeechFrame(if (read == floats.size) floats else floats.copyOf(read))
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    onError(e.message ?: "Wake word audio loop interrupted.")
                }
            } finally {
                if (activeRecord === recorder) {
                    activeRecord = null
                }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                pcm.fill(0)
                floats.fill(0f)
            }
        }
    }

    fun stop() {
        val recorder = activeRecord
        activeRecord = null
        loopJob?.cancel()
        loopJob = null
        runCatching { recorder?.stop() }
    }
}

/**
 * Default Play-safe adapter when no commercially cleared "Hey Rex" ONNX weights
 * are bundled yet. Inspects assets/kws/ and wires the RAM-only [WakeWordAudioLoop]
 * so cleared sherpa-onnx weights (v2.0.x on JitPack, 16 KB ELF aligned) can be
 * plugged in cleanly without shipping unlicensed GigaSpeech/CC-BY-NC weights.
 */
class PendingLicenseSherpaOnnxEngine(
    private val assetReport: KwsAssetReport = KwsAssetInspector.evaluateFileList(emptyList())
) : WakeWordEngine {
    override val engineName: String = if (assetReport.isComplete) {
        "sherpa-onnx (weights found — awaiting native AAR link)"
    } else {
        "sherpa-onnx (pending cleared weights)"
    }
    override val licensingStatus: WakeWordLicensingStatus = if (assetReport.isComplete) {
        WakeWordLicensingStatus.DEV_ONLY_PENDING_MODEL_LICENSE
    } else {
        WakeWordLicensingStatus.MODEL_MISSING
    }
    override val isModelAvailable: Boolean = false
    override val missingAssetFiles: List<String> = assetReport.missingFiles

    private val audioLoop = WakeWordAudioLoop()

    override fun start(onWakeWordDetected: () -> Unit, onError: (String) -> Unit) {
        val missingMsg = if (missingAssetFiles.isNotEmpty()) {
            "Missing assets/kws/ files: ${missingAssetFiles.joinToString()}. "
        } else {
            "Weights found in assets/kws/, link com.github.k2-fsa:sherpa-onnx:v2.0.1 and verify 16 KB ELF alignment. "
        }
        onError(
            missingMsg +
                "Use the 1 cm 3D Floating Orb, default Assistant trigger, or Push-to-Talk in the meantime."
        )
    }

    override fun stop() {
        audioLoop.stop()
    }
}

data class WakeWordGateInput(
    val featureFlagEnabled: Boolean,
    val modelAvailable: Boolean,
    val hasMicPermission: Boolean,
    val inPhoneCallOrVoip: Boolean,
    val anotherAppUsingMic: Boolean
)

sealed interface WakeWordGateDecision {
    data object AllowListening : WakeWordGateDecision
    data class Pause(val reason: String) : WakeWordGateDecision
    data class Disallow(val reason: String) : WakeWordGateDecision
}

object WakeWordGate {
    fun evaluate(input: WakeWordGateInput): WakeWordGateDecision = when {
        !input.featureFlagEnabled ->
            WakeWordGateDecision.Disallow("Wake word is disabled by feature flag in this build.")
        !input.hasMicPermission ->
            WakeWordGateDecision.Disallow("Microphone permission is required for Hey Rex.")
        !input.modelAvailable ->
            WakeWordGateDecision.Disallow("Commercially cleared Hey Rex model weights are not installed yet.")
        input.inPhoneCallOrVoip ->
            WakeWordGateDecision.Pause("Paused during active phone or VoIP call.")
        input.anotherAppUsingMic ->
            WakeWordGateDecision.Pause("Paused while another app is using the microphone.")
        else -> WakeWordGateDecision.AllowListening
    }
}

/**
 * Enforces Android 14/15/16 foreground service boot rules:
 * NEVER start a microphone foreground service directly from BOOT_COMPLETED.
 */
object BootResumePolicy {
    fun canStartMicForegroundServiceFromBoot(sdkInt: Int): Boolean = false

    fun shouldPostTapToResumeNotification(userHadWakeWordEnabled: Boolean): Boolean =
        userHadWakeWordEnabled
}
