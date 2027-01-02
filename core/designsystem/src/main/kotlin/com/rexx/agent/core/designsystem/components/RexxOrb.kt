package com.rexx.agent.core.designsystem.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.theme.RexxColors
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.AssistantState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * AGSL domain-warped liquid-glass plasma shader (Android 13+ / API 33+).
 * Renders volumetric iridescent silk ribbons swirling inside a 3D optical sphere
 * with Fresnel chromatic dispersion, specular dome reflection, and inner depth.
 */
private const val LIQUID_ORB_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float uAmp;
uniform float uWave;
uniform float3 uColorA;
uniform float3 uColorB;
uniform float3 uColorC;
uniform float3 uHighlight;
uniform float2 uTilt;

float2 rot2(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}

half4 main(float2 fragCoord) {
    float2 minDim = float2(min(uResolution.x, uResolution.y));
    float2 uv = (fragCoord - 0.5 * uResolution) / (minDim * 0.5);
    float dist = length(uv);

    // Subtle organic liquid wobble tied to voice amplitude
    float angle = atan(uv.y, uv.x);
    float wobble = (0.008 + uAmp * 0.032) * (
        0.55 * sin(angle * 3.0 + uTime * 1.4) +
        0.30 * cos(angle * 5.0 - uTime * 1.9) +
        0.15 * sin(angle * 2.0 + uTime * 0.9)
    );
    float sphereR = 0.72 + wobble;

    // Wide soft outer optical bloom on the surrounding obsidian canvas
    float bloom = exp(-max(dist - sphereR, 0.0) * 4.4) * (0.42 + uAmp * 0.24);
    float3 bloomColor = mix(uColorA, uColorB, 0.5 + 0.5 * sin(angle * 2.0 + uTime * 0.7));
    float edgeMask = smoothstep(sphereR + 0.008, sphereR - 0.012, dist);

    // Sphere normal for true 3D shading + parallax tilt
    float2 sUv = uv / sphereR;
    float r2 = clamp(dot(sUv, sUv), 0.0, 1.0);
    float z = sqrt(max(1.0 - r2, 0.0001));
    float3 n = normalize(float3(sUv.x + uTilt.x * 0.18, sUv.y + uTilt.y * 0.18, z));

    // Refracted interior domain-warped coordinates
    float2 p = n.xy * 1.45;
    float t = uTime * 0.72;
    float2 q = p;
    q += 0.38 * float2(sin(q.y * 2.4 + t), cos(q.x * 2.1 - t * 0.85));
    q = rot2(q, 0.35 * sin(t * 0.42));
    q += 0.26 * float2(cos(q.y * 3.6 - t * 1.15), sin(q.x * 3.1 + t * 0.95));

    // Optical silk bands (intersecting glowing ribbons inside deep dark glass)
    float w1 = sin(q.x * 2.8 + q.y * 1.9 + t * 1.1);
    float w2 = cos(q.y * 3.2 - q.x * 2.1 - t * 0.95);
    float w3 = sin(length(q) * 4.2 - t * 1.6);

    float bandA = smoothstep(-0.35, 0.88, w1);
    float bandB = smoothstep(-0.30, 0.92, w2);
    float caustic = pow(clamp(0.5 + 0.5 * w3, 0.0, 1.0), 3.0);

    // Base deep sapphire-obsidian glass interior
    float3 interior = float3(0.025, 0.032, 0.068);
    interior += uColorA * bandA * 0.85;
    interior += uColorB * bandB * 0.82;
    interior += uColorC * (0.35 + 0.65 * caustic) * (1.0 - r2 * 0.45) * 0.75;

    // Bright pearlescent inner caustic heart
    float coreDist = length(n.xy - float2(-0.12 + 0.14 * sin(t * 1.1), -0.15 + 0.10 * cos(t * 0.9)));
    float heart = exp(-coreDist * coreDist * 4.8);
    interior += uHighlight * heart * (0.48 + uAmp * 0.32);

    // Subtle internal acoustic silk wave filament during Listening / Speaking
    if (uWave > 0.01) {
        float env = smoothstep(0.92, 0.12, abs(sUv.x));
        float wy1 = sin(sUv.x * 6.5 + uTime * 5.0) * (0.11 + uAmp * 0.18) * env;
        float wy2 = sin(sUv.x * 9.0 - uTime * 3.8 + 1.6) * (0.07 + uAmp * 0.12) * env;
        float line1 = exp(-abs(sUv.y - wy1) * 34.0) * env;
        float line2 = exp(-abs(sUv.y - wy2) * 42.0) * env * 0.65;
        interior += mix(uHighlight, float3(1.0), 0.7) * (line1 + line2) * uWave;
    }

    // Real Fresnel chromatic dispersion rim (cyan left, white top, violet right)
    float fresnel = pow(1.0 - clamp(n.z, 0.0, 1.0), 3.1);
    float3 disp = mix(uColorC, uColorB, 0.5 + 0.5 * sUv.x);
    disp = mix(disp, float3(1.0), smoothstep(0.1, -0.7, sUv.y) * 0.55);
    interior += disp * fresnel * 1.25;

    // Crisp upper-left studio specular lens reflection
    float3 lightDir = normalize(float3(-0.48, -0.62, 0.62));
    float spec = pow(max(dot(n, lightDir), 0.0), 18.0);
    float specSharp = pow(max(dot(n, lightDir), 0.0), 64.0);
    interior += float3(1.0) * (spec * 0.28 + specSharp * 0.58);

    // Lower hemisphere subtle bounce caustic for 3D weight
    float bounce = pow(max(sUv.y, 0.0), 3.0) * (0.20 + fresnel * 0.35);
    interior += mix(uColorA, uColorC, 0.5) * bounce;

    // Soft edge antialiasing and premultiplied bloom composition
    float3 rgb = mix(bloomColor * bloom, interior, edgeMask);
    float alpha = clamp(max(edgeMask, bloom * 0.85), 0.0, 1.0);
    return half4(clamp(rgb, 0.0, 1.0) * alpha, alpha);
}
"""

/**
 * Flagship iridescent liquid-light voice sphere.
 * - Android 13+ (API 33+): Real-time GPU AGSL domain-warped liquid plasma shader
 *   with Fresnel chromatic dispersion and optical specular dome.
 * - Android 8–12 (API 26–32): Layered Screen-blended Lissajous silk-ribbon glass fallback.
 * Automatically renders a calm static glass sphere when Lite / Reduce-Motion is active.
 */
@Composable
fun RexxOrb(
    state: AssistantState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 260.dp,
    amplitude: Float = 0f
) {
    val ext = RexxThemeDefaults.colors
    val rich = RexxThemeDefaults.motion.useRichEffects
    val haptics = LocalHapticFeedback.current

    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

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
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 340f),
        label = "orbAmp"
    )

    val paletteTarget = remember(state) { orbPaletteFor(state) }
    val c1 by animateColorAsState(paletteTarget.lobeA, tween(600, easing = FastOutSlowInEasing), label = "orbC1")
    val c2 by animateColorAsState(paletteTarget.lobeB, tween(600, easing = FastOutSlowInEasing), label = "orbC2")
    val c3 by animateColorAsState(paletteTarget.lobeC, tween(600, easing = FastOutSlowInEasing), label = "orbC3")
    val coreHighlight by animateColorAsState(paletteTarget.highlight, tween(500, easing = FastOutSlowInEasing), label = "orbHi")

    val waveStrength by animateFloatAsState(
        targetValue = if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) 1f else 0f,
        animationSpec = tween(350),
        label = "orbWave"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "liquidOrbAnim")
    val flowPhase by if (rich) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.THINKING -> 4600
                        AssistantState.LISTENING -> 5400
                        AssistantState.SPEAKING -> 4800
                        else -> 9800
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbFlow"
        )
    } else {
        remember { mutableFloatStateOf(0.85f) }
    }

    val breathe by if (rich) {
        infiniteTransition.animateFloat(
            initialValue = 0.975f,
            targetValue = when (state) {
                AssistantState.LISTENING -> 1.045f + smoothAmp * 0.04f
                AssistantState.SPEAKING -> 1.035f
                AssistantState.THINKING -> 1.022f
                else -> 1.014f
            },
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        AssistantState.LISTENING -> 640
                        AssistantState.SPEAKING -> 520
                        AssistantState.THINKING -> 960
                        else -> 2800
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbBreathe"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val shaderHolder = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_ORB_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val wavePath = remember { Path() }
    val blobPath = remember { Path() }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = paletteTarget.desc }
            .pointerInput(rich) {
                if (rich) {
                    detectDragGestures(
                        onDragEnd = { tiltX = 0f; tiltY = 0f },
                        onDragCancel = { tiltX = 0f; tiltY = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        tiltX = (tiltX + dragAmount.x * 0.06f).coerceIn(-10f, 10f)
                        tiltY = (tiltY - dragAmount.y * 0.06f).coerceIn(-10f, 10f)
                    }
                }
            }
            .graphicsLayer {
                scaleX = breathe
                scaleY = breathe
                rotationY = animTiltX
                rotationX = animTiltY
                cameraDistance = 14f * density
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHolder != null) {
            AgslOrbCanvas(
                shader = shaderHolder,
                size = size,
                time = flowPhase,
                amplitude = if (state == AssistantState.LISTENING) smoothAmp else if (state == AssistantState.SPEAKING) 0.42f else 0.06f,
                waveStrength = waveStrength,
                c1 = c1,
                c2 = c2,
                c3 = c3,
                highlight = coreHighlight,
                tiltX = animTiltX / 10f,
                tiltY = animTiltY / 10f,
                showSuccessCheck = state == AssistantState.SUCCESS,
                wavePath = wavePath
            )
        } else {
            Canvas(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                drawSilkRibbonOrbFallback(
                    state = state,
                    rich = rich,
                    isDark = ext.isDark,
                    flowPhase = flowPhase,
                    smoothAmp = smoothAmp,
                    c1 = c1,
                    c2 = c2,
                    c3 = c3,
                    coreHighlight = coreHighlight,
                    tiltX = animTiltX,
                    tiltY = animTiltY,
                    blobPath = blobPath,
                    wavePath = wavePath
                )
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslOrbCanvas(
    shader: RuntimeShader,
    size: Dp,
    time: Float,
    amplitude: Float,
    waveStrength: Float,
    c1: Color,
    c2: Color,
    c3: Color,
    highlight: Color,
    tiltX: Float,
    tiltY: Float,
    showSuccessCheck: Boolean,
    wavePath: Path
) {
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = Modifier.size(size)) {
        shader.setFloatUniform("uResolution", this.size.width, this.size.height)
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uAmp", amplitude)
        shader.setFloatUniform("uWave", waveStrength)
        shader.setFloatUniform("uColorA", c1.red, c1.green, c1.blue)
        shader.setFloatUniform("uColorB", c2.red, c2.green, c2.blue)
        shader.setFloatUniform("uColorC", c3.red, c3.green, c3.blue)
        shader.setFloatUniform("uHighlight", highlight.red, highlight.green, highlight.blue)
        shader.setFloatUniform("uTilt", tiltX, tiltY)
        drawRect(brush = brush)

        if (showSuccessCheck) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = minOf(this.size.width, this.size.height) * 0.34f
            wavePath.reset()
            wavePath.moveTo(center.x - r * 0.22f, center.y + r * 0.02f)
            wavePath.lineTo(center.x - r * 0.04f, center.y + r * 0.20f)
            wavePath.lineTo(center.x + r * 0.25f, center.y - r * 0.16f)
            drawPath(
                path = wavePath,
                color = Color.White.copy(alpha = 0.96f),
                style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

private fun DrawScope.drawSilkRibbonOrbFallback(
    state: AssistantState,
    rich: Boolean,
    isDark: Boolean,
    flowPhase: Float,
    smoothAmp: Float,
    c1: Color,
    c2: Color,
    c3: Color,
    coreHighlight: Color,
    tiltX: Float,
    tiltY: Float,
    blobPath: Path,
    wavePath: Path
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseR = minOf(size.width, size.height) * 0.35f
    val wobble = if (rich) {
        when (state) {
            AssistantState.LISTENING -> 0.026f + smoothAmp * 0.036f
            AssistantState.SPEAKING -> 0.024f
            AssistantState.THINKING -> 0.016f
            else -> 0.008f
        }
    } else 0f

    // 1. Ambient outer optical spill
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                c1.copy(alpha = if (isDark) 0.40f else 0.24f),
                c2.copy(alpha = if (isDark) 0.16f else 0.09f),
                Color.Transparent
            ),
            center = center,
            radius = baseR * 1.56f
        ),
        radius = baseR * 1.56f,
        center = center
    )

    buildOrganicBlobPath(blobPath, center, baseR, flowPhase, wobble)

    clipPath(blobPath) {
        // Deep glass core backing
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF101730), Color(0xFF060812), Color(0xFF020306)),
                center = center,
                radius = baseR * 1.24f
            )
        )

        val pShiftX = tiltX * 1.5f
        val pShiftY = -tiltY * 1.5f

        // 2. Volumetric Screen-blended plasma lobes
        val lobes = listOf(
            Triple(Offset(center.x + cos(flowPhase) * baseR * 0.34f + pShiftX, center.y + sin(flowPhase) * baseR * 0.28f + pShiftY), baseR * 1.02f, c1.copy(alpha = 0.90f)),
            Triple(Offset(center.x + cos(-flowPhase + 2.1f) * baseR * 0.38f + pShiftX * 0.5f, center.y + sin(-flowPhase + 2.1f) * baseR * 0.36f + pShiftY * 0.5f), baseR * 0.94f, c2.copy(alpha = 0.86f)),
            Triple(Offset(center.x + sin(flowPhase * 1.4f + 4.1f) * baseR * 0.30f - pShiftX * 0.4f, center.y + cos(flowPhase * 1.4f + 4.1f) * baseR * 0.34f - pShiftY * 0.4f), baseR * 0.86f, c3.copy(alpha = 0.82f)),
            Triple(Offset(center.x - baseR * 0.14f + sin(flowPhase * 2f) * baseR * 0.10f, center.y - baseR * 0.16f + cos(flowPhase * 2f) * baseR * 0.08f), baseR * 0.65f, coreHighlight.copy(alpha = 0.58f))
        )
        for ((lCenter, lR, lCol) in lobes) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(lCol, lCol.copy(alpha = lCol.alpha * 0.35f), Color.Transparent),
                    center = lCenter,
                    radius = lR
                ),
                radius = lR,
                center = lCenter,
                blendMode = BlendMode.Screen
            )
        }

        // 3. Intersecting Lissajous silk ribbons (Siri-inspired overlapping caustics)
        val ribbonBrush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), coreHighlight, Color.White.copy(alpha = 0.85f), Color.Transparent),
            startX = center.x - baseR * 0.92f,
            endX = center.x + baseR * 0.92f
        )
        val ribbonAmpBoost = when (state) {
            AssistantState.LISTENING -> 1.15f + smoothAmp * 0.85f
            AssistantState.SPEAKING -> 1.35f
            AssistantState.THINKING -> 0.95f
            else -> 0.55f
        }
        for (layer in 0..3) {
            val lAmp = baseR * (0.14f + layer * 0.045f) * ribbonAmpBoost
            val freq = 1.6f + layer * 0.65f
            val shift = flowPhase * (1.8f - layer * 0.35f) + layer * 1.55f
            wavePath.reset()
            val steps = 44
            for (s in 0..steps) {
                val u = s / steps.toFloat()
                val x = center.x - baseR * 0.92f + u * baseR * 1.84f
                val env = sin(u * PI).toFloat()
                val y = center.y + sin(u * PI.toFloat() * freq + shift) * lAmp * env * env
                if (s == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                brush = ribbonBrush,
                style = Stroke(width = if (layer == 0) 4.5f else 2.2f, cap = StrokeCap.Round),
                alpha = if (layer == 0) 0.72f else 0.34f,
                blendMode = BlendMode.Screen
            )
        }

        if (state == AssistantState.SUCCESS) {
            wavePath.reset()
            wavePath.moveTo(center.x - baseR * 0.22f, center.y + baseR * 0.02f)
            wavePath.lineTo(center.x - baseR * 0.04f, center.y + baseR * 0.20f)
            wavePath.lineTo(center.x + baseR * 0.25f, center.y - baseR * 0.16f)
            drawPath(wavePath, Color.White.copy(alpha = 0.96f), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // 4. Studio glass specular dome
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(center.x - baseR * 0.28f, center.y - baseR * 0.36f),
                radius = baseR * 0.52f
            ),
            topLeft = Offset(center.x - baseR * 0.62f, center.y - baseR * 0.72f),
            size = Size(baseR * 0.86f, baseR * 0.54f)
        )
    }

    // 5. Triple-pass chromatic dispersion Fresnel rim (cyan / white / violet)
    drawPath(
        path = blobPath,
        brush = Brush.linearGradient(
            colors = listOf(c3.copy(alpha = 0.55f), Color.White.copy(alpha = 0.76f), c2.copy(alpha = 0.62f), c1.copy(alpha = 0.35f)),
            start = Offset(center.x - baseR, center.y - baseR),
            end = Offset(center.x + baseR, center.y + baseR)
        ),
        style = Stroke(width = 2.6f)
    )
}

private fun buildOrganicBlobPath(
    path: Path,
    center: Offset,
    radius: Float,
    phase: Float,
    wobble: Float
) {
    path.reset()
    val segments = 60
    for (i in 0..segments) {
        val theta = (i.toFloat() / segments) * (PI * 2.0).toFloat()
        val deform = 1f + wobble * (
            0.55f * sin(theta * 3f + phase) +
                0.30f * cos(theta * 5f - phase * 1.4f) +
                0.15f * sin(theta * 2f + phase * 0.8f)
            )
        val r = radius * deform
        val x = center.x + cos(theta) * r
        val y = center.y + sin(theta) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

private data class LiquidOrbPalette(
    val lobeA: Color,
    val lobeB: Color,
    val lobeC: Color,
    val highlight: Color,
    val desc: String
)

private fun orbPaletteFor(state: AssistantState): LiquidOrbPalette = when (state) {
    AssistantState.IDLE -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraSapphire,
        lobeB = RexxColors.AuroraViolet,
        lobeC = RexxColors.AuroraCyan,
        highlight = Color(0xFFEAF2FF),
        desc = "REXX is ready. Tap to speak."
    )
    AssistantState.LISTENING -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraMint,
        lobeB = RexxColors.AuroraCyan,
        lobeC = RexxColors.AuroraSapphire,
        highlight = Color(0xFFEAFFFF),
        desc = "REXX is listening."
    )
    AssistantState.THINKING -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraViolet,
        lobeB = RexxColors.AuroraMagenta,
        lobeC = RexxColors.AuroraSapphire,
        highlight = Color(0xFFFCEBFF),
        desc = "REXX is thinking."
    )
    AssistantState.SPEAKING -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraSky,
        lobeB = RexxColors.AuroraOrchid,
        lobeC = RexxColors.AuroraSapphire,
        highlight = Color.White,
        desc = "REXX is speaking."
    )
    AssistantState.SUCCESS -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraEmerald,
        lobeB = RexxColors.AuroraTeal,
        lobeC = RexxColors.AuroraCyan,
        highlight = Color(0xFFEAFFF8),
        desc = "Command completed."
    )
    AssistantState.ERROR -> LiquidOrbPalette(
        lobeA = RexxColors.AuroraRose,
        lobeB = RexxColors.AuroraCrimson,
        lobeC = RexxColors.AuroraViolet,
        highlight = Color(0xFFFFE6EA),
        desc = "Something went wrong. Tap to try again."
    )
}
