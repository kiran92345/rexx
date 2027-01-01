package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun HelpAboutScreen(
    onSubmitFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    var feedback by remember { mutableStateOf("") }
    val ext = RexxThemeDefaults.colors

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            RexxTopHeader(
                title = "Help, troubleshooting & about",
                subtitle = "REXX (${com.rexx.agent.BuildConfig.APPLICATION_ID}) • v${com.rexx.agent.BuildConfig.VERSION_NAME}",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Troubleshooting & battery tips", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "• Wake word stops when locked: Set REXX battery mode to \"Unrestricted\" in Android Settings.\n" +
                                    "• After phone reboot: Android 15+ blocks auto-starting microphone services. Tap REXX's notification to resume.\n" +
                                    "• Voice not understood: REXX auto-detects all 6 languages in the cloud using Gemini with Groq Whisper fallback.\n" +
                                    "• Accessibility script stopped: If an app updates its layout, REXX stops safely and asks you to tap manually.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Send feedback", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = feedback,
                                onValueChange = { feedback = it },
                                label = { Text("Describe an issue or idea") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (feedback.isNotBlank()) {
                                        onSubmitFeedback(feedback.trim())
                                        feedback = ""
                                    }
                                },
                                enabled = feedback.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Send feedback")
                            }
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("About & open-source attribution", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "• Weather data: MET Norway Locationforecast 2.0 (CC BY 4.0)\n" +
                                    "• AndroidX, Jetpack Compose, Material 3, Hilt, Kotlin (Apache 2.0)\n" +
                                    "• Crash reports (Phase 2): Firebase Crashlytics without command text or personal data\n" +
                                    "• Accessibility posture: isAccessibilityTool=false, prominent disclosure required, never autonomous.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
