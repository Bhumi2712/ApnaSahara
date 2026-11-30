package com.apnasahara.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String,
    val type: String,
    val dateTime: Long,
    val repeatType: String,
    val isCompleted: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long
)
