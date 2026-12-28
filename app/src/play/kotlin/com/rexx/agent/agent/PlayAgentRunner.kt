package com.rexx.agent.agent

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Play Store compliant implementation strictly isolated inside `app/src/play/`.
 * ZERO autonomous screen-reading planner code and ZERO automatic email send logic
 * are compiled into `play` APKs/AABs.
 */
@Singleton
class PlayAgentRunner @Inject constructor() : AgentRunner {

    override val isAutonomousEnabled: Boolean = false
    override val flavorLabel: String = "Play Safe (Deterministic Scripts)"

    private val _stepLogs = MutableStateFlow<List<AgentStepLog>>(emptyList())
    override val stepLogs: StateFlow<List<AgentStepLog>> = _stepLogs.asStateFlow()

    override suspend fun runGoal(goal: String): AgentRunResult {
        return AgentRunResult(
            succeeded = false,
            summary = "This Play build runs fixed user-commanded actions and Android Intents only (no autonomous screen agent)."
        )
    }

    override suspend fun trySendPreparedEmail(subject: String): AgentRunResult {
        return AgentRunResult(
            succeeded = false,
            summary = "Email draft \"$subject\" is open in your mail app. Please tap Send yourself (Play build).",
            requiresUserConfirmation = true
        )
    }

    override fun clearStepLogs() {
        _stepLogs.value = emptyList()
    }

    override fun cancel() = Unit
}
