package com.rexx.agent.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults

/**
 * Soft dual-shadow neumorphic modifier. On Lite/fallback devices it skips blurred
 * shadows in favor of a clean high-contrast border + surface gradient to hold 60 fps.
 */
@Composable
fun Modifier.neumorphicSurface(
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 6.dp,
    containerColor: Color = RexxThemeDefaults.colors.neuSurface,
    accentRim: Color? = null
): Modifier {
    val ext = RexxThemeDefaults.colors
    val rich = RexxThemeDefaults.motion.useRichEffects
    val shape: Shape = RoundedCornerShape(cornerRadius)

    val shadowModifier = if (rich) {
        this.drawBehind {
            val radiusPx = cornerRadius.toPx()
            val offsetPx = elevation.toPx() * 0.65f
            val blurPx = elevation.toPx() * 1.35f

            drawIntoCanvas { canvas ->
                val lightPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        blurPx,
                        -offsetPx,
                        -offsetPx,
                        ext.neuShadowLight.copy(alpha = if (ext.isDark) 0.42f else 0.9f).toArgb()
                    )
                }
                val darkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        blurPx,
                        offsetPx,
                        offsetPx,
                        ext.neuShadowDark.copy(alpha = if (ext.isDark) 0.78f else 0.7f).toArgb()
                    )
                }
                canvas.nativeCanvas.drawRoundRect(
                    0f, 0f, size.width, size.height,
                    radiusPx, radiusPx,
                    lightPaint
                )
                canvas.nativeCanvas.drawRoundRect(
                    0f, 0f, size.width, size.height,
                    radiusPx, radiusPx,
                    darkPaint
                )
            }
        }
    } else {
        this
    }

    val rimColor = accentRim ?: if (ext.isDark) {
        ext.neuShadowLight.copy(alpha = 0.5f)
    } else {
        ext.neuShadowDark.copy(alpha = 0.55f)
    }

    return shadowModifier
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    containerColor.copy(alpha = 0.98f),
                    containerColor
                )
            )
        )
        .border(width = 1.dp, color = rimColor, shape = shape)
}

@Composable
fun RexxNeuCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 6.dp,
    containerColor: Color = RexxThemeDefaults.colors.neuSurface,
    accentRim: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .neumorphicSurface(
                cornerRadius = cornerRadius,
                elevation = elevation,
                containerColor = containerColor,
                accentRim = accentRim
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun RexxNeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = RexxThemeDefaults.colors.neuElevated,
    accentRim: Color? = RexxThemeDefaults.colors.accentPrimary.copy(alpha = 0.50f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val elevation by animateDpAsState(
        targetValue = if (pressed) 2.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "neuBtnElev"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .neumorphicSurface(
                cornerRadius = cornerRadius,
                elevation = elevation,
                containerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.55f),
                accentRim = if (enabled) accentRim else null
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content
    )
}
