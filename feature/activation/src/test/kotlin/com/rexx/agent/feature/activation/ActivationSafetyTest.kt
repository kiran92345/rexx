package com.rexx.agent.feature.activation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationSafetyTest {

    @Test
    fun wakeWordGateRespectsFlagModelPermissionCallAndActiveMic() {
        // Feature flag off by default -> disallowed
        assertTrue(
            WakeWordGate.evaluate(
                WakeWordGateInput(
                    featureFlagEnabled = false,
                    modelAvailable = true,
                    hasMicPermission = true,
                    inPhoneCallOrVoip = false,
                    anotherAppUsingMic = false
                )
            ) is WakeWordGateDecision.Disallow
        )

        // Missing cleared weights -> disallowed
        assertTrue(
            WakeWordGate.evaluate(
                WakeWordGateInput(
                    featureFlagEnabled = true,
                    modelAvailable = false,
                    hasMicPermission = true,
                    inPhoneCallOrVoip = false,
                    anotherAppUsingMic = false
                )
            ) is WakeWordGateDecision.Disallow
        )

        // Active call -> paused
        assertTrue(
            WakeWordGate.evaluate(
                WakeWordGateInput(
                    featureFlagEnabled = true,
                    modelAvailable = true,
                    hasMicPermission = true,
                    inPhoneCallOrVoip = true,
                    anotherAppUsingMic = false
                )
            ) is WakeWordGateDecision.Pause
        )

        // Another app using microphone -> paused
        assertTrue(
            WakeWordGate.evaluate(
                WakeWordGateInput(
                    featureFlagEnabled = true,
                    modelAvailable = true,
                    hasMicPermission = true,
                    inPhoneCallOrVoip = false,
                    anotherAppUsingMic = true
                )
            ) is WakeWordGateDecision.Pause
        )

        // All clear -> allowed
        assertEquals(
            WakeWordGateDecision.AllowListening,
            WakeWordGate.evaluate(
                WakeWordGateInput(
                    featureFlagEnabled = true,
                    modelAvailable = true,
                    hasMicPermission = true,
                    inPhoneCallOrVoip = false,
                    anotherAppUsingMic = false
                )
            )
        )
    }

    @Test
    fun bootPolicyNeverStartsMicrophoneFgsDirectly() {
        listOf(26, 29, 33, 34, 35, 36).forEach { sdk ->
            assertFalse(BootResumePolicy.canStartMicForegroundServiceFromBoot(sdk))
        }
        assertTrue(BootResumePolicy.shouldPostTapToResumeNotification(true))
        assertFalse(BootResumePolicy.shouldPostTapToResumeNotification(false))
    }

    @Test
    fun batteryDrainSnapshotCalculatesPercentPerHour() {
        val snap = BatteryDrainSnapshot(
            startPercent = 90,
            startEpochMs = 0L,
            endPercent = 86,
            endEpochMs = 7_200_000L // 2 hours
        )
        assertEquals(4, snap.percentDropped)
        assertEquals(2.0, snap.estimatedPercentPerHour, 0.001)
    }
}
