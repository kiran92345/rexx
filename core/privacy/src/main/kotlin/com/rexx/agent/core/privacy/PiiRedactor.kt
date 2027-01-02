package com.rexx.agent.core.privacy

/**
 * Strips phone numbers, OTPs, emails, and message bodies BEFORE any unmatched
 * command text can leave the device toward the Cloudflare Worker / Gemini proxy.
 */
object PiiRedactor {
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val phoneRegex = Regex("(?<!\\w)\\+?\\d[\\d\\s()-]{7,}\\d(?!\\w)")
    private val otpForwardRegex = Regex(
        "(?i)(?:\\b(?:otp|mpin|pin|passcode|code|cvv)\\b|ఓటీపీ|ओटीपी|ಒಟಿಪಿ|ഒടിപി|ஓடிபி)\\s*(?:is|:|=)?\\s*(?:\\d{3,4}\\s\\d{3,4}|\\d{3,8})"
    )
    private val otpBackwardRegex = Regex(
        "(?i)\\b(?:\\d{3,4}\\s\\d{3,4}|\\d{3,8})\\s+(?:is\\s+(?:my|the)\\s+)?(?:otp|mpin|pin|passcode|code|cvv)\\b"
    )
    private val quotedBodyRegex = Regex("\"[^\"]{2,}\"")
    private val sayingBodyRegex = Regex(
        "(?i)\\b(?:saying|that|body|message:)\\s+(.+)$"
    )
    private val englishDirectMsgRegex = Regex(
        "(?i)\\b(?:whatsapp|sms|text|dm|message)\\s+(?:to\\s+)?[\\p{L}\\p{M}\\p{N}]+(?:\\s+on\\s+(?:whatsapp|sms))?\\s*[:\\-]\\s*(.+)$"
    )
    private val teluguMessageBodyRegex = Regex(
        "(?i)(?:whatsapp[‌లో\\s]*|వాట్సాప్[‌లో\\s]*|sms[\\sలో]*|ఎస్ఎంఎస్[\\sలో]*)\\s+(.+?)\\s+(అని\\s+మెసేజ్|అని\\s+పంపు|అని\\s+చెప్పు)"
    )

    fun redactForAi(rawCommand: String): String {
        var text = rawCommand.replace("\u200C", "").replace("\u200D", "").trim()
        text = emailRegex.replace(text, "[EMAIL]")
        text = otpForwardRegex.replace(text, "[OTP]")
        text = otpBackwardRegex.replace(text, "[OTP]")
        text = phoneRegex.replace(text, "[PHONE]")
        text = quotedBodyRegex.replace(text, "\"[MESSAGE]\"")

        val englishMsgMatch = sayingBodyRegex.find(text)
        if (englishMsgMatch != null && (text.contains("whatsapp", ignoreCase = true) ||
                text.contains("sms", ignoreCase = true) ||
                text.contains("message", ignoreCase = true) ||
                text.contains("text", ignoreCase = true))
        ) {
            text = text.replaceRange(englishMsgMatch.groups[1]!!.range, "[MESSAGE]")
        } else {
            englishDirectMsgRegex.find(text)?.let { m ->
                text = text.replaceRange(m.groups[1]!!.range, "[MESSAGE]")
            }
        }

        teluguMessageBodyRegex.find(text)?.let { m ->
            text = text.replaceRange(m.groups[1]!!.range, "[MESSAGE]")
        }

        return text
    }
}
