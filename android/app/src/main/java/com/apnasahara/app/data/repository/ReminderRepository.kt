package com.apnasahara.app.data.repository

import com.apnasahara.app.data.local.dao.ReminderDao
import com.apnasahara.app.data.local.entity.ReminderEntity
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReminderRepository(
    private val reminderDao: ReminderDao
) {

    fun getAllReminders(): Flow<List<Reminder>> {
        return reminderDao.getAllReminders().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getActiveReminders(): Flow<List<Reminder>> {
        return reminderDao.getActiveReminders().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getUpcomingReminders(currentTime: Long = System.currentTimeMillis()): Flow<List<Reminder>> {
        return reminderDao.getUpcomingReminders(currentTime).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getReminderById(id: Long): Reminder? {
        return reminderDao.getReminderById(id)?.toDomain()
    }

    suspend fun insertReminder(reminder: Reminder): Long {
        return reminderDao.insert(reminder.toEntity())
    }

    suspend fun hasActiveReminder(title: String, dateTime: Long): Boolean {
        return reminderDao.hasActiveReminder(title, dateTime)
    }

    suspend fun insertReminderIfNoActiveDuplicate(reminder: Reminder): Long {
        return reminderDao.insertIfNoActiveDuplicate(reminder.toEntity())
    }

    suspend fun updateReminder(reminder: Reminder) {
        reminderDao.update(reminder.toEntity())
    }

    suspend fun deleteReminder(reminder: Reminder) {
        reminderDao.delete(reminder.toEntity())
    }

    suspend fun markAsCompleted(id: Long, completed: Boolean = true) {
        val existing = reminderDao.getReminderById(id) ?: return
        reminderDao.update(existing.copy(isCompleted = completed, isDue = if (completed) false else existing.isDue))
    }

    suspend fun markAsDue(id: Long) = reminderDao.setDue(id, true)

    suspend fun setReminderActive(id: Long, isActive: Boolean) {
        val existing = reminderDao.getReminderById(id) ?: return
        reminderDao.update(existing.copy(isActive = isActive))
    }

    companion object {
        fun ReminderEntity.toDomain(): Reminder {
            val parsedType = runCatching { ReminderType.valueOf(type) }
                .getOrDefault(ReminderType.CUSTOM)
            val parsedRepeat = runCatching { RepeatType.valueOf(repeatType) }
                .getOrDefault(RepeatType.ONCE)

            return Reminder(
                id = id,
                title = title,
                description = description,
                type = parsedType,
                dateTime = dateTime,
                repeatType = parsedRepeat,
                isCompleted = isCompleted,
                isActive = isActive,
                createdAt = createdAt,
                kind = runCatching { com.apnasahara.app.domain.model.ReminderKind.valueOf(kind) }
                    .getOrDefault(com.apnasahara.app.domain.model.ReminderKind.REMINDER),
                isDue = isDue,
                alarmSoundUri = alarmSoundUri
            )
        }

        fun Reminder.toEntity(): ReminderEntity {
            return ReminderEntity(
                id = id,
                title = title,
                description = description,
                type = type.name,
                dateTime = dateTime,
                repeatType = repeatType.name,
                isCompleted = isCompleted,
                isActive = isActive,
                createdAt = createdAt,
                kind = kind.name,
                isDue = isDue,
                alarmSoundUri = alarmSoundUri
            )
        }
    }
}
