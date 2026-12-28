package com.rexx.agent.feature.ai

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2GatewayParsersTest {

    @Test
    fun parsesTranscribeAndNormalizesAllSixLanguages() {
        val te = GatewayResponseParsers.parseTranscribeJson(
            """{"text":"YouTube తెరువు","languageTag":"te-IN","provider":"gemini"}"""
        )
        assertNotNull(te)
        assertEquals(AppLanguage.TELUGU, te!!.language)
        assertEquals("gemini", te.provider)

        assertEquals(AppLanguage.HINDI, GatewayResponseParsers.normalizeLanguage("hindi"))
        assertEquals(AppLanguage.KANNADA, GatewayResponseParsers.normalizeLanguage("kn"))
        assertEquals(AppLanguage.MALAYALAM, GatewayResponseParsers.normalizeLanguage("ml-IN"))
        assertEquals(AppLanguage.TAMIL, GatewayResponseParsers.normalizeLanguage("tamil"))
        assertEquals(AppLanguage.ENGLISH, GatewayResponseParsers.normalizeLanguage("en-US"))
    }

    @Test
    fun parsesEmailDraftAndRejectsIncompleteDraft() {
        val ok = GatewayResponseParsers.parseEmailDraftJson(
            """{"subject":"Leave Request","greeting":"Dear Manager,","body":"I need leave tomorrow.","signOff":"Thanks,","provider":"groq"}"""
        )
        assertNotNull(ok)
        assertEquals("Leave Request", ok!!.subject)
        assertEquals("groq", ok.provider)
        assertTrue(ok.toFormattedBody().contains("Dear Manager,"))
        assertNull(GatewayResponseParsers.parseEmailDraftJson("""{"subject":"Only subject"}"""))
    }

    @Test
    fun parsesHealthStatusForBothProviders() {
        val both = GatewayResponseParsers.parseHealthJson(
            """{"ok":true,"providers":{"geminiConfigured":true,"groqFallbackConfigured":true}}"""
        )
        assertTrue(both.reachable)
        assertTrue(both.geminiConfigured && both.groqFallbackConfigured)
        assertTrue(both.summary.contains("Gemini + Groq"))
    }
}
