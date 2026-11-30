package com.apnasahara.app.domain.model

data class ChatMessage(
    val id: Long = 0,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long,
    val language: String = "hi"
)
