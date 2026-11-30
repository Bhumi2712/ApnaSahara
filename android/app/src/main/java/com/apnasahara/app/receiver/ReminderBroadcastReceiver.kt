package com.apnasahara.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.service.notification.ReminderRingingService
import com.apnasahara.app.service.notification.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ReminderBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER &&
            intent.action != ReminderScheduler.ACTION_REMINDER_RETRY
        ) return

        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L)
        if (reminderId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val repository = ReminderRepository(
                    ApnaSaharaDatabase.getInstance(appContext).reminderDao()
                )
                val reminder = repository.getReminderById(reminderId) ?: return@launch
                if (!reminder.isActive || reminder.isCompleted) {
                    ReminderScheduler(appContext).cancelReminder(reminderId)
                    return@launch
                }
                if (intent.action == ReminderScheduler.ACTION_REMINDER && reminder.isDue) {
                    return@launch
                }

                repository.markAsDue(reminderId)
                if (intent.action == ReminderScheduler.ACTION_REMINDER) {
                    val nextTime = when (reminder.repeatType) {
                        com.apnasahara.app.domain.model.RepeatType.DAILY -> reminder.dateTime + TimeUnit.DAYS.toMillis(1)
                        com.apnasahara.app.domain.model.RepeatType.WEEKLY -> reminder.dateTime + TimeUnit.DAYS.toMillis(7)
                        com.apnasahara.app.domain.model.RepeatType.ONCE -> 0L
                    }
                    if (nextTime > System.currentTimeMillis()) {
                        ReminderScheduler(appContext).scheduleReminder(reminder.copy(dateTime = nextTime))
                    }
                }

                val serviceIntent = Intent(appContext, ReminderRingingService::class.java).apply {
                    action = ReminderRingingService.ACTION_START_RINGING
                    putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                    putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, reminder.title)
                }
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
