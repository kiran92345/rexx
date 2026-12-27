package com.rexx.agent.core.designsystem.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a lightweight, cached procedural fur micro-texture used sparingly
 * on the REXX orb and hero highlights. Falls back gracefully to a static soft
 * grain bitmap on low-end devices or when Reduce Motion / Lite mode is enabled.
 */
@Composable
fun rememberFurTextureBitmap(
    isDark: Boolean,
    richDetail: Boolean,
    sizePx: Int = if (richDetail) 192 else 96
): ImageBitmap {
    return remember(isDark, richDetail, sizePx) {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        val random = Random(seed = 202612)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        val strandCount = if (richDetail) 520 else 120
        val baseRgb = if (isDark) {
            Triple(165, 255, 210)
        } else {
            Triple(10, 120, 78)
        }

        repeat(strandCount) {
            val startX = random.nextFloat() * sizePx
            val startY = random.nextFloat() * sizePx
            val angle = -0.8 + random.nextDouble() * 1.6
            val length = if (richDetail) 5f + random.nextFloat() * 11f else 3f + random.nextFloat() * 5f
            val alpha = if (richDetail) 14 + random.nextInt(32) else 10 + random.nextInt(18)

            paint.strokeWidth = if (richDetail) 1.0f + random.nextFloat() * 0.9f else 1.2f
            paint.color = android.graphics.Color.argb(
                alpha,
                baseRgb.first,
                baseRgb.second,
                baseRgb.third
            )

            val endX = startX + (cos(angle) * length).toFloat()
            val endY = startY + (sin(angle) * length).toFloat()
            canvas.drawLine(startX, startY, endX, endY, paint)
        }

        bitmap.asImageBitmap()
    }
}
