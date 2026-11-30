package com.apnasahara.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.apnasahara.app.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("UPDATE reminders SET isDue = :isDue WHERE id = :id")
    suspend fun setDue(id: Long, isDue: Boolean)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("SELECT * FROM reminders ORDER BY dateTime ASC")
    fun getAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isActive = 1 ORDER BY dateTime ASC")
    fun getActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM reminders WHERE lower(trim(title)) = lower(trim(:title)) AND dateTime = :dateTime AND isActive = 1 AND isCompleted = 0)")
    suspend fun hasActiveReminder(title: String, dateTime: Long): Boolean

    @Transaction
    suspend fun insertIfNoActiveDuplicate(reminder: ReminderEntity): Long {
        if (hasActiveReminder(reminder.title, reminder.dateTime)) return -1L
        return insert(reminder)
    }

    @Query("SELECT * FROM reminders WHERE dateTime >= :currentTime AND isActive = 1 AND isCompleted = 0 ORDER BY dateTime ASC")
    fun getUpcomingReminders(currentTime: Long): Flow<List<ReminderEntity>>
}
