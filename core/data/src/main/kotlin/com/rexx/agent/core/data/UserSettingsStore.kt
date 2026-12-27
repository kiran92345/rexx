package com.rexx.agent.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rexx.agent.core.model.ActivationMode
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.core.model.UserSettings
import com.rexx.agent.core.model.VisualQualityMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.rexxPrefs: DataStore<Preferences> by preferencesDataStore(name = "rexx_settings")

@Singleton
class UserSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PRIMARY_LANG = stringPreferencesKey("primary_language")
        val ACTIVATION_MODE = stringPreferencesKey("activation_mode")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val VISUAL_QUALITY = stringPreferencesKey("visual_quality")
        val READ_NOTIFICATIONS = booleanPreferencesKey("read_notifications_opt_in")
        val MANUAL_CITY = stringPreferencesKey("manual_city")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val settingsFlow: Flow<UserSettings> = context.rexxPrefs.data.map { prefs ->
        UserSettings(
            primaryLanguage = AppLanguage.entries.firstOrNull {
                it.tag == prefs[Keys.PRIMARY_LANG]
            } ?: AppLanguage.ENGLISH,
            activationMode = ActivationMode.entries.firstOrNull {
                it.name == prefs[Keys.ACTIVATION_MODE]
            } ?: ActivationMode.FLOATING_BUTTON,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.7f, 1.5f),
            themeMode = ThemeMode.entries.firstOrNull {
                it.name == prefs[Keys.THEME_MODE]
            } ?: ThemeMode.DARK,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            visualQualityMode = VisualQualityMode.entries.firstOrNull {
                it.name == prefs[Keys.VISUAL_QUALITY]
            } ?: VisualQualityMode.AUTO,
            readNotificationsOptIn = prefs[Keys.READ_NOTIFICATIONS] ?: false,
            manualCity = prefs[Keys.MANUAL_CITY] ?: "Hyderabad"
        )
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.rexxPrefs.data.map { prefs ->
        prefs[Keys.ONBOARDING_DONE] ?: false
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun saveSettings(settings: UserSettings) {
        context.rexxPrefs.edit { prefs ->
            prefs[Keys.PRIMARY_LANG] = settings.primaryLanguage.tag
            prefs[Keys.ACTIVATION_MODE] = settings.activationMode.name
            prefs[Keys.SPEECH_RATE] = settings.speechRate.coerceIn(0.6f, 1.8f)
            prefs[Keys.SPEECH_PITCH] = settings.speechPitch.coerceIn(0.7f, 1.5f)
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.REDUCE_MOTION] = settings.reduceMotion
            prefs[Keys.VISUAL_QUALITY] = settings.visualQualityMode.name
            prefs[Keys.READ_NOTIFICATIONS] = settings.readNotificationsOptIn
            prefs[Keys.MANUAL_CITY] = settings.manualCity.take(80)
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.rexxPrefs.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun clearAll() {
        context.rexxPrefs.edit { it.clear() }
    }
}
