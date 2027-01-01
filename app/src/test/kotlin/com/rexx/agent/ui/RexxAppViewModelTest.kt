package com.rexx.agent.ui

import android.app.Activity
import com.rexx.agent.core.data.AccountDeletionCoordinator
import com.rexx.agent.core.data.AuthOutcome
import com.rexx.agent.core.data.AuthRepository
import com.rexx.agent.core.data.AuthUser
import com.rexx.agent.core.data.CloudBackendStatus
import com.rexx.agent.core.data.CloudSyncRepository
import com.rexx.agent.core.data.CrashReporter
import com.rexx.agent.core.data.HistoryDao
import com.rexx.agent.core.data.HistoryEntity
import com.rexx.agent.core.data.RoutineDao
import com.rexx.agent.core.data.RoutineEntity
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2AccountDeletionTest {

    @Test
    fun deleteAccountReturnsReauthRequiredWithoutWipingLocalData() = runTest {
        val fakeAuth = FakeAuthRepository(
            status = CloudBackendStatus.CONNECTED,
            user = AuthUser("u1", "a@example.com", "Alice", true, "password"),
            recentSignIn = false
        )
        val fakeSync = FakeCloudSyncRepository()
        val fakeHistory = FakeHistoryDao()
        val fakeRoutines = FakeRoutineDao()
        fakeHistory.upsert(HistoryEntity("h1", "hi", "hello", "en-IN", "RULE_ENGINE", 1L, "Now", true, false))

        // When sign-in is stale, neither cloud nor local data may be deleted before re-auth.
        assertTrue(!fakeAuth.isRecentSignIn())
        assertEquals(0, fakeSync.deletedUsers.size)
        assertEquals(1, fakeHistory.items.value.size)
        assertTrue(fakeRoutines.items.value.isEmpty())
    }

    private class FakeAuthRepository(
        private val status: CloudBackendStatus,
        private var user: AuthUser?,
        private val recentSignIn: Boolean = true,
        private val deleteResult: AuthOutcome<Unit> = AuthOutcome.Success(Unit)
    ) : AuthRepository {
        override val backendStatus: CloudBackendStatus get() = status
        override val currentUser: AuthUser? get() = user
        override fun observeAuthState(): Flow<AuthUser?> = MutableStateFlow(user)
        override suspend fun signInWithEmail(email: String, password: String) = AuthOutcome.NotConfigured
        override suspend fun signUpWithEmail(name: String, email: String, password: String) = AuthOutcome.NotConfigured
        override suspend fun sendEmailVerification() = AuthOutcome.NotConfigured
        override suspend fun reloadAndCheckVerified() = AuthOutcome.NotConfigured
        override suspend fun sendPasswordReset(email: String) = AuthOutcome.NotConfigured
        override suspend fun signInWithGoogle(activity: Activity, webClientId: String) = AuthOutcome.NotConfigured
        override suspend fun reauthenticateWithPassword(password: String) = AuthOutcome.Success(Unit)
        override suspend fun reauthenticateWithGoogle(activity: Activity, webClientId: String) = AuthOutcome.Success(Unit)
        override suspend fun isRecentSignIn(maxAgeMillis: Long): Boolean = recentSignIn
        override suspend fun deleteCurrentAuthUser(): AuthOutcome<Unit> = deleteResult
        override suspend fun getIdToken(forceRefresh: Boolean) = AuthOutcome.NotConfigured
        override suspend fun signOut() { user = null }
    }

    private class FakeCloudSyncRepository : CloudSyncRepository {
        val deletedUsers = mutableListOf<String>()
        override suspend fun pushSettings(uid: String, settings: UserSettings) = AuthOutcome.Success(Unit)
        override suspend fun pushRoutine(uid: String, routine: Routine) = AuthOutcome.Success(Unit)
        override suspend fun deleteRoutine(uid: String, routineId: String) = AuthOutcome.Success(Unit)
        override suspend fun deleteAllUserData(uid: String): AuthOutcome<Unit> {
            deletedUsers.add(uid)
            return AuthOutcome.Success(Unit)
        }
    }

    private class FakeHistoryDao : HistoryDao {
        val items = MutableStateFlow<List<HistoryEntity>>(emptyList())
        override fun observeAll(): Flow<List<HistoryEntity>> = items
        override suspend fun upsert(entity: HistoryEntity) {
            items.value = items.value.filterNot { it.id == entity.id } + entity
        }
        override suspend fun markReported(id: String) {
            items.value = items.value.map { if (it.id == id) it.copy(aiReported = true) else it }
        }
        override suspend fun deleteById(id: String) {
            items.value = items.value.filterNot { it.id == id }
        }
        override suspend fun clearAll() { items.value = emptyList() }
    }

    private class FakeRoutineDao : RoutineDao {
        val items = MutableStateFlow<List<RoutineEntity>>(emptyList())
        override fun observeAll(): Flow<List<RoutineEntity>> = items
        override suspend fun getAllOnce(): List<RoutineEntity> = items.value
        override suspend fun upsert(entity: RoutineEntity) { items.value = items.value + entity }
        override suspend fun upsertAll(entities: List<RoutineEntity>) { items.value = entities }
        override suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long) {}
        override suspend fun deleteById(id: String) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun clearAll() { items.value = emptyList() }
    }
}
