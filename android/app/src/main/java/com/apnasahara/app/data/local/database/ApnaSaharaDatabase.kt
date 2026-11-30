package com.apnasahara.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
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
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE reminders ADD COLUMN kind TEXT NOT NULL DEFAULT 'REMINDER'")
                database.execSQL("ALTER TABLE reminders ADD COLUMN isDue INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE reminders ADD COLUMN alarmSoundUri TEXT")
            }
        }
    }
}
