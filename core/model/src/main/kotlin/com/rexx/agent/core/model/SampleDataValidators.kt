package com.rexx.agent.core.model

object SampleDataValidators {
    fun isValidRoutine(name: String, triggerPhrase: String, steps: List<RoutineStep>): Boolean =
        name.trim().isNotEmpty() &&
            triggerPhrase.trim().isNotEmpty() &&
            steps.isNotEmpty() &&
            steps.all { it.label.trim().isNotEmpty() && it.commandPreview.trim().isNotEmpty() }

    fun nextPreviewState(current: AssistantState): AssistantState = when (current) {
        AssistantState.IDLE -> AssistantState.LISTENING
        AssistantState.LISTENING -> AssistantState.THINKING
        AssistantState.THINKING -> AssistantState.SPEAKING
        AssistantState.SPEAKING -> AssistantState.SUCCESS
        AssistantState.SUCCESS -> AssistantState.ERROR
        AssistantState.ERROR -> AssistantState.IDLE
    }

    fun filterExamples(
        examples: List<CommandExample>,
        category: CommandCategory?,
        query: String,
        language: AppLanguage
    ): List<CommandExample> {
        val trimmed = query.trim().lowercase()
        return examples.filter { item ->
            val categoryMatch = category == null || item.category == category
            if (!categoryMatch) return@filter false
            if (trimmed.isEmpty()) return@filter true
            val phrase = item.phrases[language].orEmpty().lowercase()
            val enPhrase = item.phrases[AppLanguage.ENGLISH].orEmpty().lowercase()
            item.title.lowercase().contains(trimmed) ||
                phrase.contains(trimmed) ||
                enPhrase.contains(trimmed)
        }
    }
}
