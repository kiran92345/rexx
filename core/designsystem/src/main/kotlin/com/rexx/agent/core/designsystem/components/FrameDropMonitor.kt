package com.rexx.agent.core.designsystem.components

import android.app.Activity
import android.os.Build
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Listens to frame durations on API 24+ and notifies when sustained frame drops
 * exceed 20ms (~<50fps) so visual effects downgrade cleanly to static fallback.
 */
@Composable
fun FrameDropMonitor(
    enabled: Boolean,
    onSustainedFrameDrop: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(enabled, context) {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return@DisposableEffect onDispose {}
        }
        val window: Window? = (context as? Activity)?.window
        if (window == null) {
            return@DisposableEffect onDispose {}
        }

        var slowStreak = 0
        var totalFrames = 0
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            totalFrames++
            if (totalNs > 24_000_000L) {
                slowStreak++
            } else {
                slowStreak = (slowStreak - 1).coerceAtLeast(0)
            }
            if (totalFrames >= 30 && slowStreak >= 12) {
                onSustainedFrameDrop()
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
        onDispose {
            try {
                window.removeOnFrameMetricsAvailableListener(listener)
            } catch (_: IllegalArgumentException) {
                // Already detached by the window lifecycle.
            }
        }
    }
}
