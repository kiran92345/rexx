package com.rexx.agent.core.model

/**
 * Production multilingual command reference catalog used by Command Library
 * and Home suggested-command chips. Contains zero demo/fake history or routines.
 */
object CommandCatalog {

    val defaultSettings: UserSettings = UserSettings()

    /** Initial permission state before live OS permission checks run on resume. */
    fun initialPermissions(): List<PermissionItemState> =
        PermissionKind.entries.map { PermissionItemState(kind = it, granted = false) }

    val commandExamples: List<CommandExample> = listOf(
        CommandExample(
            id = "open_app",
            category = CommandCategory.NAVIGATION,
            title = "Open an app",
            usesIntentOnly = true,
            phrases = mapOf(
                AppLanguage.ENGLISH to "Open YouTube",
                AppLanguage.TELUGU to "YouTube తెరువు",
                AppLanguage.HINDI to "YouTube खोलो",
                AppLanguage.KANNADA to "YouTube ತೆರೆ",
                AppLanguage.MALAYALAM to "YouTube തുറക്കൂ",
                AppLanguage.TAMIL to "YouTube திற"
            )
        ),
        CommandExample(
            id = "system_nav",
            category = CommandCategory.NAVIGATION,
            title = "Go home",
            usesIntentOnly = false,
            note = "Requires optional Accessibility access",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Go home",
                AppLanguage.TELUGU to "హోమ్‌కి వెళ్లు",
                AppLanguage.HINDI to "होम जाओ",
                AppLanguage.KANNADA to "ಹೋಮ್‌ಗೆ ಹೋಗಿ",
                AppLanguage.MALAYALAM to "ഹോമിലേക്ക് പോകൂ",
                AppLanguage.TAMIL to "முகப்புக்குச் செல்"
            )
        ),
        CommandExample(
            id = "call_contact",
            category = CommandCategory.COMMUNICATION,
            title = "Call a contact",
            usesIntentOnly = true,
            note = "Uses safe ACTION_DIAL by default",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Call Amma",
                AppLanguage.TELUGU to "అమ్మకు కాల్ చేయి",
                AppLanguage.HINDI to "अम्मा को कॉल करो",
                AppLanguage.KANNADA to "ಅಮ್ಮನಿಗೆ ಕರೆ ಮಾಡಿ",
                AppLanguage.MALAYALAM to "അമ്മയെ വിളിക്കൂ",
                AppLanguage.TAMIL to "அம்மாவுக்கு அழை"
            )
        ),
        CommandExample(
            id = "send_whatsapp",
            category = CommandCategory.COMMUNICATION,
            title = "Send WhatsApp or SMS",
            usesIntentOnly = true,
            note = "Opens composer pre-filled",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Message Ravi on WhatsApp I am reaching in 10 minutes",
                AppLanguage.TELUGU to "రవికి WhatsApp‌లో నేను 10 నిమిషాల్లో వస్తున్నాను అని మెసేజ్ చేయి",
                AppLanguage.HINDI to "रवि को WhatsApp पर मैसेज भेजो मैं 10 मिनट में पहुँच रहा हूँ",
                AppLanguage.KANNADA to "ರವಿಗೆ WhatsApp ನಲ್ಲಿ ನಾನು 10 ನಿಮಿಷಗಳಲ್ಲಿ ಬರುತ್ತಿದ್ದೇನೆ ಎಂದು ಸಂದೇಶ ಕಳುಹಿಸಿ",
                AppLanguage.MALAYALAM to "രവിക്ക് WhatsApp-ൽ ഞാൻ 10 മിനിറ്റിനുള്ളിൽ എത്തുമെന്ന് സന്ദേശം അയയ്ക്കൂ",
                AppLanguage.TAMIL to "ரவிக்கு WhatsApp-ல் நான் 10 நிமிடத்தில் வருகிறேன் என்று செய்தி அனுப்பு"
            )
        ),
        CommandExample(
            id = "draft_email",
            category = CommandCategory.COMMUNICATION,
            title = "Draft a professional email",
            usesIntentOnly = true,
            note = "Opens pre-filled mail draft",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Draft a formal email to Priya about leave tomorrow",
                AppLanguage.TELUGU to "ప్రియకు రేపు సెలవు గురించి ఫార్మల్ ఇమెయిల్ రాయి",
                AppLanguage.HINDI to "प्रिया को कल की छुट्टी के बारे में ईमेल लिखो",
                AppLanguage.KANNADA to "ಪ್ರಿಯಾಗೆ ನಾಳೆ ರಜೆ ಬಗ್ಗೆ ಇಮೇಲ್ ಬರೆಯಿರಿ",
                AppLanguage.MALAYALAM to "പ്രിയയ്ക്ക് നാളത്തെ അവധിയെക്കുറിച്ച് ഇമെയിൽ എഴുതൂ",
                AppLanguage.TAMIL to "பிரியாவுக்கு நாளை விடுப்பு குறித்து மின்னஞ்சல் எழுது"
            )
        ),
        CommandExample(
            id = "play_youtube",
            category = CommandCategory.MEDIA,
            title = "Search & play on YouTube",
            usesIntentOnly = true,
            phrases = mapOf(
                AppLanguage.ENGLISH to "Play AR Rahman songs on YouTube",
                AppLanguage.TELUGU to "YouTube‌లో ఇళయరాజా పాటలు పెట్టు",
                AppLanguage.HINDI to "YouTube पर अरिजीत सिंह के गाने चलाओ",
                AppLanguage.KANNADA to "YouTube ನಲ್ಲಿ ಕನ್ನಡ ಹಾಡುಗಳನ್ನು ಪ್ಲೇ ಮಾಡಿ",
                AppLanguage.MALAYALAM to "YouTube-ൽ മലയാളം പാട്ടുകൾ പ്ലേ ചെയ്യൂ",
                AppLanguage.TAMIL to "YouTube-ல் இளையராஜா பாடல்களை இயக்கு"
            )
        ),
        CommandExample(
            id = "in_app_search",
            category = CommandCategory.INFO,
            title = "Search inside apps",
            usesIntentOnly = true,
            note = "Never completes purchases automatically",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Search wireless earbuds on Flipkart",
                AppLanguage.TELUGU to "Flipkart లో wireless earbuds వెతుకు",
                AppLanguage.HINDI to "Flipkart पर wireless earbuds खोजो",
                AppLanguage.KANNADA to "Flipkart ನಲ್ಲಿ wireless earbuds ಹುಡುಕಿ",
                AppLanguage.MALAYALAM to "Flipkart-ൽ wireless earbuds തിരയൂ",
                AppLanguage.TAMIL to "Flipkart-ல் wireless earbuds தேடு"
            )
        ),
        CommandExample(
            id = "alarm_timer",
            category = CommandCategory.TIME,
            title = "Set alarm or timer",
            usesIntentOnly = true,
            note = "Delegates to system Clock app",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Set an alarm for 6:30 AM",
                AppLanguage.TELUGU to "ఉదయం 6:30 కు అలారం పెట్టు",
                AppLanguage.HINDI to "सुबह 6:30 का अलार्म लगाओ",
                AppLanguage.KANNADA to "ಬೆಳಿಗ್ಗೆ 6:30 ಕ್ಕೆ ಅಲಾರಂ ಇಡಿ",
                AppLanguage.MALAYALAM to "രാവിലെ 6:30-ന് അലാറം വെക്കൂ",
                AppLanguage.TAMIL to "காலை 6:30 மணிக்கு அலாரம் வை"
            )
        ),
        CommandExample(
            id = "flashlight",
            category = CommandCategory.DEVICE,
            title = "Flashlight, Volume & Brightness",
            usesIntentOnly = true,
            phrases = mapOf(
                AppLanguage.ENGLISH to "Turn on flashlight",
                AppLanguage.TELUGU to "టార్చ్ ఆన్ చేయి",
                AppLanguage.HINDI to "फ्लैशलाइट चालू करो",
                AppLanguage.KANNADA to "ಫ್ಲ್ಯಾಶ್‌ಲೈಟ್ ಆನ್ ಮಾಡಿ",
                AppLanguage.MALAYALAM to "ഫ്ലാഷ്‌ലൈറ്റ് ഓൺ ചെയ്യൂ",
                AppLanguage.TAMIL to "டார்ச்சை ஆன் செய்"
            )
        ),
        CommandExample(
            id = "weather",
            category = CommandCategory.INFO,
            title = "Weather & Maps navigation",
            usesIntentOnly = true,
            note = "Weather powered by MET Norway (CC BY 4.0)",
            phrases = mapOf(
                AppLanguage.ENGLISH to "What is the weather in Hyderabad?",
                AppLanguage.TELUGU to "హైదరాబాద్‌లో వాతావరణం ఎలా ఉంది?",
                AppLanguage.HINDI to "हैदराबाद में मौसम कैसा है?",
                AppLanguage.KANNADA to "ಹೈದರಾಬಾದ್‌ನಲ್ಲಿ ಹವಾಮಾನ ಹೇಗಿದೆ?",
                AppLanguage.MALAYALAM to "ഹൈദരാബാദിലെ കാലാവസ്ഥ എങ്ങനെയാണ്?",
                AppLanguage.TAMIL to "ஹைதராபாத்தில் வானிலை எப்படி உள்ளது?"
            )
        ),
        CommandExample(
            id = "camera_photo",
            category = CommandCategory.CAMERA,
            title = "Open Camera & take photo",
            usesIntentOnly = true,
            note = "Uses visible CameraX preview",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Take a photo",
                AppLanguage.TELUGU to "ఫోటో తీయి",
                AppLanguage.HINDI to "फोटो खींचो",
                AppLanguage.KANNADA to "ಫೋಟೋ ತೆಗೆಯಿರಿ",
                AppLanguage.MALAYALAM to "ഫോട്ടോ എടുക്കൂ",
                AppLanguage.TAMIL to "புகைப்படம் எடு"
            )
        ),
        CommandExample(
            id = "history",
            category = CommandCategory.INFO,
            title = "Open, repeat or clear history",
            usesIntentOnly = true,
            note = "On-device history only • Clearing asks for confirmation",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Show my history",
                AppLanguage.TELUGU to "చరిత్ర చూపించు",
                AppLanguage.HINDI to "इतिहास दिखाओ",
                AppLanguage.KANNADA to "ಇತಿಹಾಸ ತೋರಿಸಿ",
                AppLanguage.MALAYALAM to "ചരിത്രം കാണിക്കൂ",
                AppLanguage.TAMIL to "வரலாறு காட்டு"
            )
        ),
        CommandExample(
            id = "rex_stop",
            category = CommandCategory.SAFETY,
            title = "Cancel anything immediately",
            usesIntentOnly = true,
            phrases = mapOf(
                AppLanguage.ENGLISH to "Rex stop",
                AppLanguage.TELUGU to "రెక్స్ ఆపు",
                AppLanguage.HINDI to "रेक्स रुको",
                AppLanguage.KANNADA to "ರೆಕ್ಸ್ ನಿಲ್ಲಿಸಿ",
                AppLanguage.MALAYALAM to "റെക്സ് നിർത്തൂ",
                AppLanguage.TAMIL to "ரெக்ஸ் நிறுத்து"
            )
        )
    )
}
