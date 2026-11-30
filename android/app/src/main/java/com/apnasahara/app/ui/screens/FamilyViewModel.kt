package com.apnasahara.app.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.remote.FamilyConnectRequest
import com.apnasahara.app.data.remote.RetrofitClient
import com.apnasahara.app.data.repository.EmergencyContactRepository
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.domain.model.EmergencyContact
import com.apnasahara.app.domain.model.FamilyMember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FamilyDashboardState(
    val userId: String = "",
    val userName: String = "",
    val lastActive: String = "",
    val remindersToday: Int = 0,
    val remindersCompleted: Int = 0,
    val emergencyStatus: String = "safe"
)

class FamilyViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApnaSaharaDatabase.getInstance(application)
    private val emergencyContactRepository = EmergencyContactRepository(database.emergencyContactDao())
    private val reminderRepository = ReminderRepository(database.reminderDao())
    private val userPreferencesRepository = UserPreferencesRepository(application)

    private val _members = MutableStateFlow<List<FamilyMember>>(emptyList())
    val members: StateFlow<List<FamilyMember>> = _members.asStateFlow()

    private val _dashboard = MutableStateFlow(FamilyDashboardState())
    val dashboard: StateFlow<FamilyDashboardState> = _dashboard.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        loadDashboard()
    }

    fun loadDashboard(userId: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            val prefs = runCatching { userPreferencesRepository.getPreferences() }.getOrNull()
            val resolvedUserId = userId
                ?: prefs?.userName?.takeIf { it.isNotBlank() }
                ?: "default_user"

            val localReminders = runCatching {
                reminderRepository.getAllReminders().first()
            }.getOrDefault(emptyList())

            val localContacts = runCatching {
                emergencyContactRepository.getAllByPriority().first()
            }.getOrDefault(emptyList())

            try {
                val response = RetrofitClient.apiService.getFamilyDashboard(resolvedUserId)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    _dashboard.value = FamilyDashboardState(
                        userId = body.userId,
                        userName = body.userName,
                        lastActive = body.lastActive,
                        remindersToday = body.remindersToday,
                        remindersCompleted = body.remindersCompleted,
                        emergencyStatus = body.emergencyStatus
                    )

                    val remoteMembers = body.familyMembers.map { dto ->
                        FamilyMember(
                            id = dto.id,
                            name = dto.name,
                            phoneNumber = dto.phoneNumber,
                            relationship = dto.relationship,
                            lastActiveTime = dto.lastActiveTime,
                            isConnected = dto.isConnected
                        )
                    }
                    _members.value = if (remoteMembers.isNotEmpty()) {
                        remoteMembers
                    } else {
                        mapContactsToFamilyMembers(localContacts)
                    }
                } else {
                    applyLocalFallback(resolvedUserId, prefs?.userName.orEmpty(), localReminders.size, localReminders.count { it.isCompleted }, localContacts)
                }
            } catch (_: Exception) {
                applyLocalFallback(resolvedUserId, prefs?.userName.orEmpty(), localReminders.size, localReminders.count { it.isCompleted }, localContacts)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refresh() {
        loadDashboard()
    }

    fun connectFamilyMember(
        familyMemberId: String,
        relationship: String
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val userId = _dashboard.value.userId.ifBlank { "default_user" }
                val response = RetrofitClient.apiService.connectFamilyMember(
                    FamilyConnectRequest(
                        userId = userId,
                        familyMemberId = familyMemberId,
                        relationship = relationship
                    )
                )
                if (response.isSuccessful) {
                    loadDashboard(userId)
                } else {
                    _errorMessage.value = "Could not connect family member."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Network error: ${e.message ?: "Unable to connect"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addLocalFamilyMember(name: String, phoneNumber: String, relationship: String) {
        viewModelScope.launch {
            val currentMaxPriority = _members.value.size + 1
            emergencyContactRepository.insertContact(
                EmergencyContact(
                    name = name.trim(),
                    phoneNumber = phoneNumber.trim(),
                    relationship = relationship.trim(),
                    priority = currentMaxPriority,
                    isActive = true
                )
            )
            loadDashboard()
        }
    }

    private fun applyLocalFallback(
        userId: String,
        userName: String,
        remindersTotal: Int,
        remindersDone: Int,
        localContacts: List<EmergencyContact>
    ) {
        val nowFormatted = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        _dashboard.value = FamilyDashboardState(
            userId = userId,
            userName = userName.ifBlank { "ApnaSahara User" },
            lastActive = nowFormatted,
            remindersToday = remindersTotal,
            remindersCompleted = remindersDone,
            emergencyStatus = "safe"
        )
        _members.value = mapContactsToFamilyMembers(localContacts)
    }

    private fun mapContactsToFamilyMembers(contacts: List<EmergencyContact>): List<FamilyMember> {
        return contacts.map { contact ->
            FamilyMember(
                id = contact.id,
                name = contact.name,
                phoneNumber = contact.phoneNumber,
                relationship = contact.relationship,
                lastActiveTime = System.currentTimeMillis(),
                isConnected = contact.isActive
            )
        }
    }
}
