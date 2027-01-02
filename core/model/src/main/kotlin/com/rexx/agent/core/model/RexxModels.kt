package com.rexx.agent.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppLanguage(
    val tag: String,
    val englishName: String,
    val nativeName: String,
    val sampleGreeting: String
) {
    ENGLISH("en-IN", "English (India)", "English", "Hi! How can I help you today?"),
    TELUGU("te-IN", "Telugu", "తెలుగు", "నమస్కారం! నేను మీకు ఎలా సహాయం చేయగలను?"),
    HINDI("hi-IN", "Hindi", "हिन्दी", "नमस्ते! आज मैं आपकी क्या मदद कर सकता हूँ?"),
    KANNADA("kn-IN", "Kannada", "ಕನ್ನಡ", "ನಮಸ್ಕಾರ! ನಾನು ನಿಮಗೆ ಹೇಗೆ ಸಹಾಯ ಮಾಡಬಹುದು?"),
    MALAYALAM("ml-IN", "Malayalam", "മലയാളം", "നമസ്കാരം! എനിക്ക് എങ്ങനെ സഹായിക്കാനാകും?"),
    TAMIL("ta-IN", "Tamil", "தமிழ்", "வணக்கம்! இன்று நான் உங்களுக்கு எவ்வாறு உதவலாம்?")
}

@Serializable
enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    SUCCESS,
    ERROR
}

@Serializable
enum class ActivationMode(val title: String, val description: String) {
    WAKE_WORD("Hey Rex wake word", "Hands-free microphone foreground service with stop button"),
    FLOATING_BUTTON("Floating button", "Draggable overlay button — lowest battery drain"),
    BOTH("Both", "Wake word plus quick-access floating button")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class VisualQualityMode(val label: String) {
    AUTO("Adaptive (60 fps)"),
    FULL("Rich depth + fur"),
    LITE("Static fallback")
}

@Serializable
enum class PermissionKind(
    val title: String,
    val whyNeeded: String,
    val whenRequested: String,
    val isSpecialAccess: Boolean = false,
    val requiresDisclosure: Boolean = false,
    val optionalLimitedFallback: String
) {
    MICROPHONE(
        title = "Microphone",
        whyNeeded = "Listens to your spoken commands when you tap or say \"Hey Rex\". Audio is never stored.",
        whenRequested = "First push-to-talk or wake word toggle",
        optionalLimitedFallback = "Use typed quick commands and routines instead."
    ),
    NOTIFICATIONS(
        title = "Notifications",
        whyNeeded = "Shows the active wake word status with a Stop button and tap-to-resume after reboot.",
        whenRequested = "When turning on wake word",
        optionalLimitedFallback = "Foreground notification still follows OS rules."
    ),
    CONTACTS(
        title = "Contacts",
        whyNeeded = "Matches names across Telugu, Hindi, Kannada, Malayalam, Tamil, and English scripts. Never uploaded.",
        whenRequested = "First call or message command",
        optionalLimitedFallback = "Speak or enter phone numbers directly."
    ),
    CAMERA(
        title = "Camera",
        whyNeeded = "Shows an in-app preview when you ask REXX to take a photo.",
        whenRequested = "First \"take a photo\" command",
        optionalLimitedFallback = "Opens your default Camera app instead."
    ),
    OVERLAY(
        title = "Display over other apps",
        whyNeeded = "Displays the optional draggable REXX button above other apps.",
        whenRequested = "When enabling Floating Button",
        isSpecialAccess = true,
        optionalLimitedFallback = "Launch REXX from the app icon or notification."
    ),
    WRITE_SETTINGS(
        title = "Modify system settings",
        whyNeeded = "Changes system-wide screen brightness on your command.",
        whenRequested = "First brightness command",
        isSpecialAccess = true,
        optionalLimitedFallback = "Opens Android Display settings panel."
    ),
    LOCATION(
        title = "Approximate location",
        whyNeeded = "Fetches local weather from MET Norway (keyless, CC BY 4.0). Never sent to AI.",
        whenRequested = "First weather command",
        optionalLimitedFallback = "Choose your city manually in Settings."
    ),
    NOTIFICATION_ACCESS(
        title = "Notification access (Opt-in)",
        whyNeeded = "Reads non-sensitive notifications aloud when you ask. OTPs, banking, and payment apps are hard-blocked.",
        whenRequested = "When turning on Read Notifications",
        isSpecialAccess = true,
        requiresDisclosure = true,
        optionalLimitedFallback = "All other commands work normally."
    ),
    ACCESSIBILITY(
        title = "Accessibility service (Limited / Opt-in)",
        whyNeeded = "Performs Home, Back, Recents, Notifications, and Scroll on your command. Deterministic scripts only — never autonomous.",
        whenRequested = "When enabling screen navigation commands",
        isSpecialAccess = true,
        requiresDisclosure = true,
        optionalLimitedFallback = "REXX runs in limited mode using Android Intents and APIs."
    )
}

@Serializable
data class PermissionItemState(
    val kind: PermissionKind,
    val granted: Boolean,
    val disclosureAccepted: Boolean = false
)

@Serializable
enum class CommandCategory(val title: String) {
    NAVIGATION("Apps & Navigation"),
    COMMUNICATION("Calls & Messages"),
    MEDIA("YouTube & Music"),
    TIME("Alarms, Timers & Calendar"),
    DEVICE("Device Controls"),
    INFO("Maps, Search & Weather"),
    CAMERA("Camera & Notifications"),
    SAFETY("Safety Control")
}

@Serializable
data class CommandExample(
    val id: String,
    val category: CommandCategory,
    val title: String,
    val usesIntentOnly: Boolean,
    val phrases: Map<AppLanguage, String>,
    val note: String? = null
)

@Serializable
data class RoutineStep(
    val id: String,
    val label: String,
    val commandPreview: String
)

@Serializable
data class Routine(
    val id: String,
    val name: String,
    val triggerPhrase: String,
    val language: AppLanguage,
    val steps: List<RoutineStep>,
    val isEnabled: Boolean = true
)

@Serializable
enum class CommandSource {
    RULE_ENGINE,
    GEMINI_PROXY,
    ROUTINE
}

@Serializable
data class HistoryItem(
    val id: String,
    val transcript: String,
    val reply: String,
    val language: AppLanguage,
    val source: CommandSource,
    val timestampLabel: String,
    val succeeded: Boolean,
    val aiReported: Boolean = false,
    val timestampEpochMs: Long = 0L
)

@Serializable
data class BlockedAppEntry(
    val packageName: String,
    val appName: String,
    val reason: String,
    val isSystemHardBlock: Boolean = true
)

@Serializable
data class FeatureFlags(
    val wakeWordEnabled: Boolean = false,
    val directCallEnabled: Boolean = false,
    val accessibilityScriptsEnabled: Boolean = false,
    val broadLauncherQueryEnabled: Boolean = false
)

@Serializable
data class UserSettings(
    val primaryLanguage: AppLanguage = AppLanguage.ENGLISH,
    val activationMode: ActivationMode = ActivationMode.FLOATING_BUTTON,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val reduceMotion: Boolean = false,
    val visualQualityMode: VisualQualityMode = VisualQualityMode.AUTO,
    val readNotificationsOptIn: Boolean = false,
    val manualCity: String = "Hyderabad",
    val featureFlags: FeatureFlags = FeatureFlags()
)

@Serializable
data class LanguagePackStatus(
    val language: AppLanguage,
    val speechPackInstalled: Boolean,
    val voicePackInstalled: Boolean
)
