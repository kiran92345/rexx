package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuButton
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.components.RexxOrb
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.ui.components.RexxScreenBackground

@Composable
fun OnboardingScreen(
    onContinueToAuth: () -> Unit
) {
    val ext = RexxThemeDefaults.colors

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            RexxOrb(state = AssistantState.LISTENING, onClick = onContinueToAuth, size = 164.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Meet REXX",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Just speak naturally — REXX automatically detects your language and replies in kind.",
                style = MaterialTheme.typography.bodyLarge,
                color = ext.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))

            FeatureHighlightCard(
                icon = Icons.Rounded.Translate,
                title = "Auto language detection",
                body = "Supports Telugu, English, Hindi, Kannada, Malayalam, Tamil, and mixed speech — no manual setup needed."
            )
            Spacer(modifier = Modifier.height(12.dp))
            FeatureHighlightCard(
                icon = Icons.Rounded.Mic,
                title = "Fast cloud voice & smart fallback",
                body = "On-device wake word keeps audio private; spoken commands transcribe via Gemini with Groq Whisper fallback."
            )
            Spacer(modifier = Modifier.height(12.dp))
            FeatureHighlightCard(
                icon = Icons.Rounded.Lock,
                title = "Hard privacy boundaries",
                body = "Never touches banking, UPI, password managers, authenticators, OTPs, or payment screens."
            )

            Spacer(modifier = Modifier.height(28.dp))
            RexxNeuButton(
                onClick = onContinueToAuth,
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primary,
                accentRim = ext.accentPrimary,
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(I18nR.string.action_continue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FeatureHighlightCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val ext = RexxThemeDefaults.colors
    RexxNeuCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 4.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }
        }
    }
}
