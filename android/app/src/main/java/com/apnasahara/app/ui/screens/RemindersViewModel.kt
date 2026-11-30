package com.apnasahara.app.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.service.notification.ReminderScheduler
import com.apnasahara.app.service.notification.NotificationService
import com.apnasahara.app.service.notification.ReminderRingingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

class RemindersViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApnaSaharaDatabase.getInstance(application)
    private val reminderRepository = ReminderRepository(database.reminderDao())
    private val reminderScheduler = ReminderScheduler(application)
    private val saveMutex = Mutex()

    private val _selectedFilter = MutableStateFlow<ReminderType?>(null)
    val selectedFilter: StateFlow<ReminderType?> = _selectedFilter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val reminders: StateFlow<List<Reminder>> = reminderRepository.getAllReminders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val filteredReminders: StateFlow<List<Reminder>> = combine(
        reminders,
        _selectedFilter
    ) { list, filter ->
        if (filter == null) list else list.filter { it.type == filter }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val upcomingReminders: StateFlow<List<Reminder>> = reminderRepository
        .getUpcomingReminders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun setFilter(type: ReminderType?) {
        _selectedFilter.value = type
    }

    fun addReminder(
        title: String,
        description: String = "",
        type: ReminderType = ReminderType.CUSTOM,
        dateTime: Long,
        repeatType: RepeatType = RepeatType.ONCE
    ) {
        val reminder = Reminder(
            title = title.trim(),
            description = description.trim(),
            type = type,
            dateTime = dateTime,
            repeatType = repeatType,
            isCompleted = false,
            isActive = true,
            createdAt = System.currentTimeMillis()
        )
        insertReminder(reminder)
    }

    sealed interface SaveResult {
        data class Saved(
            val notificationScheduled: Boolean,
            val exactAlarmAvailable: Boolean,
            val notificationsEnabled: Boolean,
            val fullScreenAllowed: Boolean
        ) : SaveResult
        data object Duplicate : SaveResult
        data object InvalidDateTime : SaveResult
        data object AlreadySaving : SaveResult
        data class Failed(val message: String) : SaveResult
    }

    suspend fun saveReminder(reminder: Reminder): SaveResult {
        if (!saveMutex.tryLock()) return SaveResult.AlreadySaving
        _isLoading.value = true
        try {
            val title = reminder.title.trim()
            if (title.isEmpty() || reminder.dateTime <= System.currentTimeMillis()) {
                return SaveResult.InvalidDateTime
            }
            val savedId = reminderRepository.insertReminderIfNoActiveDuplicate(reminder.copy(title = title))
            if (savedId < 0L) return SaveResult.Duplicate
            val saved = reminder.copy(title = title, id = savedId)
            if (saved.id <= 0L) return SaveResult.Failed("Reminder could not be saved.")

            return try {
                val exactAlarm = reminderScheduler.scheduleReminder(saved)
                val notificationService = NotificationService(getApplication())
                SaveResult.Saved(
                    notificationScheduled = true,
                    exactAlarmAvailable = exactAlarm,
                    notificationsEnabled = notificationService.canPostNotifications(),
                    fullScreenAllowed = notificationService.canUseFullScreenIntent()
                )
            } catch (_: Exception) {
                // The reminder is persisted; report that its alarm could not be scheduled.
                val notificationService = NotificationService(getApplication())
                SaveResult.Saved(
                    notificationScheduled = false,
                    exactAlarmAvailable = false,
                    notificationsEnabled = notificationService.canPostNotifications(),
                    fullScreenAllowed = notificationService.canUseFullScreenIntent()
                )
            }
        } catch (error: Exception) {
            return SaveResult.Failed(error.message ?: "Reminder could not be saved.")
        } finally {
            _isLoading.value = false
            saveMutex.unlock()
        }
    }

    fun insertReminder(reminder: Reminder) {
        viewModelScope.launch {
            saveReminder(reminder)
        }
    }

    fun updateReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderRepository.updateReminder(reminder)
            if (reminder.isActive && !reminder.isCompleted) {
                reminderScheduler.scheduleReminder(reminder)
            } else {
                reminderScheduler.cancelReminder(reminder.id)
                ReminderRingingService.requestStopRinging(
                    getApplication(),
                    reminder.id,
                    reminder.title
                )
            }
        }
    }

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(reminder.id)
            reminderRepository.deleteReminder(reminder)
            ReminderRingingService.requestStopRinging(
                getApplication(),
                reminder.id,
                reminder.title
            )
        }
    }

    fun toggleCompleted(reminder: Reminder) {
        val updated = reminder.copy(isCompleted = !reminder.isCompleted)
        updateReminder(updated)
    }

    fun toggleActive(reminder: Reminder) {
        val updated = reminder.copy(isActive = !reminder.isActive)
        updateReminder(updated)
    }
}
