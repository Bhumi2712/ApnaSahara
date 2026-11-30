package com.apnasahara.app.domain.model

data class UserPreferences(
    val language: String = "hi",
    val voiceSpeed: Float = 1.0f,
    val textScale: Float = 1.0f,
    val isOnboardingComplete: Boolean = false,
    val userName: String = "",
    val emergencyMessage: String = "Mujhe madad chahiye! Yeh mera emergency hai."
)
