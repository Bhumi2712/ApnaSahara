package com.apnasahara.app.domain.model

enum class ReminderType {
    MEDICINE,
    APPOINTMENT,
    DAILY_TASK,
    CUSTOM
}

enum class RepeatType {
    ONCE,
    DAILY,
    WEEKLY
}

enum class ReminderKind {
    REMINDER,
    ALARM
}

data class Reminder(
    val id: Long = 0,
    val title: String,
    val description: String,
    val type: ReminderType,
    val dateTime: Long,
    val repeatType: RepeatType,
    val isCompleted: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long,
    val kind: ReminderKind = ReminderKind.REMINDER,
    val isDue: Boolean = false,
    val alarmSoundUri: String? = null
)
