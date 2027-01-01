package com.rexx.agent.feature.automation

import com.rexx.agent.core.rules.MessageChannel

sealed interface ScriptDecision {
    data class ClickNode(val nodeId: String, val confirmationMessage: String) : ScriptDecision
    data class Abort(val reason: String) : ScriptDecision
}

/**
 * Hand-written, deterministic send-button scripts (zero AI planning, zero loops).
 * Disabled by default unless FeatureFlags.accessibilityScriptsEnabled == true.
 * If the live screen does not match strictly, aborts politely and asks the user to tap Send.
 */
object DeterministicMessagingScript {

    private val whatsappPackages = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val smsPackages = setOf("com.google.android.apps.messaging")

    fun evaluateSendStep(
        channel: MessageChannel,
        featureFlagEnabled: Boolean,
        foregroundPackage: String,
        nodes: List<UiNodeSnapshot>
    ): ScriptDecision {
        if (!featureFlagEnabled) {
            return ScriptDecision.Abort(
                "Automated Send is disabled by default for Play safety. Please tap Send yourself."
            )
        }
        when (val pkgCheck = PrivacyNodeGuard.checkPackage(foregroundPackage)) {
            is GuardDecision.Blocked -> return ScriptDecision.Abort(pkgCheck.reason)
            GuardDecision.Allowed -> Unit
        }
        val expectedPackages = when (channel) {
            MessageChannel.WHATSAPP -> whatsappPackages
            MessageChannel.SMS -> smsPackages
        }
        if (foregroundPackage !in expectedPackages) {
            return ScriptDecision.Abort("Screen didn't match the expected app. Please tap Send yourself.")
        }
        when (val screenCheck = PrivacyNodeGuard.checkScreenHasNoSensitiveFields(nodes)) {
            is GuardDecision.Blocked -> return ScriptDecision.Abort(screenCheck.reason)
            GuardDecision.Allowed -> Unit
        }

        val matchingSendButtons = when (channel) {
            MessageChannel.WHATSAPP -> nodes.filter { node ->
                node.isClickable && (
                    node.viewIdResourceName == "com.whatsapp:id/send" ||
                        node.viewIdResourceName == "com.whatsapp.w4b:id/send" ||
                        node.contentDescription.equals("Send", ignoreCase = true)
                    )
            }
            MessageChannel.SMS -> {
                val clickable = nodes.filter { it.isClickable }
                clickable.filter { it.viewIdResourceName == "com.google.android.apps.messaging:id/send_message_button_container" }
                    .ifEmpty {
                        clickable.filter { it.viewIdResourceName == "com.google.android.apps.messaging:id/send_message_button_icon" }
                    }
                    .ifEmpty {
                        clickable.filter {
                            it.contentDescription.equals("Send SMS", ignoreCase = true) ||
                                it.contentDescription.equals("Send", ignoreCase = true)
                        }
                    }
            }
        }

        return when (matchingSendButtons.size) {
            1 -> ScriptDecision.ClickNode(
                nodeId = matchingSendButtons.first().id,
                confirmationMessage = "Tapped Send."
            )
            0 -> ScriptDecision.Abort(
                "Screen didn't match (Send button not found). Please tap Send yourself."
            )
            else -> ScriptDecision.Abort(
                "Screen didn't match (multiple Send buttons found). Please tap Send yourself."
            )
        }
    }
}
