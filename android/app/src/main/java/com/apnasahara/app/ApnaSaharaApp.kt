package com.apnasahara.app

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.apnasahara.app.util.Constants

class ApnaSaharaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val notificationManager = getSystemService(NotificationManager::class.java) ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val remindersChannel = NotificationChannel(
            Constants.CHANNEL_REMINDERS,
            getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_reminders_desc)
            enableLights(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
            setSound(alarmSound, alarmAttributes)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val emergencyChannel = NotificationChannel(
            Constants.CHANNEL_EMERGENCY,
            getString(R.string.channel_emergency_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_emergency_desc)
            enableLights(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 700, 250, 700, 250, 700)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val familyChannel = NotificationChannel(
            Constants.CHANNEL_FAMILY,
            getString(R.string.channel_family_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_family_desc)
            enableLights(true)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }

        val generalChannel = NotificationChannel(
            Constants.CHANNEL_GENERAL,
            getString(R.string.channel_general_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_general_desc)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        notificationManager.createNotificationChannels(
            listOf(remindersChannel, emergencyChannel, familyChannel, generalChannel)
        )
    }

    companion object {
        @Volatile
        lateinit var instance: ApnaSaharaApp
            private set
    }
}
