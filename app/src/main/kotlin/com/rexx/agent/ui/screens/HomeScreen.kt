package com.rexx.agent.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.rexx.agent.core.model.SampleDataSource
import com.rexx.agent.core.rules.ContactCandidate
import com.rexx.agent.ui.RexxUiState
import com.rexx.agent.ui.components.SampleModeBanner

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: RexxUiState,
    onTapOrb: () -> Unit,
    onSelectPreviewState: (AssistantState) -> Unit,
    onQuickPhrase: (String) -> Unit,
    onSelectContact: (ContactCandidate) -> Unit,
    onRexStop: () -> Unit,
    onReportAiReply: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val ext = RexxThemeDefaults.colors
    val lang = state.settings.primaryLanguage

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(I18nR.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.accentNeon
                )
                Text(
                    text = "${lang.nativeName} • ${state.settings.activationMode.title}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textSecondary
                )
            }
            TextButton(onClick = onOpenPermissions) {
                Text("Permissions")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        SampleModeBanner()
        Spacer(modifier = Modifier.height(14.dp))

        RexxOrb(
            state = state.assistantState,
            onClick = onTapOrb,
            size = 224.dp
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = when (state.assistantState) {
                AssistantState.IDLE -> stringResource(I18nR.string.home_tap_to_talk)
                AssistantState.LISTENING -> "Listening in ${lang.englishName}…"
                AssistantState.THINKING -> "Matching rules locally…"
                AssistantState.SPEAKING -> "Speaking reply…"
                AssistantState.SUCCESS -> "Done"
                AssistantState.ERROR -> "Blocked or couldn't run"
            },
            style = MaterialTheme.typography.labelLarge,
            color = ext.accentMint
        )

        Spacer(modifier = Modifier.height(14.dp))
        RexxNeuCard(
            modifier = Modifier.fillMaxWidth(),
            accentRim = if (state.assistantState == AssistantState.ERROR) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            } else {
                ext.accentEmerald.copy(alpha = 0.35f)
            }
        ) {
            AnimatedContent(
                targetState = Triple(state.liveTranscript, state.lastReply, state.lastReplyFromAi),
                label = "transcriptSwap"
            ) { (transcript, reply, fromAi) ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (transcript.isNotBlank()) {
                        Text(
                            text = "You: \"$transcript\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.accentNeon
                        )
                    }
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Start
                    )
                    if (state.disambiguationOptions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.disambiguationOptions.forEach { candidate ->
                                AssistChip(
                                    onClick = { onSelectContact(candidate) },
                                    label = { Text("${candidate.displayName} (${candidate.phoneNumber.takeLast(4)})") }
                                )
                            }
                        }
                    }
                    if (fromAi) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AI fallback match",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                            TextButton(
                                onClick = onReportAiReply,
                                enabled = !state.lastReplyReported
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (state.lastReplyReported) "Reported"
                                    else stringResource(I18nR.string.action_report_ai)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RexxNeuButton(
                onClick = onTapOrb,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Push to talk",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            OutlinedButton(
                onClick = onRexStop,
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(I18nR.string.action_stop))
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Preview orb states",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssistantState.entries.forEach { previewState ->
                FilterChip(
                    selected = state.assistantState == previewState,
                    onClick = { onSelectPreviewState(previewState) },
                    label = {
                        Text(previewState.name.lowercase().replaceFirstChar { it.uppercase() })
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Try sample commands (${lang.nativeName})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SampleDataSource.commandExamples.take(4).forEach { cmd ->
                val phrase = cmd.phrases[lang].orEmpty()
                AssistChip(
                    onClick = { onQuickPhrase(phrase) },
                    label = { Text(phrase, maxLines = 2) }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
