package com.rexx.agent.feature.activation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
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

data class OemBatteryGuideInfo(
    val oemName: String,
    val title: String,
    val steps: List<String>,
    val note: String
)

/**
 * Pure manufacturer-to-guide mapper covering aggressive OEM background killers
 * requested in REXX v2: Xiaomi/MIUI/HyperOS, OnePlus, Vivo, Oppo/Realme, Samsung,
 * and Stock Android fallback.
 */
object OemBatteryGuide {
    fun guideFor(manufacturer: String?): OemBatteryGuideInfo {
        val m = manufacturer?.trim()?.lowercase().orEmpty()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemBatteryGuideInfo(
                oemName = "Xiaomi / Redmi / POCO (MIUI / HyperOS)",
                title = "Keep REXX alive on MIUI / HyperOS",
                steps = listOf(
                    "Open Settings → Apps → Manage apps → REXX.",
                    "Turn ON Autostart (or Background autostart).",
                    "Open Battery saver → select No restrictions.",
                    "In Recent Apps, long-press REXX and tap Lock (padlock icon)."
                ),
                note = "MIUI/HyperOS aggressively stops background listeners unless Autostart + No restrictions are enabled."
            )
            m.contains("oneplus") -> OemBatteryGuideInfo(
                oemName = "OnePlus (OxygenOS)",
                title = "Keep REXX alive on OnePlus",
                steps = listOf(
                    "Open Settings → Apps → App management → REXX → Battery usage.",
                    "Turn ON Allow background activity and Allow auto-launch.",
                    "Open Settings → Battery → More settings → App battery management → REXX → Don't optimize.",
                    "Lock REXX in Recent Apps if wake word stops when idle."
                ),
                note = "OxygenOS 13–16 combines Android Doze with extra background auto-launch controls."
            )
            m.contains("vivo") || m.contains("iqoo") -> OemBatteryGuideInfo(
                oemName = "Vivo / iQOO (FuntouchOS / OriginOS)",
                title = "Keep REXX alive on Vivo / iQOO",
                steps = listOf(
                    "Open Settings → Battery → Background power consumption management → REXX.",
                    "Select High background power consumption (Unrestricted).",
                    "Open Settings → Apps → Special app access / Autostart → allow REXX.",
                    "Lock REXX in Recent Apps switcher."
                ),
                note = "Vivo stops background services quickly unless high background power is allowed."
            )
            m.contains("oppo") || m.contains("realme") -> OemBatteryGuideInfo(
                oemName = "Oppo / Realme (ColorOS / Realme UI)",
                title = "Keep REXX alive on Oppo / Realme",
                steps = listOf(
                    "Open Settings → Apps → App management → REXX → Battery usage.",
                    "Enable Allow background activity and Allow auto-launch.",
                    "In Settings → Battery → App quick freeze, turn OFF freeze for REXX.",
                    "Lock REXX in Recent Apps."
                ),
                note = "ColorOS App Quick Freeze pauses floating buttons and wake word after screen-off."
            )
            m.contains("samsung") -> OemBatteryGuideInfo(
                oemName = "Samsung (One UI)",
                title = "Keep REXX alive on Samsung One UI",
                steps = listOf(
                    "Open Settings → Apps → REXX → Battery → select Unrestricted.",
                    "Open Settings → Device care → Battery → Background usage limits.",
                    "Tap Never auto sleeping apps → add REXX.",
                    "Make sure REXX is NOT inside Sleeping or Deep sleeping apps."
                ),
                note = "One UI Deep Sleep completely stops floating overlays and background notifications."
            )
            else -> OemBatteryGuideInfo(
                oemName = manufacturer?.takeIf { it.isNotBlank() } ?: "Android",
                title = "Battery optimization setup",
                steps = listOf(
                    "Open Settings → Apps → REXX → Battery.",
                    "Select Unrestricted (instead of Optimized or Restricted).",
                    "Keep Notifications ON so wake word Stop controls stay visible.",
                    "After reboot on Android 15+, tap REXX's notification to resume wake word."
                ),
                note = "The floating button uses much less battery than continuous wake word listening."
            )
        }
    }

    fun candidateOemAutostartIntents(manufacturer: String?): List<Pair<String, String>> {
        val m = manufacturer?.trim()?.lowercase().orEmpty()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            m.contains("oppo") || m.contains("realme") -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
            )
            m.contains("vivo") || m.contains("iqoo") -> listOf(
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
            )
            m.contains("oneplus") -> listOf(
                "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
            )
            else -> emptyList()
        }
    }
}

/**
 * Play-safe battery optimisation guidance and simple drain measurement helper.
 * Opens the system Battery Optimization list or OEM autostart screen (does NOT
 * declare restricted REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission).
 */
@Singleton
class BatteryGuideHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun currentOemGuide(): OemBatteryGuideInfo = OemBatteryGuide.guideFor(Build.MANUFACTURER)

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

    fun buildAppDetailsSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    fun buildBestOemBatteryIntent(): Intent {
        val pm = context.packageManager
        for ((pkg, cls) in OemBatteryGuide.candidateOemAutostartIntents(Build.MANUFACTURER)) {
            val candidate = Intent().apply {
                component = ComponentName(pkg, cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (candidate.resolveActivity(pm) != null) return candidate
        }
        return buildBatteryOptimizationSettingsIntent()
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
