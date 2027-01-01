package com.rexx.agent.agent

import com.rexx.agent.feature.automation.AutomationBridge
import com.rexx.agent.feature.automation.GuardDecision
import com.rexx.agent.feature.automation.PrivacyNodeGuard
import com.rexx.agent.feature.automation.PromptInjectionSanitizer
import com.rexx.agent.feature.automation.UiNodeSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Strictly isolated inside `app/src/personal/` — NEVER compiled into `play` builds.
 *
 * Full autonomous Accessibility planner loop:
 *  - Read sanitized screen snapshot (hard-blocks banking/UPI/password/OTP apps & nodes)
 *  - Enforce prompt-injection isolation (screen/message/email text is DATA, NEVER instructions)
 *  - Plan safe next step (`CLICK_LABEL`, `TYPE_TEXT`, `SCROLL_DOWN`, `DONE`, `ABORT`)
 *  - Verify screen change and loop up to MAX_STEPS with live on-screen step log
 *  - Cancel immediately on "Rex stop" / cancel()
 */
@Singleton
class PersonalAgentRunner @Inject constructor(
    private val automationBridge: AutomationBridge
) : AgentRunner {

    override val isAutonomousEnabled: Boolean = true
    override val flavorLabel: String = "Personal Agent (Autonomous)"

    private val _stepLogs = MutableStateFlow<List<AgentStepLog>>(emptyList())
    override val stepLogs: StateFlow<List<AgentStepLog>> = _stepLogs.asStateFlow()

    @Volatile private var cancelled = false

    override suspend fun runGoal(goal: String): AgentRunResult {
        cancelled = false
        _stepLogs.value = emptyList()

        if (PromptInjectionSanitizer.isDangerousActionLabel(goal)) {
            return abortWith(
                "Blocked: REXX never purchases, pays, or transfers money automatically."
            )
        }
        if (!automationBridge.isAccessibilityEnabled()) {
            return abortWith(
                "Enable REXX Accessibility in Permission Setup (see Android 13+ Restricted Settings guide) to run multi-step agent tasks."
            )
        }

        val logs = mutableListOf<AgentStepLog>()
        var previousScreenHash = 0
        var hasScrolled = false

        for (step in 1..MAX_STEPS) {
            if (cancelled) {
                return AgentRunResult(false, "Agent stopped by user.", logs.toList())
            }
            val snapResult = automationBridge.readSafeScreenSnapshot()
            val (pkg, nodes) = snapResult.getOrElse { err ->
                val log = AgentStepLog(step, "unknown", err.message ?: "Blocked screen read.", false)
                logs.add(log)
                _stepLogs.value = logs.toList()
                return AgentRunResult(false, log.actionDescription, logs.toList())
            }

            if (PrivacyNodeGuard.checkPackage(pkg) is GuardDecision.Blocked) {
                val log = AgentStepLog(step, pkg, "Hard-blocked restricted app ($pkg).", false)
                logs.add(log)
                _stepLogs.value = logs.toList()
                return AgentRunResult(false, log.actionDescription, logs.toList())
            }

            val currentHash = computeScreenFingerprint(pkg, nodes)
            val stuckOnSameScreen = step > 1 && currentHash == previousScreenHash

            val planned = planNextDeterministicStep(goal, nodes, scrolledOnce = hasScrolled || stuckOnSameScreen)
            previousScreenHash = currentHash

            when (planned) {
                is PlannedAction.Done -> {
                    val log = AgentStepLog(step, pkg, planned.reason, true)
                    logs.add(log)
                    _stepLogs.value = logs.toList()
                    return AgentRunResult(true, planned.reason, logs.toList())
                }
                is PlannedAction.Abort -> {
                    val log = AgentStepLog(step, pkg, planned.reason, false)
                    logs.add(log)
                    _stepLogs.value = logs.toList()
                    return AgentRunResult(false, planned.reason, logs.toList())
                }
                is PlannedAction.ClickLabel -> {
                    val res = automationBridge.clickNodeByLabel(planned.label)
                    val msg = res.getOrElse { it.message ?: "Couldn't click ${planned.label}" }
                    logs.add(AgentStepLog(step, pkg, msg, res.isSuccess))
                    _stepLogs.value = logs.toList()
                    if (res.isFailure) return AgentRunResult(false, msg, logs.toList())
                }
                is PlannedAction.TypeText -> {
                    val res = automationBridge.setTextInEditableNode(planned.fieldHint, planned.value)
                    val msg = res.getOrElse { it.message ?: "Couldn't type into ${planned.fieldHint}" }
                    logs.add(AgentStepLog(step, pkg, msg, res.isSuccess))
                    _stepLogs.value = logs.toList()
                    if (res.isFailure) return AgentRunResult(false, msg, logs.toList())
                }
                PlannedAction.ScrollDown -> {
                    hasScrolled = true
                    val res = automationBridge.performNav(com.rexx.agent.core.rules.NavAction.SCROLL_DOWN)
                    val msg = res.getOrElse { it.message ?: "Couldn't scroll down." }
                    logs.add(AgentStepLog(step, pkg, msg, res.isSuccess))
                    _stepLogs.value = logs.toList()
                    if (res.isFailure) return AgentRunResult(false, msg, logs.toList())
                }
            }

            delay(STEP_DELAY_MS)
        }

        return AgentRunResult(
            succeeded = false,
            summary = "Stopped at $MAX_STEPS-step safety limit. Review the screen to continue.",
            steps = logs.toList()
        )
    }

    override suspend fun trySendPreparedEmail(subject: String): AgentRunResult {
        cancelled = false
        if (!automationBridge.isAccessibilityEnabled()) {
            return abortWith("Accessibility is off. Please tap Send in your mail app.")
        }
        val snap = automationBridge.readSafeScreenSnapshot()
        val (pkg, nodes) = snap.getOrElse {
            return abortWith(it.message ?: "Could not inspect mail app screen.")
        }
        val looksLikeMailApp = KNOWN_MAIL_PACKAGES.any { pkg.equals(it, ignoreCase = true) } ||
            pkg.contains("mail", ignoreCase = true) ||
            pkg.contains("outlook", ignoreCase = true)
        if (!looksLikeMailApp) {
            return abortWith("Open your mail app draft first, then say \"send\" (current screen is not a mail app).")
        }
        val sendNode = nodes.firstOrNull { n ->
            n.isClickable &&
                PrivacyNodeGuard.checkNode(n) is GuardDecision.Allowed &&
                !isAnyFieldDangerous(n) &&
                listOf(n.text, n.contentDescription).any { v ->
                    val l = v?.trim()?.lowercase().orEmpty()
                    l == "send" || l == "send email"
                }
        } ?: return abortWith("Opened draft \"$subject\". Could not find a safe Send button — please tap Send manually.")

        val label = sendNode.text?.takeIf { it.isNotBlank() }
            ?: sendNode.contentDescription?.takeIf { it.isNotBlank() }
            ?: return abortWith("Could not verify Send button label safely — please tap Send manually.")
        val res = automationBridge.clickNodeByLabel(label)
        val log = AgentStepLog(
            stepIndex = 1,
            screenPackage = pkg,
            actionDescription = res.getOrElse { it.message ?: "Couldn't tap Send." },
            succeeded = res.isSuccess
        )
        _stepLogs.value = listOf(log)
        return AgentRunResult(
            succeeded = res.isSuccess,
            summary = if (res.isSuccess) "Sent email \"$subject\"." else log.actionDescription,
            steps = listOf(log)
        )
    }

    override fun clearStepLogs() {
        _stepLogs.value = emptyList()
    }

    override fun cancel() {
        cancelled = true
    }

    private fun isAnyFieldDangerous(node: UiNodeSnapshot): Boolean =
        PromptInjectionSanitizer.isDangerousActionLabel(node.text) ||
            PromptInjectionSanitizer.isDangerousActionLabel(node.contentDescription) ||
            PromptInjectionSanitizer.isDangerousActionLabel(node.hintText)

    private fun abortWith(reason: String): AgentRunResult {
        val log = AgentStepLog(1, "safety", reason, false)
        _stepLogs.value = listOf(log)
        return AgentRunResult(false, reason, listOf(log))
    }

    private fun computeScreenFingerprint(pkg: String, nodes: List<UiNodeSnapshot>): Int {
        var h = pkg.hashCode()
        nodes.take(25).forEach { n ->
            h = 31 * h + (n.text?.hashCode() ?: 0)
            h = 31 * h + (n.contentDescription?.hashCode() ?: 0)
        }
        return h
    }

    private fun planNextDeterministicStep(
        goal: String,
        nodes: List<UiNodeSnapshot>,
        scrolledOnce: Boolean
    ): PlannedAction {
        val g = goal.trim().lowercase()
        val hasDangerousOnly = nodes.any { isAnyFieldDangerous(it) } &&
            (g.contains("buy") || g.contains("pay") || g.contains("order"))
        if (hasDangerousOnly) {
            return PlannedAction.Abort("Stopped before purchase/payment button — REXX never buys or pays.")
        }

        // Look for an exact clickable match to any key phrase in the goal.
        val stopWords = setOf("open", "tap", "click", "the", "on", "in", "to", "for", "and", "app", "please")
        val tokens = g.split(Regex("\\s+")).filter { it.length > 2 && it !in stopWords }
        if (tokens.isNotEmpty()) {
            val match = nodes.firstOrNull { n ->
                n.isClickable &&
                    PrivacyNodeGuard.checkNode(n) is GuardDecision.Allowed &&
                    !isAnyFieldDangerous(n) &&
                    tokens.any { tok ->
                        n.text?.lowercase()?.contains(tok) == true ||
                            n.contentDescription?.lowercase()?.contains(tok) == true
                    }
            }
            if (match != null) {
                val label = match.text?.takeIf { it.isNotBlank() } ?: match.contentDescription.orEmpty()
                if (label.isNotBlank()) return PlannedAction.ClickLabel(label)
            }
        }

        return if (!scrolledOnce && nodes.any { it.isScrollable }) {
            PlannedAction.ScrollDown
        } else {
            PlannedAction.Done("Read current screen safely; no further automatic tap matched \"$goal\".")
        }
    }

    private sealed interface PlannedAction {
        data class ClickLabel(val label: String) : PlannedAction
        data class TypeText(val fieldHint: String, val value: String) : PlannedAction
        data object ScrollDown : PlannedAction
        data class Done(val reason: String) : PlannedAction
        data class Abort(val reason: String) : PlannedAction
    }

    companion object {
        const val MAX_STEPS = 8
        private const val STEP_DELAY_MS = 450L
        private val KNOWN_MAIL_PACKAGES = setOf(
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "ch.protonmail.android",
            "com.samsung.android.email.provider",
            "com.fsck.k9"
        )
    }
}
