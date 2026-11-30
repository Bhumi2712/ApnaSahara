package com.apnasahara.app.service.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.ui.screens.AlarmRingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ReminderRingingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mediaPlayers = ConcurrentHashMap<Long, MediaPlayer>()
    private val ringingReminders = ConcurrentHashMap<Long, com.apnasahara.app.domain.model.Reminder>()
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var repository: ReminderRepository
    private lateinit var scheduler: ReminderScheduler

    override fun onCreate() {
        super.onCreate()
        val dao = ApnaSaharaDatabase.getInstance(applicationContext).reminderDao()
        repository = ReminderRepository(dao)
        scheduler = ReminderScheduler(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reminderId = intent?.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L) ?: 0L
        if (reminderId <= 0L) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val notificationId = NotificationService.REMINDER_NOTIFICATION_OFFSET + reminderId.toInt()
        val title = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE).orEmpty().ifBlank { "Reminder" }
        if (intent?.action == ACTION_STOP_RINGING) {
            scope.launch {
                scheduler.cancelReminder(reminderId)
                finishRinging(reminderId, notificationId, startId)
            }
            return START_NOT_STICKY
        }

        startForeground(notificationId, NotificationService(this).buildRingingReminderNotification(
            com.apnasahara.app.domain.model.Reminder(
                id = reminderId,
                title = title,
                description = "",
                type = com.apnasahara.app.domain.model.ReminderType.CUSTOM,
                dateTime = System.currentTimeMillis(),
                repeatType = com.apnasahara.app.domain.model.RepeatType.ONCE,
                createdAt = System.currentTimeMillis(),
                isDue = true
            )
        ))

        scope.launch {
            val reminder = repository.getReminderById(reminderId)
            if (reminder == null || !reminder.isActive || reminder.isCompleted) {
                scheduler.cancelReminder(reminderId)
                finishRinging(reminderId, notificationId, startId)
                return@launch
            }

            when (intent?.action) {
                ACTION_DONE -> {
                    repository.markAsCompleted(reminderId)
                    scheduler.cancelReminder(reminderId)
                    finishRinging(reminderId, notificationId, startId)
                }
                ACTION_SNOOZE -> {
                    repository.markAsDue(reminderId)
                    scheduler.scheduleReminderRetry(reminderId, System.currentTimeMillis() + SNOOZE_MILLIS)
                    finishRinging(reminderId, notificationId, startId)
                }
                else -> {
                    repository.markAsDue(reminderId)
                    scheduler.scheduleReminderRetry(reminderId, System.currentTimeMillis() + SNOOZE_MILLIS)
                    ringingReminders[reminderId] = reminder
                    startRinging(reminderId, reminder.alarmSoundUri)
                    startForeground(
                        notificationId,
                        NotificationService(this@ReminderRingingService).buildRingingReminderNotification(reminder)
                    )
                    ringingReminders.values.forEach { active ->
                        val activeNotificationId = NotificationService.REMINDER_NOTIFICATION_OFFSET + active.id.toInt()
                        NotificationManagerCompat.from(this@ReminderRingingService).notify(
                            activeNotificationId,
                            NotificationService(this@ReminderRingingService).buildRingingReminderNotification(active)
                        )
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    @Synchronized
    private fun startRinging(reminderId: Long, soundUri: String?) {
        if (mediaPlayers.containsKey(reminderId)) return
        if (wakeLock == null) {
            wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:reminder-ringing")
        }
        if (wakeLock?.isHeld != true) wakeLock?.acquire()
        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                val uri = soundUri?.let(Uri::parse)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setDataSource(this@ReminderRingingService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrElse {
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        ?: return@runCatching null
                    setDataSource(this@ReminderRingingService, fallbackUri)
                    isLooping = true
                    prepare()
                    start()
                }
            }.getOrNull()
        }
        if (player != null) mediaPlayers[reminderId] = player
        else releaseWakeLockIfIdle()
    }

    @Synchronized
    private fun stopRinging(reminderId: Long) {
        val player = mediaPlayers.remove(reminderId)
        runCatching { player?.stop() }
        runCatching { player?.release() }
        ringingReminders.remove(reminderId)
        releaseWakeLockIfIdle()
    }

    private fun finishRinging(reminderId: Long, notificationId: Int, startId: Int) {
        stopRinging(reminderId)
        NotificationManagerCompat.from(this).cancel(notificationId)
        sendBroadcast(
            Intent(AlarmRingingActivity.ACTION_CLOSE_ALARM_SCREEN)
                .setPackage(packageName)
                .putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
        )
        val nextReminder = ringingReminders.values.firstOrNull()
        if (nextReminder == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        } else {
            val nextNotificationId = NotificationService.REMINDER_NOTIFICATION_OFFSET + nextReminder.id.toInt()
            startForeground(
                nextNotificationId,
                NotificationService(this).buildRingingReminderNotification(nextReminder)
            )
        }
    }

    private fun releaseWakeLockIfIdle() {
        if (mediaPlayers.isNotEmpty()) return
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        mediaPlayers.keys.toList().forEach(::stopRinging)
        releaseWakeLockIfIdle()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START_RINGING = "com.apnasahara.app.ACTION_START_RINGING"
        const val ACTION_STOP_RINGING = "com.apnasahara.app.ACTION_STOP_RINGING"
        const val ACTION_DONE = "com.apnasahara.app.ACTION_REMINDER_DONE"
        const val ACTION_SNOOZE = "com.apnasahara.app.ACTION_REMINDER_SNOOZE"
        const val SNOOZE_MILLIS = 10 * 60 * 1000L

        fun requestStopRinging(context: Context, reminderId: Long, title: String) {
            val intent = Intent(context, ReminderRingingService::class.java).apply {
                action = ACTION_STOP_RINGING
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
            }
            context.startService(intent)
        }
    }
}
