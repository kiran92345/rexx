package com.rexx.agent.core.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Enforces privacy-by-construction for Crashlytics: only allowlisted, non-personal
 * diagnostic keys may ever be attached, and any email/phone/long text is scrubbed.
 */
object CrashPiiSanitizer {
    private val allowedKeys = setOf(
        "error_code",
        "module",
        "language_tag",
        "sdk_int",
        "activation_mode",
        "visual_quality",
        "online"
    )

    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val phoneRegex = Regex("(?<!\\w)\\+?\\d[\\d\\s()-]{7,}\\d(?!\\w)")
    private val bearerRegex = Regex("(?i)Bearer\\s+[A-Za-z0-9._-]+")

    fun sanitizeKeyValues(raw: Map<String, String>): Map<String, String> =
        raw.entries
            .filter { (k, _) -> k in allowedKeys }
            .associate { (k, v) -> k to sanitizeValue(v) }

    fun sanitizeValue(value: String): String {
        val redacted = value
            .replace(bearerRegex, "Bearer [REDACTED]")
            .replace(emailRegex, "[EMAIL]")
            .replace(phoneRegex, "[PHONE]")
            .replace(Regex("[\\r\\n]+"), " ")
            .trim()
        return redacted.take(64)
    }

    fun sanitizeMessage(message: String?): String =
        if (message.isNullOrBlank()) "non_fatal_event"
        else sanitizeValue(message)
}

interface CrashReporter {
    fun recordNonFatal(throwable: Throwable, metadata: Map<String, String> = emptyMap())
    fun setDiagnosticKey(key: String, value: String)
}

@Singleton
class ZeroPiiCrashReporter @Inject constructor(
    @ApplicationContext private val context: Context
) : CrashReporter {

    private fun crashlyticsOrNull(): FirebaseCrashlytics? {
        return try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseCrashlytics.getInstance()
            } else {
                null
            }
        } catch (_: IllegalStateException) {
            null
        }
    }

    override fun recordNonFatal(throwable: Throwable, metadata: Map<String, String>) {
        val instance = crashlyticsOrNull() ?: return
        val safeMeta = CrashPiiSanitizer.sanitizeKeyValues(metadata)
        safeMeta.forEach { (k, v) -> instance.setCustomKey(k, v) }
        // Record only the exception class + sanitized brief reason, never raw command text.
        val safeThrowable = RuntimeException(
            "${throwable::class.java.simpleName}: ${CrashPiiSanitizer.sanitizeMessage(throwable.message)}"
        )
        safeThrowable.stackTrace = throwable.stackTrace
        instance.recordException(safeThrowable)
    }

    override fun setDiagnosticKey(key: String, value: String) {
        val instance = crashlyticsOrNull() ?: return
        val safe = CrashPiiSanitizer.sanitizeKeyValues(mapOf(key to value))
        safe.forEach { (k, v) -> instance.setCustomKey(k, v) }
    }
}
