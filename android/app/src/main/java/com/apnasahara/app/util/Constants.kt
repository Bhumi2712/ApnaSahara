package com.apnasahara.app.util

object Constants {

    // Application & Database
    const val APP_PACKAGE_NAME = "com.apnasahara.app"
    const val DATABASE_NAME = "apnasahara_db"
    const val DATABASE_VERSION = 1

    // External App Package Names
    const val WHATSAPP_PACKAGE = "com.whatsapp"
    const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val PHONE_DIALER_PACKAGE = "com.google.android.dialer"

    // Notification Channel IDs
    const val CHANNEL_REMINDERS = "apnasahara_reminders"
    const val CHANNEL_EMERGENCY = "apnasahara_emergency"
    const val CHANNEL_FAMILY = "apnasahara_family"
    const val CHANNEL_GENERAL = "apnasahara_general"

    // Notification IDs
    const val NOTIFICATION_ID_SOS_FOREGROUND = 1001
    const val NOTIFICATION_ID_REMINDER_BASE = 2000
    const val NOTIFICATION_ID_FAMILY_CHECKIN = 3001
    const val NOTIFICATION_ID_GENERAL = 4001

    // Broadcast & Service Actions
    const val ACTION_REMINDER = "com.apnasahara.app.ACTION_REMINDER"
    const val ACTION_REMINDER_TAKEN = "com.apnasahara.app.ACTION_REMINDER_TAKEN"
    const val ACTION_REMINDER_SNOOZE = "com.apnasahara.app.ACTION_REMINDER_SNOOZE"
    const val ACTION_SOS_START = "com.apnasahara.app.ACTION_SOS_START"
    const val ACTION_SOS_STOP = "com.apnasahara.app.ACTION_SOS_STOP"

    // Intent Extras
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_CATEGORY = "extra_reminder_category"
    const val EXTRA_SOS_MESSAGE = "extra_sos_message"

    // DataStore & Preferences
    const val PREFS_NAME = "apnasahara_prefs"
    const val KEY_LANGUAGE = "pref_language"
    const val KEY_ONBOARDING_COMPLETE = "pref_onboarding_complete"
    const val KEY_USER_NAME = "pref_user_name"
    const val KEY_USER_PHONE = "pref_user_phone"
    const val KEY_VOICE_SPEED = "pref_voice_speed"
    const val KEY_LARGE_TEXT = "pref_large_text"
    const val KEY_FAMILY_LINK_CODE = "pref_family_link_code"
    const val KEY_LAST_CHECKIN_TIME = "pref_last_checkin_time"

    // Defaults & Configuration
    const val LANGUAGE_HINDI = "hi"
    const val LANGUAGE_ENGLISH = "en"
    const val DEFAULT_LANGUAGE = LANGUAGE_HINDI
    const val DEFAULT_VOICE_SPEED = 0.85f
    const val DEFAULT_SNOOZE_MINUTES = 10
    const val SOS_COUNTDOWN_SECONDS = 5
    const val SOS_LOCATION_INTERVAL_MS = 15_000L

    // Networking
    const val BACKEND_BASE_URL = "http://10.0.2.2:8000/"
    const val API_TIMEOUT_SECONDS = 30L

    // Helplines (India)
    const val EMERGENCY_HELPLINE_NUMBER = "112"
    const val SENIOR_CITIZEN_HELPLINE_NUMBER = "14567"
    const val AMBULANCE_HELPLINE_NUMBER = "108"
}
