package com.apnasahara.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.service.notification.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = ApnaSaharaDatabase.getInstance(context.applicationContext)
                val repository = ReminderRepository(database.reminderDao())
                val scheduler = ReminderScheduler(context.applicationContext)
                val activeReminders = repository.getActiveReminders().first()

                activeReminders.filter { !it.isCompleted }.forEach { reminder ->
                    scheduler.scheduleReminder(reminder)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
