package com.apnasahara.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.apnasahara.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apna_sahara_preferences"
)

class UserPreferencesRepository(
    private val context: Context
) {

    private object PreferencesKeys {
        val LANGUAGE = stringPreferencesKey("language")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val IS_ONBOARDING_COMPLETE = booleanPreferencesKey("is_onboarding_complete")
        val USER_NAME = stringPreferencesKey("user_name")
        val EMERGENCY_MESSAGE = stringPreferencesKey("emergency_message")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                language = prefs[PreferencesKeys.LANGUAGE] ?: "hi",
                voiceSpeed = prefs[PreferencesKeys.VOICE_SPEED] ?: 1.0f,
                textScale = prefs[PreferencesKeys.TEXT_SCALE] ?: 1.0f,
                isOnboardingComplete = prefs[PreferencesKeys.IS_ONBOARDING_COMPLETE] ?: false,
                userName = prefs[PreferencesKeys.USER_NAME] ?: "",
                emergencyMessage = prefs[PreferencesKeys.EMERGENCY_MESSAGE]
                    ?: "Mujhe madad chahiye!"
            )
        }

    suspend fun getPreferences(): UserPreferences {
        return userPreferencesFlow.first()
    }

    suspend fun saveUserPreferences(preferences: UserPreferences) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.LANGUAGE] = preferences.language
            prefs[PreferencesKeys.VOICE_SPEED] = preferences.voiceSpeed.coerceIn(0.5f, 2.0f)
            prefs[PreferencesKeys.TEXT_SCALE] = preferences.textScale.coerceIn(0.8f, 2.0f)
            prefs[PreferencesKeys.IS_ONBOARDING_COMPLETE] = preferences.isOnboardingComplete
            prefs[PreferencesKeys.USER_NAME] = preferences.userName
            prefs[PreferencesKeys.EMERGENCY_MESSAGE] = preferences.emergencyMessage
        }
    }

    suspend fun updateLanguage(language: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.LANGUAGE] = language
        }
    }

    suspend fun updateVoiceSpeed(voiceSpeed: Float) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.VOICE_SPEED] = voiceSpeed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun updateTextScale(textScale: Float) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.TEXT_SCALE] = textScale.coerceIn(0.8f, 2.0f)
        }
    }

    suspend fun setOnboardingComplete(isComplete: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.IS_ONBOARDING_COMPLETE] = isComplete
        }
    }

    suspend fun updateUserName(userName: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_NAME] = userName
        }
    }

    suspend fun updateEmergencyMessage(emergencyMessage: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.EMERGENCY_MESSAGE] = emergencyMessage
        }
    }
}
