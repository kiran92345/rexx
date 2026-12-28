package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.privacy.PrivacyBlocklist

/**
 * Deterministic, pure-Kotlin rule engine (Phase 3: English en-IN + Telugu te-IN,
 * including code-mixed phrases like "YouTube తెరువు" or "WhatsApp‌లో Ravi కి ...").
 * Always runs BEFORE any network/AI fallback.
 */
object RuleEngine {

    fun parse(rawInput: String, language: AppLanguage = AppLanguage.ENGLISH): RexxCommand {
        val text = rawInput
            .replace("\u200C", "")
            .replace("\u200D", "")
            .trim()
            .replace(Regex("\\s+"), " ")
        if (text.isBlank()) return RexxCommand.Unknown(rawInput)

        // 1. Immediate cancellation ("Rex stop" / "రెక్స్ ఆపు") always wins.
        if (isRexStop(text)) return RexxCommand.RexStop

        // 2. Hard safety/privacy blocks always run before parsing commands.
        PrivacyBlocklist.checkCommandSafetyBlock(text)?.let { reason ->
            return RexxCommand.Blocked(reason)
        }

        // 3. Try selected language parser first, then cross-check the other active parser
        //    to support mixed speech seamlessly.
        val primary = when (language) {
            AppLanguage.TELUGU -> parseTelugu(text)
            AppLanguage.HINDI -> IndicRuleParsers.parseHindi(text)
            AppLanguage.KANNADA -> IndicRuleParsers.parseKannada(text)
            AppLanguage.MALAYALAM -> IndicRuleParsers.parseMalayalam(text)
            AppLanguage.TAMIL -> IndicRuleParsers.parseTamil(text)
            AppLanguage.ENGLISH -> parseEnglish(text)
        }
        val resolved = primary
            ?: parseEnglish(text)
            ?: parseTelugu(text)
            ?: IndicRuleParsers.parseHindi(text)
            ?: IndicRuleParsers.parseKannada(text)
            ?: IndicRuleParsers.parseMalayalam(text)
            ?: IndicRuleParsers.parseTamil(text)
            ?: RexxCommand.Unknown(text)

        // 4. Re-check OpenApp against the hard-blocked app package/name list.
        if (resolved is RexxCommand.OpenApp && PrivacyBlocklist.isAppQueryBlocked(resolved.appQuery)) {
            return RexxCommand.Blocked("Blocked: REXX never opens or controls banking, UPI, password manager, authenticator, or store apps.")
        }
        return resolved
    }

    private fun isRexStop(text: String): Boolean {
        val lower = text.lowercase()
        val stopPhrases = listOf(
            "rex stop", "hey rex stop", "stop rex", "cancel", "abort",
            "రెక్స్ ఆపు", "ఆపు రెక్స్", "ఆపు", "ఆపేయి", "రద్దు చేయి", "వద్దు"
        ) + IndicRuleParsers.extraStopPhrases
        return stopPhrases.any { lower == it || lower.startsWith("rex stop") || lower.startsWith("రెక్స్ ఆపు") }
    }

    private fun parseEnglish(text: String): RexxCommand? {
        val lower = text.lowercase()

        // Camera & photo
        if (Regex("\\b(take|click|capture|snap)\\s+(a\\s+)?(photo|picture|selfie|pic)\\b").containsMatchIn(lower)) {
            return RexxCommand.TakePhoto
        }
        if (Regex("\\bopen\\s+(the\\s+)?camera\\b").containsMatchIn(lower)) {
            return RexxCommand.OpenCamera
        }

        // System navigation
        when {
            Regex("\\b(go\\s+)?home\\b").matches(lower) || lower == "home screen" ->
                return RexxCommand.SystemNav(NavAction.HOME)
            Regex("\\b(go\\s+)?back\\b").matches(lower) ->
                return RexxCommand.SystemNav(NavAction.BACK)
            Regex("\\b(recent(s)?|recent\\s+apps|overview)\\b").containsMatchIn(lower) ->
                return RexxCommand.SystemNav(NavAction.RECENTS)
            Regex("\\b(read|check)\\s+(my\\s+)?notifications\\b").containsMatchIn(lower) ->
                return RexxCommand.ReadNotifications
            Regex("\\b(open|show|pull\\s+down)\\s+(the\\s+)?notifications\\b").containsMatchIn(lower) ->
                return RexxCommand.SystemNav(NavAction.NOTIFICATIONS)
            Regex("\\bscroll\\s+down\\b").containsMatchIn(lower) ->
                return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
            Regex("\\bscroll\\s+up\\b").containsMatchIn(lower) ->
                return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        }

        // Flashlight
        if (Regex("\\b(turn\\s+on|switch\\s+on|enable)\\s+(the\\s+)?(flash\\s*light|torch)\\b").containsMatchIn(lower) ||
            lower == "flashlight on" || lower == "torch on"
        ) return RexxCommand.SetFlashlight(true)
        if (Regex("\\b(turn\\s+off|switch\\s+off|disable)\\s+(the\\s+)?(flash\\s*light|torch)\\b").containsMatchIn(lower) ||
            lower == "flashlight off" || lower == "torch off"
        ) return RexxCommand.SetFlashlight(false)

        // Panels
        if (Regex("\\b(open|show|toggle)\\s+(the\\s+)?wi-?fi(\\s+panel|\\s+settings)?\\b").containsMatchIn(lower)) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if (Regex("\\b(open|show|toggle)\\s+(the\\s+)?bluetooth(\\s+panel|\\s+settings)?\\b").containsMatchIn(lower)) {
            return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        }

        // Volume
        if (lower.contains("mute") && (lower.contains("volume") || lower.contains("media") || lower == "mute")) {
            return RexxCommand.SetVolume(mute = true)
        }
        Regex("\\bset\\s+(media\\s+)?volume\\s+(to\\s+)?(\\d{1,3})\\s*%?\\b").find(lower)?.let {
            return RexxCommand.SetVolume(percent = it.groupValues[3].toInt().coerceIn(0, 100))
        }
        if (Regex("\\b(volume\\s+up|increase\\s+volume|louder|turn\\s+up\\s+(the\\s+)?volume)\\b").containsMatchIn(lower)) {
            return RexxCommand.SetVolume(deltaSteps = 2)
        }
        if (Regex("\\b(volume\\s+down|decrease\\s+volume|quieter|lower\\s+(the\\s+)?volume)\\b").containsMatchIn(lower)) {
            return RexxCommand.SetVolume(deltaSteps = -2)
        }

        // Brightness
        Regex("\\bset\\s+brightness\\s+(to\\s+)?(\\d{1,3})\\s*%?\\b").find(lower)?.let {
            return RexxCommand.SetBrightness(percent = it.groupValues[2].toInt().coerceIn(5, 100))
        }
        if (Regex("\\b(increase\\s+brightness|brightness\\s+up|brighter)\\b").containsMatchIn(lower)) {
            return RexxCommand.SetBrightness(deltaSteps = 20)
        }
        if (Regex("\\b(decrease\\s+brightness|brightness\\s+down|dim\\s+(the\\s+)?screen|dimmer)\\b").containsMatchIn(lower)) {
            return RexxCommand.SetBrightness(deltaSteps = -20)
        }

        // Alarm & Timer
        parseEnglishAlarm(lower)?.let { return it }
        parseEnglishTimer(lower)?.let { return it }

        // Calendar / Reminder
        Regex("(?i)\\b(remind\\s+me\\s+to|add\\s+(a\\s+)?(calendar\\s+)?event|schedule)\\s+(.+)$").find(text)?.let {
            return RexxCommand.CreateCalendarEvent(title = it.groupValues[4].trim())
        }

        // Weather
        if (lower.contains("weather") || lower.contains("temperature") || lower.contains("rain")) {
            val city = Regex("(?i)\\bin\\s+([A-Za-z][A-Za-z\\s]{1,30})\\??$").find(text)
                ?.groupValues?.get(1)?.trim()
            return RexxCommand.GetWeather(city)
        }

        // Confirm sending an open email/message draft
        if (lower in setOf("send", "send it", "send email", "send the email", "send draft", "send now", "పంపు", "भेजो")) {
            return RexxCommand.ConfirmSendDraft
        }

        // Professional email drafter
        Regex("(?i)\\b(?:draft|write|compose|create)\\s+(?:a\\s+|an\\s+)?(?:professional\\s+|formal\\s+)?(?:e-?mail|mail)(?:\\s+to\\s+([^.,]+?))?\\s+(?:about|regarding|for|saying|that)\\s+(.+)$")
            .find(text)?.let { m ->
                val recipient = m.groupValues[1].trim().takeIf { it.isNotEmpty() }
                val concern = m.groupValues[2].trim()
                if (concern.isNotEmpty()) {
                    return RexxCommand.DraftEmail(recipientQuery = recipient, concern = concern)
                }
            }
        Regex("(?i)\\b(?:e-?mail|mail)\\s+([^.,]+?)\\s+(?:about|regarding|saying|that)\\s+(.+)$")
            .find(text)?.let { m ->
                val recipient = m.groupValues[1].trim().takeIf { it.isNotEmpty() }
                val concern = m.groupValues[2].trim()
                if (concern.isNotEmpty()) {
                    return RexxCommand.DraftEmail(recipientQuery = recipient, concern = concern)
                }
            }

        // In-app search (e.g., "search wireless earbuds on Flipkart", "find biryani in Swiggy")
        Regex("(?i)\\b(?:search|find|look\\s+for)\\s+(.+?)\\s+(?:on|in)\\s+(flipkart|amazon|swiggy|zomato|spotify|maps|google\\s+maps|youtube|chrome|telegram|instagram)\\b")
            .find(text)?.let { m ->
                val query = m.groupValues[1].trim()
                val app = m.groupValues[2].trim()
                if (query.isNotEmpty()) {
                    return if (app.equals("youtube", ignoreCase = true)) {
                        RexxCommand.PlayYouTube(query)
                    } else {
                        RexxCommand.InAppSearch(appQuery = app, query = query)
                    }
                }
            }

        // Maps navigation
        Regex("(?i)\\b(navigate\\s+to|directions\\s+to|take\\s+me\\s+to|open\\s+maps\\s+to)\\s+(.+)$").find(text)?.let {
            return RexxCommand.MapsNavigate(destination = it.groupValues[2].trim())
        }

        // YouTube & Music
        Regex("(?i)\\b(?:play|search)\\s+(.+?)\\s+on\\s+youtube\\b").find(text)?.let {
            return RexxCommand.PlayYouTube(query = it.groupValues[1].trim())
        }
        Regex("(?i)\\byoutube\\s+(?:search|play)\\s+(.+)$").find(text)?.let {
            return RexxCommand.PlayYouTube(query = it.groupValues[1].trim())
        }
        Regex("(?i)\\bplay\\s+(?:music|songs?)(?:\\s+(.+))?$").find(text)?.let {
            return RexxCommand.PlayMusic(query = it.groupValues[1].trim())
        }

        // WhatsApp & SMS
        Regex("(?i)\\b(?:send\\s+)?(?:a\\s+)?whatsapp(?:\\s+message)?\\s+to\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+(?:saying|that|:)\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.WHATSAPP, it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("(?i)\\bmessage\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+on\\s+whatsapp\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.WHATSAPP, it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("(?i)\\b(?:send\\s+)?(?:an?\\s+)?(?:sms|text)(?:\\s+message)?\\s+to\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+(?:saying|that|:)\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.SMS, it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        // Call
        Regex("(?i)\\b(?:call|dial|phone|ring)\\s+([\\p{L}\\p{M}\\p{N}\\s+]+)$").find(text)?.let {
            return RexxCommand.CallContact(recipientQuery = it.groupValues[1].trim())
        }

        // Web search
        Regex("(?i)\\b(?:search|google|look\\s+up)(?:\\s+for)?\\s+(.+)$").find(text)?.let {
            return RexxCommand.WebSearch(query = it.groupValues[1].trim())
        }

        // Open app (checked last among action verbs so "open maps to X" or "open camera" win first)
        Regex("(?i)^(?:open|launch|start)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?$").find(text)?.let {
            return RexxCommand.OpenApp(appQuery = it.groupValues[1].trim())
        }

        return null
    }

    private fun parseTelugu(text: String): RexxCommand? {
        val lower = text.lowercase()

        // Camera & photo
        if (text.contains("ఫోటో తీ") || text.contains("సెల్ఫీ తీ") || text.contains("పిక్ తీ")) {
            return RexxCommand.TakePhoto
        }
        if ((text.contains("కెమెరా") || lower.contains("camera")) &&
            (text.contains("తెరువు") || text.contains("ఓపెన్") || lower.contains("open"))
        ) return RexxCommand.OpenCamera

        // System navigation
        when {
            text.contains("హోమ్") -> return RexxCommand.SystemNav(NavAction.HOME)
            text.contains("వెనుకకు") || text.contains("బ్యాక్") -> return RexxCommand.SystemNav(NavAction.BACK)
            text.contains("రీసెంట్") -> return RexxCommand.SystemNav(NavAction.RECENTS)
            text.contains("నోటిఫికేషన్") && text.contains("చదువు") -> return RexxCommand.ReadNotifications
            text.contains("నోటిఫికేషన్") -> return RexxCommand.SystemNav(NavAction.NOTIFICATIONS)
            text.contains("క్రిందికి స్క్రోల్") || text.contains("కిందకి స్క్రోల్") ->
                return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
            text.contains("పైకి స్క్రోల్") -> return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        }

        // Flashlight
        if (text.contains("టార్చ్") || text.contains("ఫ్లాష్‌లైట్") || lower.contains("torch") || lower.contains("flashlight")) {
            if (text.contains("ఆఫ్") || text.contains("ఆపు") || text.contains("బంద్") || lower.contains("off")) {
                return RexxCommand.SetFlashlight(false)
            }
            if (text.contains("ఆన్") || text.contains("వేయి") || text.contains("వెలిగించు") || lower.contains("on")) {
                return RexxCommand.SetFlashlight(true)
            }
        }

        // Panels
        if (text.contains("వైఫై") || lower.contains("wifi") || lower.contains("wi-fi")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if (text.contains("బ్లూటూత్") || lower.contains("bluetooth")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        }

        // Volume
        if (text.contains("వాల్యూమ్") || text.contains("సౌండ్") || lower.contains("volume")) {
            Regex("(\\d{1,3})").find(text)?.let {
                return RexxCommand.SetVolume(percent = it.groupValues[1].toInt().coerceIn(0, 100))
            }
            if (text.contains("మ్యూట్") || text.contains("ఆపు")) return RexxCommand.SetVolume(mute = true)
            if (text.contains("పెంచు") || text.contains("ఎక్కువ")) return RexxCommand.SetVolume(deltaSteps = 2)
            if (text.contains("తగ్గించు") || text.contains("తక్కువ")) return RexxCommand.SetVolume(deltaSteps = -2)
        }

        // Brightness
        if (text.contains("బ్రైట్‌నెస్") || text.contains("బ్రైట్నెస్") || lower.contains("brightness")) {
            Regex("(\\d{1,3})").find(text)?.let {
                return RexxCommand.SetBrightness(percent = it.groupValues[1].toInt().coerceIn(5, 100))
            }
            if (text.contains("పెంచు") || text.contains("ఎక్కువ")) return RexxCommand.SetBrightness(deltaSteps = 20)
            if (text.contains("తగ్గించు") || text.contains("తక్కువ")) return RexxCommand.SetBrightness(deltaSteps = -20)
        }

        // Alarm & Timer
        if (text.contains("అలారం") || lower.contains("alarm")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toInt().coerceIn(0, 23)
                val minute = timeMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                if ((text.contains("సాయంత్రం") || text.contains("రాత్రి") || lower.contains("pm")) && hour < 12) {
                    hour += 12
                }
                if ((text.contains("ఉదయం") || lower.contains("am")) && hour == 12) {
                    hour = 0
                }
                return RexxCommand.SetAlarm(hour, minute)
            }
        }
        if (text.contains("టైమర్") || lower.contains("timer")) {
            val num = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
            if (num != null) {
                val secs = when {
                    text.contains("గంట") -> num * 3600
                    text.contains("సెకన్") -> num
                    else -> num * 60
                }
                return RexxCommand.SetTimer(secs.coerceAtLeast(1))
            }
        }

        // Weather
        if (text.contains("వాతావరణం") || text.contains("వర్షం") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)లో\\s+వాతావరణం").find(text)?.groupValues?.get(1)?.trim()
                ?: Regex("(?i)in\\s+([A-Za-z\\s]+)").find(text)?.groupValues?.get(1)?.trim()
            return RexxCommand.GetWeather(city)
        }

        // YouTube / Music
        if ((text.contains("యూట్యూబ్") || lower.contains("youtube")) &&
            (text.contains("పాట") || text.contains("పెట్టు") || text.contains("వెతుకు") || text.contains("ప్లే"))
        ) {
            val q = text
                .replace(Regex("(?i)youtube[లో‌]*|యూట్యూబ్[లో‌]*|పాటలు|పెట్టు|ప్లే|చేయి|వెతుకు"), "")
                .trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Telugu songs" })
        }

        // WhatsApp / SMS message (code-mixed support!)
        if (text.contains("వాట్సాప్") || lower.contains("whatsapp") || text.contains("మెసేజ్") || lower.contains("sms")) {
            val channel = if (text.contains("ఎస్ఎంఎస్") || lower.contains("sms")) MessageChannel.SMS else MessageChannel.WHATSAPP
            val msgMatch = Regex("(?i)(?:whatsapp[‌లో]*|వాట్సాప్[‌లో]*)\\s+(.+?)\\s+అని\\s+(?:మెసేజ్|పంపు)").find(text)
            if (msgMatch != null) {
                val beforeAni = text.substringBefore("whatsapp", missingDelimiterValue = text.substringBefore("వాట్సాప్"))
                    .replace(Regex("(కు|కి)\\s*$"), "")
                    .trim()
                val recipient = beforeAni.ifBlank { "Contact" }
                return RexxCommand.SendMessage(channel, recipient, msgMatch.groupValues[1].trim())
            }
        }

        // Call contact
        if (text.contains("కాల్ చేయి") || text.contains("ఫోన్ చేయి") || text.contains("కాల్ చెయ్") || text.contains("ఫోన్ చెయ్")) {
            val rawRecipient = text
                .replace(Regex("(కాల్\\s*చేయి|ఫోన్\\s*చేయి|కాల్\\s*చెయ్|ఫోన్\\s*చెయ్)"), "")
                .trim()
            if (rawRecipient.isNotBlank()) {
                return RexxCommand.CallContact(rawRecipient)
            }
        }

        // Open app ("YouTube తెరువు" / "మ్యాప్స్ ఓపెన్ చేయి")
        Regex("^(.+?)\\s+(?:తెరువు|తెరవండి|ఓపెన్\\s*చేయి|ఓపెన్\\s*చెయ్|ఓపెన్)$").find(text)?.let {
            val app = it.groupValues[1].trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }

        // Maps navigation
        if (text.contains("దారి") || text.contains("మ్యాప్స్") || lower.contains("maps")) {
            val dest = text.replace(Regex("(కు|కి)\\s+దారి.*|మ్యాప్స్.*"), "").trim()
            if (dest.isNotBlank()) return RexxCommand.MapsNavigate(dest)
        }

        // Web search
        if (text.contains("వెతుకు") || text.contains("సెర్చ్")) {
            val q = text.replace(Regex("(వెతుకు|సెర్చ్\\s*చేయి|సెర్చ్)"), "").trim()
            if (q.isNotBlank()) return RexxCommand.WebSearch(q)
        }

        return null
    }

    private fun parseEnglishAlarm(lower: String): RexxCommand.SetAlarm? {
        if (!lower.contains("alarm")) return null
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?").find(lower) ?: return null
        var hour = match.groupValues[1].toInt().coerceIn(0, 23)
        val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        val mer = match.groupValues[3].replace(".", "")
        if (mer == "pm" && hour < 12) hour += 12
        if (mer == "am" && hour == 12) hour = 0
        return RexxCommand.SetAlarm(hour, minute)
    }

    private fun parseEnglishTimer(lower: String): RexxCommand.SetTimer? {
        if (!lower.contains("timer")) return null
        val match = Regex("(\\d+)\\s*(hour|hr|hrs|hours|minute|min|mins|minutes|second|sec|secs|seconds)").find(lower)
            ?: return null
        val value = match.groupValues[1].toInt()
        val unit = match.groupValues[2]
        val seconds = when {
            unit.startsWith("h") -> value * 3600
            unit.startsWith("s") -> value
            else -> value * 60
        }
        return RexxCommand.SetTimer(seconds.coerceAtLeast(1))
    }
}
