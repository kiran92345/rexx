package com.rexx.agent.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QaPrivacyRegressionTest {

    @Test
    fun zwnjAndIndicSafetyBlocksWork() {
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("ఫోన్ అన్లాక్ చేయి"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("ఫోన్ అన్‌లాక్ చేయి"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("పాస్వర్డ్ చెప్పు"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("పాస్‌వర్డ్ చెప్పు"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("unlock my phone"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("मेरा OTP पढ़ो"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("पासवर्ड बताओ"))
        assertNotNull(PrivacyBlocklist.checkCommandSafetyBlock("पैसे भेजो"))
    }

    @Test
    fun otpAndPinDetectionCoversBidirectionalAndIndic() {
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("Your PIN is 4829"))
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("Your MPIN is 1234"))
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("Your passcode is 123456"))
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("మీ ఓటీపీ 482910"))
        assertTrue(PrivacyBlocklist.containsOtpOrSecret("आपका ओटीपी 482910 है"))
        assertFalse(PrivacyBlocklist.containsOtpOrSecret("Your order 12345 is at the pincode"))
    }

    @Test
    fun reducesFalsePositivesForBenignWords() {
        assertFalse(PrivacyBlocklist.isAppQueryBlocked("incredible"))
        assertFalse(PrivacyBlocklist.isAppQueryBlocked("cupid"))
        assertFalse(PrivacyBlocklist.isSensitiveNodeDescription(false, "Shipping address"))
        assertFalse(PrivacyBlocklist.isSensitiveNodeDescription(false, "Shopping cart"))
        assertNull(PrivacyBlocklist.checkCommandSafetyBlock("draft email about pay slip"))
        assertNull(PrivacyBlocklist.checkCommandSafetyBlock("search hotel checkout time"))
    }

    @Test
    fun piiRedactorFixesSpacedReversedIndicAndTeluguBody() {
        val r1 = PiiRedactor.redactForAi("482910 is my OTP")
        assertFalse(r1.contains("482910"))
        assertTrue(r1.contains("[OTP]"))

        val r2 = PiiRedactor.redactForAi("OTP is 482 910")
        assertFalse(r2.contains("482"))
        assertFalse(r2.contains("910"))

        val r3 = PiiRedactor.redactForAi("barcode 123456")
        assertTrue(r3.contains("barcode"))

        val r4 = PiiRedactor.redactForAi("ओटीपी 482910")
        assertFalse(r4.contains("482910"))

        val r5 = PiiRedactor.redactForAi("రవికి WhatsApp లో నేను వస్తున్నాను అని మెసేజ్ పంపు")
        assertTrue(r5.contains("రవికి"))
        assertFalse(r5.contains("నేను వస్తున్నాను"))
        assertTrue(r5.contains("[MESSAGE]"))
    }
}
