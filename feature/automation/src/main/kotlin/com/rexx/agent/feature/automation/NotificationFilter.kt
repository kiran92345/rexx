package com.rexx.agent.feature.automation

import com.rexx.agent.core.privacy.PrivacyBlocklist

data class RawNotificationInput(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val isOngoing: Boolean = false,
    val isGroupSummary: Boolean = false
)

data class SafeNotificationSummary(
    val appLabel: String,
    val title: String,
    val text: String
)

/**
 * Filters out banking/UPI/authenticator/password-manager notifications, ongoing system
 * noise, and any OTP/PIN/2FA/CVV secret before anything can be read aloud by TTS.
 */
object NotificationFilter {

    fun filterForReadAloud(
        raw: List<RawNotificationInput>,
        maxCount: Int = 5
    ): List<SafeNotificationSummary> {
        return raw
            .asSequence()
            .filter { !it.isOngoing && !it.isGroupSummary }
            .filter { !PrivacyBlocklist.isPackageBlocked(it.packageName) }
            .filter { it.title.isNotBlank() || it.text.isNotBlank() }
            .filter { !PrivacyBlocklist.containsOtpOrSecret("${it.title} ${it.text}") }
            .take(maxCount)
            .map {
                SafeNotificationSummary(
                    appLabel = it.appLabel.ifBlank { it.packageName.substringAfterLast('.') },
                    title = it.title.trim().take(80),
                    text = it.text.trim().take(200)
                )
            }
            .toList()
    }

    fun formatSpokenSummary(items: List<SafeNotificationSummary>): String {
        if (items.isEmpty()) {
            return "You have no readable notifications (sensitive and OTP alerts are filtered out)."
        }
        val lines = items.map { item ->
            buildString {
                append(item.appLabel)
                if (item.title.isNotBlank()) append(", from ").append(item.title)
                if (item.text.isNotBlank()) append(": ").append(item.text)
            }
        }
        return "Here are your latest ${items.size} notifications. " + lines.joinToString(". ")
    }
}
