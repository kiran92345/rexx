package com.rexx.agent.feature.activation

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.abs

/**
 * Optional draggable green floating REXX activation button (SYSTEM_ALERT_WINDOW).
 * Lowest battery drain hands-free/quick-launch option. Tapping opens REXX directly
 * into listening mode (no background microphone capture).
 */
class FloatingButtonService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null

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
        if (bubbleView == null) {
            attachBubble()
        }
        return START_STICKY
    }

    private fun attachBubble() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val sizePx = (56 * resources.displayMetrics.density).toInt()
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - 24
            y = resources.displayMetrics.heightPixels / 2
        }

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.parseColor("#5BFF8B"), Color.parseColor("#067A55"))
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = sizePx * 0.7f
                setStroke(3, Color.parseColor("#A7F3D0"))
            }
            elevation = 14f
            contentDescription = "Open REXX voice assistant"
        }

        val icon = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setColorFilter(Color.parseColor("#041710"))
            val pad = (14 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        container.addView(icon)

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false

        container.setOnTouchListener { view, event ->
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
                    if (abs(dx) > 10 || abs(dy) > 10) dragged = true
                    params.x = startX + dx
                    params.y = startY + dy
                    runCatching { wm.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        openRexxListening()
                    } else {
                        // Snap to nearest horizontal screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + sizePx / 2 < screenW / 2) 16 else screenW - sizePx - 16
                        runCatching { wm.updateViewLayout(view, params) }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = container
        try {
            wm.addView(container, params)
        } catch (_: Exception) {
            bubbleView = null
            stopSelf()
        }
    }

    private fun openRexxListening() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, true)
        }
        if (launch != null) {
            runCatching { startActivity(launch) }
        }
    }

    private fun removeBubble() {
        val view = bubbleView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // Already detached
        }
        bubbleView = null
    }

    override fun onDestroy() {
        removeBubble()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.rexx.agent.action.STOP_FLOATING_BUTTON"
    }
}
