package com.rexx.agent.ui.navigation

import kotlinx.serialization.Serializable

sealed interface RexxRoute {
    @Serializable data object Splash : RexxRoute
    @Serializable data object Onboarding : RexxRoute
    @Serializable data object SignIn : RexxRoute
    @Serializable data object SignUp : RexxRoute
    @Serializable data object ForgotPassword : RexxRoute
    @Serializable data object EmailVerification : RexxRoute
    @Serializable data object PermissionsWizard : RexxRoute
    @Serializable data object Home : RexxRoute
    @Serializable data object CommandLibrary : RexxRoute
    @Serializable data object Routines : RexxRoute
    @Serializable data object History : RexxRoute
    @Serializable data object Settings : RexxRoute
    @Serializable data object PrivacyCentre : RexxRoute
    @Serializable data object HelpAbout : RexxRoute
    @Serializable data object CameraCapture : RexxRoute
}
