package com.rexx.agent.feature.activation

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Minimal RecognitionService companion referenced by voice_interaction_service.xml
 * so older Android builds validate REXX's VoiceInteractionService metadata cleanly.
 * Actual voice recognition routes through CloudVoiceRecorder -> Worker STT.
 */
class RexxRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        // Trigger REXX app listening loop instead of running offline recognition here.
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, true)
        }
        if (launch != null) runCatching { startActivity(launch) }
        runCatching { listener?.error(SpeechRecognizer.ERROR_NO_MATCH) }
    }

    override fun onCancel(listener: Callback?) = Unit
    override fun onStopListening(listener: Callback?) = Unit
}
