package com.rexx.agent.feature.activation

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/**
 * Android 14/15/16 compliant reboot receiver.
 * NEVER starts a microphone foreground service from BOOT_COMPLETED (which throws
 * ForegroundServiceStartNotAllowedException on API 35+). Instead, posts a polite
 * "Tap to resume Hey Rex" notification so the user brings REXX into the foreground.
 */
class BootResumeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            return
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wantedWakeWord = prefs.getBoolean(KEY_WAKE_WORD_REQUESTED, false)
        if (!BootResumePolicy.shouldPostTapToResumeNotification(wantedWakeWord)) return

        WakeWordForegroundService.ensureNotificationChannel(context)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        } ?: return
        val pending = PendingIntent.getActivity(
            context,
            201,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, WakeWordForegroundService.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Tap to resume Hey Rex")
            .setContentText("Android pauses background microphone listeners after reboot. Tap to open REXX and resume.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(RESUME_NOTIFICATION_ID, notification)
    }

    companion object {
        const val PREFS_NAME = "rexx_activation_boot_prefs"
        const val KEY_WAKE_WORD_REQUESTED = "wake_word_requested"
        private const val RESUME_NOTIFICATION_ID = 4102

        fun setWakeWordRequested(context: Context, requested: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_WAKE_WORD_REQUESTED, requested)
                .apply()
        }
    }
}
