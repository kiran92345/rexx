package com.rexx.agent

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rexx.agent.core.designsystem.components.FrameDropMonitor
import com.rexx.agent.core.designsystem.theme.RexxTheme
import com.rexx.agent.core.model.VisualQualityMode
import com.rexx.agent.feature.activation.WakeWordForegroundService
import com.rexx.agent.ui.RexxAppViewModel
import com.rexx.agent.ui.navigation.RexxNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: RexxAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleVoiceLaunchIntent(intent)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleVoiceLaunchIntent(intent)
    }

    private fun handleVoiceLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, false) == true) {
            intent.removeExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY)
            viewModel.startLiveListening()
        }
    }
}
