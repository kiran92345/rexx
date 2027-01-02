package com.rexx.agent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.rexx.agent.core.designsystem.theme.RexxColors
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.AssistantState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Optical living-light atmospheric background rendered EXCLUSIVELY on the Home screen.
 * Inspired by Apple Intelligence and Gemini Live: pure OLED obsidian (or pure alabaster)
 * illuminated only by ultra-soft drifting caustic light plumes behind the voice sphere
 * and a whisper-thin horizon shimmer during active voice states. No noisy particle dots.
 */
@Composable
fun HomeLiveBackground(
    state: AssistantState,
    amplitude: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val ext = RexxThemeDefaults.colors
    val rich = RexxThemeDefaults.motion.useRichEffects
    val isDark = ext.isDark

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 280f),
        label = "homeBgAmp"
    )

    val plumeATarget = when (state) {
        AssistantState.IDLE -> RexxColors.AuroraSapphire
        AssistantState.LISTENING -> RexxColors.AuroraMint
        AssistantState.THINKING -> RexxColors.AuroraViolet
        AssistantState.SPEAKING -> RexxColors.AuroraSky
        AssistantState.SUCCESS -> RexxColors.AuroraEmerald
        AssistantState.ERROR -> RexxColors.AuroraRose
    }
    val plumeBTarget = when (state) {
        AssistantState.IDLE -> RexxColors.AuroraViolet
        AssistantState.LISTENING -> RexxColors.AuroraCyan
        AssistantState.THINKING -> RexxColors.AuroraMagenta
        AssistantState.SPEAKING -> RexxColors.AuroraOrchid
        AssistantState.SUCCESS -> RexxColors.AuroraTeal
        AssistantState.ERROR -> RexxColors.AuroraCrimson
    }
    val plumeCTarget = when (state) {
        AssistantState.IDLE -> RexxColors.AuroraCyan
        AssistantState.LISTENING -> RexxColors.AuroraSapphire
        AssistantState.THINKING -> RexxColors.AuroraSapphire
        AssistantState.SPEAKING -> RexxColors.AuroraSapphire
        AssistantState.SUCCESS -> RexxColors.AuroraCyan
        AssistantState.ERROR -> RexxColors.AuroraViolet
    }

    val cA by animateColorAsState(plumeATarget, tween(700, easing = FastOutSlowInEasing), label = "causticA")
    val cB by animateColorAsState(plumeBTarget, tween(700, easing = FastOutSlowInEasing), label = "causticB")
    val cC by animateColorAsState(plumeCTarget, tween(700, easing = FastOutSlowInEasing), label = "causticC")

    val phase by if (rich) {
        rememberInfiniteTransition(label = "homeCaustic").animateFloat(
            initialValue = 0f,
            targetValue = (PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.THINKING -> 8500
                        AssistantState.LISTENING -> 9500
                        AssistantState.SPEAKING -> 9000
                        else -> 16000
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "causticPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.9f) }
    }

    val baseBg = if (isDark) RexxColors.PureBlack else RexxColors.LightBackground

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ampLift = if (state == AssistantState.LISTENING) smoothAmp * 0.14f else 0f
            val activeBoost = when (state) {
                AssistantState.LISTENING, AssistantState.SPEAKING, AssistantState.THINKING -> 1.25f
                else -> 0.85f
            }

            // Primary optical caustic plume directly behind the liquid orb
            val p1 = Offset(
                x = w * (0.46f + 0.10f * sin(phase)),
                y = h * (0.34f + 0.04f * cos(phase))
            )
            val r1 = minOf(w, h) * (0.78f + ampLift)
            val a1 = ((if (isDark) 0.24f else 0.14f) * activeBoost + ampLift * 0.45f).coerceAtMost(0.42f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cA.copy(alpha = a1), cA.copy(alpha = a1 * 0.28f), Color.Transparent),
                    center = p1,
                    radius = r1
                ),
                radius = r1,
                center = p1
            )

            // Secondary counter-drifting iridescent silk plume
            val p2 = Offset(
                x = w * (0.62f + 0.14f * cos(phase + 1.8f)),
                y = h * (0.30f + 0.09f * sin(phase * 1.0f + 0.9f))
            )
            val r2 = minOf(w, h) * 0.68f
            val a2 = ((if (isDark) 0.20f else 0.11f) * activeBoost).coerceAtMost(0.32f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cB.copy(alpha = a2), Color.Transparent),
                    center = p2,
                    radius = r2
                ),
                radius = r2,
                center = p2
            )

            // Deep ambient lower-center reflection
            val p3 = Offset(
                x = w * (0.36f + 0.14f * sin(phase + 3.4f)),
                y = h * (0.48f + 0.07f * cos(phase + 2.2f))
            )
            val r3 = minOf(w, h) * 0.62f
            val a3 = (if (isDark) 0.12f else 0.08f) * activeBoost
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cC.copy(alpha = a3), Color.Transparent),
                    center = p3,
                    radius = r3
                ),
                radius = r3,
                center = p3
            )

            // Apple Intelligence-style whisper horizon glow during active voice states
            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING || state == AssistantState.THINKING) {
                val horizonAlpha = ((if (isDark) 0.26f else 0.14f) + ampLift * 0.5f).coerceAtMost(0.38f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.72f to Color.Transparent,
                            0.94f to cA.copy(alpha = horizonAlpha * 0.35f),
                            1.0f to cB.copy(alpha = horizonAlpha)
                        )
                    )
                )
            }
        }

        content()
    }
}
