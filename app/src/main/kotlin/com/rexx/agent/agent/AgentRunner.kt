package com.rexx.agent.agent

import kotlinx.coroutines.flow.StateFlow

data class AgentStepLog(
    val stepIndex: Int,
    val screenPackage: String,
    val actionDescription: String,
    val succeeded: Boolean
)

data class AgentRunResult(
    val succeeded: Boolean,
    val summary: String,
    val steps: List<AgentStepLog> = emptyList(),
    val requiresUserConfirmation: Boolean = false
)

/**
 * Distribution-flavour boundary:
 * - `personal` binds `PersonalAgentRunner` (full Accessibility planner loop with step cap,
 *   prompt-injection boundary, live step log, and explicit-"send" email sending).
 * - `play` binds `PlayAgentRunner` (deterministic scripts & Intents only; zero autonomous
 *   planner code is compiled into the `play` APK/AAB).
 */
interface AgentRunner {
    val isAutonomousEnabled: Boolean
    val flavorLabel: String
    val stepLogs: StateFlow<List<AgentStepLog>>

    suspend fun runGoal(goal: String): AgentRunResult
    suspend fun trySendPreparedEmail(subject: String): AgentRunResult
    fun clearStepLogs()
    fun cancel()
}
