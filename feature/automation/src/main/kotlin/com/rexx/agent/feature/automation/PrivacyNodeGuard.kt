package com.rexx.agent.feature.automation

import com.rexx.agent.core.privacy.PrivacyBlocklist

/**
 * Pure-Kotlin snapshot of an Accessibility node so all hard privacy blocks
 * and deterministic messaging scripts can be rigorously unit-tested without an emulator.
 */
data class UiNodeSnapshot(
    val id: String,
    val packageName: String,
    val viewIdResourceName: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val hintText: String? = null,
    val isPassword: Boolean = false,
    val isAccessibilityDataSensitive: Boolean = false,
    val isClickable: Boolean = false,
    val isScrollable: Boolean = false,
    val isEditable: Boolean = false
)

sealed interface GuardDecision {
    data object Allowed : GuardDecision
    data class Blocked(val reason: String) : GuardDecision
}

/**
 * Hard-block privacy gate enforced BEFORE every Accessibility read, scroll, or tap.
 * Cannot be overridden by user settings, routines, or AI responses.
 */
object PrivacyNodeGuard {

    fun checkPackage(packageName: String?): GuardDecision {
        val pkg = packageName?.trim().orEmpty()
        if (PrivacyBlocklist.isPackageBlocked(pkg)) {
            return GuardDecision.Blocked(
                "Blocked: REXX never reads or controls banking, UPI, payment, password manager, authenticator, or store apps."
            )
        }
        return GuardDecision.Allowed
    }

    fun checkNode(node: UiNodeSnapshot): GuardDecision {
        val pkgDecision = checkPackage(node.packageName)
        if (pkgDecision is GuardDecision.Blocked) return pkgDecision

        val combinedMeta = listOfNotNull(node.contentDescription, node.hintText, node.text)
            .joinToString(" ")
        if (PrivacyBlocklist.isSensitiveNodeDescription(
                isPassword = node.isPassword,
                hintOrContentDescription = combinedMeta,
                isAccessibilityDataSensitive = node.isAccessibilityDataSensitive
            )
        ) {
            return GuardDecision.Blocked(
                "Blocked: REXX never reads or interacts with passwords, OTPs, PINs, or sensitive fields."
            )
        }
        return GuardDecision.Allowed
    }

    fun checkScreenHasNoSensitiveFields(nodes: List<UiNodeSnapshot>): GuardDecision {
        for (node in nodes) {
            val d = checkNode(node)
            if (d is GuardDecision.Blocked) return d
        }
        return GuardDecision.Allowed
    }
}
