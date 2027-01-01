package com.rexx.agent.feature.automation

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Opt-in Notification Listener. Reads active notifications ONLY on explicit user
 * command, never stores/uploads notification content, and drops banking/UPI/OTP alerts.
 */
class RexxNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun readSafeActiveNotifications(maxCount: Int = 5): List<SafeNotificationSummary> {
        val raw = try {
            activeNotifications.orEmpty().map { sbn -> sbn.toRawInput() }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return NotificationFilter.filterForReadAloud(raw, maxCount = maxCount)
    }

    private fun StatusBarNotification.toRawInput(): RawNotificationInput {
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val shortText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val lines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            ?.joinToString(" ")
            .orEmpty()
        val combinedBody = listOf(bigText, shortText, lines, subText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val appLabel = try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
        return RawNotificationInput(
            packageName = packageName,
            appLabel = appLabel,
            title = title,
            text = combinedBody,
            isOngoing = isOngoing,
            isGroupSummary = isSummary
        )
    }

    companion object {
        @Volatile
        var instance: RexxNotificationListenerService? = null
            private set
    }
}
