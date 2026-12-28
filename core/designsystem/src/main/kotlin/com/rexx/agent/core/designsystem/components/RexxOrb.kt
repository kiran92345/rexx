package com.rexx.agent.core.designsystem.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.theme.RexxColors
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.AssistantState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Animated 3D-shaded REXX orb featuring the real luxury obsidian/ivory fur texture,
 * live voice-amplitude waves in LISTENING, rotating electric-blue thinking arcs,
 * radiating orange reply waves in SPEAKING, drag parallax tilt, spring physics,
 * haptic feedback, and automatic static fallback for older hardware.
 */
@Composable
fun RexxOrb(
    state: AssistantState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 224.dp,
    amplitude: Float = 0f
) {
    val ext = RexxThemeDefaults.colors
    val motion = RexxThemeDefaults.motion
    val rich = motion.useRichEffects
    val haptics = LocalHapticFeedback.current
    val furTexture = rememberFurTextureBitmap(isDark = ext.isDark, richDetail = rich)

    var tiltX by remember { mutableStateOf(0f) }
    var tiltY by remember { mutableStateOf(0f) }

    val animTiltX by animateFloatAsState(
        targetValue = if (rich) tiltX else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "orbTiltX"
    )
    val animTiltY by animateFloatAsState(
        targetValue = if (rich) tiltY else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "orbTiltY"
    )
    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "orbAmp"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "rexxOrbAnim")
    val pulse by if (rich) {
        infiniteTransition.animateFloat(
            initialValue = 0.965f,
            targetValue = when (state) {
                AssistantState.LISTENING -> 1.07f + smoothAmp * 0.04f
                AssistantState.SPEAKING -> 1.055f
                AssistantState.THINKING -> 1.02f
                AssistantState.ERROR -> 1.035f
                else -> 1.015f
            },
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.LISTENING -> 620
                        AssistantState.SPEAKING -> 480
                        AssistantState.THINKING -> 880
                        else -> 2200
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbPulse"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    val spinDeg by if (rich) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.THINKING -> 1800
                        AssistantState.LISTENING -> 4200
                        AssistantState.SPEAKING -> 3600
                        else -> 14000
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbSpin"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val palette = when (state) {
        AssistantState.IDLE -> OrbPalette(
            core = RexxColors.EmberBright,
            mid = RexxColors.EmberOrange,
            deep = Color(0xFF2B1105),
            halo = RexxColors.EmberOrange.copy(alpha = 0.30f),
            glyph = Color.White,
            desc = "REXX is idle. Tap to listen."
        )
        AssistantState.LISTENING -> OrbPalette(
            core = Color(0xFFFF6B81),
            mid = RexxColors.CrimsonRed,
            deep = Color(0xFF3A0610),
            halo = RexxColors.CrimsonRed.copy(alpha = 0.50f),
            glyph = Color.White,
            desc = "REXX is listening."
        )
        AssistantState.THINKING -> OrbPalette(
            core = RexxColors.SkyElectric,
            mid = RexxColors.ElectricBlue,
            deep = Color(0xFF071C3B),
            halo = RexxColors.ElectricBlue.copy(alpha = 0.45f),
            glyph = Color.White,
            desc = "REXX is thinking."
        )
        AssistantState.SPEAKING -> OrbPalette(
            core = RexxColors.AmberGlow,
            mid = RexxColors.EmberOrange,
            deep = Color(0xFF2E1205),
            halo = RexxColors.EmberBright.copy(alpha = 0.44f),
            glyph = Color.White,
            desc = "REXX is speaking."
        )
        AssistantState.SUCCESS -> OrbPalette(
            core = RexxColors.WarmPeach,
            mid = RexxColors.EmberOrange,
            deep = Color(0xFF301606),
            halo = RexxColors.AmberGlow.copy(alpha = 0.52f),
            glyph = Color.White,
            desc = "Command completed."
        )
        AssistantState.ERROR -> OrbPalette(
            core = Color(0xFFFF8595),
            mid = RexxColors.CrimsonRed,
            deep = Color(0xFF3B060F),
            halo = RexxColors.CrimsonRed.copy(alpha = 0.46f),
            glyph = Color.White,
            desc = "Something went wrong. Tap to try again."
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = palette.desc }
            .pointerInput(rich) {
                if (rich) {
                    detectDragGestures(
                        onDragEnd = { tiltX = 0f; tiltY = 0f },
                        onDragCancel = { tiltX = 0f; tiltY = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        tiltX = (tiltX + dragAmount.x * 0.08f).coerceIn(-12f, 12f)
                        tiltY = (tiltY - dragAmount.y * 0.08f).coerceIn(-12f, 12f)
                    }
                }
            }
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
                rotationY = animTiltX
                rotationX = animTiltY
                cameraDistance = 12f * density
            }
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val orbRadius = minOf(w, h) * 0.34f

            // Outer ambient glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.halo, Color.Transparent),
                    center = center,
                    radius = orbRadius * (1.68f + if (state == AssistantState.LISTENING) smoothAmp * 0.2f else 0f)
                ),
                radius = orbRadius * (1.68f + if (state == AssistantState.LISTENING) smoothAmp * 0.2f else 0f),
                center = center
            )

            // Live expanding soundwave rings in LISTENING and SPEAKING
            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                val amp = if (state == AssistantState.LISTENING) smoothAmp.coerceIn(0.10f, 1f) else 0.55f
                for (i in 0..1) {
                    val phase = ((spinDeg / 360f) + i * 0.5f) % 1f
                    val ringR = orbRadius * (1.03f + phase * (0.34f + amp * 0.26f))
                    drawCircle(
                        color = palette.mid.copy(alpha = (1f - phase) * (0.55f + 0.35f * amp)),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = (3f + amp * 3.5f))
                    )
                }
            }

            // Rotating energy rim
            rotate(degrees = spinDeg, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.core.copy(alpha = if (state == AssistantState.THINKING) 0.95f else 0.62f),
                            palette.mid.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = orbRadius * 1.24f,
                    center = center,
                    style = Stroke(width = if (state == AssistantState.THINKING) 6f else 3.5f)
                )
            }

            // 3D sphere shading
            val lightSpot = Offset(
                center.x - orbRadius * 0.28f + animTiltX * 1.4f,
                center.y - orbRadius * 0.32f - animTiltY * 1.4f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.core, palette.mid, palette.deep, RexxColors.ObsidianBlack),
                    center = lightSpot,
                    radius = orbRadius * 1.46f
                ),
                radius = orbRadius,
                center = center
            )

            // Real luxury fur texture clipped inside the orb with subtle lighting overlay
            val sphereClip = Path().apply {
                addOval(Rect(center = center, radius = orbRadius))
            }
            clipPath(sphereClip) {
                drawImage(
                    image = furTexture,
                    dstOffset = IntOffset(
                        (center.x - orbRadius).roundToInt(),
                        (center.y - orbRadius).roundToInt()
                    ),
                    dstSize = IntSize(
                        (orbRadius * 2f).roundToInt(),
                        (orbRadius * 2f).roundToInt()
                    ),
                    alpha = if (rich) 0.34f else 0.18f
                )

                // Specular highlight dome
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(center.x - orbRadius * 0.34f, center.y - orbRadius * 0.36f),
                        radius = orbRadius * 0.56f
                    ),
                    radius = orbRadius * 0.56f,
                    center = Offset(center.x - orbRadius * 0.34f, center.y - orbRadius * 0.36f)
                )
            }

            // Thin crisp outer rim
            drawCircle(
                color = palette.core.copy(alpha = 0.72f),
                radius = orbRadius,
                center = center,
                style = Stroke(width = 2.4f)
            )

            // Center animated glyph / voice waveform
            val eyeOffsetX = orbRadius * 0.28f + animTiltX * 0.8f
            val eyeY = center.y - orbRadius * 0.04f - animTiltY * 0.5f

            when (state) {
                AssistantState.SPEAKING -> {
                    val barSpacing = orbRadius * 0.19f
                    for (i in -2..2) {
                        val ph = (spinDeg * 0.085f) + i * 1.15f
                        val barHalf = orbRadius * (0.10f + 0.18f * abs(sin(ph)))
                        val bx = center.x + i * barSpacing
                        drawLine(
                            color = palette.glyph,
                            start = Offset(bx, center.y - barHalf),
                            end = Offset(bx, center.y + barHalf),
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                AssistantState.LISTENING -> {
                    val amp = smoothAmp.coerceIn(0.14f, 1f)
                    val barSpacing = orbRadius * 0.18f
                    for (i in -2..2) {
                        val ph = (spinDeg * 0.095f) + i * 1.1f
                        val centerBoost = 1f - abs(i) * 0.16f
                        val barHalf = orbRadius * (0.09f + 0.28f * amp * (0.55f + 0.45f * abs(sin(ph))) * centerBoost)
                        val bx = center.x + i * barSpacing
                        drawLine(
                            color = palette.glyph,
                            start = Offset(bx, center.y - barHalf),
                            end = Offset(bx, center.y + barHalf),
                            strokeWidth = 7.5f,
                            cap = StrokeCap.Round
                        )
                    }
                    val arcR = orbRadius * 1.12f
                    drawArc(
                        color = palette.core.copy(alpha = 0.72f),
                        startAngle = -36f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcR, center.y - arcR),
                        size = Size(arcR * 2, arcR * 2),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = palette.core.copy(alpha = 0.72f),
                        startAngle = 144f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcR, center.y - arcR),
                        size = Size(arcR * 2, arcR * 2),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }
                AssistantState.THINKING -> {
                    for (i in 0..2) {
                        val angle = Math.toRadians((spinDeg + i * 120.0))
                        val dx = center.x + (cos(angle) * orbRadius * 0.28f).toFloat()
                        val dy = center.y + (sin(angle) * orbRadius * 0.16f).toFloat()
                        drawCircle(color = palette.glyph, radius = orbRadius * 0.08f, center = Offset(dx, dy))
                    }
                }
                AssistantState.SUCCESS -> {
                    val checkPath = Path().apply {
                        moveTo(center.x - orbRadius * 0.26f, center.y + orbRadius * 0.02f)
                        lineTo(center.x - orbRadius * 0.06f, center.y + orbRadius * 0.22f)
                        lineTo(center.x + orbRadius * 0.28f, center.y - orbRadius * 0.18f)
                    }
                    drawPath(
                        path = checkPath,
                        color = palette.glyph,
                        style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                AssistantState.ERROR -> {
                    val d = orbRadius * 0.20f
                    drawLine(
                        color = palette.glyph,
                        start = Offset(center.x - d, center.y - d),
                        end = Offset(center.x + d, center.y + d),
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = palette.glyph,
                        start = Offset(center.x + d, center.y - d),
                        end = Offset(center.x - d, center.y + d),
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )
                }
                AssistantState.IDLE -> {
                    listOf(-1f, 1f).forEach { dir ->
                        val ex = center.x + dir * eyeOffsetX
                        drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = orbRadius * 0.105f, center = Offset(ex, eyeY))
                        drawCircle(color = Color.White, radius = orbRadius * 0.042f, center = Offset(ex - 4f, eyeY - 4f))
                    }
                }
            }
        }
    }
}

private data class OrbPalette(
    val core: Color,
    val mid: Color,
    val deep: Color,
    val halo: Color,
    val glyph: Color,
    val desc: String
)
