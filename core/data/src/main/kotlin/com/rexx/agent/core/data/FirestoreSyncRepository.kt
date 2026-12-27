package com.rexx.agent.core.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

interface CloudSyncRepository {
    suspend fun pushSettings(uid: String, settings: UserSettings): AuthOutcome<Unit>
    suspend fun pushRoutine(uid: String, routine: Routine): AuthOutcome<Unit>
    suspend fun deleteRoutine(uid: String, routineId: String): AuthOutcome<Unit>
    suspend fun deleteAllUserData(uid: String): AuthOutcome<Unit>
}

@Singleton
class FirebaseFirestoreSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crashReporter: CrashReporter,
    private val json: Json
) : CloudSyncRepository {

    private fun dbOrNull(): FirebaseFirestore? = try {
        if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseFirestore.getInstance() else null
    } catch (_: IllegalStateException) {
        null
    }

    override suspend fun pushSettings(uid: String, settings: UserSettings): AuthOutcome<Unit> {
        val db = dbOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            val payload = mapOf(
                "primaryLanguage" to settings.primaryLanguage.tag,
                "activationMode" to settings.activationMode.name,
                "speechRate" to settings.speechRate.toDouble(),
                "speechPitch" to settings.speechPitch.toDouble(),
                "themeMode" to settings.themeMode.name,
                "reduceMotion" to settings.reduceMotion,
                "visualQualityMode" to settings.visualQualityMode.name,
                "manualCity" to settings.manualCity.take(80),
                "updatedAtEpochMs" to System.currentTimeMillis()
            )
            db.collection("users").document(uid)
                .collection("settings").document("preferences")
                .set(payload)
                .await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "firestore", "error_code" to "push_settings"))
            AuthOutcome.Error("Couldn't sync settings right now. Saved locally.")
        }
    }

    override suspend fun pushRoutine(uid: String, routine: Routine): AuthOutcome<Unit> {
        val db = dbOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            val payload = mapOf(
                "id" to routine.id,
                "name" to routine.name.take(80),
                "triggerPhrase" to routine.triggerPhrase.take(120),
                "languageTag" to routine.language.tag,
                "stepsJson" to json.encodeToString(routine.steps),
                "isEnabled" to routine.isEnabled,
                "updatedAtEpochMs" to System.currentTimeMillis()
            )
            db.collection("users").document(uid)
                .collection("routines").document(routine.id)
                .set(payload)
                .await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "firestore", "error_code" to "push_routine"))
            AuthOutcome.Error("Couldn't sync routine right now. Saved locally.")
        }
    }

    override suspend fun deleteRoutine(uid: String, routineId: String): AuthOutcome<Unit> {
        val db = dbOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            db.collection("users").document(uid)
                .collection("routines").document(routineId)
                .delete()
                .await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "firestore", "error_code" to "delete_routine"))
            AuthOutcome.Error("Couldn't remove routine from cloud right now.")
        }
    }

    override suspend fun deleteAllUserData(uid: String): AuthOutcome<Unit> {
        val db = dbOrNull() ?: return AuthOutcome.NotConfigured
        return try {
            val userRef = db.collection("users").document(uid)
            // Delete subcollections explicitly (Firestore client SDK does not cascade delete).
            val routinesSnap = userRef.collection("routines").get().await()
            routinesSnap.documents.forEach { it.reference.delete().await() }
            val settingsSnap = userRef.collection("settings").get().await()
            settingsSnap.documents.forEach { it.reference.delete().await() }
            userRef.delete().await()
            AuthOutcome.Success(Unit)
        } catch (e: Exception) {
            crashReporter.recordNonFatal(e, mapOf("module" to "firestore", "error_code" to "delete_user_data"))
            AuthOutcome.Error("Could not delete cloud data right now. Please check your connection.")
        }
    }
}
