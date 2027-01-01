package com.rexx.agent.core.data

import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.RoutineStep
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashPiiSanitizerTest {

    @Test
    fun dropsDisallowedCommandAndPersonalKeys() {
        val raw = mapOf(
            "module" to "auth",
            "error_code" to "email_signin",
            "transcript" to "Call Ravi 9876543210",
            "email" to "user@example.com",
            "message_body" to "OTP is 123456"
        )
        val sanitized = CrashPiiSanitizer.sanitizeKeyValues(raw)
        assertEquals(setOf("module", "error_code"), sanitized.keys)
        assertFalse(sanitized.containsKey("transcript"))
        assertFalse(sanitized.containsKey("email"))
        assertFalse(sanitized.containsKey("message_body"))
    }

    @Test
    fun redactsEmailsPhonesAndTruncatesLongMessages() {
        val message = "Failed for user.name@gmail.com calling +1 (415) 555-0199 Bearer eyJhbGciOiJIUzI1NiJ9.abc " + "x".repeat(120)
        val clean = CrashPiiSanitizer.sanitizeMessage(message)
        assertFalse(clean.contains("user.name@gmail.com"))
        assertFalse(clean.contains("555-0199"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertTrue(clean.contains("[EMAIL]"))
        assertTrue(clean.contains("[PHONE]"))
        assertTrue(clean.length <= 64)
    }

    @Test
    fun roomEntityRoundTripsPreserveTeluguAndSteps() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val routine = Routine(
            id = "r_te",
            name = "ఉదయం",
            triggerPhrase = "శుభోదయం రెక్స్",
            language = AppLanguage.TELUGU,
            steps = listOf(RoutineStep("s1", "టార్చ్ ఆఫ్ చేయి", "flashlight.off"))
        )
        assertEquals(routine, routine.toEntity(json).toModel(json))

        val history = HistoryItem(
            id = "h1",
            transcript = "YouTube తెరువు",
            reply = "Opening YouTube.",
            language = AppLanguage.TELUGU,
            source = CommandSource.RULE_ENGINE,
            timestampLabel = "10:00 AM",
            succeeded = true,
            timestampEpochMs = 1234L
        )
        assertEquals(history, history.toEntity(1234L).toModel())
    }
}
