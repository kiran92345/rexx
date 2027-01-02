package com.rexx.agent.feature.activation

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Draggable ~64dp (~1.0 cm) 3D floating REXX activation sphere (SYSTEM_ALERT_WINDOW).
 * Pops up directly above any app when "Hey Rex" triggers or when enabled as a floating bubble.
 * Mirrors live assistant state from [RexxLiveAssistantBus] across all 6 animated
 * states, including live voice-amplitude waves while listening and reply pulses
 * while speaking.
 */
class FloatingButtonService : Service() {

    private var windowManager: WindowManager? = null
    private var orbView: FloatingOrbView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var busJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeBubble()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val isPopUp = intent?.action == ACTION_POP_UP
        if (orbView == null) {
            attachBubble()
        } else if (isPopUp) {
            orbView?.let { orb ->
                orb.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                orb.playPopIn3D()
            }
        }
        if (isPopUp) {
            onOrbTapped(forceListen = true)
        }
        return START_STICKY
    }

    private fun attachBubble() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density
        val sizePx = computePopupSizePx(resources.displayMetrics)
        val edgeMarginPx = (EDGE_MARGIN_DP * density).toInt()
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - edgeMarginPx
            y = (resources.displayMetrics.heightPixels * 0.45f).toInt()
        }

        val orb = FloatingOrbView(this).apply {
            elevation = 20f * density
            contentDescription = "REXX voice assistant 3D floating orb"
            applySnapshot(RexxLiveAssistantBus.snapshot.value)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        val touchSlopPx = (10 * density).toInt()

        orb.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx) dragged = true
                    val maxX = (resources.displayMetrics.widthPixels - sizePx).coerceAtLeast(0)
                    val maxY = (resources.displayMetrics.heightPixels - sizePx).coerceAtLeast(0)
                    params.x = (startX + dx).coerceIn(0, maxX)
                    params.y = (startY + dy).coerceIn(0, maxY)
                    runCatching { wm.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onOrbTapped()
                    } else {
                        // Snap to nearest horizontal screen edge.
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + sizePx / 2 < screenW / 2) {
                            edgeMarginPx
                        } else {
                            (screenW - sizePx - edgeMarginPx).coerceAtLeast(0)
                        }
                        runCatching { wm.updateViewLayout(view, params) }
                    }
                    true
                }
                else -> false
            }
        }

        orbView = orb
        try {
            wm.addView(orb, params)
            observeLiveBus(orb)
        } catch (_: Exception) {
            orbView = null
            stopSelf()
        }
    }

    private fun observeLiveBus(orb: FloatingOrbView) {
        busJob?.cancel()
        busJob = serviceScope.launch {
            RexxLiveAssistantBus.snapshot.collectLatest { snapshot ->
                orb.applySnapshot(snapshot)
                orb.contentDescription = "REXX: ${snapshot.statusLabel}"
            }
        }
    }

    private fun onOrbTapped(forceListen: Boolean = false) {
        val wasListening = !forceListen &&
            RexxLiveAssistantBus.snapshot.value.assistantState == com.rexx.agent.core.model.AssistantState.LISTENING
        RexxLiveAssistantBus.emitAction(
            if (wasListening) AssistantOverlayAction.StopAll else AssistantOverlayAction.ToggleListening
        )
        if (!wasListening) {
            val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, true)
            }
            if (launch != null) {
                runCatching { startActivity(launch) }
            }
        }
    }

    private fun removeBubble() {
        busJob?.cancel()
        busJob = null
        val view: View = orbView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // Already detached
        }
        orbView = null
    }

    override fun onDestroy() {
        removeBubble()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val BUBBLE_SIZE_DP = 64
        const val TARGET_DIAMETER_MM = 10f
        private const val EDGE_MARGIN_DP = 8
        const val ACTION_POP_UP = "com.rexx.agent.action.POP_UP_FLOATING_ORB"
        const val ACTION_STOP = "com.rexx.agent.action.STOP_FLOATING_BUTTON"

        /**
         * Computes a ~1 cm physical orb size on screen, clamped safely to 56dp..76dp
         * so the 3D circle stays crisp and tappable on every DPI.
         */
        fun computePopupSizePx(metrics: android.util.DisplayMetrics): Int {
            val physical10Mm = android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_MM,
                TARGET_DIAMETER_MM,
                metrics
            )
            val minPx = 56f * metrics.density
            val maxPx = 76f * metrics.density
            return physical10Mm.coerceIn(minPx, maxPx).toInt()
        }

        fun showPopup(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingButtonService::class.java).apply {
                action = ACTION_POP_UP
            }
            return runCatching { context.startService(intent) }.isSuccess
        }
    }
}
