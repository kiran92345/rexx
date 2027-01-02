package com.rexx.agent.core.designsystem.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.rexx.agent.core.designsystem.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val furBitmapCache = mutableMapOf<String, ImageBitmap>()

/**
 * Loads the real luxury fur texture asset (`rexx_fur_dark` / `rexx_fur_light`)
 * from `res/drawable-nodpi/`. Automatically falls back to a tiny lightweight
 * static micro-grain bitmap on Lite mode, low-end fallback, or decode error.
 * Cached in memory so multiple screens and the Home orb share a single decode.
 */
@Composable
fun rememberFurTextureBitmap(
    isDark: Boolean,
    richDetail: Boolean,
    sizePx: Int = if (richDetail) 512 else 128
): ImageBitmap {
    val context = LocalContext.current
    return remember(isDark, richDetail, sizePx) {
        val key = "$isDark:$richDetail:$sizePx"
        synchronized(furBitmapCache) {
            furBitmapCache[key]?.let { return@remember it }
        }
        val bitmap = if (richDetail) {
            val resId = if (isDark) R.drawable.rexx_fur_dark else R.drawable.rexx_fur_light
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inSampleSize = if (sizePx >= 512) 2 else 4
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }.getOrNull()?.asImageBitmap()
        } else {
            null
        } ?: buildStaticFallbackTexture(isDark = isDark, sizePx = 96).asImageBitmap()

        synchronized(furBitmapCache) {
            furBitmapCache[key] = bitmap
        }
        bitmap
    }
}

private fun buildStaticFallbackTexture(isDark: Boolean, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(
        if (isDark) android.graphics.Color.rgb(12, 15, 22)
        else android.graphics.Color.rgb(245, 247, 250)
    )
    val random = Random(seed = 202612)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.1f
    }
    repeat(110) {
        val sx = random.nextFloat() * sizePx
        val sy = random.nextFloat() * sizePx
        val angle = -0.7 + random.nextDouble() * 1.4
        val len = 3f + random.nextFloat() * 5f
        val alpha = 8 + random.nextInt(14)
        paint.color = if (isDark) {
            android.graphics.Color.argb(alpha, 142, 180, 255)
        } else {
            android.graphics.Color.argb(alpha, 55, 78, 118)
        }
        canvas.drawLine(sx, sy, sx + (cos(angle) * len).toFloat(), sy + (sin(angle) * len).toFloat(), paint)
    }
    return bitmap
}
