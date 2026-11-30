package com.apnasahara.app.service.intent

import com.apnasahara.app.domain.model.UserIntent

class IntentClassifier {

    data class ClassificationResult(
        val intent: UserIntent,
        val confidence: Float,
        val matchedKeywords: List<String> = emptyList()
    )

    private val intentPatterns: Map<UserIntent, List<String>> = mapOf(
        UserIntent.EMERGENCY_SOS to listOf(
            "madad", "bachao", "emergency", "sos", "help", "danger", "khatra",
            "ambulance", "police", "gir gaya", "gir gayi", "bimar", "chakkar",
            "heart attack", "hospital", "doctor jaldi", "jaldi aao",
            "मदद", "बचाओ", "आपातकाल", "खतरा", "एम्बुलेंस", "पुलिस"
        ),
        UserIntent.CANCEL to listOf(
            "cancel", "band karo", "ruko", "stop", "chhodo", "chodo", "hatao",
            "abort", "quit", "back", "रद्द", "रुको", "बंद करो", "छोड़ो", "हटाओ"
        ),
        UserIntent.DENY to listOf(
            "nahi", "na", "mat", "mat karo", "rehne do", "no", "nope", "don't",
            "dont", "galat", "wrong", "never", "cancel it",
            "नहीं", "ना", "मत", "मत करो", "रहने दो", "गलत"
        ),
        UserIntent.CONFIRM to listOf(
            "haan", "ha", "han", "hanji", "haanji", "yes", "yeah", "yep",
            "ok", "okay", "theek hai", "thik hai", "kar do", "kardo",
            "bhej do", "bhejdo", "confirm", "proceed", "bilkul", "zaroor", "sahi hai",
            "हाँ", "हां", "जी", "ठीक है", "कर दो", "भेज दो", "बिल्कुल", "सही है"
        ),
        UserIntent.REPEAT to listOf(
            "repeat", "dobara", "phir se", "fir se", "again", "say again",
            "samajh nahi aaya", "kya kaha", "kya bola", "pardon", "sunai nahi diya",
            "दोबारा", "फिर से", "क्या कहा", "समझ नहीं आया"
        ),
        UserIntent.CHANGE to listOf(
            "change", "badlo", "badal do", "edit", "modify", "update",
            "alag", "doosra", "dusra", "naam badlo", "time badlo",
            "बदलो", "बदल दो", "दूसरा", "अलग"
        ),
        UserIntent.MAKE_CALL to listOf(
            "call", "phone", "baat karo", "baat karao", "baat karni hai",
            "mila do", "milao", "lagao", "dial", "ring", "phone lagao", "call karo",
            "कॉल", "फ़ोन", "फोन", "बात करो", "बात कराओ", "मिला दो", "लगाओ"
        ),
        UserIntent.SEND_MESSAGE to listOf(
            "message", "msg", "sms", "whatsapp", "bhejo", "bhej", "likho",
            "sandesh", "text", "bol do", "khabar bhejo",
            "मैसेज", "संदेश", "भेजो", "लिखो", "व्हाट्सएप"
        ),
        UserIntent.SET_REMINDER to listOf(
            "remind", "reminder", "yaad", "yaad dilao", "yaad rakhna",
            "dawai", "dawa", "medicine", "tablet", "goli", "doctor",
            "appointment", "alarm", "baje", "schedule",
            "याद", "याद दिलाओ", "दवाई", "दवा", "गोली", "डॉक्टर", "रिमाइंडर", "अलार्म"
        ),
        UserIntent.OPEN_APP to listOf(
            "open", "kholo", "khol do", "kholdo", "launch", "start",
            "chalao", "youtube", "facebook", "camera", "whatsapp kholo",
            "खोलो", "खोल दो", "चलाओ", "यूट्यूब", "फेसबुक", "कैमरा"
        ),
        UserIntent.ASK_QUESTION to listOf(
            "kya", "kaise", "kab", "kahan", "kaun", "kitna", "kitne", "kyun",
            "batao", "bataiye", "samjhao", "what", "how", "when", "where",
            "who", "why", "tell me", "weather", "mausam", "time", "samay", "taarikh", "date",
            "क्या", "कैसे", "कब", "कहाँ", "कौन", "कितना", "बताओ", "बताइए", "समय", "मौसम"
        )
    )

    // Priority order breaks ties safely (e.g., SOS > control intents > actions > question)
    private val priorityOrder = listOf(
        UserIntent.EMERGENCY_SOS,
        UserIntent.CANCEL,
        UserIntent.DENY,
        UserIntent.CONFIRM,
        UserIntent.REPEAT,
        UserIntent.CHANGE,
        UserIntent.MAKE_CALL,
        UserIntent.SEND_MESSAGE,
        UserIntent.SET_REMINDER,
        UserIntent.OPEN_APP,
        UserIntent.ASK_QUESTION
    )

    fun classify(text: String): ClassificationResult {
        val normalized = text.lowercase().trim()
        if (normalized.isEmpty()) {
            return ClassificationResult(UserIntent.ASK_QUESTION, 0.1f, emptyList())
        }

        val tokens = normalized.split(Regex("[\\s,।?!.]+")).filter { it.isNotBlank() }

        var bestIntent = UserIntent.ASK_QUESTION
        var bestScore = 0.0f
        var bestMatches = emptyList<String>()

        for (intent in priorityOrder) {
            val keywords = intentPatterns[intent].orEmpty()
            val matches = mutableListOf<String>()
            var score = 0f

            for (keyword in keywords) {
                val isPhrase = keyword.contains(" ")
                val matched = if (isPhrase) {
                    normalized.contains(keyword)
                } else {
                    tokens.contains(keyword)
                }

                if (matched) {
                    matches.add(keyword)
                    score += if (isPhrase) 0.45f else 0.35f
                }
            }

            // Disambiguate WhatsApp: "whatsapp pe message bhejo" -> SEND_MESSAGE, "whatsapp kholo" -> OPEN_APP
            if (intent == UserIntent.OPEN_APP &&
                normalized.contains("whatsapp") &&
                (normalized.contains("bhejo") || normalized.contains("message") || normalized.contains("send") || normalized.contains("भेजो"))
            ) {
                score -= 0.4f
            }

            // Disambiguate "call" vs "cancel" / "confirm"
            if (intent == UserIntent.CONFIRM && tokens.size > 3 && matches.none { it in listOf("haan", "yes", "ok", "okay", "confirm", "हाँ", "हां") }) {
                score -= 0.25f
            }

            if (score > bestScore) {
                bestScore = score
                bestIntent = intent
                bestMatches = matches
            }
        }

        val finalConfidence = if (bestMatches.isEmpty()) {
            0.35f
        } else {
            (0.55f + bestScore.coerceAtMost(0.43f)).coerceIn(0.0f, 0.98f)
        }

        return ClassificationResult(
            intent = bestIntent,
            confidence = finalConfidence,
            matchedKeywords = bestMatches.distinct()
        )
    }

    fun classifyIntent(text: String): UserIntent {
        return classify(text).intent
    }
}
