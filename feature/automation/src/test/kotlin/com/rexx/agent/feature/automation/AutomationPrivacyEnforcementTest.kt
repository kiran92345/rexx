package com.rexx.agent.feature.automation

import com.rexx.agent.core.rules.MessageChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationPrivacyEnforcementTest {

    @Test
    fun blocksBankingUpiPasswordManagerAndAuthenticatorNodes() {
        val blockedPkgs = listOf(
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",
            "com.sbi.lotusintouch",
            "com.x8bit.bitwarden",
            "com.google.android.apps.authenticator2"
        )
        blockedPkgs.forEach { pkg ->
            val result = PrivacyNodeGuard.checkNode(UiNodeSnapshot("n1", pkg, text = "Balance"))
            assertTrue("Expected $pkg to be blocked", result is GuardDecision.Blocked)
        }
    }

    @Test
    fun blocksPasswordOtpAndAccessibilityDataSensitiveFields() {
        val pwd = UiNodeSnapshot("n1", "com.example.app", isPassword = true)
        val sensitive = UiNodeSnapshot("n2", "com.example.app", isAccessibilityDataSensitive = true)
        val upiHint = UiNodeSnapshot("n3", "com.example.app", hintText = "Enter UPI PIN")
        assertTrue(PrivacyNodeGuard.checkNode(pwd) is GuardDecision.Blocked)
        assertTrue(PrivacyNodeGuard.checkNode(sensitive) is GuardDecision.Blocked)
        assertTrue(PrivacyNodeGuard.checkNode(upiHint) is GuardDecision.Blocked)
        assertTrue(
            PrivacyNodeGuard.checkNode(UiNodeSnapshot("n4", "com.whatsapp", contentDescription = "Send"))
                is GuardDecision.Allowed
        )
    }

    @Test
    fun whatsappScriptEnforcesFlagStrictScreenMatchAndNoSensitiveNodes() {
        val sendNode = UiNodeSnapshot(
            id = "send1",
            packageName = "com.whatsapp",
            viewIdResourceName = "com.whatsapp:id/send",
            contentDescription = "Send",
            isClickable = true
        )

        // Flag off by default -> always aborts
        assertTrue(
            DeterministicMessagingScript.evaluateSendStep(
                MessageChannel.WHATSAPP, featureFlagEnabled = false, "com.whatsapp", listOf(sendNode)
            ) is ScriptDecision.Abort
        )

        // Flag on + exact verified screen -> clicks exact Send node
        val ok = DeterministicMessagingScript.evaluateSendStep(
            MessageChannel.WHATSAPP, featureFlagEnabled = true, "com.whatsapp", listOf(sendNode)
        )
        assertEquals(ScriptDecision.ClickNode("send1", "Tapped Send."), ok)

        // Wrong foreground app -> aborts
        assertTrue(
            DeterministicMessagingScript.evaluateSendStep(
                MessageChannel.WHATSAPP, featureFlagEnabled = true, "com.phonepe.app", listOf(sendNode)
            ) is ScriptDecision.Abort
        )

        // Password/sensitive node present -> aborts even inside WhatsApp
        val pwd = UiNodeSnapshot("p", "com.whatsapp", isPassword = true)
        assertTrue(
            DeterministicMessagingScript.evaluateSendStep(
                MessageChannel.WHATSAPP, featureFlagEnabled = true, "com.whatsapp", listOf(sendNode, pwd)
            ) is ScriptDecision.Abort
        )

        // Missing Send button (UI changed) -> aborts safely
        assertTrue(
            DeterministicMessagingScript.evaluateSendStep(
                MessageChannel.WHATSAPP, featureFlagEnabled = true, "com.whatsapp", emptyList()
            ) is ScriptDecision.Abort
        )

        // Multiple Send buttons (ambiguous) -> aborts safely
        val send2 = sendNode.copy(id = "send2")
        assertTrue(
            DeterministicMessagingScript.evaluateSendStep(
                MessageChannel.WHATSAPP, featureFlagEnabled = true, "com.whatsapp", listOf(sendNode, send2)
            ) is ScriptDecision.Abort
        )
    }

    @Test
    fun notificationFilterDropsBankingOngoingAndOtpAlerts() {
        val raw = listOf(
            RawNotificationInput("com.phonepe.app", "PhonePe", "Paid ₹500", "Sent to Ravi"),
            RawNotificationInput("com.google.android.apps.messaging", "Messages", "BANK", "Your OTP is 482910. Do not share."),
            RawNotificationInput("com.whatsapp", "WhatsApp", "Ongoing call", "01:12", isOngoing = true),
            RawNotificationInput("com.whatsapp", "WhatsApp", "Ravi", "See you at 6 PM")
        )
        val filtered = NotificationFilter.filterForReadAloud(raw)
        assertEquals(1, filtered.size)
        assertEquals("Ravi", filtered.first().title)
        assertTrue(NotificationFilter.formatSpokenSummary(filtered).contains("See you at 6 PM"))
    }
}
