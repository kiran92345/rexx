package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5RuleParsingTest {

    @Test
    fun parsesProfessionalEmailDraftCommands() {
        val cmd = RuleEngine.parse("Draft a formal email to Priya about leave tomorrow", AppLanguage.ENGLISH)
        assertTrue(cmd is RexxCommand.DraftEmail)
        val draft = cmd as RexxCommand.DraftEmail
        assertEquals("Priya", draft.recipientQuery)
        assertEquals("leave tomorrow", draft.concern)

        val cmd2 = RuleEngine.parse("Write an email about internet outage", AppLanguage.ENGLISH)
        assertTrue(cmd2 is RexxCommand.DraftEmail)
        assertEquals("internet outage", (cmd2 as RexxCommand.DraftEmail).concern)
    }

    @Test
    fun parsesConfirmSendDraft() {
        assertEquals(RexxCommand.ConfirmSendDraft, RuleEngine.parse("send", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.ConfirmSendDraft, RuleEngine.parse("send email", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.ConfirmSendDraft, RuleEngine.parse("పంపు", AppLanguage.TELUGU))
    }

    @Test
    fun parsesInAppSearchCommands() {
        val flipkart = RuleEngine.parse("search wireless earbuds on Flipkart", AppLanguage.ENGLISH)
        assertTrue(flipkart is RexxCommand.InAppSearch)
        assertEquals("Flipkart", (flipkart as RexxCommand.InAppSearch).appQuery)
        assertEquals("wireless earbuds", flipkart.query)

        val swiggy = RuleEngine.parse("find biryani in Swiggy", AppLanguage.ENGLISH)
        assertTrue(swiggy is RexxCommand.InAppSearch)
        assertEquals("Swiggy", (swiggy as RexxCommand.InAppSearch).appQuery)
        assertEquals("biryani", swiggy.query)

        val yt = RuleEngine.parse("search telugu songs on YouTube", AppLanguage.ENGLISH)
        assertTrue(yt is RexxCommand.PlayYouTube)
    }

    @Test
    fun hardBlocksPaymentAndUpiAppsEvenForSearchOrEmail() {
        val blocked = RuleEngine.parse("Open PhonePe and pay 500", AppLanguage.ENGLISH)
        assertTrue(blocked is RexxCommand.Blocked)
    }
}
