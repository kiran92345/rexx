package com.rexx.agent.feature.activation

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession

/**
 * Android VoiceInteractionService for REXX (ROLE_ASSISTANT).
 * Supports launch from the lock screen via `supportsLaunchVoiceAssistFromKeyguard="true"`.
 * Private actions still prompt the user to unlock via KeyguardManager — never bypasses lock.
 */
class RexxVoiceInteractionService : VoiceInteractionService() {

    override fun onLaunchVoiceAssistFromKeyguard() {
        val args = Bundle().apply {
            putBoolean(EXTRA_LAUNCHED_FROM_KEYGUARD, true)
        }
        runCatching {
            showSession(args, VoiceInteractionSession.SHOW_WITH_ASSIST)
        }.onFailure {
            // Fallback: open main activity over keyguard in safe mode.
            val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, true)
                putExtra(EXTRA_LAUNCHED_FROM_KEYGUARD, true)
            }
            if (launch != null) runCatching { startActivity(launch) }
        }
    }

    companion object {
        const val EXTRA_LAUNCHED_FROM_KEYGUARD = "extra_launched_from_keyguard"
        const val EXTRA_REQUEST_UNLOCK = "extra_request_unlock"
    }
}
