package com.apnasahara.app.util

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val HINDI_DIGITS = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

fun Long.toFormattedDate(locale: Locale = Locale("hi", "IN")): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", locale)
    return formatter.format(Date(this))
}

fun Long.toFormattedTime(is24Hour: Boolean = false, locale: Locale = Locale("en", "IN")): String {
    val pattern = if (is24Hour) "HH:mm" else "hh:mm a"
    val formatter = SimpleDateFormat(pattern, locale)
    return formatter.format(Date(this))
}

fun Long.toFormattedDateTime(locale: Locale = Locale("en", "IN")): String {
    val formatter = SimpleDateFormat("dd MMM, hh:mm a", locale)
    return formatter.format(Date(this))
}

fun Long.toRelativeDateLabel(useHindi: Boolean = true): String {
    val target = Calendar.getInstance().apply { timeInMillis = this@toRelativeDateLabel }
    val today = Calendar.getInstance()
    val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        target.isSameDayAs(today) -> if (useHindi) "आज" else "Today"
        target.isSameDayAs(tomorrow) -> if (useHindi) "कल" else "Tomorrow"
        target.isSameDayAs(yesterday) -> if (useHindi) "बीता कल" else "Yesterday"
        else -> toFormattedDate(if (useHindi) Locale("hi", "IN") else Locale.getDefault())
    }
}

private fun Calendar.isSameDayAs(other: Calendar): Boolean {
    return get(Calendar.YEAR) == other.get(Calendar.YEAR) &&
        get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR)
}

fun Int.toHindiDigits(): String = this.toString().toHindiDigits()

fun String.toHindiDigits(): String {
    val builder = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            builder.append(HINDI_DIGITS[ch - '0'])
        } else {
            builder.append(ch)
        }
    }
    return builder.toString()
}

fun String.fromHindiDigits(): String {
    val builder = StringBuilder(length)
    for (ch in this) {
        val index = HINDI_DIGITS.indexOf(ch)
        if (index >= 0) {
            builder.append(('0'.code + index).toChar())
        } else {
            builder.append(ch)
        }
    }
    return builder.toString()
}

fun Context.hasPermission(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

fun Context.hasAllPermissions(permissions: Collection<String>): Boolean {
    return permissions.all { hasPermission(it) }
}

fun Context.hasLocationPermission(): Boolean {
    return hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
        hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
}

fun Context.hasAudioPermission(): Boolean {
    return hasPermission(Manifest.permission.RECORD_AUDIO)
}

fun Context.hasCallAndSmsPermissions(): Boolean {
    return hasPermission(Manifest.permission.CALL_PHONE) &&
        hasPermission(Manifest.permission.SEND_SMS)
}

fun Context.hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        hasPermission(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        true
    }
}

fun Context.isAppInstalled(packageName: String): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}

fun Context.launchApp(packageName: String): Boolean {
    val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        startActivity(launchIntent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

fun Context.dialPhoneNumber(phoneNumber: String, directCallIfPermitted: Boolean = false): Boolean {
    val sanitized = phoneNumber.sanitizePhoneNumber()
    if (sanitized.isBlank()) return false

    val useDirectCall = directCallIfPermitted && hasPermission(Manifest.permission.CALL_PHONE)
    val action = if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
    val intent = Intent(action, Uri.parse("tel:$sanitized")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

fun Context.openWhatsAppChat(phoneNumber: String, message: String = ""): Boolean {
    val digitsOnly = phoneNumber.filter { it.isDigit() }
    val normalized = if (digitsOnly.length == 10) "91$digitsOnly" else digitsOnly
    val encodedMessage = Uri.encode(message)
    val uri = Uri.parse("https://wa.me/$normalized?text=$encodedMessage")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        when {
            isAppInstalled(Constants.WHATSAPP_PACKAGE) -> setPackage(Constants.WHATSAPP_PACKAGE)
            isAppInstalled(Constants.WHATSAPP_BUSINESS_PACKAGE) -> setPackage(Constants.WHATSAPP_BUSINESS_PACKAGE)
        }
    }
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

fun String.sanitizePhoneNumber(): String {
    return trim().filterIndexed { index, c ->
        c.isDigit() || (c == '+' && index == 0)
    }
}

fun Context.showLongToast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
