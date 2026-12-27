package com.rexx.agent.feature.activation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class BatteryDrainSnapshot(
    val startPercent: Int,
    val startEpochMs: Long,
    val endPercent: Int,
    val endEpochMs: Long
) {
    val percentDropped: Int get() = (startPercent - endPercent).coerceAtLeast(0)
    val elapsedHours: Double get() = ((endEpochMs - startEpochMs).coerceAtLeast(1L)) / 3_600_000.0
    val estimatedPercentPerHour: Double get() = percentDropped / elapsedHours
}

/**
 * Play-safe battery optimisation guidance and simple drain measurement helper.
 * Opens the system Battery Optimization list (does NOT declare restricted
 * REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission).
 */
@Singleton
class BatteryGuideHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun currentBatteryPercent(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun buildBatteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildOverlaySettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    fun startFloatingButton() {
        runCatching {
            context.startService(Intent(context, FloatingButtonService::class.java))
        }
    }

    fun stopFloatingButton() {
        runCatching {
            context.startService(
                Intent(context, FloatingButtonService::class.java).apply {
                    action = FloatingButtonService.ACTION_STOP
                }
            )
        }
    }
}
