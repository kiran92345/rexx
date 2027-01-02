package com.rexx.agent.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupPersistenceTest {

    @Test
    fun signedInUserRoutesToHomeEvenIfOnboardingFlagUnset() {
        assertEquals(
            StartupDestination.HOME,
            resolveStartupDestination(isSignedIn = true, onboardingCompleted = false)
        )
    }

    @Test
    fun offlineUserWhoCompletedOnboardingRoutesToHomeAfterSwipe() {
        assertEquals(
            StartupDestination.HOME,
            resolveStartupDestination(isSignedIn = false, onboardingCompleted = true)
        )
    }

    @Test
    fun signedInUserWithCompletedOnboardingRoutesToHome() {
        assertEquals(
            StartupDestination.HOME,
            resolveStartupDestination(isSignedIn = true, onboardingCompleted = true)
        )
    }

    @Test
    fun freshInstallRoutesToOnboarding() {
        assertEquals(
            StartupDestination.ONBOARDING,
            resolveStartupDestination(isSignedIn = false, onboardingCompleted = false)
        )
    }

    @Test
    fun startupIsNotReadyUntilBothAuthAndOnboardingLoad() {
        assertFalse(RexxUiState().isStartupReady)
        assertFalse(RexxUiState(isAuthResolved = true, isOnboardingLoaded = false).isStartupReady)
        assertFalse(RexxUiState(isAuthResolved = false, isOnboardingLoaded = true).isStartupReady)
        assertTrue(RexxUiState(isAuthResolved = true, isOnboardingLoaded = true).isStartupReady)
    }
}
