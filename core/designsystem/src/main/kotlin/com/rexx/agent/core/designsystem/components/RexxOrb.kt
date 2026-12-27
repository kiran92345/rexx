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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Animated 3D-shaded REXX orb/mascot with subtle procedural fur overlay,
 * drag parallax tilt, spring physics, and adaptive fallback for older hardware.
 */
@Composable
fun RexxOrb(
    state: AssistantState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp
) {
    val ext = RexxThemeDefaults.colors
    val motion = RexxThemeDefaults.motion
    val rich = motion.useRichEffects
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

    val infiniteTransition = rememberInfiniteTransition(label = "rexxOrbAnim")
    val pulse by if (rich) {
        infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = when (state) {
                AssistantState.LISTENING -> 1.07f
                AssistantState.SPEAKING -> 1.05f
                AssistantState.THINKING -> 1.02f
                AssistantState.ERROR -> 1.03f
                else -> 1.01f
            },
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.LISTENING -> 650
                        AssistantState.SPEAKING -> 500
                        AssistantState.THINKING -> 900
                        else -> 2100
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
                        AssistantState.THINKING -> 2200
                        AssistantState.LISTENING -> 5000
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

    val (coreColor, midColor, haloColor, description) = when (state) {
        AssistantState.IDLE -> OrbPalette(
            core = RexxColors.MintGlow,
            mid = RexxColors.EmeraldCore,
            halo = RexxColors.NeonEmerald.copy(alpha = 0.28f),
            desc = "REXX is idle. Tap to listen."
        )
        AssistantState.LISTENING -> OrbPalette(
            core = RexxColors.NeonLime,
            mid = RexxColors.NeonEmerald,
            halo = RexxColors.NeonLime.copy(alpha = 0.48f),
            desc = "REXX is listening."
        )
        AssistantState.THINKING -> OrbPalette(
            core = Color(0xFFB5FFDA),
            mid = Color(0xFF0A8761),
            halo = RexxColors.MintGlow.copy(alpha = 0.42f),
            desc = "REXX is thinking."
        )
        AssistantState.SPEAKING -> OrbPalette(
            core = RexxColors.NeonLime,
            mid = RexxColors.EmeraldCore,
            halo = RexxColors.NeonEmerald.copy(alpha = 0.42f),
            desc = "REXX is speaking."
        )
        AssistantState.SUCCESS -> OrbPalette(
            core = Color(0xFF9BFFBA),
            mid = Color(0xFF0FB36A),
            halo = RexxColors.NeonLime.copy(alpha = 0.50f),
            desc = "Command completed."
        )
        AssistantState.ERROR -> OrbPalette(
            core = Color(0xFFFFBBA8),
            mid = Color(0xFFB8432E),
            halo = Color(0xFFFF8F7A).copy(alpha = 0.38f),
            desc = "Something went wrong. Tap to try again."
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
            .pointerInput(rich) {
                if (rich) {
                    detectDragGestures(
                        onDragEnd = {
                            tiltX = 0f
                            tiltY = 0f
                        },
                        onDragCancel = {
                            tiltX = 0f
                            tiltY = 0f
                        }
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
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val orbRadius = (minOf(w, h) * 0.34f)

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor, Color.Transparent),
                    center = center,
                    radius = orbRadius * 1.65f
                ),
                radius = orbRadius * 1.65f,
                center = center
            )

            // Orbiting energy ring
            rotate(degrees = spinDeg, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            coreColor.copy(alpha = if (state == AssistantState.THINKING) 0.92f else 0.55f),
                            midColor.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = orbRadius * 1.24f,
                    center = center,
                    style = Stroke(width = if (state == AssistantState.LISTENING) 5f else 3f)
                )
            }

            // 3D sphere shading
            val lightSpot = Offset(
                center.x - orbRadius * 0.30f + animTiltX * 1.4f,
                center.y - orbRadius * 0.34f - animTiltY * 1.4f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreColor, midColor, RexxColors.ForestDeep),
                    center = lightSpot,
                    radius = orbRadius * 1.42f
                ),
                radius = orbRadius,
                center = center
            )

            // Soft fur texture clipped inside sphere (sparingly layered)
            val sphereClip = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center = center,
                        radius = orbRadius
                    )
                )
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
                    alpha = if (rich) 0.36f else 0.20f
                )

                // Specular rim reflection
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(center.x - orbRadius * 0.34f, center.y - orbRadius * 0.36f),
                        radius = orbRadius * 0.52f
                    ),
                    radius = orbRadius * 0.52f,
                    center = Offset(center.x - orbRadius * 0.34f, center.y - orbRadius * 0.36f)
                )
            }

            // Friendly mascot "eyes" reacting to state
            val eyeOffsetX = orbRadius * 0.30f + animTiltX * 0.9f
            val eyeY = center.y - orbRadius * 0.04f - animTiltY * 0.6f
            val eyeColor = RexxColors.ForestNight.copy(alpha = 0.85f)
            val eyeGlow = Color.White.copy(alpha = 0.85f)

            when (state) {
                AssistantState.SPEAKING -> {
                    val barCount = 5
                    val barSpacing = orbRadius * 0.18f
                    for (i in 0 until barCount) {
                        val phase = (spinDeg * 0.09f) + i * 1.15f
                        val barHalf = orbRadius * (0.09f + 0.12f * kotlin.math.abs(sin(phase)))
                        val bx = center.x + (i - 2) * barSpacing
                        drawLine(
                            color = eyeColor,
                            start = Offset(bx, center.y - barHalf),
                            end = Offset(bx, center.y + barHalf),
                            strokeWidth = 7f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
                AssistantState.LISTENING -> {
                    listOf(-1f, 1f).forEach { dir ->
                        val ex = center.x + dir * eyeOffsetX
                        drawCircle(color = eyeColor, radius = orbRadius * 0.11f, center = Offset(ex, eyeY))
                        drawCircle(color = eyeGlow, radius = orbRadius * 0.038f, center = Offset(ex - 4f, eyeY - 4f))
                    }
                    // Subtle sound wave arcs
                    val waveR = orbRadius * 1.12f
                    drawArc(
                        color = coreColor.copy(alpha = 0.65f),
                        startAngle = -35f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - waveR, center.y - waveR),
                        size = androidx.compose.ui.geometry.Size(waveR * 2, waveR * 2),
                        style = Stroke(width = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                    drawArc(
                        color = coreColor.copy(alpha = 0.65f),
                        startAngle = 145f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - waveR, center.y - waveR),
                        size = androidx.compose.ui.geometry.Size(waveR * 2, waveR * 2),
                        style = Stroke(width = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
                AssistantState.THINKING -> {
                    for (i in 0..2) {
                        val angle = Math.toRadians((spinDeg + i * 120.0))
                        val dx = center.x + (cos(angle) * orbRadius * 0.28f).toFloat()
                        val dy = center.y + (sin(angle) * orbRadius * 0.16f).toFloat()
                        drawCircle(color = eyeColor, radius = orbRadius * 0.075f, center = Offset(dx, dy))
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
                        color = eyeColor,
                        style = Stroke(
                            width = 9f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    )
                }
                AssistantState.ERROR -> {
                    val d = orbRadius * 0.19f
                    drawLine(
                        color = Color(0xFF420D05),
                        start = Offset(center.x - d, center.y - d),
                        end = Offset(center.x + d, center.y + d),
                        strokeWidth = 9f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF420D05),
                        start = Offset(center.x + d, center.y - d),
                        end = Offset(center.x - d, center.y + d),
                        strokeWidth = 9f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
                AssistantState.IDLE -> {
                    listOf(-1f, 1f).forEach { dir ->
                        val ex = center.x + dir * eyeOffsetX
                        drawCircle(color = eyeColor, radius = orbRadius * 0.09f, center = Offset(ex, eyeY))
                        drawCircle(color = eyeGlow, radius = orbRadius * 0.03f, center = Offset(ex - 3f, eyeY - 3f))
                    }
                }
            }
        }
    }
}

private data class OrbPalette(
    val core: Color,
    val mid: Color,
    val halo: Color,
    val desc: String
)
