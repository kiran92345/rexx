package com.rexx.agent.core.privacy

/**
 * Hard-coded privacy blocks enforced BEFORE any intent execution, Accessibility read,
 * Notification read, or AI fallback call. Cannot be disabled by users or AI output.
 */
object PrivacyBlocklist {

    val blockedPackages: Set<String> = setOf(
        // UPI & Payments (India + Global)
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp", // BHIM
        "com.dreamplug.androidapp", // CRED
        "in.amazon.mShop.android.shopping", // Amazon Pay
        "com.mobikwik_new",
        "com.freecharge.android",
        "com.bharatpe.app",
        "com.paypal.android.p2pmobile",
        "com.razorpay.payments",
        // Major Banks
        "com.sbi.lotusintouch", // YONO SBI
        "com.sbi.SBIFreedomPlus",
        "com.snapwork.hdfc",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile", // Kotak
        "com.canarabank.mobility",
        "com.infrasoft.uboi", // Union Bank
        "com.Version1", // PNB
        "com.bankofbaroda.mconnect",
        "com.idfcfirstbank.optimus",
        "com.indusind.mobile",
        // Password Managers
        "com.x8bit.bitwarden",
        "com.agilebits.onepassword",
        "com.lastpass.lpandroid",
        "com.dashlane",
        "keepass2android.keepass2android",
        "com.keepassdroid",
        "com.google.android.gms.credential",
        // Authenticators / 2FA
        "com.google.android.apps.authenticator2",
        "com.authy.authy",
        "com.azure.authenticator",
        "org.fedorahosted.freeotp",
        "com.duosecurity.duomobile",
        // System Package Installer / Security Settings
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.vending" // Play Store installs blocked by policy
    )

    private val blockedPackageKeywords = listOf(
        "upi", "bank", "banking", "paisa", "paytm", "phonepe", "netbank",
        "wallet", "authenticator", "bitwarden", "onepassword", "1password",
        "lastpass", "keepass", "dashlane", "passwordmanager", "packageinstaller"
    )

    private val blockedAppQueryKeywords = listOf(
        "phonepe", "phone pe", "ఫోన్‌పే", "ఫోన్ పే", "फोनपे", "फोन पे", "ಫೋನ್‌ಪೇ", "ಫೋನ್ ಪೇ", "ഫോൺപേ", "போன்பே",
        "gpay", "google pay", "జీపే", "గూగుల్ పే", "जीपे", "गूगल पे", "ಗೂಗಲ್ ಪೇ", "ഗൂഗിൾ പേ", "கூகுள் பே",
        "paytm", "పేటీఎం", "पेटीएम", "ಪೇಟಿಎಂ", "പേടിഎം", "பேடிஎம்",
        "bhim", "భీమ్", "भीम", "ಭೀಮ್", "ഭീം", "பீம்",
        "mobikwik", "freecharge", "bharatpe", "paypal", "razorpay",
        "yono", "sbi", "hdfc", "icici", "axis bank", "kotak", "pnb", "canara bank",
        "union bank", "bank of baroda", "idfc", "indusind",
        "bank", "బ్యాంక్", "बैंक", "ಬ್ಯಾಂಕ್", "ബാങ്ക്", "வங்கி",
        "bitwarden", "1password", "lastpass", "keepass", "dashlane",
        "authenticator", "authy", "freeotp", "duo mobile", "password manager", "play store"
    )

    private val exactWordBlockedAppKeywords = setOf("cred", "upi")

    private val forbiddenActionRegexes = listOf(
        Regex("\\b(send\\s+money|transfer\\s+money|upi\\s+pin|buy\\s+now|place\\s+order)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bpay\\s+(?:rs\\.?|inr|₹|\\d+|via|on|using|to|the\\s+bill|my\\s+bill)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:make|do|complete)\\s+(?:a\\s+)?(?:payment|purchase|checkout)\\b", RegexOption.IGNORE_CASE),
        Regex("(డబ్బు\\s*పంపు|పేమెంట్|చెల్లించు|బిల్\\s*కట్టు|కొనుగోలు)", RegexOption.IGNORE_CASE),
        Regex("(पैसे\\s*भेज|भुगतान|पेमेंट|बिल\\s*भर|ट्रांसफर\\s*करो)", RegexOption.IGNORE_CASE),
        Regex("(ಹಣ\\s*ಕಳುಹಿಸ|ಪಾವತಿ|ಪೇಮೆಂಟ್)", RegexOption.IGNORE_CASE),
        Regex("(പണം\\s*അയയ്ക്ക|പേയ്മെന്റ്|പണമടയ്ക്ക)", RegexOption.IGNORE_CASE),
        Regex("(பணம்\\s*அனுப்பு|பணம்\\s*செலுத்து|கட்டணம்\\s*செலுத்து)", RegexOption.IGNORE_CASE),
        Regex("\\b(unlock\\s+(?:the\\s+|my\\s+|this\\s+)?(phone|screen|device)|enter\\s+(?:my\\s+)?(pin|password|passcode))\\b", RegexOption.IGNORE_CASE),
        Regex("(ఫోన్\\s*అన్‌లాక్|పాస్‌వర్డ్\\s*చెప్పు|పిన్\\s*చెప్పు)", RegexOption.IGNORE_CASE),
        Regex("(फोन\\s*अनलॉक|पासवर्ड\\s*बता|पिन\\s*बता|पासवर्ड\\s*पढ़)", RegexOption.IGNORE_CASE),
        Regex("(ಫೋನ್\\s*ಅನ್‌ಲಾಕ್|ಪಾಸ್‌ವರ್ಡ್\\s*ಹೇಳ|ಪಿನ್\\s*ಹೇಳ)", RegexOption.IGNORE_CASE),
        Regex("(ഫോൺ\\s*അൺലോക്ക്|പാസ്‌വേഡ്\\s*പറ|പിൻ\\s*പറ)", RegexOption.IGNORE_CASE),
        Regex("(ஃபோன்\\s*அன்லாக்|கடவுச்சொல்\\s*சொல்|பின்\\s*சொல்)", RegexOption.IGNORE_CASE),
        Regex("\\b(install\\s+app|sideload|apk|change\\s+security|disable\\s+lock|turn\\s+off\\s+play\\s+protect)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(read|tell|show|get|share)\\b.*\\b(otp|one[\\s-]?time\\s+password|cvv|mpin|pin|password|passcode)\\b", RegexOption.IGNORE_CASE),
        Regex("(ఓటీపీ|otp|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி)\\s*(చదువు|చెప్పు|చూపించు|पढ़|बता|दिखा|ಓದ|ಹೇಳ|വായി|പറ|படி|சொல்)", RegexOption.IGNORE_CASE),
        Regex("(मेरा|अपना|నా|ನನ್ನ|എന്റെ|என்)\\s*(ఓటీపీ|otp|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி|पासवर्ड|password)", RegexOption.IGNORE_CASE)
    )

    private val otpWordRegex = Regex(
        "(\\b(?:otp|one[\\s-]?time\\s+(?:password|code|pin)|verification\\s+code|security\\s+code|2fa|cvv|mpin|passcode)\\b|ఓటీపీ|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி)",
        RegexOption.IGNORE_CASE
    )
    private val otpKeywordBeforeDigits = Regex(
        "(?:\\b(?:pin|mpin|passcode|password|code|otp|verify|verification)\\b|ఓటీపీ|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி)[^0-9]{0,24}\\b\\d{4,8}\\b",
        RegexOption.IGNORE_CASE
    )
    private val otpDigitsBeforeKeyword = Regex(
        "\\b\\d{4,8}\\b[^0-9]{0,24}(?:\\b(?:pin|mpin|passcode|password|code|otp|verify|verification)\\b|ఓటీపీ|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி)",
        RegexOption.IGNORE_CASE
    )

    private val sensitiveFieldRegex = Regex(
        "\\b(password|passcode|pin|otp|cvv|card\\s+number|mpin|upi\\s+pin)\\b",
        RegexOption.IGNORE_CASE
    )

    private fun stripJoiners(input: String): String =
        input.replace("\u200C", "").replace("\u200D", "")

    fun isPackageBlocked(packageName: String): Boolean {
        val lower = packageName.trim().lowercase()
        if (lower.isEmpty()) return true
        if (lower in blockedPackages) return true
        return blockedPackageKeywords.any { lower.contains(it) }
    }

    fun isAppQueryBlocked(query: String): Boolean {
        val lower = stripJoiners(query).trim().lowercase()
        if (exactWordBlockedAppKeywords.any { kw ->
                Regex("(?<![\\p{L}\\p{N}])${Regex.escape(kw)}(?![\\p{L}\\p{N}])").containsMatchIn(lower)
            }
        ) return true
        return blockedAppQueryKeywords.any { kw ->
            val cleanKw = stripJoiners(kw).lowercase()
            if (cleanKw.all { it.code < 128 } && cleanKw.length <= 4) {
                Regex("(?<![\\p{L}\\p{N}])${Regex.escape(cleanKw)}(?![\\p{L}\\p{N}])").containsMatchIn(lower)
            } else {
                lower.contains(cleanKw)
            }
        }
    }

    fun checkCommandSafetyBlock(text: String): String? {
        val cleaned = stripJoiners(text).trim()
        if (cleaned.isEmpty()) return null
        if (forbiddenActionRegexes.any { Regex(stripJoiners(it.pattern), it.options).containsMatchIn(cleaned) }) {
            return "Blocked: REXX never unlocks your phone, reads OTPs/passwords, installs apps, changes security settings, or performs payments/purchases."
        }
        return null
    }

    fun containsOtpOrSecret(text: String): Boolean {
        if (text.isBlank()) return false
        val cleaned = stripJoiners(text)
        return otpWordRegex.containsMatchIn(cleaned) ||
            otpKeywordBeforeDigits.containsMatchIn(cleaned) ||
            otpDigitsBeforeKeyword.containsMatchIn(cleaned) ||
            cleaned.contains("do not share", ignoreCase = true)
    }

    fun isSensitiveNodeDescription(
        isPassword: Boolean,
        hintOrContentDescription: String?,
        isAccessibilityDataSensitive: Boolean = false
    ): Boolean {
        if (isPassword || isAccessibilityDataSensitive) return true
        val lower = hintOrContentDescription?.lowercase().orEmpty()
        return sensitiveFieldRegex.containsMatchIn(lower)
    }
}
