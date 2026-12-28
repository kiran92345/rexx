package com.rexx.agent

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.rexx.agent.core.data.CloudBackendStatus
import com.rexx.agent.core.designsystem.theme.RexxTheme
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.model.PermissionKind
import com.rexx.agent.core.model.CommandCatalog
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.ui.screens.PermissionsWizardScreen
import com.rexx.agent.ui.screens.SettingsScreen
import com.rexx.agent.ui.screens.SignInScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class Phase7UiTests {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun signInScreenShowsOfflineFallbackWhenFirebaseNotConfigured() {
        var offlineClicked = false
        composeRule.setContent {
            RexxTheme(themeMode = ThemeMode.DARK) {
                SignInScreen(
                    backendStatus = CloudBackendStatus.NOT_CONFIGURED,
                    isBusy = false,
                    authError = null,
                    onClearError = {},
                    onSignInEmail = { _, _ -> },
                    onSignInGoogle = {},
                    onContinueOffline = { offlineClicked = true },
                    onGoToSignUp = {},
                    onGoToForgot = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithText("Sign in to REXX").assertIsDisplayed()
        composeRule.onNodeWithText("Continue offline on this device").performClick()
        assertTrue(offlineClicked)
    }

    @Test
    fun permissionsWizardTriggersAccessibilityDisclosureCallback() {
        var toggled: PermissionKind? = null
        composeRule.setContent {
            RexxTheme(themeMode = ThemeMode.LIGHT) {
                PermissionsWizardScreen(
                    permissions = listOf(
                        PermissionItemState(PermissionKind.ACCESSIBILITY, granted = false)
                    ),
                    onTogglePermission = { toggled = it },
                    onContinueToHome = {}
                )
            }
        }
        composeRule.onNodeWithText("Review disclosure").performClick()
        assertEquals(PermissionKind.ACCESSIBILITY, toggled)
    }

    @Test
    fun settingsScreenDisplaysActivationAndPrivacyLinks() {
        composeRule.setContent {
            RexxTheme(themeMode = ThemeMode.DARK) {
                SettingsScreen(
                    settings = CommandCatalog.defaultSettings,
                    lowEndFallbackActive = false,
                    backendHealthSummary = "Online • Gemini + Groq fallback ready",
                    onSelectActivation = {},
                    onSelectLanguage = {},
                    onSpeechRateChange = {},
                    onSpeechPitchChange = {},
                    onSelectTheme = {},
                    onReduceMotionChange = {},
                    onSelectQuality = {},
                    onManualCityChange = {},
                    onRefreshBackendHealth = {},
                    onOpenBatteryGuide = {},
                    onOpenPermissions = {},
                    onOpenPrivacyCentre = {},
                    onOpenHelpAbout = {}
                )
            }
        }
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Activation mode").assertIsDisplayed()
    }
}
