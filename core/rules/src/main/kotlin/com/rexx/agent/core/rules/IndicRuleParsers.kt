package com.rexx.agent.core.rules

/**
 * Deterministic rule parsers for Hindi (hi-IN), Kannada (kn-IN), Malayalam (ml-IN),
 * and Tamil (ta-IN), supporting native scripts and English code-mixed app names.
 */
object IndicRuleParsers {

    val extraStopPhrases: Set<String> = setOf(
        // Hindi
        "रेक्स रुको", "रुको रेक्स", "रुको", "रद्द करो",
        // Kannada
        "ರೆಕ್ಸ್ ನಿಲ್ಲಿಸಿ", "ನಿಲ್ಲಿಸಿ", "ರದ್ದು ಮಾಡಿ",
        // Malayalam
        "റെക്സ് നിർത്തൂ", "നിർത്തൂ", "നിർത്ത്", "റദ്ദാക്കൂ",
        // Tamil
        "ரெக்ஸ் நிறுத்து", "நிறுத்து", "ரத்து செய்"
    )

    fun parseHindi(text: String): RexxCommand? {
        val lower = text.lowercase()
        if (text.contains("फोटो खींच") || text.contains("फोटो लो") || text.contains("सेल्फी")) return RexxCommand.TakePhoto
        if ((text.contains("कैमरा") || lower.contains("camera")) && text.contains("खोल")) return RexxCommand.OpenCamera
        if (text.contains("होम")) return RexxCommand.SystemNav(NavAction.HOME)
        if (text.contains("पीछे") || text.contains("बैक")) return RexxCommand.SystemNav(NavAction.BACK)
        if (text.contains("रीसेंट")) return RexxCommand.SystemNav(NavAction.RECENTS)
        if (text.contains("नोटिफिकेशन") && text.contains("पढ़")) return RexxCommand.ReadNotifications
        if (text.contains("नोटिफिकेशन")) return RexxCommand.SystemNav(NavAction.NOTIFICATIONS)
        if (text.contains("नीचे स्क्रॉल")) return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
        if (text.contains("ऊपर स्क्रॉल")) return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        if (text.contains("फ्लैशलाइट") || text.contains("टॉर्च") || lower.contains("flashlight") || lower.contains("torch")) {
            if (text.contains("बंद") || Regex("\\boff\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(false)
            if (text.contains("चालू") || text.contains("जला") || Regex("\\bon\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(true)
        }
        if ((text.contains("वाईफाई") || text.contains("वाई-फाई") || lower.contains("wifi")) &&
            !text.contains("खोजो") && !text.contains("सर्च") && !lower.contains("search")
        ) return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        if ((text.contains("ब्लूटूथ") || lower.contains("bluetooth")) &&
            !text.contains("खोजो") && !text.contains("सर्च") && !lower.contains("search")
        ) return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        parseAlarm(text, pmWords = listOf("शाम", "रात", "pm"), amWords = listOf("सुबह", "am"), nightWords = listOf("रात"), keyword = "अलार्म")?.let { return it }
        parseTimer(text, keyword = "टाइमर", hourWord = "घंट", secWord = "सेकंड")?.let { return it }
        if (text.contains("मौसम") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)\\s+में\\s+मौसम").find(text)?.groupValues?.get(1)
                ?.replace(Regex("^(आज|कल|अभी)\\s+"), "")?.trim()?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }
        if ((text.contains("यूट्यूब") || lower.contains("youtube")) && (text.contains("गाने") || text.contains("चला") || text.contains("प्ले"))) {
            val q = text.replace(Regex("(?i)youtube|यूट्यूब|पर|के|गाने|चलाओ|चला|प्ले"), "").trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Hindi songs" })
        }
        if (text.contains("कॉल करो") || text.contains("फोन करो") || text.contains("कॉल लगाओ")) {
            val who = text.replace(Regex("(को\\s+)?(कॉल करो|फोन करो|कॉल लगाओ)"), "").trim()
            if (who.isNotBlank()) return RexxCommand.CallContact(who)
        }
        if ((text.contains("इतिहास") || text.contains("हिस्ट्री") || lower.contains("history")) &&
            (text.contains("साफ") || text.contains("डिलीट") || text.contains("हटा") || lower.contains("clear") || lower.contains("delete"))
        ) return RexxCommand.ClearHistory
        if (text.contains("पिछला कमांड") || text.contains("पिछली कमांड") || text.contains("फिर से चला") || text.contains("दोहरा")) {
            return RexxCommand.RepeatLastCommand
        }
        if ((text.contains("इतिहास") || text.contains("हिस्ट्री") || lower.contains("history")) &&
            !text.contains("खोजो") && !text.contains("सर्च") && !lower.contains("book")
        ) return RexxCommand.OpenHistory
        if (text.contains("खोलो") || text.contains("खोलें") || text.contains("ओपन करो")) {
            val app = text.replace(Regex("(खोलो|खोलें|ओपन करो)"), "").trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }
        if (text.contains("रास्ता") || text.contains("नेविगेट")) {
            val dest = text.replace(Regex("(का\\s+रास्ता|तक\\s+नेविगेट|नेविगेट).*"), "").trim()
            if (dest.isNotBlank()) return RexxCommand.MapsNavigate(dest)
        }
        if (text.contains("सर्च") || text.contains("खोजो")) {
            val q = text.replace(Regex("(सर्च करो|सर्च|खोजो)"), "").trim()
            if (q.isNotBlank()) return RexxCommand.WebSearch(q)
        }
        return null
    }

    fun parseKannada(text: String): RexxCommand? {
        val lower = text.lowercase()
        if (text.contains("ಫೋಟೋ ತೆಗೆ") || text.contains("ಸೆಲ್ಫಿ")) return RexxCommand.TakePhoto
        if ((text.contains("ಕ್ಯಾಮೆರಾ") || lower.contains("camera")) && text.contains("ತೆರೆ")) return RexxCommand.OpenCamera
        if (text.contains("ಹೋಮ್")) return RexxCommand.SystemNav(NavAction.HOME)
        if (text.contains("ಹಿಂದೆ") || text.contains("ಬ್ಯಾಕ್")) return RexxCommand.SystemNav(NavAction.BACK)
        if (text.contains("ರೀಸೆಂಟ್")) return RexxCommand.SystemNav(NavAction.RECENTS)
        if (text.contains("ನೋಟಿಫಿಕೇಶನ್") && text.contains("ಓದಿ")) return RexxCommand.ReadNotifications
        if (text.contains("ಕೆಳಗೆ ಸ್ಕ್ರೋಲ್")) return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
        if (text.contains("ಮೇಲೆ ಸ್ಕ್ರೋಲ್")) return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        if (text.contains("ಫ್ಲ್ಯಾಶ್ಲೈಟ್") || text.contains("ಟಾರ್ಚ್") || lower.contains("flashlight")) {
            if (text.contains("ಆಫ್") || Regex("\\boff\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(false)
            if (text.contains("ಆನ್") || Regex("\\bon\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(true)
        }
        if ((text.contains("ವೈಫೈ") || lower.contains("wifi")) && !text.contains("ಹುಡುಕ") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if ((text.contains("ಬ್ಲೂಟೂತ್") || lower.contains("bluetooth")) && !text.contains("ಹುಡುಕ") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        }
        parseAlarm(text, pmWords = listOf("ಸಂಜೆ", "ರಾತ್ರಿ", "pm"), amWords = listOf("ಬೆಳಿಗ್ಗೆ", "am"), nightWords = listOf("ರಾತ್ರಿ"), keyword = "ಅಲಾರಂ")?.let { return it }
        parseTimer(text, keyword = "ಟೈಮರ್", hourWord = "ಗಂಟೆ", secWord = "ಸೆಕೆಂಡ")?.let { return it }
        if (text.contains("ಹವಾಮಾನ") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)ನಲ್ಲಿ\\s+ಹವಾಮಾನ").find(text)?.groupValues?.get(1)
                ?.replace(Regex("^(ಇಂದು|ನಾಳೆ|ಈಗ)\\s+"), "")?.trim()?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }
        if ((text.contains("ಯೂಟ್ಯೂಬ್") || lower.contains("youtube")) && (text.contains("ಹಾಡು") || text.contains("ಪ್ಲೇ"))) {
            val q = text.replace(Regex("(?i)youtube|ಯೂಟ್ಯೂಬ್|ನಲ್ಲಿ|ಹಾಡುಗಳನ್ನು|ಹಾಡು|ಪ್ಲೇ|ಮಾಡಿ"), "").trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Kannada songs" })
        }
        if (text.contains("ಕರೆ ಮಾಡಿ") || text.contains("ಕಾಲ್ ಮಾಡಿ")) {
            val who = text.replace(Regex("(ಕರೆ ಮಾಡಿ|ಕಾಲ್ ಮಾಡಿ)"), "").trim()
            if (who.isNotBlank()) return RexxCommand.CallContact(who)
        }
        if ((text.contains("ಇತಿಹಾಸ") || lower.contains("history")) &&
            (text.contains("ಅಳಿಸ") || text.contains("ತೆಗೆದುಹಾಕ") || lower.contains("clear") || lower.contains("delete"))
        ) return RexxCommand.ClearHistory
        if (text.contains("ಕೊನೆಯ ಕಮಾಂಡ್") || text.contains("ಮತ್ತೆ ಮಾಡಿ") || text.contains("ಪುನರಾವರ್ತಿಸಿ")) {
            return RexxCommand.RepeatLastCommand
        }
        if ((text.contains("ಇತಿಹಾಸ") || lower.contains("history")) && !text.contains("ಹುಡುಕ") && !lower.contains("book")) {
            return RexxCommand.OpenHistory
        }
        if (text.contains("ತೆರೆ") || text.contains("ತೆರೆಯಿರಿ") || text.contains("ಓಪನ್")) {
            val app = text.replace(Regex("(ತೆರೆಯಿರಿ|ತೆರೆ|ಓಪನ್ ಮಾಡಿ|ಓಪನ್)"), "").trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }
        return null
    }

    fun parseMalayalam(text: String): RexxCommand? {
        val lower = text.lowercase()
        if (text.contains("ഫോട്ടോ എടു") || text.contains("സെൽഫി")) return RexxCommand.TakePhoto
        if ((text.contains("ക്യാമറ") || lower.contains("camera")) && text.contains("തുറ")) return RexxCommand.OpenCamera
        if (text.contains("ഹോം") || text.contains("ഹോമില")) return RexxCommand.SystemNav(NavAction.HOME)
        if (text.contains("പിന്നോട്ട്") || text.contains("ബാക്ക്")) return RexxCommand.SystemNav(NavAction.BACK)
        if (text.contains("താഴേക്ക് സ്ക്രോൾ")) return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
        if (text.contains("മുകളിലേക്ക് സ്ക്രോൾ")) return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        if (text.contains("നോട്ടിഫിക്കേഷൻ") && text.contains("വായി")) return RexxCommand.ReadNotifications
        if (text.contains("ഫ്ലാഷ്ലൈറ്റ്") || text.contains("ടോർച്ച്") || lower.contains("flashlight")) {
            if (text.contains("ഓഫ്") || Regex("\\boff\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(false)
            if (text.contains("ഓൺ") || Regex("\\bon\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(true)
        }
        if ((text.contains("വൈഫൈ") || lower.contains("wifi")) && !text.contains("തിരയ") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if ((text.contains("ബ്ലൂടൂത്ത്") || lower.contains("bluetooth")) && !text.contains("തിരയ") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        }
        parseAlarm(text, pmWords = listOf("വൈകുന്നേരം", "രാത്രി", "pm"), amWords = listOf("രാവിലെ", "am"), nightWords = listOf("രാത്രി"), keyword = "അലാറം")?.let { return it }
        parseTimer(text, keyword = "ടൈമർ", hourWord = "മണിക്കൂർ", secWord = "സെക്കൻഡ്")?.let { return it }
        if (text.contains("കാലാവസ്ഥ") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)ലെ\\s+കാലാവസ്ഥ").find(text)?.groupValues?.get(1)
                ?.replace(Regex("^(ഇന്ന്|നാളെ|ഇപ്പോൾ)\\s+"), "")?.trim()?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }
        if ((text.contains("യൂട്യൂബ്") || lower.contains("youtube")) && (text.contains("പാട്ട") || text.contains("പ്ലേ"))) {
            val q = text.replace(Regex("(?i)youtube|യൂട്യൂബ്|ൽ|പാട്ടുകൾ|പ്ലേ|ചെയ്യൂ"), "").trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Malayalam songs" })
        }
        if (text.contains("വിളിക്കൂ") || text.contains("കോൾ ചെയ്യൂ")) {
            val who = text.replace(Regex("(വിളിക്കൂ|കോൾ ചെയ്യൂ)"), "").trim()
            if (who.isNotBlank()) return RexxCommand.CallContact(who)
        }
        if ((text.contains("ചരിത്രം") || lower.contains("history")) &&
            (text.contains("മായ്ക്ക") || text.contains("കളയ") || lower.contains("clear") || lower.contains("delete"))
        ) return RexxCommand.ClearHistory
        if (text.contains("അവസാന കമാൻഡ്") || text.contains("വീണ്ടും ചെയ്യ")) {
            return RexxCommand.RepeatLastCommand
        }
        if ((text.contains("ചരിത്രം") || lower.contains("history")) && !text.contains("തിരയ") && !lower.contains("book")) {
            return RexxCommand.OpenHistory
        }
        if (text.contains("തുറക്കൂ") || text.contains("തുറക്കുക") || text.contains("ഓപ്പൺ")) {
            val app = text.replace(Regex("(തുറക്കൂ|തുറക്കുക|ഓപ്പൺ ചെയ്യൂ|ഓപ്പൺ)"), "").trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }
        return null
    }

    fun parseTamil(text: String): RexxCommand? {
        val lower = text.lowercase()
        if (text.contains("புகைப்படம் எடு") || text.contains("போட்டோ எடு") || text.contains("செல்ஃபி")) return RexxCommand.TakePhoto
        if ((text.contains("கேமரா") || lower.contains("camera")) && text.contains("திற")) return RexxCommand.OpenCamera
        if (text.contains("முகப்பு") || text.contains("ஹோம்")) return RexxCommand.SystemNav(NavAction.HOME)
        if (text.contains("பின்னால்") || text.contains("பேக்")) return RexxCommand.SystemNav(NavAction.BACK)
        if (text.contains("கீழே உருட்டு") || text.contains("கீழே ஸ்க்ரோல்")) return RexxCommand.SystemNav(NavAction.SCROLL_DOWN)
        if (text.contains("மேலே உருட்டு") || text.contains("மேலே ஸ்க்ரோல்")) return RexxCommand.SystemNav(NavAction.SCROLL_UP)
        if (text.contains("அறிவிப்பு") && text.contains("படி")) return RexxCommand.ReadNotifications
        if (text.contains("டார்ச்") || text.contains("ஃப்ளாஷ்லைட்") || lower.contains("torch") || lower.contains("flashlight")) {
            if (text.contains("ஆஃப்") || text.contains("நிறுத்து") || Regex("\\boff\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(false)
            if (text.contains("ஆன்") || Regex("\\bon\\b").containsMatchIn(lower)) return RexxCommand.SetFlashlight(true)
        }
        if ((text.contains("வைஃபை") || lower.contains("wifi")) && !text.contains("தேடு") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        }
        if ((text.contains("ப்ளூடூத்") || lower.contains("bluetooth")) && !text.contains("தேடு") && !lower.contains("search")) {
            return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        }
        parseAlarm(text, pmWords = listOf("மாலை", "இரவு", "pm"), amWords = listOf("காலை", "am"), nightWords = listOf("இரவு"), keyword = "அலாரம்")?.let { return it }
        parseTimer(text, keyword = "டைமர்", hourWord = "மணி", secWord = "வினாடி")?.let { return it }
        if (text.contains("வானிலை") || lower.contains("weather")) {
            val city = (Regex("([\\p{L}\\p{M}\\s]+?)த்தில்\\s+வானிலை").find(text)?.groupValues?.get(1)
                ?: Regex("([\\p{L}\\p{M}\\s]+?)ல்\\s+வானிலை").find(text)?.groupValues?.get(1))
                ?.replace(Regex("^(இன்று|நாளை|இப்போது)\\s+"), "")?.trim()?.takeIf { it.isNotEmpty() }
            return RexxCommand.GetWeather(city)
        }
        if ((text.contains("யூடியூப்") || lower.contains("youtube")) && (text.contains("பாடல்") || text.contains("இயக்கு") || text.contains("ப்ளே"))) {
            val q = text.replace(Regex("(?i)youtube|யூடியூப்|ல்|பாடல்களை|பாடல்|இயக்கு|ப்ளே"), "").trim()
            return RexxCommand.PlayYouTube(q.ifBlank { "Tamil songs" })
        }
        if (text.contains("அழை") || text.contains("கால் செய்")) {
            val who = text.replace(Regex("(அழை|கால் செய்)"), "").trim()
            if (who.isNotBlank()) return RexxCommand.CallContact(who)
        }
        if ((text.contains("வரலாறு") || lower.contains("history")) &&
            (text.contains("அழி") || text.contains("நீக்கு") || lower.contains("clear") || lower.contains("delete"))
        ) return RexxCommand.ClearHistory
        if (text.contains("கடைசி கட்டளை") || text.contains("மீண்டும் செய்")) {
            return RexxCommand.RepeatLastCommand
        }
        if ((text.contains("வரலாறு") || lower.contains("history")) && !text.contains("தேடு") && !lower.contains("book")) {
            return RexxCommand.OpenHistory
        }
        if (text.contains("திற") || text.contains("ஓபன்")) {
            val app = text.replace(Regex("(திற|ஓபன் செய்|ஓபன்)"), "").trim()
            if (app.isNotBlank()) return RexxCommand.OpenApp(app)
        }
        return null
    }

    private fun parseAlarm(
        text: String,
        pmWords: List<String>,
        amWords: List<String>,
        nightWords: List<String> = emptyList(),
        keyword: String
    ): RexxCommand.SetAlarm? {
        val lower = text.lowercase()
        if (!text.contains(keyword) && !lower.contains("alarm")) return null
        val match = Regex("\\b(\\d{1,2})(?::(\\d{1,2}))?\\b").find(text) ?: return null
        var hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null
        val isNight = nightWords.any { text.contains(it, ignoreCase = true) }
        val isPm = pmWords.any { text.contains(it, ignoreCase = true) }
        val isAm = amWords.any { text.contains(it, ignoreCase = true) }
        if (isNight && hour == 12) hour = 0
        else if (isPm && hour < 12) hour += 12
        else if (isAm && hour == 12) hour = 0
        return RexxCommand.SetAlarm(hour, minute)
    }

    private fun parseTimer(
        text: String,
        keyword: String,
        hourWord: String,
        secWord: String
    ): RexxCommand.SetTimer? {
        if (!text.contains(keyword) && !text.contains("timer", ignoreCase = true)) return null
        val num = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val secs = when {
            text.contains(hourWord) -> num * 3600
            text.contains(secWord) -> num
            else -> num * 60
        }
        return RexxCommand.SetTimer(secs.coerceAtLeast(1))
    }
}
