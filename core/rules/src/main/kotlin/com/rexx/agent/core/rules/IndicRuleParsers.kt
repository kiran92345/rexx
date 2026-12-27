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
            if (text.contains("बंद") || lower.contains("off")) return RexxCommand.SetFlashlight(false)
            if (text.contains("चालू") || text.contains("जला") || lower.contains("on")) return RexxCommand.SetFlashlight(true)
        }
        if (text.contains("वाईफाई") || text.contains("वाई-फाई") || lower.contains("wifi")) return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        if (text.contains("ब्लूटूथ") || lower.contains("bluetooth")) return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        parseAlarm(text, pmWords = listOf("शाम", "रात", "pm"), amWords = listOf("सुबह", "am"), keyword = "अलार्म")?.let { return it }
        parseTimer(text, keyword = "टाइमर", hourWord = "घंट", secWord = "सेकंड")?.let { return it }
        if (text.contains("मौसम") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)\\s+में\\s+मौसम").find(text)?.groupValues?.get(1)?.trim()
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
        if (text.contains("ಫ್ಲ್ಯಾಶ್‌ಲೈಟ್") || text.contains("ಫ್ಲ್ಯಾಶ್ಲೈಟ್") || text.contains("ಟಾರ್ಚ್") || lower.contains("flashlight")) {
            if (text.contains("ಆಫ್") || lower.contains("off")) return RexxCommand.SetFlashlight(false)
            if (text.contains("ಆನ್") || lower.contains("on")) return RexxCommand.SetFlashlight(true)
        }
        if (text.contains("ವೈಫೈ") || lower.contains("wifi")) return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        if (text.contains("ಬ್ಲೂಟೂತ್") || lower.contains("bluetooth")) return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        parseAlarm(text, pmWords = listOf("ಸಂಜೆ", "ರಾತ್ರಿ", "pm"), amWords = listOf("ಬೆಳಿಗ್ಗೆ", "am"), keyword = "ಅಲಾರಂ")?.let { return it }
        parseTimer(text, keyword = "ಟೈಮರ್", hourWord = "ಗಂಟೆ", secWord = "ಸೆಕೆಂಡ")?.let { return it }
        if (text.contains("ಹವಾಮಾನ") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)ನಲ್ಲಿ\\s+ಹವಾಮಾನ").find(text)?.groupValues?.get(1)?.trim()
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
        if (text.contains("ഫ്ലാഷ്‌ലൈറ്റ്") || text.contains("ഫ്ലാഷ്ലൈറ്റ്") || text.contains("ടോർച്ച്") || lower.contains("flashlight")) {
            if (text.contains("ഓഫ്") || lower.contains("off")) return RexxCommand.SetFlashlight(false)
            if (text.contains("ഓൺ") || lower.contains("on")) return RexxCommand.SetFlashlight(true)
        }
        if (text.contains("വൈഫൈ") || lower.contains("wifi")) return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        if (text.contains("ബ്ലൂടൂത്ത്") || lower.contains("bluetooth")) return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        parseAlarm(text, pmWords = listOf("വൈകുന്നേരം", "രാത്രി", "pm"), amWords = listOf("രാവിലെ", "am"), keyword = "അലാറം")?.let { return it }
        parseTimer(text, keyword = "ടൈമർ", hourWord = "മണിക്കൂർ", secWord = "സെക്കൻഡ്")?.let { return it }
        if (text.contains("കാലാവസ്ഥ") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)ലെ\\s+കാലാവസ്ഥ").find(text)?.groupValues?.get(1)?.trim()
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
            if (text.contains("ஆஃப்") || text.contains("நிறுத்து") || lower.contains("off")) return RexxCommand.SetFlashlight(false)
            if (text.contains("ஆன்") || lower.contains("on")) return RexxCommand.SetFlashlight(true)
        }
        if (text.contains("வைஃபை") || lower.contains("wifi")) return RexxCommand.OpenPanel(SettingsPanelKind.WIFI)
        if (text.contains("ப்ளூடூத்") || lower.contains("bluetooth")) return RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH)
        parseAlarm(text, pmWords = listOf("மாலை", "இரவு", "pm"), amWords = listOf("காலை", "am"), keyword = "அலாரம்")?.let { return it }
        parseTimer(text, keyword = "டைமர்", hourWord = "மணி", secWord = "வினாடி")?.let { return it }
        if (text.contains("வானிலை") || lower.contains("weather")) {
            val city = Regex("([\\p{L}\\p{M}\\s]+?)த்தில்\\s+வானிலை").find(text)?.groupValues?.get(1)?.trim()
                ?: Regex("([\\p{L}\\p{M}\\s]+?)ல்\\s+வானிலை").find(text)?.groupValues?.get(1)?.trim()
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
        keyword: String
    ): RexxCommand.SetAlarm? {
        val lower = text.lowercase()
        if (!text.contains(keyword) && !lower.contains("alarm")) return null
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text) ?: return null
        var hour = match.groupValues[1].toInt().coerceIn(0, 23)
        val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        if (pmWords.any { text.contains(it, ignoreCase = true) } && hour < 12) hour += 12
        if (amWords.any { text.contains(it, ignoreCase = true) } && hour == 12) hour = 0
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
