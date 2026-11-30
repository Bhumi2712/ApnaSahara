package com.apnasahara.app.domain.model

enum class Language {
    HINDI,
    ENGLISH,
    HINGLISH
}

enum class UserIntent {
    MAKE_CALL,
    SEND_MESSAGE,
    OPEN_APP,
    SET_REMINDER,
    EMERGENCY_SOS,
    ASK_QUESTION,
    CANCEL,
    CONFIRM,
    DENY,
    REPEAT,
    CHANGE
}

data class VoiceCommand(
    val transcribedText: String,
    val detectedLanguage: Language,
    val intent: UserIntent,
    val entities: Map<String, String>,
    val confidence: Float
)
