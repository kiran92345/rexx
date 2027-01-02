package com.rexx.agent.feature.activation

import com.rexx.agent.core.model.AssistantState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4WakeAndPopupTest {

    @Test
    fun followUpPolicyHonorsTurnCapCancelAndExitPhrases() {
        assertTrue(FollowUpPolicy.isExitPhrase("stop"))
        assertTrue(FollowUpPolicy.isExitPhrase("Bye."))
        assertTrue(FollowUpPolicy.isExitPhrase("Rex stop"))
        assertTrue(FollowUpPolicy.isExitPhrase("ఆపు"))
        assertFalse(FollowUpPolicy.isExitPhrase("what is the weather"))

        assertTrue(
            FollowUpPolicy.shouldOpenFollowUp(
                completedTurnCount = 0,
                lastCommandSucceeded = true,
                hasMicPermission = true,
                userCancelled = false,
                isSpeakingPrompt = false
            )
        )
        assertFalse(
            FollowUpPolicy.shouldOpenFollowUp(
                completedTurnCount = FollowUpPolicy.DEFAULT_MAX_TURNS,
                lastCommandSucceeded = true,
                hasMicPermission = true,
                userCancelled = false,
                isSpeakingPrompt = false
            )
        )
        assertFalse(
            FollowUpPolicy.shouldOpenFollowUp(
                completedTurnCount = 1,
                lastCommandSucceeded = true,
                hasMicPermission = true,
                userCancelled = true,
                isSpeakingPrompt = false
            )
        )
        assertFalse(
            FollowUpPolicy.shouldOpenFollowUp(
                completedTurnCount = 1,
                lastCommandSucceeded = false,
                hasMicPermission = true,
                userCancelled = false,
                isSpeakingPrompt = false
            )
        )
    }

    @Test
    fun lockScreenPolicyAllowsSafeQueriesAndBlocksPrivateActionsWhenLocked() {
        assertEquals(
            LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = false, transcript = "call mom")
        )
        assertEquals(
            LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "what is the weather")
        )
        assertEquals(
            LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "set timer 5 minutes")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "call Mom")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "read notifications")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "send email to boss")
        )
        // Unknown commands fail closed on lock screen.
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(isKeyguardLocked = true, transcript = "do something unusual")
        )
    }

    @Test
    fun oemBatteryGuideCoversAllRequiredManufacturers() {
        assertTrue(OemBatteryGuide.guideFor("Xiaomi").oemName.contains("Xiaomi"))
        assertTrue(OemBatteryGuide.guideFor("Redmi").oemName.contains("MIUI"))
        assertTrue(OemBatteryGuide.guideFor("OnePlus").oemName.contains("OnePlus"))
        assertTrue(OemBatteryGuide.guideFor("vivo").oemName.contains("Vivo"))
        assertTrue(OemBatteryGuide.guideFor("OPPO").oemName.contains("Oppo"))
        assertTrue(OemBatteryGuide.guideFor("realme").oemName.contains("Realme"))
        assertTrue(OemBatteryGuide.guideFor("Samsung").oemName.contains("Samsung"))
        assertTrue(OemBatteryGuide.guideFor("Google").steps.isNotEmpty())
        assertTrue(OemBatteryGuide.candidateOemAutostartIntents("Xiaomi").isNotEmpty())
        assertTrue(OemBatteryGuide.candidateOemAutostartIntents("OnePlus").isNotEmpty())
        assertTrue(OemBatteryGuide.candidateOemAutostartIntents("Vivo").isNotEmpty())
        assertTrue(OemBatteryGuide.candidateOemAutostartIntents("Oppo").isNotEmpty())
    }

    @Test
    fun kwsAssetInspectorDetectsMissingAndCompleteSets() {
        val missing = KwsAssetInspector.evaluateFileList(listOf("tokens.txt"))
        assertFalse(missing.isComplete)
        assertEquals(4, missing.missingFiles.size)

        val complete = KwsAssetInspector.evaluateFileList(KwsAssetInspector.REQUIRED_FILES)
        assertTrue(complete.isComplete)
        assertTrue(complete.missingFiles.isEmpty())
    }

    @Test
    fun energyVadGateSeparatesSilenceFromSpeechWithHangover() {
        val gate = EnergyVadGate(speechRmsThreshold = 0.02f, hangoverFrames = 2)
        val silence = ShortArray(512) { 0 }
        val speech = ShortArray(512) { 3_000 }

        assertFalse(gate.shouldPassToKws(silence, silence.size))
        assertTrue(gate.shouldPassToKws(speech, speech.size))
        // Hangover keeps 2 trailing frames active so clipped syllables survive
        assertTrue(gate.shouldPassToKws(silence, silence.size))
        assertTrue(gate.shouldPassToKws(silence, silence.size))
        assertFalse(gate.shouldPassToKws(silence, silence.size))
    }

    @Test
    fun liveAssistantBusUpdatesSnapshotAndFloatingSizeMatchesSpec() {
        RexxLiveAssistantBus.reset()
        RexxLiveAssistantBus.updateState(
            assistantState = AssistantState.LISTENING,
            amplitude = 0.72f,
            followUpActive = true
        )
        val snap = RexxLiveAssistantBus.snapshot.value
        assertEquals(AssistantState.LISTENING, snap.assistantState)
        assertEquals(0.72f, snap.amplitude, 0.001f)
        assertTrue(snap.followUpActive)
        assertEquals(64, FloatingButtonService.BUBBLE_SIZE_DP)
        assertEquals(10f, FloatingButtonService.TARGET_DIAMETER_MM, 0.01f)
    }

    @Test
    fun liveAssistantBusEmitsOverlayActions() = runTest {
        var received: AssistantOverlayAction? = null
        val job = launch {
            received = RexxLiveAssistantBus.actions.first()
        }
        testScheduler.runCurrent()
        RexxLiveAssistantBus.emitAction(AssistantOverlayAction.ToggleListening)
        testScheduler.runCurrent()
        assertEquals(AssistantOverlayAction.ToggleListening, received)
        job.cancel()
    }

    @Test
    fun historyCommandsRequireUnlockOnLockScreen() {
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "show my history")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "clear history")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "repeat last command")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "చరిత్ర చూపించు")
        )
        assertEquals(
            LockScreenActionDecision.ALLOW_ON_LOCK_SCREEN,
            LockScreenActionPolicy.evaluate(false, "show my history")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "hi transfer 5000")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "hey rex read my otp")
        )
        assertEquals(
            LockScreenActionDecision.REQUIRE_UNLOCK,
            LockScreenActionPolicy.evaluate(true, "stop and send money")
        )
    }
}
