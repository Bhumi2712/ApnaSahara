package com.apnasahara.app.service.sos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.apnasahara.app.data.remote.ApiService
import com.apnasahara.app.data.remote.EmergencyAlertRequest
import com.apnasahara.app.data.remote.RetrofitClient
import com.apnasahara.app.data.repository.EmergencyContactRepository
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.domain.model.EmergencyContact
import com.apnasahara.app.service.notification.NotificationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.resume

class SOSService(
    private val context: Context,
    private val emergencyContactRepository: EmergencyContactRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val apiService: ApiService = RetrofitClient.apiService
) {

    data class LocationData(
        val latitude: Double,
        val longitude: Double,
        val accuracy: Float = 0f,
        val timestamp: Long = System.currentTimeMillis()
    )

    data class ContactNotificationStatus(
        val contact: EmergencyContact,
        val smsSent: Boolean,
        val apiNotified: Boolean,
        val errorMessage: String? = null
    )

    data class SOSResult(
        val success: Boolean,
        val alertId: String? = null,
        val location: LocationData? = null,
        val contactStatuses: List<ContactNotificationStatus> = emptyList(),
        val message: String
    )

    suspend fun triggerSOS(
        customMessage: String? = null,
        startForegroundService: Boolean = true
    ): SOSResult = withContext(Dispatchers.IO) {
        val preferences = runCatching { userPreferencesRepository.getPreferences() }.getOrNull()
        val activeContacts = runCatching {
            emergencyContactRepository.getActiveContacts().first()
        }.getOrDefault(emptyList())

        val location = getLocation()
        val baseMessage = customMessage?.takeIf { it.isNotBlank() }
            ?: preferences?.emergencyMessage?.takeIf { it.isNotBlank() }
            ?: "Mujhe madad chahiye! Emergency!"

        val senderPrefix = preferences?.userName?.takeIf { it.isNotBlank() }
            ?.let { "$it needs help! " }
            ?: ""

        val fullMessage = buildEmergencyText(senderPrefix + baseMessage, location)

        var alertId: String? = UUID.randomUUID().toString()
        var apiSuccess = false

        try {
            val response = apiService.sendEmergencyAlert(
                EmergencyAlertRequest(
                    userId = preferences?.userName?.ifBlank { "default_user" } ?: "default_user",
                    latitude = location?.latitude ?: 0.0,
                    longitude = location?.longitude ?: 0.0,
                    contacts = activeContacts.map { it.phoneNumber },
                    timestamp = Instant.now().toString(),
                    message = fullMessage
                )
            )
            if (response.isSuccessful) {
                alertId = response.body()?.alertId ?: alertId
                apiSuccess = true
            }
        } catch (_: Exception) {
            apiSuccess = false
        }

        val statuses = activeContacts.map { contact ->
            val smsSent = sendEmergencySMS(contact.phoneNumber, fullMessage)
            ContactNotificationStatus(
                contact = contact,
                smsSent = smsSent,
                apiNotified = apiSuccess,
                errorMessage = if (!smsSent && !apiSuccess) {
                    "SMS permission missing or network unavailable"
                } else {
                    null
                }
            )
        }

        NotificationService(context).showEmergencyNotification(
            title = "Emergency SOS Sent",
            message = if (activeContacts.isNotEmpty()) {
                "Alert sent to ${activeContacts.size} emergency contact(s)."
            } else {
                "SOS active! Please add emergency contacts in SOS settings."
            }
        )

        if (startForegroundService) {
            startSOSForegroundService(alertId, fullMessage)
        }

        val anyNotified = apiSuccess || statuses.any { it.smsSent }
        SOSResult(
            success = anyNotified || activeContacts.isEmpty(),
            alertId = alertId,
            location = location,
            contactStatuses = statuses,
            message = when {
                activeContacts.isEmpty() -> "SOS active. Koi emergency contact save nahi hai."
                anyNotified -> "Emergency SOS bhej diya gaya hai (${activeContacts.size} contacts)."
                else -> "SOS active hai, lekin SMS aur internet dono uplabdh nahi hain."
            }
        )
    }

    suspend fun cancelSOS() = withContext(Dispatchers.Main) {
        val stopIntent = Intent(context, SOSForegroundService::class.java).apply {
            action = SOSForegroundService.ACTION_STOP_SOS
        }
        context.stopService(stopIntent)
        NotificationService(context).cancelNotification(NotificationService.EMERGENCY_NOTIFICATION_ID)
    }

    suspend fun getLocation(): LocationData? = withContext(Dispatchers.IO) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return@withContext null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            try {
                if (!locationManager.isProviderEnabled(provider)) continue
                val loc = locationManager.getLastKnownLocation(provider) ?: continue
                if (bestLocation == null || loc.accuracy < bestLocation.accuracy) {
                    bestLocation = loc
                }
            } catch (_: SecurityException) {
            }
        }

        if (bestLocation != null) {
            return@withContext LocationData(
                latitude = bestLocation.latitude,
                longitude = bestLocation.longitude,
                accuracy = bestLocation.accuracy,
                timestamp = bestLocation.time
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers.firstOrNull {
                runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false)
            } ?: return@withContext null

            val freshLocation = withTimeoutOrNull(3000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cancellationSignal = CancellationSignal()
                    cont.invokeOnCancellation { cancellationSignal.cancel() }
                    try {
                        locationManager.getCurrentLocation(
                            activeProvider,
                            cancellationSignal,
                            context.mainExecutor
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    } catch (_: SecurityException) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }

            if (freshLocation != null) {
                return@withContext LocationData(
                    latitude = freshLocation.latitude,
                    longitude = freshLocation.longitude,
                    accuracy = freshLocation.accuracy,
                    timestamp = freshLocation.time
                )
            }
        }

        null
    }

    fun sendEmergencySMS(phoneNumber: String, message: String): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return false

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPermission) return false

        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(cleaned, null, parts, null, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startSOSForegroundService(alertId: String?, message: String) {
        val intent = Intent(context, SOSForegroundService::class.java).apply {
            action = SOSForegroundService.ACTION_START_SOS
            putExtra(SOSForegroundService.EXTRA_ALERT_ID, alertId)
            putExtra(SOSForegroundService.EXTRA_MESSAGE, message)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
        }
    }

    private fun buildEmergencyText(baseMessage: String, location: LocationData?): String {
        return if (location != null) {
            val mapsUrl = "https://maps.google.com/?q=${location.latitude},${location.longitude}"
            "$baseMessage Location: $mapsUrl"
        } else {
            baseMessage
        }
    }
}
