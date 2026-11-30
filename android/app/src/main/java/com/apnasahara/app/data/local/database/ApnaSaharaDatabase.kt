package com.apnasahara.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.apnasahara.app.data.local.dao.ChatMessageDao
import com.apnasahara.app.data.local.dao.EmergencyContactDao
import com.apnasahara.app.data.local.dao.ReminderDao
import com.apnasahara.app.data.local.entity.ChatMessageEntity
import com.apnasahara.app.data.local.entity.EmergencyContactEntity
import com.apnasahara.app.data.local.entity.ReminderEntity

@Database(
    entities = [
        ReminderEntity::class,
        EmergencyContactEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ApnaSaharaDatabase : RoomDatabase() {

    abstract fun reminderDao(): ReminderDao
    abstract fun emergencyContactDao(): EmergencyContactDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var INSTANCE: ApnaSaharaDatabase? = null

        fun getInstance(context: Context): ApnaSaharaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ApnaSaharaDatabase::class.java,
                    "apna_sahara_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
