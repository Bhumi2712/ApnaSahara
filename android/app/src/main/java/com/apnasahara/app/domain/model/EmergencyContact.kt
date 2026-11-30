package com.apnasahara.app.domain.model

data class EmergencyContact(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val priority: Int,
    val isActive: Boolean = true
)
