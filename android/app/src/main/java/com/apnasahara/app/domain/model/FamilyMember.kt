package com.apnasahara.app.domain.model

data class FamilyMember(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val lastActiveTime: Long = 0,
    val isConnected: Boolean = false
)
