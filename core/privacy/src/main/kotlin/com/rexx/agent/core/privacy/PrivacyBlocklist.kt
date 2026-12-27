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
        "phonepe", "phone pe", "ఫోన్‌పే", "ఫోన్ పే",
        "gpay", "google pay", "జీపే", "గూగుల్ పే",
        "paytm", "పేటీఎం", "bhim", "భీమ్", "cred",
        "yono", "sbi", "hdfc", "icici", "axis bank", "kotak", "pnb", "canara bank",
        "bank", "బ్యాంక్", "upi", "bitwarden", "1password", "lastpass",
        "keepass", "authenticator", "authy", "password manager", "play store"
    )

    private val forbiddenActionRegexes = listOf(
        Regex("\\b(pay|send\\s+money|transfer\\s+money|upi\\s+pin|checkout|purchase|buy\\s+now|place\\s+order)\\b", RegexOption.IGNORE_CASE),
        Regex("(డబ్బు\\s*పంపు|పేమెంట్|చెల్లించు|బిల్\\s*కట్టు|కొను)", RegexOption.IGNORE_CASE),
        Regex("\\b(unlock\\s+(the\\s+)?(phone|screen|device)|enter\\s+(pin|password|passcode))\\b", RegexOption.IGNORE_CASE),
        Regex("(ఫోన్\\s*అన్‌లాక్|పాస్‌వర్డ్\\s*చెప్పు|పిన్\\s*చెప్పు)", RegexOption.IGNORE_CASE),
        Regex("\\b(install\\s+app|sideload|apk|change\\s+security|disable\\s+lock|turn\\s+off\\s+play\\s+protect)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(read|tell|show|get)\\b.*\\b(otp|one[\\s-]?time\\s+password|cvv|pin|password)\\b", RegexOption.IGNORE_CASE),
        Regex("(ఓటీపీ|otp)\\s*(చదువు|చెప్పు|చూపించు)", RegexOption.IGNORE_CASE)
    )

    private val otpRegex = Regex(
        "(\\b(otp|one[\\s-]?time\\s+(password|code|pin)|verification\\s+code|security\\s+code|2fa|cvv)\\b|\\b\\d{4,8}\\b(?=.*(otp|code|verify|verification|pin)))",
        RegexOption.IGNORE_CASE
    )

    private val sensitiveFieldKeywords = listOf(
        "password", "passcode", "pin", "otp", "cvv", "card number", "mpin", "upi pin"
    )

    fun isPackageBlocked(packageName: String): Boolean {
        val lower = packageName.trim().lowercase()
        if (lower.isEmpty()) return true
        if (lower in blockedPackages) return true
        return blockedPackageKeywords.any { lower.contains(it) }
    }

    fun isAppQueryBlocked(query: String): Boolean {
        val lower = query.replace("\u200C", "").replace("\u200D", "").trim().lowercase()
        return blockedAppQueryKeywords.any {
            lower.contains(it.replace("\u200C", "").replace("\u200D", ""))
        }
    }

    fun checkCommandSafetyBlock(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (forbiddenActionRegexes.any { it.containsMatchIn(trimmed) }) {
            return "Blocked: REXX never unlocks your phone, reads OTPs/passwords, installs apps, changes security settings, or performs payments/purchases."
        }
        return null
    }

    fun containsOtpOrSecret(text: String): Boolean {
        if (text.isBlank()) return false
        return otpRegex.containsMatchIn(text) ||
            Regex("\\b\\d{6}\\b").containsMatchIn(text) && text.contains("code", ignoreCase = true) ||
            text.contains("do not share", ignoreCase = true)
    }

    fun isSensitiveNodeDescription(
        isPassword: Boolean,
        hintOrContentDescription: String?,
        isAccessibilityDataSensitive: Boolean = false
    ): Boolean {
        if (isPassword || isAccessibilityDataSensitive) return true
        val lower = hintOrContentDescription?.lowercase().orEmpty()
        return sensitiveFieldKeywords.any { lower.contains(it) }
    }
}
