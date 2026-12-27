package com.rexx.agent.core.privacy

/**
 * Strips phone numbers, OTPs, emails, and message bodies BEFORE any unmatched
 * command text can leave the device toward the Cloudflare Worker / Gemini proxy.
 */
object PiiRedactor {
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val phoneRegex = Regex("(?<!\\w)\\+?\\d[\\d\\s()-]{7,}\\d(?!\\w)")
    private val otpRegex = Regex("(?i)(otp|pin|code|cvv)\\s*(is|:|=)?\\s*\\d{3,8}")
    private val quotedBodyRegex = Regex("\"[^\"]{2,}\"")
    private val sayingBodyRegex = Regex(
        "(?i)\\b(?:saying|that|body|message:)\\s+(.+)$"
    )
    private val teluguMessageBodyRegex = Regex(
        "(.+)\\s+(అని\\s+మెసేజ్|అని\\s+పంపు|అని\\s+చెప్పు)"
    )

    fun redactForAi(rawCommand: String): String {
        var text = rawCommand.trim()
        text = emailRegex.replace(text, "[EMAIL]")
        text = otpRegex.replace(text, "[OTP]")
        text = phoneRegex.replace(text, "[PHONE]")
        text = quotedBodyRegex.replace(text, "\"[MESSAGE]\"")

        val englishMsgMatch = sayingBodyRegex.find(text)
        if (englishMsgMatch != null && (text.contains("whatsapp", ignoreCase = true) ||
                text.contains("sms", ignoreCase = true) ||
                text.contains("message", ignoreCase = true) ||
                text.contains("text", ignoreCase = true))
        ) {
            text = text.replaceRange(englishMsgMatch.groups[1]!!.range, "[MESSAGE]")
        }

        val teMsgMatch = teluguMessageBodyRegex.find(text)
        if (teMsgMatch != null) {
            text = text.replaceRange(teMsgMatch.groups[1]!!.range, "[MESSAGE]")
        }

        return text
    }
}
