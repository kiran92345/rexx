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

        // 2b. Refuse negated English commands so "don't clear history" or "don't call Ravi" never execute.
        if (isNegatedCommand(text)) return RexxCommand.Unknown(text)

        // 3. Try selected language parser first, then cross-check other parsers
        //    to support code-mixed speech (skip Indic fallbacks for pure-ASCII text).
        val isPureAscii = text.all { it.code < 128 }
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
            ?: if (!isPureAscii) {
                parseTelugu(text)
                    ?: IndicRuleParsers.parseHindi(text)
                    ?: IndicRuleParsers.parseKannada(text)
                    ?: IndicRuleParsers.parseMalayalam(text)
                    ?: IndicRuleParsers.parseTamil(text)
            } else {
                null
            }
            ?: RexxCommand.Unknown(text)

        // 4. Re-check OpenApp and InAppSearch against the hard-blocked app package/name list.
        if (resolved is RexxCommand.OpenApp && PrivacyBlocklist.isAppQueryBlocked(resolved.appQuery)) {
            return RexxCommand.Blocked("Blocked: REXX never opens or controls banking, UPI, password manager, authenticator, or store apps.")
        }
        if (resolved is RexxCommand.InAppSearch && PrivacyBlocklist.isAppQueryBlocked(resolved.appQuery)) {
            return RexxCommand.Blocked("Blocked: REXX never searches inside banking, UPI, password manager, or payment apps.")
        }
        return resolved
    }

    private val negationPrefixRegex = Regex(
        "^(?:please\\s+)?(?:don'?t|do\\s+not|dont|never|not|avoid|stop|cancel)\\s+(?:ever\\s+)?(?:open|launch|start|call|dial|phone|ring|send|message|whatsapp|text|email|mail|draft|turn|switch|enable|disable|mute|set|clear|delete|wipe|erase|remove|take|click|capture|snap|play|search|navigate|scroll|read)\\b",
        RegexOption.IGNORE_CASE
    )
    private val alarmCancelRegex = Regex("\\b(?:cancel|delete|remove|stop|turn\\s+off|disable)\\b.*\\balarm\\b|\\balarm\\b.*\\b(?:cancel|delete|remove|stop|off)\\b", RegexOption.IGNORE_CASE)

    private fun isNegatedCommand(text: String): Boolean =
        negationPrefixRegex.containsMatchIn(text)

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
        if (Regex("^(?:please\\s+)?(open|show|toggle)\\s+(the\\s+)?wi-?fi(\\s+panel|\\s+settings)?$").containsMatchIn(lower)) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if (Regex("^(?:please\\s+)?(open|show|toggle)\\s+(the\\s+)?bluetooth(\\s+panel|\\s+settings)?$").containsMatchIn(lower)) {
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
        if (!alarmCancelRegex.containsMatchIn(lower)) {
            parseEnglishAlarm(lower)?.let { return it }
        }
        parseEnglishTimer(lower)?.let { return it }

        // Calendar / Reminder
        Regex("(?i)^(?:please\\s+)?(remind\\s+me\\s+to|add\\s+(a\\s+)?(calendar\\s+)?event|schedule)\\s+(.+)$").find(text)?.let {
            return RexxCommand.CreateCalendarEvent(title = it.groupValues[4].trim())
        }

        // History commands
        if (Regex("^(?:please\\s+)?(clear|delete|wipe|erase|remove)\\s+(all\\s+)?(my\\s+)?(command\\s+)?history$").containsMatchIn(lower)) {
            return RexxCommand.ClearHistory
        }
        if (Regex("^(?:please\\s+)?(repeat|redo|replay|re-?run|run)\\s+(the\\s+|my\\s+)?(last|previous)\\s+(command|request)$").containsMatchIn(lower) ||
            lower in setOf("repeat that", "repeat last", "do that again", "run that again", "what was my last command", "last command")
        ) {
            return RexxCommand.RepeatLastCommand
        }
        if (Regex("^(?:please\\s+)?(open|show|view|check)\\s+(my\\s+|the\\s+)?(command\\s+)?history$").containsMatchIn(lower) ||
            lower in setOf("history", "my history", "command history", "recent commands", "show recent commands")
        ) {
            return RexxCommand.OpenHistory
        }

        // Confirm sending an open email/message draft
        if (lower in setOf("send", "send it", "send email", "send the email", "send draft", "send now", "పంపు", "भेजो")) {
            return RexxCommand.ConfirmSendDraft
        }

        // Professional email drafter (allows '.' in email addresses and titles like "Dr. Ravi")
        Regex("(?i)\\b(?:draft|write|compose|create)\\s+(?:a\\s+|an\\s+)?(?:professional\\s+|formal\\s+)?(?:e-?mail|mail)(?:\\s+to\\s+([^,]+?))?\\s+(?:about|regarding|for|saying|that)\\s+(.+)$")
            .find(text)?.let { m ->
                val recipient = m.groupValues[1].trim().takeIf { it.isNotEmpty() }
                val concern = m.groupValues[2].trim()
                if (concern.isNotEmpty()) {
                    return RexxCommand.DraftEmail(recipientQuery = recipient, concern = concern)
                }
            }
        Regex("(?i)^(?:please\\s+)?(?:e-?mail|mail)\\s+([^,]+?)\\s+(?:about|regarding|saying|that)\\s+(.+)$")
            .find(text)?.let { m ->
                val recipient = m.groupValues[1].trim().takeIf { it.isNotEmpty() }
                val concern = m.groupValues[2].trim()
                if (concern.isNotEmpty()) {
                    return RexxCommand.DraftEmail(recipientQuery = recipient, concern = concern)
                }
            }

        // In-app search (e.g., "search wireless earbuds on Flipkart", "find biryani in Swiggy")
        Regex("(?i)^(?:please\\s+)?(?:search|find|look\\s+for)\\s+(.+?)\\s+(?:on|in)\\s+(flipkart|amazon|swiggy|zomato|spotify|maps|google\\s+maps|youtube|chrome|telegram|instagram)$")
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
        Regex("(?i)^(?:please\\s+)?(navigate\\s+to|directions\\s+to|take\\s+me\\s+to|open\\s+maps\\s+to)\\s+(.+)$").find(text)?.let {
            return RexxCommand.MapsNavigate(destination = it.groupValues[2].trim())
        }

        // YouTube & Music / Spotify
        Regex("(?i)^(?:please\\s+)?(?:play|search)\\s+(.+?)\\s+on\\s+youtube$").find(text)?.let {
            return RexxCommand.PlayYouTube(query = it.groupValues[1].trim())
        }
        Regex("(?i)^youtube\\s+(?:search|play)\\s+(.+)$").find(text)?.let {
            return RexxCommand.PlayYouTube(query = it.groupValues[1].trim())
        }
        Regex("(?i)^(?:please\\s+)?play\\s+(?:music|songs?)\\s+on\\s+spotify$").find(text)?.let {
            return RexxCommand.InAppSearch(appQuery = "spotify", query = "music")
        }
        Regex("(?i)^(?:please\\s+)?play\\s+(.+?)\\s+on\\s+spotify$").find(text)?.let {
            return RexxCommand.InAppSearch(appQuery = "spotify", query = it.groupValues[1].trim())
        }
        Regex("(?i)^(?:please\\s+)?play\\s+(?:music|songs?)(?:\\s+(.+))?$").find(text)?.let {
            return RexxCommand.PlayMusic(query = it.groupValues[1].trim())
        }

        // WhatsApp & SMS
        Regex("(?i)^(?:please\\s+)?(?:send\\s+)?(?:a\\s+)?whatsapp(?:\\s+message)?\\s+to\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+(?:saying|that|:)\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.WHATSAPP, it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("(?i)^(?:please\\s+)?message\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+on\\s+whatsapp\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.WHATSAPP, it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("(?i)^(?:please\\s+)?(?:send\\s+)?(?:an?\\s+)?(?:sms|text)(?:\\s+message)?\\s+to\\s+([\\p{L}\\p{M}\\p{N}\\s]+?)\\s+(?:saying|that|:)\\s+(.+)$").find(text)?.let {
            return RexxCommand.SendMessage(MessageChannel.SMS, it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        // Call (anchored so "where is my phone charger" never triggers CallContact)
        Regex("(?i)^(?:please\\s+)?(?:call|dial|phone|ring)\\s+([\\p{L}\\p{M}\\p{N}\\s+]+)$").find(text)?.let {
            return RexxCommand.CallContact(recipientQuery = it.groupValues[1].trim())
        }

        // Weather (checked after explicit action verbs so "search rain jacket on flipkart" never becomes weather)
        if (Regex("\\b(weather|temperature|rain|raining|rainy)\\b").containsMatchIn(lower)) {
            val rawCity = Regex("(?i)\\bin\\s+([A-Za-z][A-Za-z\\s]{1,30})\\??$").find(text)
                ?.groupValues?.get(1)?.trim()
            val city = rawCity
                ?.replace(Regex("(?i)\\s+(today|tomorrow|tonight|now|this\\s+week|this\\s+evening|this\\s+morning)$"), "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }

        // Open app (checked before WebSearch so "open google chrome" / "open google authenticator" aren't hijacked)
        Regex("(?i)^(?:please\\s+)?(?:open|launch|start)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?$").find(text)?.let {
            return RexxCommand.OpenApp(appQuery = it.groupValues[1].trim())
        }

        // Web search (anchored so "google" inside "open google maps" never triggers WebSearch)
        Regex("(?i)^(?:please\\s+)?(?:search|google|look\\s+up)(?:\\s+for)?\\s+(.+)$").find(text)?.let {
            return RexxCommand.WebSearch(query = it.groupValues[1].trim())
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

        // Flashlight (ZWNJ already stripped in RuleEngine.parse)
        if (text.contains("టార్చ్") || text.contains("ఫ్లాష్లైట్") || lower.contains("torch") || lower.contains("flashlight")) {
            if (text.contains("ఆఫ్") || text.contains("ఆపు") || text.contains("బంద్") || Regex("\\boff\\b").containsMatchIn(lower)) {
                return RexxCommand.SetFlashlight(false)
            }
            if (text.contains("ఆన్") || text.contains("వేయి") || text.contains("వెలిగించు") || Regex("\\bon\\b").containsMatchIn(lower)) {
                return RexxCommand.SetFlashlight(true)
            }
        }

        // Panels (avoid hijacking English search queries containing wifi/bluetooth)
        if ((text.contains("వైఫై") || lower.contains("wifi") || lower.contains("wi-fi")) &&
            !text.contains("వెతుకు") && !text.contains("సెర్చ్") && !lower.contains("search")
        ) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if ((text.contains("బ్లూటూత్") || lower.contains("bluetooth")) &&
            !text.contains("వెతుకు") && !text.contains("సెర్చ్") && !lower.contains("search") && !lower.contains("play")
        ) {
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

        // Brightness (ZWNJ already stripped)
        if (text.contains("బ్రైట్నెస్") || lower.contains("brightness")) {
            Regex("(\\d{1,3})").find(text)?.let {
                return RexxCommand.SetBrightness(percent = it.groupValues[1].toInt().coerceIn(5, 100))
            }
            if (text.contains("పెంచు") || text.contains("ఎక్కువ")) return RexxCommand.SetBrightness(deltaSteps = 20)
            if (text.contains("తగ్గించు") || text.contains("తక్కువ")) return RexxCommand.SetBrightness(deltaSteps = -20)
        }

        // Alarm & Timer
        if (text.contains("అలారం") || lower.contains("alarm")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{1,2}))?").find(text)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toInt()
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                if (hour in 0..23 && minute in 0..59) {
                    val isNight = text.contains("రాత్రి")
                    val isPm = text.contains("సాయంత్రం") || isNight || Regex("\\bpm\\b").containsMatchIn(lower)
                    val isAm = text.contains("ఉదయం") || Regex("\\bam\\b").containsMatchIn(lower)
                    if (isNight && hour == 12) hour = 0
                    else if (isPm && hour < 12) hour += 12
                    else if (isAm && hour == 12) hour = 0
                    return RexxCommand.SetAlarm(hour, minute)
                }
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

        // Weather (strip leading day words like "ఈరోజు")
        if (text.contains("వాతావరణం") || text.contains("వర్షం") || lower.contains("weather")) {
            val rawCity = Regex("([\\p{L}\\p{M}\\s]+?)లో\\s+వాతావరణం").find(text)?.groupValues?.get(1)?.trim()
                ?: Regex("(?i)in\\s+([A-Za-z\\s]+)").find(text)?.groupValues?.get(1)?.trim()
            val city = rawCity?.replace(Regex("^(ఈరోజు|రేపు|ఇప్పుడు)\\s+"), "")?.trim()?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }

        // YouTube / Music
        if ((text.contains("యూట్యూబ్") || lower.contains("youtube")) &&
            (text.contains("పాట") || text.contains("పెట్టు") || text.contains("వెతుకు") || text.contains("ప్లే"))
        ) {
            val q = text
                .replace(Regex("(?i)youtube[లో]*|యూట్యూబ్[లో]*|పాటలు|పెట్టు|ప్లే|చేయి|వెతుకు"), "")
                .trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Telugu songs" })
        }

        // WhatsApp / SMS message (case-insensitive, supports SMS and both word orders)
        if (text.contains("వాట్సాప్") || lower.contains("whatsapp") || text.contains("మెసేజ్") || text.contains("ఎస్ఎంఎస్") || lower.contains("sms")) {
            val channel = if (text.contains("ఎస్ఎంఎస్") || lower.contains("sms")) MessageChannel.SMS else MessageChannel.WHATSAPP
            val markerRegex = Regex("(?i)(?:whatsapp|వాట్సాప్|sms|ఎస్ఎంఎస్)[లో\\s]*")
            val bodyMatch = Regex("(?i)(?:whatsapp|వాట్సాప్|sms|ఎస్ఎంఎస్)[లో\\s]+(.+?)\\s+అని\\s+(?:మెసేజ్|పంపు)").find(text)
            if (bodyMatch != null) {
                val markerPos = markerRegex.find(text)?.range
                val beforeMarker = if (markerPos != null) text.substring(0, markerPos.first).replace(Regex("(కు|కి)\\s*$"), "").trim() else ""
                val captured = bodyMatch.groupValues[1].trim()
                if (beforeMarker.isNotBlank()) {
                    return RexxCommand.SendMessage(channel, beforeMarker, captured)
                }
                val recipAfterMarker = Regex("^([\\p{L}\\p{M}\\p{N}]+)\\s*(?:కు|కి)\\s+(.+)$").find(captured)
                if (recipAfterMarker != null) {
                    return RexxCommand.SendMessage(channel, recipAfterMarker.groupValues[1].trim(), recipAfterMarker.groupValues[2].trim())
                }
                return RexxCommand.SendMessage(channel, "Contact", captured)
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

        // History commands (Telugu + code-mixed, avoid hijacking "open history book")
        if ((text.contains("చరిత్ర") || lower.contains("history") || text.contains("హిస్టరీ")) &&
            (text.contains("క్లియర్") || text.contains("డిలీట్") || text.contains("తొలగించు") || lower.contains("clear") || lower.contains("delete"))
        ) return RexxCommand.ClearHistory
        if (text.contains("చివరి కమాండ్") || text.contains("మళ్ళీ చెప్పు") || text.contains("మళ్ళీ చేయి") || text.contains("రిపీట్")) {
            return RexxCommand.RepeatLastCommand
        }
        if ((text.contains("చరిత్ర") || text.contains("హిస్టరీ") || lower.contains("history")) &&
            !text.contains("వెతుకు") && !text.contains("సెర్చ్") && !lower.contains("book")
        ) {
            return RexxCommand.OpenHistory
        }

        // Open app ("YouTube తెరువు" / "మ్యాప్స్ ఓపెన్ చేయి")
        Regex("^(.+?)\\s+(?:తెరువు|తెరవండి|ఓపెన్\\s*చేయి|ఓపెన్\\s*చెయ్|ఓపెన్)$").find(text)?.let {
            val app = it.groupValues[1].trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }

        // Maps navigation
        if (text.contains("దారి") || text.contains("మ్యాప్స్") || (lower.contains("maps") && !lower.startsWith("open "))) {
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
        // Skip relative expressions like "set alarm in 5 minutes"
        if (Regex("\\bin\\s+\\d+\\s*(min|minute|minutes|hour|hr|hours|sec|second|seconds)\\b").containsMatchIn(lower)) {
            return null
        }
        // Ignore ordinals like "2nd alarm"
        val sanitized = lower.replace(Regex("\\b\\d+(?:st|nd|rd|th)\\b"), "")
        val match = Regex("\\b(\\d{1,2})(?::(\\d{1,2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?\\b").find(sanitized) ?: return null
        var hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null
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
