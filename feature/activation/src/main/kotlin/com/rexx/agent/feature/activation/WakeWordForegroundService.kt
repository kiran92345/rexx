package com.rexx.agent.feature.activation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.rexx.agent.core.model.FeatureFlags
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground microphone service for "Hey Rex" wake word detection.
 * - Shows a persistent visible notification with a Stop button.
 * - Pauses automatically during calls or when another app records audio.
 * - Respects FeatureFlags.wakeWordEnabled and never stores audio.
 */
@AndroidEntryPoint
class WakeWordForegroundService : Service() {

    @Inject lateinit var wakeWordEngine: WakeWordEngine

    private lateinit var audioManager: AudioManager
    private var recordingCallback: AudioManager.AudioRecordingCallback? = null
    @Volatile private var isPaused = false
    @Volatile private var wakeWordSessionId: Int = -1

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        ensureNotificationChannel(this)
        registerAudioGuard()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }

        val featureFlag = intent?.getBooleanExtra(EXTRA_FEATURE_FLAG_ENABLED, FeatureFlags().wakeWordEnabled)
            ?: FeatureFlags().wakeWordEnabled
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            postNonForegroundStatus("Grant Microphone permission to enable Hey Rex wake word.")
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Checking wake word availability…")
        val startedForeground = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        0
                    }
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

        if (!startedForeground) {
            postNonForegroundStatus("Open REXX to resume Hey Rex wake word listening.")
            stopSelf()
            return START_NOT_STICKY
        }

        evaluateAndApply(featureFlag)
        return START_NOT_STICKY
    }

    private fun evaluateAndApply(featureFlagEnabled: Boolean) {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val inCall = audioManager.mode == AudioManager.MODE_IN_CALL ||
            audioManager.mode == AudioManager.MODE_IN_COMMUNICATION ||
            audioManager.mode == AudioManager.MODE_RINGTONE
        val otherMic = audioManager.activeRecordingConfigurations.any { cfg ->
            cfg.clientAudioSessionId != wakeWordSessionId
        }

        when (val decision = WakeWordGate.evaluate(
            WakeWordGateInput(
                featureFlagEnabled = featureFlagEnabled,
                modelAvailable = wakeWordEngine.isModelAvailable,
                hasMicPermission = hasMic,
                inPhoneCallOrVoip = inCall,
                anotherAppUsingMic = otherMic
            )
        )) {
            WakeWordGateDecision.AllowListening -> {
                isPaused = false
                updateNotification("Listening for \"Hey Rex\" (tap Stop to turn off)")
                wakeWordEngine.start(
                    onWakeWordDetected = { launchAppForVoiceCapture() },
                    onError = { msg ->
                        updateNotification(msg)
                        stopEverything(keepNotification = true)
                    }
                )
            }
            is WakeWordGateDecision.Pause -> {
                isPaused = true
                wakeWordEngine.stop()
                updateNotification(decision.reason)
            }
            is WakeWordGateDecision.Disallow -> {
                updateNotification(decision.reason)
                stopEverything(keepNotification = true)
            }
        }
    }

    private fun registerAudioGuard() {
        val cb = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
                val otherAppRecording = configs.any { cfg ->
                    cfg.clientAudioSessionId != wakeWordSessionId
                }
                if (otherAppRecording && !isPaused) {
                    isPaused = true
                    wakeWordEngine.stop()
                    updateNotification("Paused while another app is using the microphone.")
                }
            }
        }
        recordingCallback = cb
        audioManager.registerAudioRecordingCallback(cb, Handler(Looper.getMainLooper()))
    }

    private fun launchAppForVoiceCapture() {
        // Prefer popping up the compact ~1 cm 3D floating sphere directly above whatever app is open.
        if (FloatingButtonService.showPopup(this)) {
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_START_VOICE_IMMEDIATELY, true)
        }
        if (launch != null) {
            runCatching { startActivity(launch) }
        }
    }

    private fun stopEverything(keepNotification: Boolean = false) {
        wakeWordEngine.stop()
        val mode = if (keepNotification) {
            ServiceCompat.STOP_FOREGROUND_DETACH
        } else {
            ServiceCompat.STOP_FOREGROUND_REMOVE
        }
        ServiceCompat.stopForeground(this, mode)
        stopSelf()
    }

    private fun postNonForegroundStatus(statusText: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun buildNotification(statusText: String): Notification {
        val stopIntent = Intent(this, WakeWordForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPending = if (openIntent != null) {
            PendingIntent.getActivity(
                this,
                102,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("REXX Wake Word")
            .setContentText(statusText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText))
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        recordingCallback?.let { runCatching { audioManager.unregisterAudioRecordingCallback(it) } }
        wakeWordEngine.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "rexx_wake_word_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_STOP = "com.rexx.agent.action.STOP_WAKE_WORD"
        const val EXTRA_FEATURE_FLAG_ENABLED = "extra_feature_flag_enabled"
        const val EXTRA_START_VOICE_IMMEDIATELY = "extra_start_voice_immediately"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "REXX Wake Word Listener",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows when Hey Rex wake word listening is active, with a Stop button."
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
