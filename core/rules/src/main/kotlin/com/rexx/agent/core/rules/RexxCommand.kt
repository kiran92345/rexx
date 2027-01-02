package com.rexx.agent.core.rules

import kotlinx.serialization.Serializable

@Serializable
enum class NavAction {
    HOME,
    BACK,
    RECENTS,
    NOTIFICATIONS,
    SCROLL_DOWN,
    SCROLL_UP
}

@Serializable
enum class MessageChannel {
    WHATSAPP,
    SMS
}

@Serializable
enum class SettingsPanelKind {
    WIFI,
    BLUETOOTH
}

@Serializable
enum class AudioStreamKind {
    MEDIA,
    RING,
    ALARM
}

/**
 * Fixed, closed set of typed commands that REXX can execute.
 * Both the deterministic rule engine and (in Phase 6) the Gemini proxy
 * may ONLY map speech to one entry here — never arbitrary taps or scripts.
 */
@Serializable
sealed interface RexxCommand {
    @Serializable data object RexStop : RexxCommand
    @Serializable data class OpenApp(val appQuery: String) : RexxCommand
    @Serializable data class SystemNav(val action: NavAction) : RexxCommand
    @Serializable data class CallContact(val recipientQuery: String) : RexxCommand
    @Serializable data class SendMessage(
        val channel: MessageChannel,
        val recipientQuery: String,
        val body: String
    ) : RexxCommand
    @Serializable data class PlayYouTube(val query: String) : RexxCommand
    @Serializable data class PlayMusic(val query: String) : RexxCommand
    @Serializable data class SetAlarm(
        val hour24: Int,
        val minute: Int,
        val label: String? = null
    ) : RexxCommand
    @Serializable data class SetTimer(val durationSeconds: Int, val label: String? = null) : RexxCommand
    @Serializable data class CreateCalendarEvent(val title: String, val startHint: String? = null) : RexxCommand
    @Serializable data class SetFlashlight(val enabled: Boolean) : RexxCommand
    @Serializable data class SetVolume(
        val stream: AudioStreamKind = AudioStreamKind.MEDIA,
        val percent: Int? = null,
        val deltaSteps: Int? = null,
        val mute: Boolean? = null
    ) : RexxCommand
    @Serializable data class SetBrightness(
        val percent: Int? = null,
        val deltaSteps: Int? = null
    ) : RexxCommand
    @Serializable data class OpenPanel(val panel: SettingsPanelKind) : RexxCommand
    @Serializable data class MapsNavigate(val destination: String) : RexxCommand
    @Serializable data class WebSearch(val query: String) : RexxCommand
    @Serializable data class InAppSearch(val appQuery: String, val query: String) : RexxCommand
    @Serializable data class DraftEmail(
        val recipientQuery: String? = null,
        val concern: String,
        val targetLanguage: String? = null
    ) : RexxCommand
    @Serializable data object ConfirmSendDraft : RexxCommand
    @Serializable data class GetWeather(val city: String? = null) : RexxCommand
    @Serializable data object ReadNotifications : RexxCommand
    @Serializable data object OpenCamera : RexxCommand
    @Serializable data object TakePhoto : RexxCommand
    @Serializable data object OpenHistory : RexxCommand
    @Serializable data object ClearHistory : RexxCommand
    @Serializable data object RepeatLastCommand : RexxCommand
    @Serializable data class Blocked(val reason: String) : RexxCommand
    @Serializable data class Unknown(val rawText: String) : RexxCommand
}
