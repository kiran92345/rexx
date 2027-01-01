package com.rexx.agent.feature.automation

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.rexx.agent.core.rules.MessageChannel
import com.rexx.agent.core.rules.NavAction

/**
 * Play-compliant Accessibility service (isAccessibilityTool="false"):
 * - Never acts in the background or autonomously.
 * - Executes strictly on explicit user command via AutomationBridge.
 * - Hard-blocks banking, UPI, payment, password manager, authenticator apps,
 *   and password/OTP/accessibilityDataSensitive nodes before any read or action.
 */
class RexxAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately passive: we never autonomously react to window events.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun performNavAction(action: NavAction): Result<String> {
        return when (action) {
            NavAction.HOME -> performGlobal(GLOBAL_ACTION_HOME, "Going home.")
            NavAction.BACK -> performGlobal(GLOBAL_ACTION_BACK, "Going back.")
            NavAction.RECENTS -> performGlobal(GLOBAL_ACTION_RECENTS, "Opening recent apps.")
            NavAction.NOTIFICATIONS -> performGlobal(GLOBAL_ACTION_NOTIFICATIONS, "Opening notifications.")
            NavAction.SCROLL_DOWN -> performSafeScroll(forward = true)
            NavAction.SCROLL_UP -> performSafeScroll(forward = false)
        }
    }

    fun executeDeterministicSend(
        channel: MessageChannel,
        featureFlagEnabled: Boolean
    ): ScriptDecision {
        val root = rootInActiveWindow
            ?: return ScriptDecision.Abort("No active screen found. Please tap Send yourself.")
        val fgPkg = root.packageName?.toString().orEmpty()
        val pkgCheck = PrivacyNodeGuard.checkPackage(fgPkg)
        if (pkgCheck is GuardDecision.Blocked) {
            return ScriptDecision.Abort(pkgCheck.reason)
        }
        val nodesById = mutableMapOf<String, AccessibilityNodeInfo>()
        val snapshots = mutableListOf<UiNodeSnapshot>()
        collectSnapshots(root, fgPkg, nodesById, snapshots, depth = 0)

        return when (val decision = DeterministicMessagingScript.evaluateSendStep(
            channel = channel,
            featureFlagEnabled = featureFlagEnabled,
            foregroundPackage = fgPkg,
            nodes = snapshots
        )) {
            is ScriptDecision.ClickNode -> {
                val target = nodesById[decision.nodeId]
                val ok = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if (ok) decision
                else ScriptDecision.Abort("Couldn't tap Send safely. Please tap Send yourself.")
            }
            is ScriptDecision.Abort -> decision
        }
    }

    /**
     * Reads a sanitized snapshot of the active window strictly guarded by [PrivacyNodeGuard].
     * Never exposes password or accessibilityDataSensitive field text.
     */
    fun readSafeScreenSnapshot(): Result<Pair<String, List<UiNodeSnapshot>>> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen available."))
        val fgPkg = root.packageName?.toString().orEmpty()
        val pkgCheck = PrivacyNodeGuard.checkPackage(fgPkg)
        if (pkgCheck is GuardDecision.Blocked) {
            return Result.failure(SecurityException(pkgCheck.reason))
        }
        val nodesById = mutableMapOf<String, AccessibilityNodeInfo>()
        val snapshots = mutableListOf<UiNodeSnapshot>()
        collectSnapshots(root, fgPkg, nodesById, snapshots, depth = 0)
        return Result.success(fgPkg to snapshots)
    }

    /**
     * Clicks a node matching [labelOrDesc] on the active window ONLY after checking
     * [PrivacyNodeGuard] and [PromptInjectionSanitizer.isDangerousActionLabel].
     */
    fun clickNodeByLabel(labelOrDesc: String): Result<String> {
        val needle = labelOrDesc.trim().lowercase()
        if (needle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Target label cannot be empty."))
        }
        if (PromptInjectionSanitizer.isDangerousActionLabel(labelOrDesc)) {
            return Result.failure(SecurityException("Blocked: REXX never clicks payment, buy, or purchase buttons."))
        }
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen available."))
        val fgPkg = root.packageName?.toString().orEmpty()
        val pkgCheck = PrivacyNodeGuard.checkPackage(fgPkg)
        if (pkgCheck is GuardDecision.Blocked) {
            return Result.failure(SecurityException(pkgCheck.reason))
        }
        val nodesById = mutableMapOf<String, AccessibilityNodeInfo>()
        val snapshots = mutableListOf<UiNodeSnapshot>()
        collectSnapshots(root, fgPkg, nodesById, snapshots, depth = 0)
        val match = snapshots.firstOrNull { snap ->
            snap.isClickable &&
                PrivacyNodeGuard.checkNode(snap) is GuardDecision.Allowed &&
                !PromptInjectionSanitizer.isDangerousActionLabel(snap.text) &&
                !PromptInjectionSanitizer.isDangerousActionLabel(snap.contentDescription) &&
                !PromptInjectionSanitizer.isDangerousActionLabel(snap.hintText) &&
                (snap.text?.lowercase()?.contains(needle) == true ||
                    snap.contentDescription?.lowercase()?.contains(needle) == true)
        } ?: return Result.failure(IllegalStateException("Couldn't find \"$labelOrDesc\" on screen."))
        val target = nodesById[match.id]
            ?: return Result.failure(IllegalStateException("Target node is no longer available."))
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val label = match.text?.takeIf { it.isNotBlank() } ?: match.contentDescription?.takeIf { it.isNotBlank() } ?: labelOrDesc
        return if (ok) Result.success("Tapped \"$label\".")
        else Result.failure(IllegalStateException("Screen declined the tap action."))
    }

    /**
     * Sets text inside an allowed editable node (never password/OTP/sensitive fields).
     */
    fun setTextInEditableNode(hintOrDesc: String, value: String): Result<String> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen available."))
        val fgPkg = root.packageName?.toString().orEmpty()
        val pkgCheck = PrivacyNodeGuard.checkPackage(fgPkg)
        if (pkgCheck is GuardDecision.Blocked) {
            return Result.failure(SecurityException(pkgCheck.reason))
        }
        val nodesById = mutableMapOf<String, AccessibilityNodeInfo>()
        val snapshots = mutableListOf<UiNodeSnapshot>()
        collectSnapshots(root, fgPkg, nodesById, snapshots, depth = 0)
        val needle = hintOrDesc.trim().lowercase()
        val match = snapshots.firstOrNull { snap ->
            snap.isEditable &&
                PrivacyNodeGuard.checkNode(snap) is GuardDecision.Allowed &&
                (snap.hintText?.lowercase()?.contains(needle) == true ||
                    snap.contentDescription?.lowercase()?.contains(needle) == true ||
                    snap.text?.lowercase()?.contains(needle) == true)
        } ?: return Result.failure(IllegalStateException("Couldn't find input field \"$hintOrDesc\"."))
        val target = nodesById[match.id]
            ?: return Result.failure(IllegalStateException("Input field is no longer available."))
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) Result.success("Entered text into \"$hintOrDesc\".")
        else Result.failure(IllegalStateException("Couldn't enter text in that field."))
    }

    private fun performGlobal(globalAction: Int, spokenOk: String): Result<String> {
        val ok = performGlobalAction(globalAction)
        return if (ok) Result.success(spokenOk)
        else Result.failure(IllegalStateException("System declined that navigation action."))
    }

    private fun performSafeScroll(forward: Boolean): Result<String> {
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active screen to scroll."))
        val fgPkg = root.packageName?.toString().orEmpty()
        val pkgGuard = PrivacyNodeGuard.checkPackage(fgPkg)
        if (pkgGuard is GuardDecision.Blocked) {
            return Result.failure(SecurityException(pkgGuard.reason))
        }
        val scrollable = findFirstScrollable(root, depth = 0)
            ?: return Result.failure(IllegalStateException("This screen cannot be scrolled."))
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return if (scrollable.performAction(action)) {
            Result.success(if (forward) "Scrolled down." else "Scrolled up.")
        } else {
            Result.failure(IllegalStateException("Reached the end of the screen."))
        }
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            val found = findFirstScrollable(child, depth + 1)
            if (found != null) return found
            if (child != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }
        return null
    }

    private fun collectSnapshots(
        node: AccessibilityNodeInfo?,
        fallbackPkg: String,
        nodesById: MutableMap<String, AccessibilityNodeInfo>,
        out: MutableList<UiNodeSnapshot>,
        depth: Int
    ) {
        if (node == null || depth > 16 || out.size >= 160) return
        val id = "n_${out.size}"
        val nodePkg = node.packageName?.toString()?.takeIf { it.isNotBlank() } ?: fallbackPkg
        val isSensitive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            node.isAccessibilityDataSensitive
        val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) node.hintText?.toString() else null

        // Do NOT expose text of password or sensitive fields into any snapshot string.
        val safeText = if (node.isPassword || isSensitive) null else node.text?.toString()

        nodesById[id] = node
        out.add(
            UiNodeSnapshot(
                id = id,
                packageName = nodePkg,
                viewIdResourceName = node.viewIdResourceName,
                text = safeText,
                contentDescription = node.contentDescription?.toString(),
                hintText = hint,
                isPassword = node.isPassword,
                isAccessibilityDataSensitive = isSensitive,
                isClickable = node.isClickable,
                isScrollable = node.isScrollable,
                isEditable = node.isEditable
            )
        )
        for (i in 0 until node.childCount) {
            collectSnapshots(node.getChild(i), nodePkg, nodesById, out, depth + 1)
        }
    }

    companion object {
        @Volatile
        var instance: RexxAccessibilityService? = null
            private set
    }
}
