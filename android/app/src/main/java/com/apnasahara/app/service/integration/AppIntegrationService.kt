package com.apnasahara.app.service.integration

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

data class IntegrationResult(
    val success: Boolean,
    val message: String,
    val errorCode: String? = null
)

class AppIntegrationService(
    private val context: Context
) {

    fun isAppInstalled(packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun openWhatsApp(phoneNumber: String? = null, message: String? = null): IntegrationResult {
        val whatsappInstalled = isAppInstalled(WHATSAPP_PACKAGE) || isAppInstalled(WHATSAPP_BUSINESS_PACKAGE)
        if (!whatsappInstalled && phoneNumber.isNullOrBlank()) {
            return IntegrationResult(
                success = false,
                message = "WhatsApp is not installed on this phone.",
                errorCode = "APP_NOT_INSTALLED"
            )
        }

        return try {
            if (!phoneNumber.isNullOrBlank()) {
                val formattedPhone = formatPhoneForWhatsApp(phoneNumber)
                val encodedMessage = Uri.encode(message.orEmpty())
                val url = if (encodedMessage.isNotEmpty()) {
                    "https://wa.me/$formattedPhone?text=$encodedMessage"
                } else {
                    "https://wa.me/$formattedPhone"
                }
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (isAppInstalled(WHATSAPP_PACKAGE)) {
                        setPackage(WHATSAPP_PACKAGE)
                    } else if (isAppInstalled(WHATSAPP_BUSINESS_PACKAGE)) {
                        setPackage(WHATSAPP_BUSINESS_PACKAGE)
                    }
                }
                context.startActivity(intent)
                IntegrationResult(
                    success = true,
                    message = "WhatsApp khol diya gaya hai. Message bhejne ke liye Send button dabayein."
                )
            } else {
                val pkg = if (isAppInstalled(WHATSAPP_PACKAGE)) WHATSAPP_PACKAGE else WHATSAPP_BUSINESS_PACKAGE
                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                    IntegrationResult(success = true, message = "WhatsApp khol diya gaya hai.")
                } else {
                    IntegrationResult(
                        success = false,
                        message = "Unable to launch WhatsApp.",
                        errorCode = "LAUNCH_FAILED"
                    )
                }
            }
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "WhatsApp kholne mein samasya aayi: ${e.message}",
                errorCode = "EXCEPTION"
            )
        }
    }

    fun openFacebook(): IntegrationResult {
        return try {
            val fbPackage = when {
                isAppInstalled(FACEBOOK_PACKAGE) -> FACEBOOK_PACKAGE
                isAppInstalled(FACEBOOK_LITE_PACKAGE) -> FACEBOOK_LITE_PACKAGE
                else -> null
            }

            val intent = if (fbPackage != null) {
                context.packageManager.getLaunchIntentForPackage(fbPackage)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com"))
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                IntegrationResult(success = true, message = "Facebook khol diya gaya hai.")
            } else {
                IntegrationResult(
                    success = false,
                    message = "Facebook kholne mein samasya aayi.",
                    errorCode = "LAUNCH_FAILED"
                )
            }
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "Facebook open failed: ${e.message}",
                errorCode = "EXCEPTION"
            )
        }
    }

    fun openYouTube(query: String? = null): IntegrationResult {
        return try {
            val youtubeUri = if (!query.isNullOrBlank()) {
                Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            } else {
                Uri.parse("https://www.youtube.com")
            }

            val intent = if (query.isNullOrBlank() && isAppInstalled(YOUTUBE_PACKAGE)) {
                context.packageManager.getLaunchIntentForPackage(YOUTUBE_PACKAGE)
            } else {
                Intent(Intent.ACTION_VIEW, youtubeUri).apply {
                    if (isAppInstalled(YOUTUBE_PACKAGE)) {
                        setPackage(YOUTUBE_PACKAGE)
                    }
                }
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                IntegrationResult(success = true, message = "YouTube khol diya gaya hai.")
            } else {
                IntegrationResult(
                    success = false,
                    message = "YouTube kholne mein samasya aayi.",
                    errorCode = "LAUNCH_FAILED"
                )
            }
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "YouTube open failed: ${e.message}",
                errorCode = "EXCEPTION"
            )
        }
    }

    fun openCamera(): IntegrationResult {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                IntegrationResult(success = true, message = "Camera khol diya gaya hai.")
            } else {
                val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                IntegrationResult(success = true, message = "Camera khol diya gaya hai.")
            }
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "Camera kholne mein samasya aayi: ${e.message}",
                errorCode = "EXCEPTION"
            )
        }
    }

    fun openAppByName(appName: String, params: Map<String, String> = emptyMap()): IntegrationResult {
        return when (appName.lowercase().trim()) {
            "whatsapp" -> openWhatsApp(params["phone_number"], params["message"])
            "facebook" -> openFacebook()
            "youtube" -> openYouTube(params["query"])
            "camera" -> openCamera()
            "phone", "dialer" -> {
                val intent = Intent(Intent.ACTION_DIAL).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                IntegrationResult(success = true, message = "Phone dialer khol diya gaya hai.")
            }
            "messages", "sms" -> {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_MESSAGING)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                    IntegrationResult(success = true, message = "Messages khol diya gaya hai.")
                } catch (e: Exception) {
                    IntegrationResult(
                        success = false,
                        message = "Messages app nahi khul saka: ${e.message}",
                        errorCode = "LAUNCH_FAILED"
                    )
                }
            }
            else -> IntegrationResult(
                success = false,
                message = "$appName app abhi support nahi hai.",
                errorCode = "UNSUPPORTED_APP"
            )
        }
    }

    fun makePhoneCall(phoneNumber: String): IntegrationResult {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) {
            return IntegrationResult(
                success = false,
                message = "Phone number uplabdh nahi hai.",
                errorCode = "INVALID_NUMBER"
            )
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        return try {
            val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
            val intent = Intent(action, Uri.parse("tel:$cleaned")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val msg = if (hasCallPermission) {
                "$cleaned par call lagaya ja raha hai."
            } else {
                "Dialer par $cleaned khol diya gaya hai. Call button dabayein."
            }
            IntegrationResult(success = true, message = msg)
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "Call karne mein samasya aayi: ${e.message}",
                errorCode = "CALL_FAILED"
            )
        }
    }

    fun sendSMS(phoneNumber: String, message: String): IntegrationResult {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) {
            return IntegrationResult(
                success = false,
                message = "Phone number uplabdh nahi hai.",
                errorCode = "INVALID_NUMBER"
            )
        }

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        return try {
            if (hasSmsPermission) {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(message)
                smsManager.sendMultipartTextMessage(cleaned, null, parts, null, null)
                IntegrationResult(success = true, message = "SMS bhej diya gaya hai.")
            } else {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                IntegrationResult(
                    success = true,
                    message = "SMS app khol diya gaya hai. Send button dabayein."
                )
            }
        } catch (e: Exception) {
            IntegrationResult(
                success = false,
                message = "SMS bhejne mein samasya aayi: ${e.message}",
                errorCode = "SMS_FAILED"
            )
        }
    }

    private fun formatPhoneForWhatsApp(phoneNumber: String): String {
        val digits = phoneNumber.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    companion object {
        private const val WHATSAPP_PACKAGE = "com.whatsapp"
        private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
        private const val FACEBOOK_PACKAGE = "com.facebook.katana"
        private const val FACEBOOK_LITE_PACKAGE = "com.facebook.lite"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }
}
