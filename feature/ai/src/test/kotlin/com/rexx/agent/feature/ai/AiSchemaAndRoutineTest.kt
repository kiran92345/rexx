package com.rexx.agent.feature.ai

import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.RoutineStep
import com.rexx.agent.core.rules.RexxCommand
import com.rexx.agent.core.rules.SettingsPanelKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSchemaAndRoutineTest {

    @Test
    fun parsesValidClosedSchemaResponses() {
        assertEquals(
            RexxCommand.SetAlarm(7, 15),
            AiCommandSchemaParser.parseStrict("""{"action":"SET_ALARM","hour24":7,"minute":15}""", "wake me")
        )
        assertEquals(
            RexxCommand.OpenPanel(SettingsPanelKind.WIFI),
            AiCommandSchemaParser.parseStrict("""{"action":"OPEN_PANEL","panel":"WIFI"}""", "wifi")
        )
        assertEquals(
            RexxCommand.SetFlashlight(true),
            AiCommandSchemaParser.parseStrict("""{"action":"SET_FLASHLIGHT","enabled":true}""", "light")
        )
        assertEquals(
            RexxCommand.OpenHistory,
            AiCommandSchemaParser.parseStrict("""{"action":"OPEN_HISTORY"}""", "show history")
        )
        assertEquals(
            RexxCommand.ClearHistory,
            AiCommandSchemaParser.parseStrict("""{"action":"CLEAR_HISTORY"}""", "clear history")
        )
        assertEquals(
            RexxCommand.RepeatLastCommand,
            AiCommandSchemaParser.parseStrict("""{"action":"REPEAT_LAST_COMMAND"}""", "repeat last")
        )
    }

    @Test
    fun rejectsUnknownOutOfRangeAndBlockedAppOutputs() {
        assertTrue(
            AiCommandSchemaParser.parseStrict("""{"action":"TAP_COORDINATES","x":100,"y":200}""", "tap")
                is RexxCommand.Unknown
        )
        assertTrue(
            AiCommandSchemaParser.parseStrict("""{"action":"SET_ALARM","hour24":29,"minute":99}""", "alarm")
                is RexxCommand.Unknown
        )
        assertTrue(
            AiCommandSchemaParser.parseStrict("""{"action":"OPEN_APP","target":"PhonePe"}""", "pay")
                is RexxCommand.Blocked
        )
        assertTrue(
            AiCommandSchemaParser.parseStrict("not json", "hello")
                is RexxCommand.Unknown
        )
    }

    @Test
    fun routineMatcherMatchesOnlyEnabledExactTrigger() {
        val routines = listOf(
            Routine(
                id = "r1",
                name = "Morning",
                triggerPhrase = "Good morning Rex",
                language = AppLanguage.ENGLISH,
                steps = listOf(RoutineStep("s1", "Turn off flashlight", "flashlight.off")),
                isEnabled = true
            ),
            Routine(
                id = "r2",
                name = "Disabled",
                triggerPhrase = "Sleep now",
                language = AppLanguage.ENGLISH,
                steps = listOf(RoutineStep("s2", "Mute volume", "mute")),
                isEnabled = false
            )
        )
        assertEquals("r1", RoutineMatcher.findMatchingRoutine("  good morning rex ", routines)?.id)
        assertNull(RoutineMatcher.findMatchingRoutine("Sleep now", routines))
    }
}
