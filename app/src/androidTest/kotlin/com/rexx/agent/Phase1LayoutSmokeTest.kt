package com.rexx.agent

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.rexx.agent.core.designsystem.theme.RexxTheme
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.ui.screens.OnboardingScreen
import org.junit.Rule
import org.junit.Test

class Phase1LayoutSmokeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingRendersTeluguTextAtLargeFontScale() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 1.5f
                )
            ) {
                RexxTheme(themeMode = ThemeMode.DARK) {
                    OnboardingScreen(
                        selectedLanguage = AppLanguage.TELUGU,
                        onSelectLanguage = {},
                        onContinueToAuth = {},
                        onSkipToHome = {}
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("Meet REXX").assertIsDisplayed()
        composeTestRule.onNodeWithText(AppLanguage.TELUGU.sampleGreeting).assertIsDisplayed()
    }
}
