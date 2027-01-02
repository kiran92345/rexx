package com.rexx.agent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rexx.agent.core.designsystem.components.RexxNeuButton
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.components.RexxOrb
import com.rexx.agent.core.designsystem.theme.RexxColors
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.core.model.CommandCatalog
import com.rexx.agent.core.model.CommandCategory
import com.rexx.agent.core.rules.ContactCandidate
import com.rexx.agent.ui.RexxUiState
import com.rexx.agent.ui.components.HomeLiveBackground
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sin

/**
 * Flagship voice stage inspired by Gemini Live and Apple Intelligence.
 * Pure OLED obsidian / pure alabaster canvas with GPU-shaded liquid-light orb,
 * levitation floor caustic reflection, icon-equipped suggestion pills, and a
 * floating frosted voice control capsule.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: RexxUiState,
    onTapOrb: () -> Unit,
    onQuickPhrase: (String) -> Unit,
    onSelectContact: (ContactCandidate) -> Unit,
    onRexStop: () -> Unit,
    onReportAiReply: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onOpenEmailDraft: () -> Unit = {},
    onSendEmailDraft: () -> Unit = {},
    onDismissEmailDraft: () -> Unit = {},
    onClearAgentLogs: () -> Unit = {},
    onOpenCommands: () -> Unit = {},
    onOpenPermissions: () -> Unit
) {
    val ext = RexxThemeDefaults.colors
    val rich = RexxThemeDefaults.motion.useRichEffects
    val lang = state.settings.primaryLanguage
    val context = LocalContext.current
    var showLanguagePicker by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val stateCaptionColor by animateColorAsState(
        targetValue = when (state.assistantState) {
            AssistantState.LISTENING -> ext.accentListening
            AssistantState.THINKING -> ext.accentThinking
            AssistantState.SPEAKING -> ext.accentWarm
            AssistantState.SUCCESS -> ext.accentSuccess
            AssistantState.ERROR -> MaterialTheme.colorScheme.error
            AssistantState.IDLE -> ext.textSecondary
        },
        animationSpec = tween(320),
        label = "homeCaptionColor"
    )

    val statusText = when (state.assistantState) {
        AssistantState.IDLE -> stringResource(I18nR.string.home_tap_to_talk)
        AssistantState.LISTENING -> if (state.followUpActive) "Listening for follow-up…" else "Listening in ${lang.englishName}…"
        AssistantState.THINKING -> "Thinking…"
        AssistantState.SPEAKING -> "Speaking…"
        AssistantState.SUCCESS -> "Done"
        AssistantState.ERROR -> "Blocked or couldn't run"
    }

    val floorGlowColor by animateColorAsState(
        targetValue = when (state.assistantState) {
            AssistantState.IDLE -> RexxColors.AuroraSapphire
            AssistantState.LISTENING -> RexxColors.AuroraMint
            AssistantState.THINKING -> RexxColors.AuroraViolet
            AssistantState.SPEAKING -> RexxColors.AuroraSky
            AssistantState.SUCCESS -> RexxColors.AuroraEmerald
            AssistantState.ERROR -> RexxColors.AuroraRose
        },
        animationSpec = tween(550),
        label = "floorCausticColor"
    )

    val isActiveVoice = state.assistantState == AssistantState.LISTENING ||
        state.assistantState == AssistantState.SPEAKING ||
        state.assistantState == AssistantState.THINKING

    val eqPhase by if (rich && (state.assistantState == AssistantState.LISTENING || state.assistantState == AssistantState.SPEAKING)) {
        rememberInfiniteTransition(label = "eqAnim").animateFloat(
            initialValue = 0f,
            targetValue = 6.283185f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "eqPhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val subtleGlass = if (ext.isDark) Color(0x14FFFFFF) else Color(0x0A09090B)
    val capsuleGlass = if (ext.isDark) Color(0xB814151C) else Color(0xE8FFFFFF)

    // Optical live caustic background strictly scoped to the Home screen.
    HomeLiveBackground(
        state = state.assistantState,
        amplitude = state.voiceAmplitude,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Editorial Borderless Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(I18nR.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.8.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = CircleShape,
                            color = subtleGlass,
                            modifier = Modifier
                                .border(0.5.dp, ext.hairline, CircleShape)
                                .clip(CircleShape)
                                .clickable { showLanguagePicker = true }
                        ) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f)
                    )
                }

                IconButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(subtleGlass)
                        .border(0.5.dp, ext.hairline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Permissions",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Levitating Liquid-Light Voice Sphere + subtle floor caustic reflection
            Box(contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(top = 216.dp)
                        .width(196.dp)
                        .height(34.dp)
                ) {
                    val alpha = if (ext.isDark) 0.34f else 0.20f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                floorGlowColor.copy(alpha = alpha),
                                floorGlowColor.copy(alpha = alpha * 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.width * 0.52f
                        )
                    )
                }

                RexxOrb(
                    state = state.assistantState,
                    onClick = onTapOrb,
                    size = 268.dp,
                    amplitude = state.voiceAmplitude
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Minimalist Live State Caption
            AnimatedContent(
                targetState = statusText,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "homeStateSwap"
            ) { caption ->
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelLarge,
                    color = stateCaptionColor,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Floating Borderless Transcript / Reply Stream
            AnimatedContent(
                targetState = Triple(state.liveTranscript, state.lastReply, state.lastReplyFromAi),
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "transcriptSwap",
                modifier = Modifier.fillMaxWidth()
            ) { (transcript, reply, fromAi) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (transcript.isNotBlank()) {
                        Text(
                            text = "“$transcript”",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (transcript.isNotBlank()) ext.textSecondary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp
                    )
                    if (state.disambiguationOptions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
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
                    val showRetry = state.assistantState == AssistantState.ERROR && state.lastCommandPhrase.isNotBlank()
                    val showCopy = fromAi && reply.isNotBlank()
                    if (fromAi || showRetry || showCopy) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (showRetry) {
                                TextButton(onClick = { onQuickPhrase(state.lastCommandPhrase) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (showCopy) {
                                TextButton(
                                    onClick = {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("REXX reply", reply))
                                        android.widget.Toast.makeText(context, "Reply copied", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (fromAi) {
                                TextButton(
                                    onClick = onReportAiReply,
                                    enabled = !state.lastReplyReported
                                ) {
                                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (state.lastReplyReported) "Reported"
                                        else stringResource(I18nR.string.action_report_ai),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.pendingEmailDraft?.let { draft ->
                Spacer(modifier = Modifier.height(16.dp))
                RexxNeuCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = ext.surfaceGlass,
                    accentRim = ext.hairline
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Email draft ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text("Subject: ${draft.subject}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(draft.toFormattedBody(), style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary, maxLines = 5)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = onOpenEmailDraft, modifier = Modifier.weight(1f)) {
                                Text("Open in Mail")
                            }
                            if (state.autonomousAgentEnabled) {
                                RexxNeuButton(
                                    onClick = onSendEmailDraft,
                                    modifier = Modifier.weight(1f),
                                    containerColor = MaterialTheme.colorScheme.primary
                                ) {
                                    Text("Send", color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            TextButton(onClick = onDismissEmailDraft) {
                                Text("Dismiss")
                            }
                        }
                        if (!state.autonomousAgentEnabled) {
                            Text(
                                "Review and tap Send inside your mail app.",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }

            if (state.agentStepLogs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                RexxNeuCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = ext.surfaceGlass,
                    accentRim = ext.hairline
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Agent activity", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onClearAgentLogs) {
                                Text("Clear", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        state.agentStepLogs.forEach { step ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (step.succeeded) ext.accentSuccess else MaterialTheme.colorScheme.error)
                                )
                                Text(
                                    text = step.actionDescription,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (step.succeeded) ext.textSecondary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Voice-only guidance text (no tappable command buttons).
            Text(
                text = "Voice only • Try saying “Write an email…” or “Open YouTube”",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textSecondary.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Floating Frosted Voice Action Capsule (pure voice: Speak + Stop)
            val pttContainer = if (state.assistantState == AssistantState.LISTENING) {
                RexxColors.AuroraMint
            } else {
                MaterialTheme.colorScheme.primary
            }
            val pttContent = if (state.assistantState == AssistantState.LISTENING) {
                Color(0xFF041720)
            } else {
                MaterialTheme.colorScheme.onPrimary
            }

            Surface(
                shape = CircleShape,
                color = capsuleGlass,
                modifier = Modifier
                    .border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (ext.isDark) Color(0x30FFFFFF) else Color(0x20000000),
                                ext.hairline
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = pttContainer,
                        modifier = Modifier
                            .height(50.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTapOrb)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (state.assistantState == AssistantState.LISTENING || state.assistantState == AssistantState.SPEAKING) {
                                MicroEqualizerBars(
                                    phase = eqPhase,
                                    amplitude = if (state.assistantState == AssistantState.LISTENING) state.voiceAmplitude.coerceIn(0.25f, 1f) else 0.72f,
                                    tint = pttContent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = pttContent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (state.assistantState) {
                                    AssistantState.LISTENING -> "Listening"
                                    AssistantState.SPEAKING -> "Speaking"
                                    else -> "Speak"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = pttContent
                            )
                        }
                    }

                    IconButton(
                        onClick = onRexStop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActiveVoice) {
                                    if (ext.isDark) Color(0x30FFFFFF) else Color(0x1E09090B)
                                } else {
                                    subtleGlass
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(I18nR.string.action_stop),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isActiveVoice) 1f else 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showLanguagePicker) {
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text("Choose language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppLanguage.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectLanguage(option)
                                    showLanguagePicker = false
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = option == lang,
                                onClick = {
                                    onSelectLanguage(option)
                                    showLanguagePicker = false
                                }
                            )
                            Column {
                                Text(option.nativeName, style = MaterialTheme.typography.bodyLarge)
                                if (option.englishName != option.nativeName) {
                                    Text(
                                        option.englishName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun MicroEqualizerBars(
    phase: Float,
    amplitude: Float,
    tint: Color
) {
    Canvas(modifier = Modifier.width(18.dp).height(18.dp)) {
        val spacing = size.width / 4f
        val midY = size.height / 2f
        for (i in 0..3) {
            val x = spacing * 0.5f + i * spacing
            val h = size.height * (0.20f + 0.58f * amplitude * abs(sin(phase + i * 1.15f)))
            drawLine(
                color = tint,
                start = Offset(x, midY - h / 2f),
                end = Offset(x, midY + h / 2f),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun suggestionIconFor(category: CommandCategory, title: String): ImageVector {
    val lower = title.lowercase()
    return when {
        "weather" in lower -> Icons.Rounded.Cloud
        "history" in lower -> Icons.Rounded.History
        "alarm" in lower || "timer" in lower || category == CommandCategory.TIME -> Icons.Rounded.Alarm
        "youtube" in lower || "play" in lower || "music" in lower || category == CommandCategory.MEDIA -> Icons.Rounded.PlayArrow
        category == CommandCategory.DEVICE || category == CommandCategory.NAVIGATION -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Mic
    }
}
