package com.rexx.agent

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rexx.agent.core.data.FirebaseConfigDiagnostics
import com.rexx.agent.core.designsystem.components.FrameDropMonitor
import com.rexx.agent.core.designsystem.theme.RexxTheme
import com.rexx.agent.core.model.VisualQualityMode
import com.rexx.agent.feature.activation.RexxVoiceInteractionService
import com.rexx.agent.feature.activation.WakeWordForegroundService
import com.rexx.agent.ui.RexxAppViewModel
import com.rexx.agent.ui.navigation.RexxNavHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: RexxAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FirebaseConfigDiagnostics.logDiagnosticSummary(this, BuildConfig.GOOGLE_WEB_CLIENT_ID)
        applyLockScreenFlagsIfNeeded(intent)
        handleVoiceLaunchIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.unlockRequestEvents.collect {
                    requestUnlockSafely()
                }
            }
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            FrameDropMonitor(
                enabled = state.settings.visualQualityMode == VisualQualityMode.AUTO &&
                    !state.lowEndFallbackActive,
                onSustainedFrameDrop = viewModel::activateLowEndFallback
            )

            RexxTheme(
                themeMode = state.settings.themeMode,
                reduceMotion = state.settings.reduceMotion,
                visualQualityMode = state.settings.visualQualityMode,
                lowEndFallbackActive = state.lowEndFallbackActive
            ) {
                RexxNavHost(viewModel = viewModel, state = state)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAssistantRoleStatus()
        viewModel.updateLockScreenState(isKeyguardLocked())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyLockScreenFlagsIfNeeded(intent)
        handleVoiceLaunchIntent(intent)
    }

    private fun applyLockScreenFlagsIfNeeded(intent: Intent?) {
        val fromKeyguard = intent?.getBooleanExtra(
            RexxVoiceInteractionService.EXTRA_LAUNCHED_FROM_KEYGUARD,
            false
        ) == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(fromKeyguard)
            setTurnScreenOn(fromKeyguard)
        } else {
            @Suppress("DEPRECATION")
            val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (fromKeyguard) window.addFlags(flags) else window.clearFlags(flags)
        }
    }

    private fun handleVoiceLaunchIntent(intent: Intent?) {
        val fromKeyguard = intent?.getBooleanExtra(
            RexxVoiceInteractionService.EXTRA_LAUNCHED_FROM_KEYGUARD,
            false
        ) == true
        val requestUnlock = intent?.getBooleanExtra(
            RexxVoiceInteractionService.EXTRA_REQUEST_UNLOCK,
            false
        ) == true
        viewModel.updateLockScreenState(fromKeyguard || isKeyguardLocked())
        if (requestUnlock) {
            intent.removeExtra(RexxVoiceInteractionService.EXTRA_REQUEST_UNLOCK)
            requestUnlockSafely()
        }
        if (intent?.getBooleanExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, false) == true) {
            intent.removeExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY)
            val hasMic = androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.startLiveListening()
            } else {
                requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 4102)
                viewModel.showMessage("Allow Microphone permission to start voice listening.")
            }
        }
    }

    private fun isKeyguardLocked(): Boolean {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isKeyguardLocked
    }

    private fun requestUnlockSafely() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) {
            viewModel.updateLockScreenState(false)
            return
        }
        km.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    viewModel.updateLockScreenState(false)
                }

                override fun onDismissCancelled() {
                    viewModel.showMessage("Device stayed locked — private actions remain protected.")
                }

                override fun onDismissError() {
                    viewModel.showMessage("Couldn't prompt unlock. Please unlock your phone first.")
                }
            }
        )
    }
}
