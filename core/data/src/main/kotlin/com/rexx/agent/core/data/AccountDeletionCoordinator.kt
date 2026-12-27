package com.rexx.agent.core.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates safe, ordered account deletion:
 * 1. Verify recent sign-in BEFORE wiping cloud data (prevents partial deletes on RecentLoginRequired)
 * 2. Delete cloud Firestore user subtree (while auth token is still valid for security rules)
 * 3. Delete Firebase Auth account
 * 4. Wipe local Room database (history + routines) and DataStore preferences
 */
@Singleton
class AccountDeletionCoordinator @Inject constructor(
    private val authRepository: AuthRepository,
    private val cloudSyncRepository: CloudSyncRepository,
    private val historyDao: HistoryDao,
    private val routineDao: RoutineDao,
    private val settingsStore: UserSettingsStore
) {
    suspend fun deleteAccountAndData(): AuthOutcome<Unit> {
        val user = authRepository.currentUser
        if (user != null && authRepository.backendStatus == CloudBackendStatus.CONNECTED) {
            if (!authRepository.isRecentSignIn()) {
                return AuthOutcome.Error(
                    message = "For your security, please re-authenticate before deleting your account.",
                    requiresReauth = true
                )
            }
            when (val cloudResult = cloudSyncRepository.deleteAllUserData(user.uid)) {
                is AuthOutcome.Error -> return cloudResult
                AuthOutcome.NotConfigured, is AuthOutcome.Success -> Unit
            }
            when (val authResult = authRepository.deleteCurrentAuthUser()) {
                is AuthOutcome.Error -> return authResult
                AuthOutcome.NotConfigured, is AuthOutcome.Success -> Unit
            }
        }
        clearLocalOnly()
        return AuthOutcome.Success(Unit)
    }

    suspend fun clearLocalOnly() {
        historyDao.clearAll()
        routineDao.clearAll()
        settingsStore.clearAll()
    }
}
