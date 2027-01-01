package com.rexx.agent.feature.activation

import com.rexx.agent.core.model.AssistantState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared snapshot pushed from the app ViewModel / VoiceInteractionSession to
 * the 96dp floating circle so every overlay surface mirrors live assistant state.
 */
data class FloatingOrbSnapshot(
    val assistantState: AssistantState = AssistantState.IDLE,
    val amplitude: Float = 0f,
    val statusLabel: String = "Tap to talk",
    val followUpActive: Boolean = false,
    val isLockedScreen: Boolean = false
)

sealed interface AssistantOverlayAction {
    data object ToggleListening : AssistantOverlayAction
    data object StopAll : AssistantOverlayAction
    data object RequestUnlock : AssistantOverlayAction
    data object DismissOverlay : AssistantOverlayAction
}

/**
 * In-process event bus connecting MainActivity / RexxAppViewModel,
 * FloatingButtonService, and RexxVoiceInteractionSession without storing audio.
 */
object RexxLiveAssistantBus {
    private val _snapshot = MutableStateFlow(FloatingOrbSnapshot())
    val snapshot: StateFlow<FloatingOrbSnapshot> = _snapshot.asStateFlow()

    private val _actions = MutableSharedFlow<AssistantOverlayAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<AssistantOverlayAction> = _actions.asSharedFlow()

    fun updateState(
        assistantState: AssistantState,
        amplitude: Float = _snapshot.value.amplitude,
        statusLabel: String = defaultLabelFor(assistantState),
        followUpActive: Boolean = _snapshot.value.followUpActive,
        isLockedScreen: Boolean = _snapshot.value.isLockedScreen
    ) {
        _snapshot.update {
            it.copy(
                assistantState = assistantState,
                amplitude = amplitude.coerceIn(0f, 1f),
                statusLabel = statusLabel,
                followUpActive = followUpActive,
                isLockedScreen = isLockedScreen
            )
        }
    }

    fun updateAmplitude(amplitude: Float) {
        _snapshot.update { it.copy(amplitude = amplitude.coerceIn(0f, 1f)) }
    }

    fun emitAction(action: AssistantOverlayAction) {
        _actions.tryEmit(action)
    }

    fun reset() {
        _snapshot.value = FloatingOrbSnapshot()
    }

    fun defaultLabelFor(state: AssistantState): String = when (state) {
        AssistantState.IDLE -> "Tap to talk"
        AssistantState.LISTENING -> "Listening…"
        AssistantState.THINKING -> "Thinking…"
        AssistantState.SPEAKING -> "Speaking…"
        AssistantState.SUCCESS -> "Done"
        AssistantState.ERROR -> "Stopped / Error"
    }
}

/**
 * Pure policy for continuous follow-up listening after REXX finishes replying,
 * so users can ask follow-up questions without repeating "Hey Rex".
 */
object FollowUpPolicy {
    const val DEFAULT_MAX_TURNS = 4
    const val FOLLOW_UP_SILENCE_TIMEOUT_MS = 6_500L

    private val exitPhrases = setOf(
        "stop", "cancel", "nevermind", "never mind", "bye", "goodbye",
        "that's all", "thats all", "nothing else", "done", "no thanks",
        "ఆపు", "సరే బై", "रुको", "बस", "बंद करो", "నిలిపివేయి",
        "ನಿಲ್ಲಿಸಿ", "മതി", "நிறுத்து"
    )

    fun isExitPhrase(rawText: String): Boolean {
        val cleaned = rawText.trim().lowercase().replace(Regex("[.!?।,]+$"), "").trim()
        if (cleaned.isEmpty()) return false
        return cleaned in exitPhrases || cleaned.startsWith("rex stop") || cleaned.startsWith("rexx stop")
    }

    fun shouldOpenFollowUp(
        completedTurnCount: Int,
        lastCommandSucceeded: Boolean,
        hasMicPermission: Boolean,
        userCancelled: Boolean,
        isSpeakingPrompt: Boolean,
        maxTurns: Int = DEFAULT_MAX_TURNS
    ): Boolean {
        if (userCancelled || !hasMicPermission || !lastCommandSucceeded || isSpeakingPrompt) return false
        return completedTurnCount < maxTurns
    }
}

/**
 * Lock-screen privacy boundary: REXX may wake and listen on a locked screen,
 * but private/sensitive commands require unlocking via KeyguardManager.
 * Never bypasses secure PIN, pattern, password, or biometric locks.
 */
enum class LockScreenActionDecision {
    ALLOW_ON_LOCK_SCREEN,
    REQUIRE_UNLOCK
}

object LockScreenActionPolicy {
    private val privateKeywords = listOf(
        "call", "dial", "phone", "message", "whatsapp", "sms", "text",
        "email", "mail", "gmail", "notification", "read notifications",
        "contact", "photo", "camera", "selfie", "search", "open ",
        "settings", "brightness", "flashlight", "torch", "wifi", "wi-fi",
        "bluetooth", "volume", "navigate", "directions", "routine", "delete",
        "history", "last command", "otp", "pin", "mpin", "password", "passcode",
        "bank", "balance", "upi", "pay", "transfer", "send money", "buy",
        "కాల్", "మెసేజ్", "ఈమెయిల్", "నోటిఫికేషన్", "చరిత్ర", "హిస్టరీ", "ఓటీపీ", "పాస్",
        "कॉल", "मैसेज", "ईमेल", "नोटिफिकेशन", "इतिहास", "हिस्ट्री", "ओटीपी", "पासवर्ड", "पैसे",
        "ಕರೆ", "ಸಂದೇಶ", "ಇಮೇಲ್", "ಇತಿಹಾಸ", "ಒಟಿಪಿ",
        "വിളിക്ക", "സന്ദേശം", "ഇമെയിൽ", "ചരിത്രം", "ഒടിപി",
        "அழை", "செய்தி", "மின்னஞ்சல்", "வரலாறு", "ஓடிபி"
    )

    private val safeLockScreenExactOrPattern = Regex(
        """^(?:hey\s+rexx?|hi|hello|stop|rex\s+stop|cancel|who\s+are\s+you|(?:what(?:'s|\s+is)\s+(?:the\s+)?)?(?:time|date|weather|temperature)(?:\s+in\s+[a-z\s]{2,25})?|(?:set\s+(?:an?\s+)?)?(?:alarm|timer)\s+.+)$"""
    )

    private val safeLockScreenIndicExact = listOf(
        "సమయం", "వాతావరణం", "ఆపు", "రెక్స్ ఆపు", "समय", "मौसम", "रुको", "रेक्स रुको"
    )

    fun evaluate(isKeyguardLocked: Boolean, transcript: String): LockScreenActionDecision {
        if (!isKeyguardLocked) return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        val normalized = transcript.trim().lowercase().replace(Regex("[.!?।,]+$"), "").trim()
        if (normalized.isEmpty()) return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        if (privateKeywords.any { normalized.contains(it) }) {
            return LockScreenActionDecision.REQUIRE_UNLOCK
        }
        if (safeLockScreenExactOrPattern.matches(normalized) ||
            safeLockScreenIndicExact.any { normalized == it || normalized.endsWith(" $it") }
        ) {
            return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        }
        // Fail closed for unrecognized commands on a locked screen.
        return LockScreenActionDecision.REQUIRE_UNLOCK
    }
}
