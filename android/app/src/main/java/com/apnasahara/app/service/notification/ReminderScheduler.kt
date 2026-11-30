package com.apnasahara.app.service.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.receiver.ReminderBroadcastReceiver
import java.util.concurrent.TimeUnit

class ReminderScheduler(
    private val context: Context
) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleReminder(reminder: Reminder): Boolean {
        if (!reminder.isActive || reminder.isCompleted) {
            cancelReminder(reminder.id)
            return false
        }

        val triggerAtMillis = computeNextTriggerTime(reminder.dateTime, reminder.repeatType)
        if (triggerAtMillis <= System.currentTimeMillis() && reminder.repeatType == RepeatType.ONCE) {
            return false
        }

        val pendingIntent = createReminderPendingIntent(reminder)
        return scheduleAt(triggerAtMillis, pendingIntent)
    }

    fun scheduleReminderRetry(reminderId: Long, triggerAtMillis: Long) {
        reminderPendingIntent(reminderId, ACTION_REMINDER_RETRY, PendingIntent.FLAG_UPDATE_CURRENT)
            ?.let { scheduleAt(triggerAtMillis, it) }
    }

    private fun scheduleAt(triggerAtMillis: Long, pendingIntent: PendingIntent): Boolean {
        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canUseExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return true
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return false
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            return false
        }
    }

    fun canScheduleExactAlarms(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun cancelReminder(reminderId: Long) {
        listOf(ACTION_REMINDER, ACTION_REMINDER_RETRY).forEach { action ->
            val pendingIntent = reminderPendingIntent(reminderId, action, PendingIntent.FLAG_NO_CREATE)
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun reminderPendingIntent(reminderId: Long, action: String, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createReminderPendingIntent(reminder: Reminder): PendingIntent {
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_DESCRIPTION, reminder.description)
            putExtra(EXTRA_REMINDER_TYPE, reminder.type.name)
            putExtra(EXTRA_REPEAT_TYPE, reminder.repeatType.name)
            putExtra(EXTRA_DATE_TIME, reminder.dateTime)
        }

        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeNextTriggerTime(dateTime: Long, repeatType: RepeatType): Long {
        val now = System.currentTimeMillis()
        if (dateTime > now || repeatType == RepeatType.ONCE) return dateTime

        val intervalMillis = when (repeatType) {
            RepeatType.DAILY -> TimeUnit.DAYS.toMillis(1)
            RepeatType.WEEKLY -> TimeUnit.DAYS.toMillis(7)
            RepeatType.ONCE -> 0L
        }
        if (intervalMillis <= 0L) return dateTime

        var nextTime = dateTime
        while (nextTime <= now) {
            nextTime += intervalMillis
        }
        return nextTime
    }

    companion object {
        const val ACTION_REMINDER = "com.apnasahara.app.ACTION_REMINDER"
        const val ACTION_REMINDER_RETRY = "com.apnasahara.app.ACTION_REMINDER_RETRY"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
        const val EXTRA_REMINDER_DESCRIPTION = "extra_reminder_description"
        const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
        const val EXTRA_REPEAT_TYPE = "extra_repeat_type"
        const val EXTRA_DATE_TIME = "extra_date_time"
    }
}
