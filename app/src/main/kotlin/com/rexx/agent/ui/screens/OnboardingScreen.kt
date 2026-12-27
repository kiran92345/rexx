package com.rexx.agent.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxNeuButton
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.components.RexxOrb
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.SampleModeBanner

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinueToAuth: () -> Unit,
    onSkipToHome: () -> Unit
) {
    val ext = RexxThemeDefaults.colors

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SampleModeBanner()
            Spacer(modifier = Modifier.height(14.dp))
            RexxOrb(state = AssistantState.LISTENING, onClick = {}, size = 148.dp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Meet REXX",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = selectedLanguage.sampleGreeting,
                style = MaterialTheme.typography.bodyLarge,
                color = ext.accentMint
            )
            Spacer(modifier = Modifier.height(18.dp))

            FeatureHighlightCard(
                icon = Icons.Rounded.Mic,
                title = "Rules first, AI fallback only",
                body = "Fast local commands work offline. Only unmatched text (with phone numbers & messages redacted) hits our proxy."
            )
            Spacer(modifier = Modifier.height(10.dp))
            FeatureHighlightCard(
                icon = Icons.Rounded.Lock,
                title = "Strict privacy hard blocks",
                body = "Never touches banking, UPI, password managers, authenticators, OTPs, or payment screens. Audio is never stored."
            )
            Spacer(modifier = Modifier.height(10.dp))
            FeatureHighlightCard(
                icon = Icons.Rounded.Translate,
                title = "6 Indian languages + code-mixing",
                body = "Full commands and replies in Telugu, English, Hindi, Kannada, Malayalam, and Tamil."
            )

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Choose your primary language",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == selectedLanguage
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) ext.accentNeon else MaterialTheme.colorScheme.outlineVariant,
                                shape = shape
                            )
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = ext.accentNeon,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "${lang.nativeName} • ${lang.englishName.substringBefore(" ")}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ext.accentNeon else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            RexxNeuButton(
                onClick = onContinueToAuth,
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primary,
                accentRim = ext.accentNeon,
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(I18nR.string.action_continue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onSkipToHome) {
                Text(
                    text = "Preview Home directly",
                    color = ext.textSecondary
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
                tint = ext.accentNeon,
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
