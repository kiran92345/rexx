package com.rexx.agent.core.data

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

interface AuthRepository {
    val backendStatus: CloudBackendStatus
    val currentUser: AuthUser?
    fun observeAuthState(): Flow<AuthUser?>
    suspend fun signInWithEmail(email: String, password: String): AuthOutcome<AuthUser>
    suspend fun signUpWithEmail(name: String, email: String, password: String): AuthOutcome<AuthUser>
    suspend fun sendEmailVerification(): AuthOutcome<Unit>
    suspend fun reloadAndCheckVerified(): AuthOutcome<Boolean>
    suspend fun sendPasswordReset(email: String): AuthOutcome<Unit>
    suspend fun signInWithGoogle(activity: Activity, webClientId: String): AuthOutcome<AuthUser>
    suspend fun reauthenticateWithPassword(password: String): AuthOutcome<Unit>
    suspend fun isRecentSignIn(maxAgeMillis: Long = 240_000L): Boolean
    suspend fun deleteCurrentAuthUser(): AuthOutcome<Unit>
    suspend fun getIdToken(forceRefresh: Boolean = false): AuthOutcome<String>
    suspend fun signOut()
}

@Singleton
class FirebaseAuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crashReporter: CrashReporter
) : AuthRepository {

    private fun authOrNull(): FirebaseAuth? = try {
        if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null
    } catch (_: IllegalStateException) {
        null
    }

    override val backendStatus: CloudBackendStatus
        get() = if (authOrNull() != null) CloudBackendStatus.CONNECTED else CloudBackendStatus.NOT_CONFIGURED

    override val currentUser: AuthUser?
        get() = authOrNull()?.currentUser?.toAuthUser()

    override fun observeAuthState(): Flow<AuthUser?> {
        val auth = authOrNull() ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser?.toAuthUser())
            }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthOutcome<AuthUser> {
        val auth = authOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AuthOutcome.Error("Sign-in did not return an account.")
            AuthOutcome.Success(user.toAuthUser())
        } catch (e: FirebaseAuthInvalidUserException) {
            AuthOutcome.Error("No account found for this email.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthOutcome.Error("Invalid email or password.")
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "email_signin"))
            AuthOutcome.Error("Couldn't sign in right now. Check your connection and try again.")
        }
    }

    override suspend fun signUpWithEmail(
        name: String,
        email: String,
        password: String
    ): AuthOutcome<AuthUser> {
        val auth = authOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AuthOutcome.Error("Could not create account.")
            if (name.isNotBlank()) {
                user.updateProfile(
                    userProfileChangeRequest { displayName = name.trim().take(60) }
                ).await()
            }
            user.sendEmailVerification().await()
            AuthOutcome.Success(user.toAuthUser())
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthOutcome.Error("An account with this email already exists.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthOutcome.Error("Enter a valid email and a password of at least 6 characters.")
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "email_signup"))
            AuthOutcome.Error("Couldn't create account right now. Please try again.")
        }
    }

    override suspend fun sendEmailVerification(): AuthOutcome<Unit> {
        val user = authOrNull()?.currentUser ?: return AuthOutcome.NotConfigured
        return try {
            user.sendEmailVerification().await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "send_verify"))
            AuthOutcome.Error("Could not send verification email right now.")
        }
    }

    override suspend fun reloadAndCheckVerified(): AuthOutcome<Boolean> {
        val user = authOrNull()?.currentUser ?: return AuthOutcome.NotConfigured
        return try {
            user.reload().await()
            AuthOutcome.Success(user.isEmailVerified)
        } catch (e: Exception) {
            AuthOutcome.Error("Could not check verification status. Check your internet connection.")
        }
    }

    override suspend fun sendPasswordReset(email: String): AuthOutcome<Unit> {
        val auth = authOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "pw_reset"))
            AuthOutcome.Error("Could not send reset email. Check the address and try again.")
        }
    }

    override suspend fun signInWithGoogle(
        activity: Activity,
        webClientId: String
    ): AuthOutcome<AuthUser> {
        val auth = authOrNull() ?: return AuthOutcome.NotConfigured
        if (webClientId.isBlank()) {
            return AuthOutcome.Error("Google Web Client ID is not configured yet.")
        }
        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
                val user = auth.signInWithCredential(firebaseCred).await().user
                    ?: return AuthOutcome.Error("Google sign-in did not return an account.")
                AuthOutcome.Success(user.toAuthUser())
            } else {
                AuthOutcome.Error("Unexpected credential type returned.")
            }
        } catch (_: GetCredentialCancellationException) {
            AuthOutcome.Error("Google sign-in cancelled.")
        } catch (e: GetCredentialException) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "google_cred"))
            AuthOutcome.Error("Google sign-in is unavailable on this device right now.")
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "google_firebase"))
            AuthOutcome.Error("Could not complete Google sign-in.")
        }
    }

    override suspend fun reauthenticateWithPassword(password: String): AuthOutcome<Unit> {
        val user = authOrNull()?.currentUser ?: return AuthOutcome.NotConfigured
        val email = user.email ?: return AuthOutcome.Error("No email attached to this account.")
        return try {
            val credential = EmailAuthProvider.getCredential(email, password)
            user.reauthenticate(credential).await()
            AuthOutcome.Success(Unit)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthOutcome.Error("Incorrect password. Please try again.")
        } catch (e: Exception) {
            AuthOutcome.Error("Re-authentication failed. Please sign out and sign in again.")
        }
    }

    override suspend fun isRecentSignIn(maxAgeMillis: Long): Boolean {
        val user = authOrNull()?.currentUser ?: return false
        return try {
            val tokenResult = user.getIdToken(false).await()
            val authTimeMs = tokenResult.authTimestamp * 1000L
            (System.currentTimeMillis() - authTimeMs) in 0L..maxAgeMillis
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun deleteCurrentAuthUser(): AuthOutcome<Unit> {
        val user = authOrNull()?.currentUser ?: return AuthOutcome.NotConfigured
        return try {
            user.delete().await()
            AuthOutcome.Success(Unit)
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            AuthOutcome.Error(
                message = "For your security, please re-authenticate before deleting your account.",
                requiresReauth = true
            )
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "auth", "error_code" to "delete_user"))
            AuthOutcome.Error("Could not delete account right now. Please try again.")
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): AuthOutcome<String> {
        val user = authOrNull()?.currentUser ?: return AuthOutcome.NotConfigured
        return try {
            val token = user.getIdToken(forceRefresh).await().token
                ?: return AuthOutcome.Error("Empty ID token.")
            AuthOutcome.Success(token)
        } catch (e: Exception) {
            AuthOutcome.Error("Could not refresh session token.")
        }
    }

    override suspend fun signOut() {
        authOrNull()?.signOut()
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName,
        isEmailVerified = isEmailVerified,
        providerId = providerData.firstOrNull { it.providerId != "firebase" }?.providerId ?: "password"
    )
}
