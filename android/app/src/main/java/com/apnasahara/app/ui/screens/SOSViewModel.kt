package com.apnasahara.app.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.EmergencyContactRepository
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.domain.model.EmergencyContact
import com.apnasahara.app.service.sos.SOSService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SOSViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApnaSaharaDatabase.getInstance(application)
    private val emergencyContactRepository = EmergencyContactRepository(database.emergencyContactDao())
    private val userPreferencesRepository = UserPreferencesRepository(application)
    private val sosService = SOSService(
        context = application,
        emergencyContactRepository = emergencyContactRepository,
        userPreferencesRepository = userPreferencesRepository
    )

    private var countdownJob: Job? = null

    private val _isSOSActive = MutableStateFlow(false)
    val isSOSActive: StateFlow<Boolean> = _isSOSActive.asStateFlow()

    private val _isCountingDown = MutableStateFlow(false)
    val isCountingDown: StateFlow<Boolean> = _isCountingDown.asStateFlow()

    private val _countdown = MutableStateFlow(DEFAULT_COUNTDOWN_SECONDS)
    val countdown: StateFlow<Int> = _countdown.asStateFlow()

    private val _contactStatuses = MutableStateFlow<List<SOSService.ContactNotificationStatus>>(emptyList())
    val contactStatuses: StateFlow<List<SOSService.ContactNotificationStatus>> = _contactStatuses.asStateFlow()

    private val _lastLocation = MutableStateFlow<SOSService.LocationData?>(null)
    val lastLocation: StateFlow<SOSService.LocationData?> = _lastLocation.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    val emergencyContacts: StateFlow<List<EmergencyContact>> = emergencyContactRepository
        .getAllByPriority()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun startSOSCountdown(seconds: Int = DEFAULT_COUNTDOWN_SECONDS) {
        if (_isCountingDown.value || _isSOSActive.value) return

        countdownJob?.cancel()
        _isCountingDown.value = true
        _countdown.value = seconds
        _statusMessage.value = "Emergency SOS will be sent in $seconds seconds..."

        countdownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _countdown.value = remaining
                delay(1_000L)
            }
            _countdown.value = 0
            _isCountingDown.value = false
            triggerSOSNow()
        }
    }

    fun triggerSOSNow(customMessage: String? = null) {
        countdownJob?.cancel()
        _isCountingDown.value = false
        _countdown.value = 0

        viewModelScope.launch {
            _isSending.value = true
            _isSOSActive.value = true
            try {
                val result = sosService.triggerSOS(customMessage = customMessage)
                _contactStatuses.value = result.contactStatuses
                _lastLocation.value = result.location
                _statusMessage.value = result.message
            } catch (e: Exception) {
                _statusMessage.value = "SOS error: ${e.message ?: "Unknown error"}"
            } finally {
                _isSending.value = false
            }
        }
    }

    fun cancelSOS() {
        countdownJob?.cancel()
        _isCountingDown.value = false
        _countdown.value = DEFAULT_COUNTDOWN_SECONDS
        _isSOSActive.value = false
        _isSending.value = false
        _contactStatuses.value = emptyList()
        _statusMessage.value = "SOS cancelled."

        viewModelScope.launch {
            sosService.cancelSOS()
        }
    }

    fun addEmergencyContact(
        name: String,
        phoneNumber: String,
        relationship: String,
        priority: Int = 1
    ) {
        viewModelScope.launch {
            emergencyContactRepository.insertContact(
                EmergencyContact(
                    name = name.trim(),
                    phoneNumber = phoneNumber.trim(),
                    relationship = relationship.trim(),
                    priority = priority,
                    isActive = true
                )
            )
        }
    }

    fun updateEmergencyContact(contact: EmergencyContact) {
        viewModelScope.launch {
            emergencyContactRepository.updateContact(contact)
        }
    }

    fun deleteEmergencyContact(contact: EmergencyContact) {
        viewModelScope.launch {
            emergencyContactRepository.deleteContact(contact)
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val DEFAULT_COUNTDOWN_SECONDS = 5
    }
}
