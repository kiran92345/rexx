package com.rexx.agent.feature.commands

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.privacy.PrivacyBlocklist
import com.rexx.agent.core.rules.AudioStreamKind
import com.rexx.agent.core.rules.ContactCandidate
import com.rexx.agent.core.rules.ContactMatchResult
import com.rexx.agent.core.rules.ContactMatcher
import com.rexx.agent.core.rules.MessageChannel
import com.rexx.agent.core.rules.RexxCommand
import com.rexx.agent.core.rules.SettingsPanelKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ExecutionOutcome {
    data class Spoken(val message: String, val succeeded: Boolean = true) : ExecutionOutcome
    data class NeedsPermission(val permission: String, val explanation: String) : ExecutionOutcome
    data class NeedsDisambiguation(
        val prompt: String,
        val options: List<ContactCandidate>,
        val pendingAction: PendingContactAction
    ) : ExecutionOutcome
    data object OpenCameraCaptureScreen : ExecutionOutcome
    data class DeferredToPhase4(val message: String) : ExecutionOutcome
    data class FallbackToAi(val rawText: String) : ExecutionOutcome
}

sealed interface PendingContactAction {
    data object Call : PendingContactAction
    data class SendMessage(val channel: MessageChannel, val body: String) : PendingContactAction
}

/**
 * Executes safe, Play-compliant commands via official Android Intents and APIs only.
 * Zero restricted permissions (no SEND_SMS, READ_CALL_LOG, QUERY_ALL_PACKAGES, SCHEDULE_EXACT_ALARM).
 */
@Singleton
class SafeCommandExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val weatherClient: MetNorwayWeatherClient
) {
    suspend fun execute(
        command: RexxCommand,
        language: AppLanguage,
        manualCity: String
    ): ExecutionOutcome = when (command) {
        RexxCommand.RexStop -> ExecutionOutcome.Spoken(
            if (language == AppLanguage.TELUGU) "ఆపేసాను." else "Stopped."
        )
        is RexxCommand.Blocked -> ExecutionOutcome.Spoken(command.reason, succeeded = false)
        is RexxCommand.OpenApp -> openApp(command.appQuery)
        is RexxCommand.CallContact -> resolveAndCall(command.recipientQuery)
        is RexxCommand.SendMessage -> resolveAndSendMessage(command.channel, command.recipientQuery, command.body)
        is RexxCommand.PlayYouTube -> playYouTube(command.query)
        is RexxCommand.PlayMusic -> playMusic(command.query)
        is RexxCommand.SetAlarm -> setAlarm(command.hour24, command.minute, command.label)
        is RexxCommand.SetTimer -> setTimer(command.durationSeconds, command.label)
        is RexxCommand.CreateCalendarEvent -> createCalendarEvent(command.title)
        is RexxCommand.SetFlashlight -> setFlashlight(command.enabled)
        is RexxCommand.SetVolume -> setVolume(command.stream, command.percent, command.deltaSteps, command.mute)
        is RexxCommand.SetBrightness -> setBrightness(command.percent, command.deltaSteps)
        is RexxCommand.OpenPanel -> openPanel(command.panel)
        is RexxCommand.MapsNavigate -> mapsNavigate(command.destination)
        is RexxCommand.WebSearch -> webSearch(command.query)
        is RexxCommand.InAppSearch -> inAppSearch(command.appQuery, command.query)
        is RexxCommand.DraftEmail -> ExecutionOutcome.Spoken(
            "Drafting email about \"${command.concern}\"…"
        )
        RexxCommand.ConfirmSendDraft -> ExecutionOutcome.Spoken(
            "No open draft ready to send yet."
        )
        is RexxCommand.GetWeather -> fetchWeather(command.city ?: manualCity)
        RexxCommand.OpenCamera -> openSystemCamera()
        RexxCommand.TakePhoto -> ExecutionOutcome.OpenCameraCaptureScreen
        RexxCommand.OpenHistory -> ExecutionOutcome.Spoken("Opening command history.")
        RexxCommand.ClearHistory -> ExecutionOutcome.Spoken("Please confirm to clear your on-device history.")
        RexxCommand.RepeatLastCommand -> ExecutionOutcome.Spoken("Repeating last command.")
        is RexxCommand.SystemNav -> ExecutionOutcome.DeferredToPhase4(
            "Screen navigation (${command.action.name.lowercase()}) uses optional Accessibility access — coming in Phase 4."
        )
        RexxCommand.ReadNotifications -> ExecutionOutcome.DeferredToPhase4(
            "Reading notifications aloud uses opt-in Notification Access — coming in Phase 4."
        )
        is RexxCommand.Unknown -> ExecutionOutcome.FallbackToAi(command.rawText)
    }

    fun executeContactChoice(candidate: ContactCandidate, action: PendingContactAction): ExecutionOutcome =
        when (action) {
            PendingContactAction.Call -> launchDialer(candidate.displayName, candidate.phoneNumber)
            is PendingContactAction.SendMessage -> launchMessageComposer(action.channel, candidate.displayName, candidate.phoneNumber, action.body)
        }

    private fun openApp(query: String): ExecutionOutcome {
        if (PrivacyBlocklist.isAppQueryBlocked(query)) {
            return ExecutionOutcome.Spoken("Blocked: REXX never opens banking, UPI, password, or authenticator apps.", false)
        }
        val known = AppAllowlist.resolvePackage(query)
            ?: return ExecutionOutcome.Spoken("I couldn't find \"$query\" in the safe app list yet.", false)
        if (PrivacyBlocklist.isPackageBlocked(known.packageName)) {
            return ExecutionOutcome.Spoken("Blocked: REXX never opens banking, UPI, payment, password, or authenticator apps.", false)
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(known.packageName)
            ?: return ExecutionOutcome.Spoken("${known.label} is not installed on this phone.", false)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            ExecutionOutcome.Spoken("Opening ${known.label}.")
        } catch (_: Exception) {
            ExecutionOutcome.Spoken("Couldn't open ${known.label}.", false)
        }
    }

    private suspend fun resolveAndCall(recipientQuery: String): ExecutionOutcome {
        val digitsOnly = recipientQuery.replace(Regex("[\\s-]"), "")
        if (digitsOnly.matches(Regex("^\\+?\\d{6,}$"))) {
            return launchDialer(recipientQuery, digitsOnly)
        }
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return ExecutionOutcome.NeedsPermission(
                Manifest.permission.READ_CONTACTS,
                "Allow Contacts permission so REXX can look up \"$recipientQuery\" locally (never uploaded)."
            )
        }
        val contacts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadDeviceContacts() }
        return when (val match = ContactMatcher.match(recipientQuery, contacts)) {
            is ContactMatchResult.Exact -> launchDialer(match.candidate.displayName, match.candidate.phoneNumber)
            is ContactMatchResult.Ambiguous -> ExecutionOutcome.NeedsDisambiguation(
                prompt = "Multiple contacts match \"$recipientQuery\". Which one?",
                options = match.candidates,
                pendingAction = PendingContactAction.Call
            )
            ContactMatchResult.NotFound -> ExecutionOutcome.Spoken(
                "No contact matched \"$recipientQuery\".", false
            )
        }
    }

    private suspend fun resolveAndSendMessage(channel: MessageChannel, recipientQuery: String, body: String): ExecutionOutcome {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return ExecutionOutcome.NeedsPermission(
                Manifest.permission.READ_CONTACTS,
                "Allow Contacts permission to find \"$recipientQuery\" locally before opening ${channel.name}."
            )
        }
        val contacts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadDeviceContacts() }
        return when (val match = ContactMatcher.match(recipientQuery, contacts)) {
            is ContactMatchResult.Exact -> launchMessageComposer(channel, match.candidate.displayName, match.candidate.phoneNumber, body)
            is ContactMatchResult.Ambiguous -> ExecutionOutcome.NeedsDisambiguation(
                prompt = "Multiple contacts match \"$recipientQuery\". Choose one to message:",
                options = match.candidates,
                pendingAction = PendingContactAction.SendMessage(channel, body)
            )
            ContactMatchResult.NotFound -> ExecutionOutcome.Spoken(
                "No contact matched \"$recipientQuery\".", false
            )
        }
    }

    private fun launchDialer(name: String, phone: String): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Opening dialer for $name.")
    }

    private fun launchMessageComposer(
        channel: MessageChannel,
        name: String,
        phone: String,
        body: String
    ): ExecutionOutcome {
        val intent = when (channel) {
            MessageChannel.SMS -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone, null)).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            MessageChannel.WHATSAPP -> {
                val digits = phone.replace(Regex("[^\\d]"), "")
                val encoded = Uri.encode(body)
                Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
        val label = if (channel == MessageChannel.WHATSAPP) "WhatsApp" else "Messages"
        return startSafely(intent, "Opening $label composer for $name.")
    }

    private fun playYouTube(query: String): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ExecutionOutcome.Spoken("Searching YouTube for \"$query\".")
        } catch (_: ActivityNotFoundException) {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            startSafely(web, "Opening YouTube search in browser.")
        }
    }

    private fun playMusic(query: String): ExecutionOutcome {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, if (query.isBlank()) "Opening music." else "Playing $query.")
    }

    private fun setAlarm(hour24: Int, minute: Int, label: String?): ExecutionOutcome {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Setting alarm for %02d:%02d in Clock.".format(hour24, minute))
    }

    private fun setTimer(seconds: Int, label: String?): ExecutionOutcome {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Starting timer in Clock.")
    }

    private fun createCalendarEvent(title: String): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Opening Calendar to add \"$title\".")
    }

    private fun setFlashlight(enabled: Boolean): ExecutionOutcome {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ExecutionOutcome.Spoken("This device has no flashlight.", false)
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val maxLevel = cm.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                if (maxLevel > 1) {
                    cm.turnOnTorchWithStrengthLevel(cameraId, maxLevel)
                } else {
                    cm.setTorchMode(cameraId, true)
                }
            } else {
                cm.setTorchMode(cameraId, enabled)
            }
            ExecutionOutcome.Spoken(if (enabled) "Flashlight turned on." else "Flashlight turned off.")
        } catch (_: Exception) {
            ExecutionOutcome.Spoken("Couldn't change flashlight right now.", false)
        }
    }

    private fun setVolume(
        stream: AudioStreamKind,
        percent: Int?,
        deltaSteps: Int?,
        mute: Boolean?
    ): ExecutionOutcome {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val streamType = when (stream) {
            AudioStreamKind.MEDIA -> AudioManager.STREAM_MUSIC
            AudioStreamKind.RING -> AudioManager.STREAM_RING
            AudioStreamKind.ALARM -> AudioManager.STREAM_ALARM
        }
        val max = am.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val current = am.getStreamVolume(streamType)
        val target = when {
            mute == true -> 0
            percent != null -> (max * percent / 100f).toInt().coerceIn(0, max)
            deltaSteps != null -> (current + deltaSteps).coerceIn(0, max)
            else -> current
        }
        return try {
            am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
            val pct = (target * 100 / max)
            ExecutionOutcome.Spoken("Volume set to $pct%.")
        } catch (_: SecurityException) {
            ExecutionOutcome.Spoken("Do Not Disturb blocks changing this volume.", false)
        }
    }

    private fun setBrightness(percent: Int?, deltaSteps: Int?): ExecutionOutcome {
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            startSafely(intent, "")
            return ExecutionOutcome.Spoken(
                "Grant 'Modify system settings' to let REXX change screen brightness.",
                succeeded = false
            )
        }
        return try {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            val current = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
            val currentPct = (current * 100 / 255)
            val newPct = (percent ?: (currentPct + (deltaSteps ?: 0))).coerceIn(5, 100)
            val raw = (newPct * 255 / 100).coerceIn(10, 255)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, raw)
            ExecutionOutcome.Spoken("Brightness set to $newPct%.")
        } catch (_: Exception) {
            ExecutionOutcome.Spoken("Couldn't adjust system brightness.", false)
        }
    }

    private fun openPanel(panel: SettingsPanelKind): ExecutionOutcome {
        val intent = when (panel) {
            SettingsPanelKind.WIFI -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_WIFI)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            SettingsPanelKind.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return startSafely(intent, "Opening ${panel.name.lowercase()} panel.")
    }

    private fun mapsNavigate(destination: String): ExecutionOutcome {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=${Uri.encode(destination)}")
        ).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ExecutionOutcome.Spoken("Starting navigation to $destination.")
        } catch (_: ActivityNotFoundException) {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(destination)}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            startSafely(web, "Opening Maps directions in browser.")
        }
    }

    private fun webSearch(query: String): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Searching for \"$query\".")
    }

    private fun inAppSearch(appQuery: String, query: String): ExecutionOutcome {
        if (PrivacyBlocklist.isAppQueryBlocked(appQuery)) {
            return ExecutionOutcome.Spoken(
                "Blocked: REXX never searches inside banking, UPI, payment, or password apps.",
                succeeded = false
            )
        }
        val encoded = Uri.encode(query)
        val appLower = appQuery.trim().lowercase()
        val deepLinkUri = when {
            appLower.contains("flipkart") -> "https://www.flipkart.com/search?q=$encoded"
            appLower.contains("amazon") -> "https://www.amazon.in/s?k=$encoded"
            appLower.contains("swiggy") -> "https://www.swiggy.com/search?query=$encoded"
            appLower.contains("zomato") -> "https://www.zomato.com/search?q=$encoded"
            appLower.contains("spotify") -> "spotify:search:$encoded"
            appLower.contains("maps") -> "geo:0,0?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded+${Uri.encode(appQuery)}"
        }
        val known = AppAllowlist.resolvePackage(appQuery)
        if (known != null && !PrivacyBlocklist.isPackageBlocked(known.packageName)) {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri)).apply {
                setPackage(known.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(appIntent) }.isSuccess) {
                return ExecutionOutcome.Spoken("Searching for \"$query\" on ${known.label}.")
            }
        }
        // Fallback: open deep link in browser if app doesn't accept direct search URI.
        val webFallback = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(webFallback, "Opening search for \"$query\" on $appQuery.")
    }

    fun openEmailDraft(
        recipientEmail: String?,
        subject: String,
        formattedBody: String
    ): ExecutionOutcome {
        val mailUri = if (!recipientEmail.isNullOrBlank() && recipientEmail.contains("@")) {
            Uri.fromParts("mailto", recipientEmail.trim(), null)
        } else {
            Uri.parse("mailto:")
        }
        val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, formattedBody)
            if (!recipientEmail.isNullOrBlank() && recipientEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ExecutionOutcome.Spoken("Opened email draft \"$subject\" in your mail app.")
        } catch (_: ActivityNotFoundException) {
            ExecutionOutcome.Spoken("No email app is installed to open this draft.", succeeded = false)
        } catch (_: Exception) {
            ExecutionOutcome.Spoken("Couldn't open email draft right now.", succeeded = false)
        }
    }

    private suspend fun fetchWeather(city: String): ExecutionOutcome {
        val result = weatherClient.fetchByCity(city)
        return result.fold(
            onSuccess = { w ->
                ExecutionOutcome.Spoken(
                    "In ${w.placeName}, it's ${"%.1f".format(w.temperatureC)}°C (${w.symbolCode}). ${w.attribution}."
                )
            },
            onFailure = { e ->
                ExecutionOutcome.Spoken(
                    "Couldn't fetch weather right now: ${e.message ?: "check your internet connection"}.",
                    succeeded = false
                )
            }
        )
    }

    private fun openSystemCamera(): ExecutionOutcome {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(intent, "Opening Camera.")
    }

    private fun loadDeviceContacts(): List<ContactCandidate> {
        val list = mutableListOf<ContactCandidate>()
        val cursor = try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null, null
            )
        } catch (_: SecurityException) {
            return emptyList()
        } ?: return emptyList()
        cursor.use { c ->
            val nameIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val name = c.getString(nameIdx)?.trim().orEmpty()
                val num = c.getString(numIdx)?.trim().orEmpty()
                if (name.isNotEmpty() && num.isNotEmpty()) {
                    list.add(ContactCandidate(name, num))
                }
            }
        }
        return list.distinctBy { "${it.displayName}|${it.phoneNumber.replace(" ", "")}" }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun startSafely(intent: Intent, spokenOk: String): ExecutionOutcome = try {
        context.startActivity(intent)
        ExecutionOutcome.Spoken(spokenOk)
    } catch (_: ActivityNotFoundException) {
        ExecutionOutcome.Spoken("No compatible app is installed to handle that command.", false)
    } catch (_: Exception) {
        ExecutionOutcome.Spoken("Couldn't complete that action on this device.", false)
    }
}
