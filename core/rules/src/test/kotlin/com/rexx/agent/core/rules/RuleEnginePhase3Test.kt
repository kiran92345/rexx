package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEnginePhase3Test {

    @Test
    fun parsesEnglishCoreCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("Rex stop", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("Open YouTube", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.CallContact("Amma"), RuleEngine.parse("Call Amma", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("Turn on flashlight", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SetFlashlight(false), RuleEngine.parse("torch off", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("Set an alarm for 6:30 AM", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SetTimer(600), RuleEngine.parse("Set a timer for 10 minutes", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenPanel(SettingsPanelKind.WIFI), RuleEngine.parse("Open Wi-Fi panel", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenPanel(SettingsPanelKind.BLUETOOTH), RuleEngine.parse("Open Bluetooth", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.GetWeather("Hyderabad"), RuleEngine.parse("What is the weather in Hyderabad?", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("Take a photo", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.SystemNav(NavAction.SCROLL_DOWN), RuleEngine.parse("scroll down", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.ReadNotifications, RuleEngine.parse("Read my notifications", AppLanguage.ENGLISH))
        assertEquals(
            RexxCommand.SendMessage(MessageChannel.WHATSAPP, "Ravi", "I am reaching in 10 minutes"),
            RuleEngine.parse("Message Ravi on WhatsApp I am reaching in 10 minutes", AppLanguage.ENGLISH)
        )
        assertEquals(
            RexxCommand.PlayYouTube("AR Rahman songs"),
            RuleEngine.parse("Play AR Rahman songs on YouTube", AppLanguage.ENGLISH)
        )
    }

    @Test
    fun parsesTeluguAndCodeMixedCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("రెక్స్ ఆపు", AppLanguage.TELUGU))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("YouTube తెరువు", AppLanguage.TELUGU))
        assertEquals(RexxCommand.CallContact("అమ్మకు"), RuleEngine.parse("అమ్మకు కాల్ చేయి", AppLanguage.TELUGU))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("టార్చ్ ఆన్ చేయి", AppLanguage.TELUGU))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("ఉదయం 6:30 కు అలారం పెట్టు", AppLanguage.TELUGU))
        assertEquals(RexxCommand.SetTimer(300), RuleEngine.parse("5 నిమిషాల టైమర్ పెట్టు", AppLanguage.TELUGU))
        assertEquals(RexxCommand.GetWeather("హైదరాబాద్"), RuleEngine.parse("హైదరాబాద్‌లో వాతావరణం ఎలా ఉంది?", AppLanguage.TELUGU))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("ఫోటో తీయి", AppLanguage.TELUGU))
        assertEquals(RexxCommand.SystemNav(NavAction.HOME), RuleEngine.parse("హోమ్‌కి వెళ్లు", AppLanguage.TELUGU))
        assertTrue(RuleEngine.parse("ఫోన్‌పే ఓపెన్ చేయి", AppLanguage.TELUGU) is RexxCommand.Blocked)
    }

    @Test
    fun contactMatcherHandlesCrossScriptAndAmbiguity() {
        val contacts = listOf(
            ContactCandidate("Amma", "+919000000001"),
            ContactCandidate("Ravi Kumar", "+919000000002"),
            ContactCandidate("Ravi Reddy", "+919000000003")
        )

        val exact = ContactMatcher.match("అమ్మకు", contacts)
        assertTrue(exact is ContactMatchResult.Exact)
        assertEquals("Amma", (exact as ContactMatchResult.Exact).candidate.displayName)

        val ambiguous = ContactMatcher.match("రవికి", contacts)
        assertTrue(ambiguous is ContactMatchResult.Ambiguous)
        assertEquals(2, (ambiguous as ContactMatchResult.Ambiguous).candidates.size)

        assertEquals(ContactMatchResult.NotFound, ContactMatcher.match("ZzzUnknown", contacts))
    }

    @Test
    fun blockedAppCannotBypassRuleEngine() {
        assertTrue(RuleEngine.parse("Open PhonePe", AppLanguage.ENGLISH) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("Open Bitwarden", AppLanguage.ENGLISH) is RexxCommand.Blocked)
    }
}
