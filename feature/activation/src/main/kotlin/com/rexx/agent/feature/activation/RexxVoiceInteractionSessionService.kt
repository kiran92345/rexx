package com.rexx.agent.feature.activation

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.rexx.agent.core.model.AssistantState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Service hosting [RexxVoiceInteractionSession] when invoked by Android's
 * assistant gesture, headset button, or lock-screen voice assist trigger.
 */
class RexxVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        RexxVoiceInteractionSession(this)
}

/**
 * Compact dark pop-up overlay session shown above any app or on top of the lock screen.
 * Mirrors [RexxLiveAssistantBus] with the animated 96dp REXX orb and live voice waves.
 * Private actions always require unlocking via KeyguardManager — never bypasses security.
 */
class RexxVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private var sessionScope: CoroutineScope? = null
    private var collectJob: Job? = null
    private var orbView: FloatingOrbView? = null
    private var statusText: TextView? = null
    private var lockHintText: TextView? = null
    private var unlockButton: Button? = null
    private var isFromKeyguard: Boolean = false

    override fun onCreate() {
        super.onCreate()
        sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    override fun onCreateContentView(): View {
        val density = context.resources.displayMetrics.density
        val pad = (18 * density).toInt()
        val orbSize = (FloatingButtonService.BUBBLE_SIZE_DP * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, (22 * density).toInt(), pad, pad)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    28 * density, 28 * density,
                    28 * density, 28 * density,
                    0f, 0f, 0f, 0f
                )
                setColor(Color.parseColor("#EB05060A"))
                setStroke((1f * density).toInt(), Color.parseColor("#5538BDF8"))
            }
        }

        val orb = FloatingOrbView(context).apply {
            layoutParams = LinearLayout.LayoutParams(orbSize, orbSize).apply {
                bottomMargin = (12 * density).toInt()
            }
            contentDescription = "REXX voice assistant 3D orb"
            setOnClickListener {
                RexxLiveAssistantBus.emitAction(AssistantOverlayAction.ToggleListening)
                launchAppVoiceCapture(requestUnlock = false)
            }
        }
        orbView = orb
        root.addView(orb)

        val status = TextView(context).apply {
            text = "Listening…"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (6 * density).toInt())
        }
        statusText = status
        root.addView(status)

        val lockHint = TextView(context).apply {
            text = "Locked screen: safe commands only. Unlock for calls, messages, or emails."
            setTextColor(Color.parseColor("#FF7DD3FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, 0, 0, (12 * density).toInt())
        }
        lockHintText = lockHint
        root.addView(lockHint)

        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val unlock = Button(context).apply {
            text = "Unlock REXX"
            visibility = View.GONE
            setTextColor(Color.BLACK)
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setColor(Color.parseColor("#FFFFFFFF"))
            }
            setPadding((18 * density).toInt(), (8 * density).toInt(), (18 * density).toInt(), (8 * density).toInt())
            setOnClickListener {
                launchAppVoiceCapture(requestUnlock = true, startVoice = false, launchedLocked = true)
                hide()
            }
        }
        unlockButton = unlock
        actionsRow.addView(unlock)

        val stopBtn = Button(context).apply {
            text = "Close"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setColor(Color.parseColor("#FF1C1F2B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                leftMargin = (12 * density).toInt()
            }
            setPadding((18 * density).toInt(), (8 * density).toInt(), (18 * density).toInt(), (8 * density).toInt())
            setOnClickListener {
                RexxLiveAssistantBus.emitAction(AssistantOverlayAction.StopAll)
                hide()
            }
        }
        actionsRow.addView(stopBtn)
        root.addView(actionsRow)

        return root
    }

    @Suppress("DEPRECATION")
    override fun onPrepareShow(args: Bundle?, showFlags: Int) {
        super.onPrepareShow(args, showFlags)
        isFromKeyguard = args?.getBoolean(RexxVoiceInteractionService.EXTRA_LAUNCHED_FROM_KEYGUARD, false) == true
        window?.window?.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val locked = km.isKeyguardLocked || isFromKeyguard

        lockHintText?.visibility = if (locked) View.VISIBLE else View.GONE
        unlockButton?.visibility = if (locked) View.VISIBLE else View.GONE
        RexxLiveAssistantBus.updateState(
            assistantState = AssistantState.LISTENING,
            statusLabel = if (locked) "Listening (locked mode)…" else "Listening…",
            isLockedScreen = locked
        )

        collectJob?.cancel()
        collectJob = sessionScope?.launch {
            RexxLiveAssistantBus.snapshot.collectLatest { snap ->
                orbView?.applySnapshot(snap)
                statusText?.text = if (snap.followUpActive && snap.assistantState == AssistantState.LISTENING) {
                    "Listening for follow-up…"
                } else {
                    snap.statusLabel
                }
            }
        }

        // Start listening through MainActivity only when unlocked or safe-launched over keyguard.
        launchAppVoiceCapture(requestUnlock = false, startVoice = true, launchedLocked = locked)
    }

    override fun onHide() {
        collectJob?.cancel()
        collectJob = null
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        RexxLiveAssistantBus.updateState(
            assistantState = RexxLiveAssistantBus.snapshot.value.assistantState,
            isLockedScreen = km.isKeyguardLocked
        )
        super.onHide()
    }

    override fun onDestroy() {
        collectJob?.cancel()
        sessionScope?.cancel()
        sessionScope = null
        super.onDestroy()
    }

    private fun launchAppVoiceCapture(
        requestUnlock: Boolean,
        startVoice: Boolean = true,
        launchedLocked: Boolean = isFromKeyguard
    ) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(WakeWordForegroundService.EXTRA_START_VOICE_IMMEDIATELY, startVoice)
            putExtra(RexxVoiceInteractionService.EXTRA_LAUNCHED_FROM_KEYGUARD, launchedLocked)
            putExtra(RexxVoiceInteractionService.EXTRA_REQUEST_UNLOCK, requestUnlock)
        }
        if (launch != null) {
            runCatching { context.startActivity(launch) }
        }
    }
}
