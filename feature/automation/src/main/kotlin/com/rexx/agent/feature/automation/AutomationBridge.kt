package com.rexx.agent.feature.automation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.rexx.agent.core.rules.MessageChannel
import com.rexx.agent.core.rules.NavAction
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single facade for checking live special-access state, building Settings intents,
 * and dispatching explicit-command Accessibility / Notification actions.
 */
@Singleton
class AutomationBridge @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(context, RexxAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val expected = ComponentName(context, RexxNotificationListenerService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun buildAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildNotificationAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun performNav(action: NavAction): Result<String> {
        val service = RexxAccessibilityService.instance
            ?: return Result.failure(
                IllegalStateException(
                    "REXX runs in limited mode without Accessibility access. Enable it in Permission Setup after reviewing the disclosure."
                )
            )
        return service.performNavAction(action)
    }

    fun readNotificationsAloud(): Result<String> {
        val service = RexxNotificationListenerService.instance
            ?: return Result.failure(
                IllegalStateException(
                    "Notification Access is off. Opt in from Permission Setup to read non-sensitive notifications aloud."
                )
            )
        val safeItems = service.readSafeActiveNotifications(maxCount = 5)
        return Result.success(NotificationFilter.formatSpokenSummary(safeItems))
    }

    fun tryAutomatedSend(channel: MessageChannel, featureFlagEnabled: Boolean): ScriptDecision {
        val service = RexxAccessibilityService.instance
            ?: return ScriptDecision.Abort("Accessibility helper is off. Please tap Send yourself.")
        return service.executeDeterministicSend(channel, featureFlagEnabled)
    }

    fun readSafeScreenSnapshot(): Result<Pair<String, List<UiNodeSnapshot>>> {
        val service = RexxAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Accessibility helper is off."))
        return service.readSafeScreenSnapshot()
    }

    fun clickNodeByLabel(labelOrDesc: String): Result<String> {
        val service = RexxAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Accessibility helper is off."))
        return service.clickNodeByLabel(labelOrDesc)
    }

    fun setTextInEditableNode(hintOrDesc: String, value: String): Result<String> {
        val service = RexxAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Accessibility helper is off."))
        return service.setTextInEditableNode(hintOrDesc, value)
    }
}
