package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QaRegressionTest {

    @Test
    fun negatedCommandsDoNotExecute() {
        assertTrue(RuleEngine.parse("don't turn on flashlight", AppLanguage.ENGLISH) is RexxCommand.Unknown)
        assertTrue(RuleEngine.parse("don't clear my history", AppLanguage.ENGLISH) is RexxCommand.Unknown)
        assertTrue(RuleEngine.parse("don't call ravi", AppLanguage.ENGLISH) is RexxCommand.Unknown)
        assertTrue(RuleEngine.parse("don't send whatsapp to ravi saying hi", AppLanguage.ENGLISH) is RexxCommand.Unknown)
        assertTrue(RuleEngine.parse("don't take a photo", AppLanguage.ENGLISH) is RexxCommand.Unknown)
        assertTrue(RuleEngine.parse("don't mute volume", AppLanguage.ENGLISH) is RexxCommand.Unknown)
    }

    @Test
    fun openGoogleAppsAndBlockedAuthenticatorAreNotHijackedByWebSearch() {
        assertEquals(RexxCommand.OpenApp("google chrome"), RuleEngine.parse("open google chrome", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenApp("google maps"), RuleEngine.parse("open google maps", AppLanguage.ENGLISH))
        assertTrue(RuleEngine.parse("open google authenticator", AppLanguage.ENGLISH) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("open paypal", AppLanguage.ENGLISH) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("open mobikwik", AppLanguage.ENGLISH) is RexxCommand.Blocked)
    }

    @Test
    fun zwnjTeluguAndIndicSafetyBlocksAreEnforced() {
        assertTrue(RuleEngine.parse("ఫోన్ అన్‌లాక్ చేయి", AppLanguage.TELUGU) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("పాస్‌వర్డ్ చెప్పు", AppLanguage.TELUGU) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("फोनपे खोलो", AppLanguage.HINDI) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("मेरा OTP पढ़ो", AppLanguage.HINDI) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("पासवर्ड बताओ", AppLanguage.HINDI) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("पैसे भेजो", AppLanguage.HINDI) is RexxCommand.Blocked)
    }

    @Test
    fun unanchoredCallAndOnSubstringBugsFixed() {
        assertFalse(RuleEngine.parse("where is my phone charger", AppLanguage.ENGLISH) is RexxCommand.CallContact)
        assertFalse(RuleEngine.parse("tell me about the ring of fire", AppLanguage.ENGLISH) is RexxCommand.CallContact)
        assertEquals(RexxCommand.OpenApp("phone"), RuleEngine.parse("open phone app", AppLanguage.ENGLISH))
        assertFalse(RuleEngine.parse("my phone flashlight", AppLanguage.ENGLISH) is RexxCommand.SetFlashlight)
        assertFalse(RuleEngine.parse("play bluetooth song", AppLanguage.ENGLISH) is RexxCommand.OpenPanel)
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("ఫ్లాష్‌లైట్ ఆన్ చేయి", AppLanguage.TELUGU))
    }

    @Test
    fun emailWithDotsAndSpotifyAndRainShoppingWork() {
        val email = RuleEngine.parse("email alice@example.com about leave tomorrow", AppLanguage.ENGLISH)
        assertEquals(RexxCommand.DraftEmail("alice@example.com", "leave tomorrow"), email)
        val drEmail = RuleEngine.parse("draft email to Dr. Ravi about meeting", AppLanguage.ENGLISH)
        assertEquals(RexxCommand.DraftEmail("Dr. Ravi", "meeting"), drEmail)

        assertEquals(
            RexxCommand.InAppSearch("spotify", "shape of you"),
            RuleEngine.parse("play shape of you on spotify", AppLanguage.ENGLISH)
        )
        assertEquals(
            RexxCommand.InAppSearch("flipkart", "rain jacket"),
            RuleEngine.parse("search rain jacket on flipkart", AppLanguage.ENGLISH)
        )
        assertEquals(
            RexxCommand.PlayYouTube("rain songs"),
            RuleEngine.parse("play rain songs on youtube", AppLanguage.ENGLISH)
        )
        assertEquals(
            RexxCommand.GetWeather("Hyderabad"),
            RuleEngine.parse("weather in Hyderabad tomorrow", AppLanguage.ENGLISH)
        )
    }

    @Test
    fun alarmEdgeCasesHandledProperly() {
        assertEquals(RexxCommand.SetAlarm(19, 5), RuleEngine.parse("set alarm for 7:5 pm", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SetAlarm(19, 0), RuleEngine.parse("set a 2nd alarm for 7pm", AppLanguage.ENGLISH))
        assertFalse(RuleEngine.parse("set alarm in 5 minutes", AppLanguage.ENGLISH) is RexxCommand.SetAlarm)
        assertFalse(RuleEngine.parse("cancel my 7am alarm", AppLanguage.ENGLISH) is RexxCommand.SetAlarm)
        assertFalse(RuleEngine.parse("set alarm for 25:00", AppLanguage.ENGLISH) is RexxCommand.SetAlarm)
        assertEquals(RexxCommand.SetAlarm(0, 0), RuleEngine.parse("रात 12 बजे अलार्म", AppLanguage.HINDI))
        assertEquals(RexxCommand.SetAlarm(0, 0), RuleEngine.parse("రాత్రి 12 అలారం", AppLanguage.TELUGU))
    }

    @Test
    fun teluguWhatsAppAndSmsParsingFixed() {
        assertEquals(
            RexxCommand.SendMessage(MessageChannel.WHATSAPP, "Ravi", "హాయ్"),
            RuleEngine.parse("Ravi కి WhatsApp లో హాయ్ అని మెసేజ్ పంపు", AppLanguage.TELUGU)
        )
        assertEquals(
            RexxCommand.SendMessage(MessageChannel.WHATSAPP, "Ravi", "హాయ్"),
            RuleEngine.parse("WhatsApp లో Ravi కి హాయ్ అని మెసేజ్ పంపు", AppLanguage.TELUGU)
        )
        assertEquals(
            RexxCommand.SendMessage(MessageChannel.SMS, "Ravi", "హాయ్"),
            RuleEngine.parse("Ravi కి SMS లో హాయ్ అని మెసేజ్ పంపు", AppLanguage.TELUGU)
        )
    }

    @Test
    fun contactMatcherAvoidsSubstringFalsePositivesAndSupportsMultiWord() {
        assertEquals(
            ContactMatchResult.NotFound,
            ContactMatcher.match("brother", listOf(ContactCandidate("Prasanna", "+919000000001")))
        )
        assertEquals(
            ContactMatchResult.NotFound,
            ContactMatcher.match("ravi", listOf(ContactCandidate("Aravind", "+919000000002")))
        )
        assertEquals(
            ContactMatchResult.Exact(ContactCandidate("Ravi Kiran", "+919000000003")),
            ContactMatcher.match("కిరణ్", listOf(ContactCandidate("Ravi Kiran", "+919000000003")))
        )
    }
}
