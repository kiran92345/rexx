package com.rexx.agent.feature.activation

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
    fun start(onWakeWordDetected: () -> Unit, onError: (String) -> Unit)
    fun stop()
}

/**
 * Default Play-safe adapter when no commercially cleared "Hey Rex" ONNX weights
 * are bundled yet. Prevents shipping unverified GigaSpeech/CC-BY-NC weights.
 *
 * Integration contract for custom/cleared sherpa-onnx (>= 1.2.9, 16 KB ELF aligned):
 *   1. Place cleared encoder/decoder/joiner/tokens/keywords under assets/kws/
 *   2. Verify every .so via `readelf -l` (ALIGN >= 0x4000)
 *   3. Bind your sherpa-onnx implementation in ActivationModule and flip FLAG_WAKE_WORD
 */
class PendingLicenseSherpaOnnxEngine : WakeWordEngine {
    override val engineName: String = "sherpa-onnx (pending cleared weights)"
    override val licensingStatus: WakeWordLicensingStatus = WakeWordLicensingStatus.MODEL_MISSING
    override val isModelAvailable: Boolean = false

    override fun start(onWakeWordDetected: () -> Unit, onError: (String) -> Unit) {
        onError(
            "Wake word weights are not bundled in this build pending commercial licensing clearance. " +
                "Use Push-to-Talk or the Floating Button."
        )
    }

    override fun stop() = Unit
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
