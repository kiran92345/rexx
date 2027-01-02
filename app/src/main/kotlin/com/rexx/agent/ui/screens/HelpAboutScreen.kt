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
    autonomousAgentEnabled: Boolean = false,
    onSubmitFeedback: (String) -> Boolean,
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
                title = "Help & about",
                subtitle = "REXX • v${com.rexx.agent.BuildConfig.VERSION_NAME}",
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
                                    "• After phone reboot: Tap REXX's notification to resume hands-free listening.\n" +
                                    "• Voice not understood: REXX auto-detects English, Telugu, Hindi, Kannada, Malayalam, and Tamil.\n" +
                                    "• Action paused: If another app changes its layout, REXX stops safely so you can tap manually.",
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
                                    if (feedback.isNotBlank() && onSubmitFeedback(feedback.trim())) {
                                        feedback = ""
                                    }
                                },
                                enabled = feedback.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Send feedback")
                            }
                            if (feedback.isNotBlank()) {
                                androidx.compose.material3.TextButton(
                                    onClick = { feedback = "" },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Clear draft")
                                }
                            }
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("About & open-source credits", style = MaterialTheme.typography.titleMedium)
                            val modeLine = if (autonomousAgentEnabled) {
                                "• Assistant mode: Personal build with optional user-triggered screen assistance."
                            } else {
                                "• Assistant mode: Fixed user-commanded actions and Android shortcuts only."
                            }
                            Text(
                                text = "• Weather data: MET Norway Locationforecast 2.0 (CC BY 4.0)\n" +
                                    "• AndroidX, Jetpack Compose, Material 3, Hilt, Kotlin (Apache 2.0)\n" +
                                    "• Crash diagnostics: Anonymous technical traces without command text or personal data\n" +
                                    modeLine,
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
