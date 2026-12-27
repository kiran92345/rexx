package com.rexx.agent.core.model

/**
 * Typed sample dataset used strictly for Phase 1 UI preview and verification.
 * Replaced incrementally by Room, DataStore, Firebase, and live device checks in Phases 2–6.
 */
object SampleDataSource {

    val initialSettings = UserSettings()

    val initialPermissions: List<PermissionItemState> = listOf(
        PermissionItemState(PermissionKind.MICROPHONE, granted = true),
        PermissionItemState(PermissionKind.NOTIFICATIONS, granted = true),
        PermissionItemState(PermissionKind.CONTACTS, granted = false),
        PermissionItemState(PermissionKind.CAMERA, granted = false),
        PermissionItemState(PermissionKind.OVERLAY, granted = false),
        PermissionItemState(PermissionKind.WRITE_SETTINGS, granted = false),
        PermissionItemState(PermissionKind.LOCATION, granted = false),
        PermissionItemState(PermissionKind.NOTIFICATION_ACCESS, granted = false),
        PermissionItemState(PermissionKind.ACCESSIBILITY, granted = false)
    )

    val languagePackStatuses: List<LanguagePackStatus> = listOf(
        LanguagePackStatus(AppLanguage.ENGLISH, speechPackInstalled = true, voicePackInstalled = true),
        LanguagePackStatus(AppLanguage.TELUGU, speechPackInstalled = true, voicePackInstalled = false),
        LanguagePackStatus(AppLanguage.HINDI, speechPackInstalled = true, voicePackInstalled = true),
        LanguagePackStatus(AppLanguage.KANNADA, speechPackInstalled = false, voicePackInstalled = false),
        LanguagePackStatus(AppLanguage.MALAYALAM, speechPackInstalled = false, voicePackInstalled = false),
        LanguagePackStatus(AppLanguage.TAMIL, speechPackInstalled = true, voicePackInstalled = false)
    )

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
            title = "Home, Back, Recents & Scroll",
            usesIntentOnly = false,
            note = "Requires optional Accessibility access",
            phrases = mapOf(
                AppLanguage.ENGLISH to "Go home / Scroll down",
                AppLanguage.TELUGU to "హోమ్‌కి వెళ్లు / క్రిందికి స్క్రోల్ చేయి",
                AppLanguage.HINDI to "होम जाओ / नीचे स्क्रॉल करो",
                AppLanguage.KANNADA to "ಹೋಮ್‌ಗೆ ಹೋಗಿ / ಕೆಳಗೆ ಸ್ಕ್ರೋಲ್ ಮಾಡಿ",
                AppLanguage.MALAYALAM to "ഹോമിലേക്ക് പോകൂ / താഴേക്ക് സ്ക്രോൾ ചെയ്യൂ",
                AppLanguage.TAMIL to "முகப்புக்குச் செல் / கீழே உருட்டு"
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
            note = "Opens composer pre-filled (Play-safe)",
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

    val initialRoutines: List<Routine> = listOf(
        Routine(
            id = "r_morning",
            name = "Morning Start",
            triggerPhrase = "Good morning Rex",
            language = AppLanguage.ENGLISH,
            steps = listOf(
                RoutineStep("s1", "Turn off flashlight", "flashlight.off"),
                RoutineStep("s2", "Set media volume to 60%", "volume.media=60"),
                RoutineStep("s3", "Check today's weather", "weather.current")
            )
        ),
        Routine(
            id = "r_commute",
            name = "Office Commute",
            triggerPhrase = "ఆఫీస్‌కు వెళ్తున్నా",
            language = AppLanguage.TELUGU,
            steps = listOf(
                RoutineStep("s4", "Open Maps to Office", "maps.navigate:Office"),
                RoutineStep("s5", "Open YouTube Music", "app.open:YouTube Music"),
                RoutineStep("s6", "Increase brightness to 85%", "brightness=85")
            )
        ),
        Routine(
            id = "r_night",
            name = "Night Wind Down",
            triggerPhrase = "Night mode",
            language = AppLanguage.ENGLISH,
            steps = listOf(
                RoutineStep("s7", "Lower brightness to 15%", "brightness=15"),
                RoutineStep("s8", "Mute media volume", "volume.media=0"),
                RoutineStep("s9", "Set 6:30 AM alarm", "alarm.set:06:30")
            )
        )
    )

    val initialHistory: List<HistoryItem> = listOf(
        HistoryItem(
            id = "h1",
            transcript = "YouTube తెరువు",
            reply = "Opening YouTube.",
            language = AppLanguage.TELUGU,
            source = CommandSource.RULE_ENGINE,
            timestampLabel = "10:42 AM",
            succeeded = true
        ),
        HistoryItem(
            id = "h2",
            transcript = "Set a timer for 10 minutes",
            reply = "Starting a 10-minute timer in Clock.",
            language = AppLanguage.ENGLISH,
            source = CommandSource.RULE_ENGINE,
            timestampLabel = "10:15 AM",
            succeeded = true
        ),
        HistoryItem(
            id = "h3",
            transcript = "Can you wake me before lunch?",
            reply = "I matched that to setting an alarm. What time would you like?",
            language = AppLanguage.ENGLISH,
            source = CommandSource.GEMINI_PROXY,
            timestampLabel = "Yesterday",
            succeeded = true
        ),
        HistoryItem(
            id = "h4",
            transcript = "Open PhonePe and pay 500",
            reply = "Blocked: REXX never accesses banking, UPI, or payment apps.",
            language = AppLanguage.ENGLISH,
            source = CommandSource.RULE_ENGINE,
            timestampLabel = "Yesterday",
            succeeded = false
        )
    )

    val blockedApps: List<BlockedAppEntry> = listOf(
        BlockedAppEntry("com.google.android.apps.nbu.paisa.user", "Google Pay", "UPI / Payments"),
        BlockedAppEntry("com.phonepe.app", "PhonePe", "UPI / Payments"),
        BlockedAppEntry("net.one97.paytm", "Paytm", "UPI / Banking"),
        BlockedAppEntry("in.org.npci.upiapp", "BHIM", "UPI / Banking"),
        BlockedAppEntry("com.dreamplug.androidapp", "CRED", "Financial / Payments"),
        BlockedAppEntry("com.sbi.lotusintouch", "YONO SBI", "Banking"),
        BlockedAppEntry("com.snapwork.hdfc", "HDFC Bank", "Banking"),
        BlockedAppEntry("com.csam.icici.bank.imobile", "iMobile Pay", "Banking"),
        BlockedAppEntry("com.axis.mobile", "Axis Mobile", "Banking"),
        BlockedAppEntry("com.x8bit.bitwarden", "Bitwarden", "Password manager"),
        BlockedAppEntry("com.agilebits.onepassword", "1Password", "Password manager"),
        BlockedAppEntry("com.google.android.apps.authenticator2", "Google Authenticator", "2FA / OTP"),
        BlockedAppEntry("com.authy.authy", "Authy", "2FA / OTP")
    )
}
