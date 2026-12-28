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
        "settings", "brightness", "flashlight", "routine", "delete",
        "కాల్", "మెసేజ్", "ఈమెయిల్", "నోటిఫికేషన్",
        "कॉल", "मैसेज", "ईमेल", "नोटिफिकेशन",
        "ಕರೆ", "ಸಂದೇಶ", "ಇಮೇಲ್",
        "വിളിക്ക", "സന്ദേശം", "ഇമെയിൽ",
        "அழை", "செய்தி", "மின்னஞ்சல்"
    )

    private val safeLockScreenWordRegex = Regex(
        """\b(time|date|weather|temperature|alarm|timer|stop|cancel|hello|hi|hey rex|who are you)\b"""
    )

    private val safeLockScreenIndicKeywords = listOf(
        "సమయం", "వాతావరణం", "ఆపు", "समय", "मौसम", "रुको"
    )

    fun evaluate(isKeyguardLocked: Boolean, transcript: String): LockScreenActionDecision {
        if (!isKeyguardLocked) return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        val normalized = transcript.trim().lowercase()
        if (normalized.isEmpty()) return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        if (privateKeywords.any { normalized.contains(it) }) {
            return LockScreenActionDecision.REQUIRE_UNLOCK
        }
        if (safeLockScreenWordRegex.containsMatchIn(normalized) ||
            safeLockScreenIndicKeywords.any { normalized.contains(it) }
        ) {
            return LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN
        }
        // Fail closed for unrecognized commands on a locked screen.
        return LockScreenActionDecision.REQUIRE_UNLOCK
    }
}
