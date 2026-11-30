package com.apnasahara.app.service.sos

import android.Manifest
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.repository.EmergencyContactRepository
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.service.notification.NotificationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SOSForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var escalationJob: Job? = null
    private lateinit var notificationService: NotificationService

    private var currentAlertId: String? = null
    private var currentMessage: String = "Emergency SOS Active"

    override fun onCreate() {
        super.onCreate()
        notificationService = NotificationService(applicationContext)
        notificationService.createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SOS, ACTION_ACKNOWLEDGE_SOS -> {
                stopSOSMonitoring()
                return START_NOT_STICKY
            }
            ACTION_START_SOS, null -> {
                currentAlertId = intent?.getStringExtra(EXTRA_ALERT_ID)
                currentMessage = intent?.getStringExtra(EXTRA_MESSAGE)
                    ?: "Emergency SOS active. Family members have been alerted."

                startForegroundWithType()
                startEscalationTimer()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        escalationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithType() {
        val notification = notificationService.buildSOSForegroundNotification(
            message = currentMessage,
            elapsedSeconds = 0
        )

        val hasLocationPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasLocationPermission) {
            startForeground(
                NotificationService.SOS_FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(
                NotificationService.SOS_FOREGROUND_NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun startEscalationTimer() {
        escalationJob?.cancel()
        escalationJob = serviceScope.launch {
            var elapsedSeconds = 0
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            while (isActive) {
                delay(TICK_INTERVAL_MS)
                elapsedSeconds += (TICK_INTERVAL_MS / 1000).toInt()

                val updatedNotification = notificationService.buildSOSForegroundNotification(
                    message = currentMessage,
                    elapsedSeconds = elapsedSeconds
                )
                notificationManager.notify(
                    NotificationService.SOS_FOREGROUND_NOTIFICATION_ID,
                    updatedNotification
                )

                if (elapsedSeconds % ESCALATION_INTERVAL_SECONDS == 0) {
                    escalateAlert()
                }
            }
        }
    }

    private suspend fun escalateAlert() {
        try {
            val db = ApnaSaharaDatabase.getInstance(applicationContext)
            val sosService = SOSService(
                context = applicationContext,
                emergencyContactRepository = EmergencyContactRepository(db.emergencyContactDao()),
                userPreferencesRepository = UserPreferencesRepository(applicationContext)
            )
            sosService.triggerSOS(
                customMessage = "REMINDER ESCALATION: $currentMessage",
                startForegroundService = false
            )
        } catch (_: Exception) {
        }
    }

    private fun stopSOSMonitoring() {
        escalationJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    companion object {
        const val ACTION_START_SOS = "com.apnasahara.app.ACTION_START_SOS"
        const val ACTION_STOP_SOS = "com.apnasahara.app.ACTION_STOP_SOS"
        const val ACTION_ACKNOWLEDGE_SOS = "com.apnasahara.app.ACTION_ACKNOWLEDGE_SOS"
        const val EXTRA_ALERT_ID = "extra_alert_id"
        const val EXTRA_MESSAGE = "extra_message"

        private const val TICK_INTERVAL_MS = 10_000L
        private const val ESCALATION_INTERVAL_SECONDS = 120
    }
}
