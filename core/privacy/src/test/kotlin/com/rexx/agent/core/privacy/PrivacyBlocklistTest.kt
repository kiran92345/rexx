package com.rexx.agent.core.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyBlocklistTest {

    @Test
    fun blocksMajorBankingUpiPasswordAndAuthenticatorPackages() {
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.phonepe.app"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.google.android.apps.nbu.paisa.user"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("net.one97.paytm"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.sbi.lotusintouch"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.x8bit.bitwarden"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.google.android.apps.authenticator2"))
        assertTrue(PrivacyBlocklist.isPackageBlocked("com.android.vending"))
        assertFalse(PrivacyBlocklist.isPackageBlocked("com.google.android.youtube"))
    }

    @Test
    fun blocksForbiddenCommandsAndOtpReading() {
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("Pay 500 on PhonePe"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("Unlock the phone"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("Read my OTP"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("ఓటీపీ చెప్పు"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("Install app from apk"))
        assertNull(PrivacyBlocklist.checkCommandSafetyBlock("Turn on flashlight"))
    }

    @Test
    fun redactsPhoneOtpEmailAndMessageBodyForAi() {
        val redacted = PiiRedactor.redactForAi(
            "Message Ravi +91 98765 43210 on WhatsApp saying I am coming with OTP 482910"
        )
        assertFalse(redacted.contains("98765"))
        assertFalse(redacted.contains("482910"))
        assertFalse(redacted.contains("I am coming"))
        assertTrue(redacted.contains("[PHONE]"))
        assertTrue(redacted.contains("[MESSAGE]"))
        assertEquals(
            "Contact [EMAIL] about alarm",
            PiiRedactor.redactForAi("Contact alice@example.com about alarm")
        )
    }

    @Test
    fun detectsSensitiveNodesAndOtpNotifications() {
        assertTrue(PrivacyBlocklist.isSensitiveNodeDescription(isPassword = true, hintOrContentDescription = null))
        assertTrue(PrivacyBlocklist.isSensitiveNodeDescription(isPassword = false, hintOrContentDescription = "Enter UPI PIN"))
        assertTrue(PrivacyBlocklist.isSensitiveNodeDescription(isPassword = false, hintOrContentDescription = "Name", isAccessibilityDataSensitive = true))
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("Your OTP is 492011. Do not share."))
        assertFalse(PrivacyBlocklist.containsOtpOrSecret("Ravi: Let's meet for coffee at 5 PM"))
    }
}
