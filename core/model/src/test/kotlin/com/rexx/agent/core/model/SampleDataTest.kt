package com.rexx.agent.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleDataTest {

    @Test
    fun allSixLanguagesPresentInEveryCommandExample() {
        val allLanguages = AppLanguage.entries.toSet()
        SampleDataSource.commandExamples.forEach { example ->
            assertEquals(
                "Missing language phrase for command ${example.id}",
                allLanguages,
                example.phrases.keys
            )
            example.phrases.values.forEach { phrase ->
                assertTrue("Blank phrase in ${example.id}", phrase.isNotBlank())
            }
        }
    }

    @Test
    fun stateCycleCoversAllSixOrbStates() {
        var state = AssistantState.IDLE
        val visited = mutableSetOf<AssistantState>()
        repeat(AssistantState.entries.size) {
            visited.add(state)
            state = SampleDataValidators.nextPreviewState(state)
        }
        assertEquals(AssistantState.entries.toSet(), visited)
        assertEquals(AssistantState.IDLE, state)
    }

    @Test
    fun routineValidationRejectsBlankFieldsOrEmptySteps() {
        val step = RoutineStep("1", "Torch on", "flashlight.on")
        assertTrue(SampleDataValidators.isValidRoutine("Night", "Night Rex", listOf(step)))
        assertFalse(SampleDataValidators.isValidRoutine("", "Night Rex", listOf(step)))
        assertFalse(SampleDataValidators.isValidRoutine("Night", "  ", listOf(step)))
        assertFalse(SampleDataValidators.isValidRoutine("Night", "Night Rex", emptyList()))
    }

    @Test
    fun filterExamplesMatchesLocalizedTeluguPhrase() {
        val filtered = SampleDataValidators.filterExamples(
            examples = SampleDataSource.commandExamples,
            category = null,
            query = "టార్చ్",
            language = AppLanguage.TELUGU
        )
        assertEquals(1, filtered.size)
        assertEquals("flashlight", filtered.first().id)
    }

    @Test
    fun allRiskyFeatureFlagsDefaultOffForPlaySafety() {
        val flags = FeatureFlags()
        assertFalse(flags.wakeWordEnabled)
        assertFalse(flags.directCallEnabled)
        assertFalse(flags.accessibilityScriptsEnabled)
        assertFalse(flags.broadLauncherQueryEnabled)
    }
}
