package com.rexx.agent.core.data

import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.UserSettings
import kotlinx.serialization.Serializable

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String?,
    val isEmailVerified: Boolean,
    val providerId: String
)

sealed interface AuthOutcome<out T> {
    data class Success<T>(val value: T) : AuthOutcome<T>
    data class Error(val message: String, val requiresReauth: Boolean = false) : AuthOutcome<Nothing>
    data object NotConfigured : AuthOutcome<Nothing>
}

enum class CloudBackendStatus {
    CONNECTED,
    NOT_CONFIGURED
}

@Serializable
data class DataExportSnapshot(
    val exportedAtEpochMs: Long,
    val schemaVersion: Int = 1,
    val settings: UserSettings,
    val routines: List<Routine>
)
