package com.apnasahara.app.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.domain.model.UserPreferences
import com.apnasahara.app.service.tts.TextToSpeechService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val userPreferencesRepository = UserPreferencesRepository(application)
    private val ttsService = TextToSpeechService(application)

    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved.asStateFlow()

    private val _ttsVoiceAvailable = MutableStateFlow<Boolean?>(null)
    val ttsVoiceAvailable: StateFlow<Boolean?> = _ttsVoiceAvailable.asStateFlow()

    init {
        ttsService.init { ready ->
            if (!ready) {
                _ttsVoiceAvailable.value = false
            } else {
                viewModelScope.launch {
                    val language = userPreferencesRepository.getPreferences().language
                    ttsService.setLanguage(language)
                    _ttsVoiceAvailable.value = ttsService.isLanguageAvailable(language)
                }
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.userPreferencesFlow.collect { preferences ->
                if (ttsService.isReady) {
                    ttsService.setLanguage(preferences.language)
                    _ttsVoiceAvailable.value = ttsService.isLanguageAvailable(preferences.language)
                }
            }
        }
    }

    fun updateLanguage(language: String, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            userPreferencesRepository.updateLanguage(language)
            ttsService.setLanguage(language)
            _ttsVoiceAvailable.value = if (ttsService.isReady) {
                ttsService.isLanguageAvailable(language)
            } else {
                null
            }
            _isSaved.value = true
            onSaved?.invoke()
        }
    }

    fun updateVoiceSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        viewModelScope.launch {
            userPreferencesRepository.updateVoiceSpeed(clamped)
            ttsService.setSpeed(clamped)
            _isSaved.value = true
        }
    }

    fun updateTextScale(scale: Float) {
        val clamped = scale.coerceIn(0.8f, 2.0f)
        viewModelScope.launch {
            userPreferencesRepository.updateTextScale(clamped)
            _isSaved.value = true
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateUserName(name.trim())
            _isSaved.value = true
        }
    }

    fun updateEmergencyMessage(message: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateEmergencyMessage(message.trim())
            _isSaved.value = true
        }
    }

    fun setOnboardingComplete(complete: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setOnboardingComplete(complete)
            _isSaved.value = true
        }
    }

    fun savePreferences(preferences: UserPreferences) {
        viewModelScope.launch {
            userPreferencesRepository.saveUserPreferences(preferences)
            ttsService.setLanguage(preferences.language)
            ttsService.setSpeed(preferences.voiceSpeed)
            _isSaved.value = true
        }
    }

    fun testVoice(sampleText: String? = null) {
        val prefs = userPreferences.value
        val text = sampleText?.takeIf { it.isNotBlank() } ?: if (prefs.language == "en") {
            "Namaste! This is how ApnaSahara will speak to you."
        } else {
            "Namaste! Main ApnaSahara hoon, aapki seva ke liye taiyar hoon."
        }
        ttsService.setSpeed(prefs.voiceSpeed)
        ttsService.speak(text, prefs.language)
    }

    fun clearSavedFlag() {
        _isSaved.value = false
    }

    override fun onCleared() {
        ttsService.shutdown()
        super.onCleared()
    }
}
