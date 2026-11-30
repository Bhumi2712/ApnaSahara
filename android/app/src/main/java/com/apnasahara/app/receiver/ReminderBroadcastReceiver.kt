package com.apnasahara.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.service.notification.NotificationService
import com.apnasahara.app.service.notification.ReminderScheduler
import java.util.concurrent.TimeUnit

class ReminderBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER) return

        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "Reminder"
        val description = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_DESCRIPTION).orEmpty()
        val typeName = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TYPE) ?: ReminderType.CUSTOM.name
        val repeatName = intent.getStringExtra(ReminderScheduler.EXTRA_REPEAT_TYPE) ?: RepeatType.ONCE.name
        val dateTime = intent.getLongExtra(ReminderScheduler.EXTRA_DATE_TIME, System.currentTimeMillis())

        val reminderType = runCatching { ReminderType.valueOf(typeName) }.getOrDefault(ReminderType.CUSTOM)
        val repeatType = runCatching { RepeatType.valueOf(repeatName) }.getOrDefault(RepeatType.ONCE)

        NotificationService(context).showReminderNotification(
            reminderId = reminderId,
            title = title,
            description = description,
            type = reminderType
        )

        if (repeatType != RepeatType.ONCE && reminderId > 0L) {
            val nextInterval = when (repeatType) {
                RepeatType.DAILY -> TimeUnit.DAYS.toMillis(1)
                RepeatType.WEEKLY -> TimeUnit.DAYS.toMillis(7)
                RepeatType.ONCE -> 0L
            }
            if (nextInterval > 0L) {
                val nextReminder = Reminder(
                    id = reminderId,
                    title = title,
                    description = description,
                    type = reminderType,
                    dateTime = dateTime + nextInterval,
                    repeatType = repeatType,
                    isCompleted = false,
                    isActive = true,
                    createdAt = System.currentTimeMillis()
                )
                ReminderScheduler(context).scheduleReminder(nextReminder)
            }
        }
    }
}
