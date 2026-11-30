package com.apnasahara.app.service.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.apnasahara.app.domain.model.ReminderType

class NotificationService(
    private val context: Context
) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Daily & Medicine Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminders for medicines, doctor appointments, and daily tasks"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
            setSound(alarmSound, audioAttributes)
        }

        val emergencyChannel = NotificationChannel(
            CHANNEL_EMERGENCY,
            "Emergency SOS Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Critical SOS emergency notifications and family alerts"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val sosServiceChannel = NotificationChannel(
            CHANNEL_SOS_SERVICE,
            "SOS Active Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing notification while Emergency SOS is active"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val generalChannel = NotificationChannel(
            CHANNEL_GENERAL,
            "General Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "General assistant updates and family messages"
        }

        notificationManager.createNotificationChannels(
            listOf(reminderChannel, emergencyChannel, sosServiceChannel, generalChannel)
        )
    }

    fun showReminderNotification(
        reminderId: Long,
        title: String,
        description: String,
        type: ReminderType = ReminderType.CUSTOM
    ) {
        if (!hasNotificationPermission()) return
        createChannels()

        val typePrefix = when (type) {
            ReminderType.MEDICINE -> "Dawai Reminder: "
            ReminderType.APPOINTMENT -> "Doctor Appointment: "
            ReminderType.DAILY_TASK -> "Daily Task: "
            ReminderType.CUSTOM -> ""
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$typePrefix$title")
            .setContentText(description.ifBlank { "Aapke reminder ka samay ho gaya hai." })
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(description.ifBlank { "Aapke reminder ka samay ho gaya hai." })
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(createLaunchPendingIntent(reminderId.toInt()))
            .build()

        NotificationManagerCompat.from(context).notify(
            REMINDER_NOTIFICATION_OFFSET + reminderId.toInt(),
            notification
        )
    }

    fun showEmergencyNotification(
        title: String,
        message: String,
        notificationId: Int = EMERGENCY_NOTIFICATION_ID
    ) {
        if (!hasNotificationPermission()) return
        createChannels()

        val notification = NotificationCompat.Builder(context, CHANNEL_EMERGENCY)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setContentIntent(createLaunchPendingIntent(notificationId))
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun buildSOSForegroundNotification(
        message: String,
        elapsedSeconds: Int = 0
    ): Notification {
        createChannels()

        val timeText = if (elapsedSeconds > 0) {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            " (${String.format("%02d:%02d", mins, secs)})"
        } else {
            ""
        }

        return NotificationCompat.Builder(context, CHANNEL_SOS_SERVICE)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Emergency SOS Active$timeText")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(createLaunchPendingIntent(SOS_FOREGROUND_NOTIFICATION_ID))
            .build()
    }

    fun cancelNotification(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private fun createLaunchPendingIntent(requestCode: Int): PendingIntent? {
        val launchIntent: Intent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            } ?: return null

        return PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "apnasahara_reminders"
        const val CHANNEL_EMERGENCY = "apnasahara_emergency"
        const val CHANNEL_SOS_SERVICE = "apnasahara_sos_service"
        const val CHANNEL_GENERAL = "apnasahara_general"

        const val REMINDER_NOTIFICATION_OFFSET = 1000
        const val EMERGENCY_NOTIFICATION_ID = 9001
        const val SOS_FOREGROUND_NOTIFICATION_ID = 9002
    }
}
