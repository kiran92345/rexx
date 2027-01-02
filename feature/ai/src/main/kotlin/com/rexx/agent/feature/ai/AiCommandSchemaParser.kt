package com.rexx.agent.feature.ai

import com.rexx.agent.core.privacy.PrivacyBlocklist
import com.rexx.agent.core.rules.MessageChannel
import com.rexx.agent.core.rules.NavAction
import com.rexx.agent.core.rules.RexxCommand
import com.rexx.agent.core.rules.SettingsPanelKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Strictly validates JSON returned by the Gemini Cloudflare Worker proxy and maps it
 * ONLY to one entry in the closed RexxCommand sealed hierarchy.
 * Rejects unknown actions, out-of-range parameters, and blocked apps.
 */
object AiCommandSchemaParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseStrict(rawJson: String, fallbackRawText: String): RexxCommand {
        val obj = try {
            json.parseToJsonElement(rawJson).jsonObject
        } catch (_: Exception) {
            return RexxCommand.Unknown(fallbackRawText)
        }
        val action = obj["action"]?.jsonPrimitive?.contentOrNull?.uppercase()
            ?: return RexxCommand.Unknown(fallbackRawText)

        return when (action) {
            "OPEN_APP" -> {
                val target = obj["target"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                when {
                    target.isEmpty() -> RexxCommand.Unknown(fallbackRawText)
                    PrivacyBlocklist.isAppQueryBlocked(target) -> RexxCommand.Blocked(
                        "Blocked: REXX never opens banking, UPI, password manager, authenticator, or store apps."
                    )
                    else -> RexxCommand.OpenApp(target)
                }
            }
            "SYSTEM_NAV" -> {
                val nav = obj["navAction"]?.jsonPrimitive?.contentOrNull?.uppercase()
                val mapped = NavAction.entries.firstOrNull { it.name == nav }
                if (mapped != null) RexxCommand.SystemNav(mapped) else RexxCommand.Unknown(fallbackRawText)
            }
            "CALL_CONTACT" -> {
                val target = obj["target"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (target.isNotEmpty()) RexxCommand.CallContact(target) else RexxCommand.Unknown(fallbackRawText)
            }
            "SEND_MESSAGE" -> {
                val target = obj["target"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val ch = MessageChannel.entries.firstOrNull {
                    it.name == obj["channel"]?.jsonPrimitive?.contentOrNull?.uppercase()
                } ?: MessageChannel.WHATSAPP
                val body = obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (target.isNotEmpty() && body.isNotEmpty()) {
                    RexxCommand.SendMessage(ch, target, body)
                } else RexxCommand.Unknown(fallbackRawText)
            }
            "PLAY_YOUTUBE" -> {
                val q = obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (q.isNotEmpty()) RexxCommand.PlayYouTube(q) else RexxCommand.Unknown(fallbackRawText)
            }
            "PLAY_MUSIC" -> RexxCommand.PlayMusic(obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty())
            "SET_ALARM" -> {
                val h = obj["hour24"]?.jsonPrimitive?.intOrNull ?: return RexxCommand.Unknown(fallbackRawText)
                val m = obj["minute"]?.jsonPrimitive?.intOrNull ?: 0
                if (h in 0..23 && m in 0..59) RexxCommand.SetAlarm(h, m) else RexxCommand.Unknown(fallbackRawText)
            }
            "SET_TIMER" -> {
                val secs = obj["durationSeconds"]?.jsonPrimitive?.intOrNull ?: return RexxCommand.Unknown(fallbackRawText)
                if (secs in 1..86_400) RexxCommand.SetTimer(secs) else RexxCommand.Unknown(fallbackRawText)
            }
            "CREATE_CALENDAR_EVENT" -> {
                val title = obj["target"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isNotEmpty()) RexxCommand.CreateCalendarEvent(title) else RexxCommand.Unknown(fallbackRawText)
            }
            "SET_FLASHLIGHT" -> {
                val enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: return RexxCommand.Unknown(fallbackRawText)
                RexxCommand.SetFlashlight(enabled)
            }
            "SET_VOLUME" -> {
                val pct = obj["percent"]?.jsonPrimitive?.intOrNull?.coerceIn(0, 100)
                if (pct != null) RexxCommand.SetVolume(percent = pct) else RexxCommand.Unknown(fallbackRawText)
            }
            "SET_BRIGHTNESS" -> {
                val pct = obj["percent"]?.jsonPrimitive?.intOrNull?.coerceIn(5, 100)
                if (pct != null) RexxCommand.SetBrightness(percent = pct) else RexxCommand.Unknown(fallbackRawText)
            }
            "OPEN_PANEL" -> {
                val panel = SettingsPanelKind.entries.firstOrNull {
                    it.name == obj["panel"]?.jsonPrimitive?.contentOrNull?.uppercase()
                }
                if (panel != null) RexxCommand.OpenPanel(panel) else RexxCommand.Unknown(fallbackRawText)
            }
            "MAPS_NAVIGATE" -> {
                val dest = obj["target"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (dest.isNotEmpty()) RexxCommand.MapsNavigate(dest) else RexxCommand.Unknown(fallbackRawText)
            }
            "WEB_SEARCH" -> {
                val q = obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (q.isNotEmpty()) RexxCommand.WebSearch(q) else RexxCommand.Unknown(fallbackRawText)
            }
            "IN_APP_SEARCH" -> {
                val app = obj["app"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: obj["target"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val q = obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                when {
                    app.isEmpty() || q.isEmpty() -> RexxCommand.Unknown(fallbackRawText)
                    PrivacyBlocklist.isAppQueryBlocked(app) -> RexxCommand.Blocked(
                        "Blocked: REXX never searches inside banking, UPI, payment, or password apps."
                    )
                    else -> RexxCommand.InAppSearch(app, q)
                }
            }
            "DRAFT_EMAIL" -> {
                val concern = obj["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val recipient = obj["target"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                if (concern.isNotEmpty()) RexxCommand.DraftEmail(recipient, concern) else RexxCommand.Unknown(fallbackRawText)
            }
            "GET_WEATHER" -> RexxCommand.GetWeather(obj["target"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() })
            "READ_NOTIFICATIONS" -> RexxCommand.ReadNotifications
            "OPEN_CAMERA" -> RexxCommand.OpenCamera
            "TAKE_PHOTO" -> RexxCommand.TakePhoto
            "OPEN_HISTORY" -> RexxCommand.OpenHistory
            "CLEAR_HISTORY" -> RexxCommand.ClearHistory
            "REPEAT_LAST_COMMAND" -> RexxCommand.RepeatLastCommand
            else -> RexxCommand.Unknown(fallbackRawText)
        }
    }
}
