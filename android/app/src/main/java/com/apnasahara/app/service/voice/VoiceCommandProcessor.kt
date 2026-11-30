package com.apnasahara.app.service.voice

import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.domain.model.VoiceCommand
import com.apnasahara.app.service.intent.IntentClassifier
import java.util.Calendar

class VoiceCommandProcessor(
    private val intentClassifier: IntentClassifier = IntentClassifier()
) {

    private val hinglishMarkers = setOf(
        "karo", "kar", "kardo", "karna", "bhejo", "bhej", "kholo", "khol",
        "baje", "dawai", "dawa", "goli", "yaad", "dilao", "madad", "bachao",
        "haan", "han", "nahi", "na", "mat", "ruko", "dobara", "phir", "fir",
        "batao", "bataiye", "ko", "ki", "ka", "ke", "pe", "par", "mein", "me",
        "hai", "hain", "chahiye", "mera", "meri", "mere", "apna", "subah",
        "shaam", "raat", "dopahar", "kal", "aaj", "roz", "rozana", "lagao",
        "milao", "baat", "sandesh", "likho", "badlo", "theek", "thik"
    )

    fun processCommand(transcribedText: String): VoiceCommand {
        val cleaned = transcribedText.trim()
        val detectedLanguage = detectLanguage(cleaned)
        val classification = intentClassifier.classify(cleaned)
        val entities = extractEntities(cleaned, classification.intent)
        val confidence = scoreConfidence(cleaned, classification.intent, classification.confidence, entities)

        return VoiceCommand(
            transcribedText = cleaned,
            detectedLanguage = detectedLanguage,
            intent = classification.intent,
            entities = entities,
            confidence = confidence
        )
    }

    fun detectLanguage(text: String): Language {
        if (text.isBlank()) return Language.HINDI

        var devanagariCount = 0
        var latinCount = 0
        for (ch in text) {
            when (ch) {
                in '\u0900'..'\u097F' -> devanagariCount++
                in 'a'..'z', in 'A'..'Z' -> latinCount++
            }
        }

        if (devanagariCount > 0) {
            return if (latinCount > devanagariCount) Language.HINGLISH else Language.HINDI
        }

        val tokens = text.lowercase().split(Regex("[\\s,?!.]+")).filter { it.isNotBlank() }
        val hinglishHits = tokens.count { it in hinglishMarkers }
        return if (hinglishHits > 0) Language.HINGLISH else Language.ENGLISH
    }

    fun extractIntent(text: String): UserIntent {
        return intentClassifier.classifyIntent(text)
    }

    fun extractEntities(text: String, intent: UserIntent): Map<String, String> {
        val entities = mutableMapOf<String, String>()
        val normalized = text.trim()

        when (intent) {
            UserIntent.MAKE_CALL -> {
                extractContactNameForCall(normalized)?.let { entities["contact_name"] = it }
                extractPhoneNumber(normalized)?.let { entities["phone_number"] = it }
            }

            UserIntent.SEND_MESSAGE -> {
                extractMessagePlatform(normalized)?.let { entities["platform"] = it }
                extractContactNameForMessage(normalized)?.let { entities["contact_name"] = it }
                extractPhoneNumber(normalized)?.let { entities["phone_number"] = it }
                extractMessageBody(normalized)?.let { entities["message"] = it }
            }

            UserIntent.OPEN_APP -> {
                extractAppName(normalized)?.let { entities["app_name"] = it }
            }

            UserIntent.SET_REMINDER -> {
                extractReminderDetails(normalized, entities)
            }

            UserIntent.ASK_QUESTION -> {
                entities["query"] = normalized
            }

            else -> Unit
        }

        return entities
    }

    private fun scoreConfidence(
        text: String,
        intent: UserIntent,
        baseConfidence: Float,
        entities: Map<String, String>
    ): Float {
        if (text.isBlank()) return 0.0f
        var score = baseConfidence
        when (intent) {
            UserIntent.MAKE_CALL -> {
                if (entities.containsKey("contact_name") || entities.containsKey("phone_number")) {
                    score += 0.1f
                } else {
                    score -= 0.15f
                }
            }
            UserIntent.SEND_MESSAGE -> {
                if (entities.containsKey("contact_name") || entities.containsKey("phone_number")) {
                    score += 0.08f
                }
                if (entities.containsKey("message")) score += 0.05f
            }
            UserIntent.OPEN_APP -> {
                if (entities.containsKey("app_name")) score += 0.12f else score -= 0.15f
            }
            UserIntent.SET_REMINDER -> {
                if (entities.containsKey("reminder_title")) score += 0.08f
                if (entities.containsKey("time_millis")) score += 0.05f
            }
            else -> Unit
        }
        return score.coerceIn(0.1f, 0.99f)
    }

    private fun extractPhoneNumber(text: String): String? {
        val match = Regex("(\\+?\\d[\\d\\s-]{7,14}\\d)").find(text)
        return match?.value?.replace(Regex("[\\s-]"), "")
    }

    private fun extractContactNameForCall(text: String): String? {
        val patterns = listOf(
            Regex("^(.+?)\\s+(?:ko|to)\\s+(?:call|phone|ring|baat|mila|lagao)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:call|phone|dial|ring)\\s+(?:to\\s+)?(.+?)(?:\\s+now|\\s+please)?$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+को\\s+(?:कॉल|फोन|फ़ोन|मिला|लगाओ)", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            val raw = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            val cleaned = cleanContactName(raw)
            if (!cleaned.isNullOrBlank()) return cleaned
        }
        return null
    }

    private fun extractContactNameForMessage(text: String): String? {
        val patterns = listOf(
            Regex("^(.+?)\\s+(?:ko|को|ke\\s+liye|के\\s+लिए)\\s+(?:whatsapp|message|msg|sms|sandesh|मैसेज|संदेश|भेजो|लिखो)", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:ko|को|ke\\s+liye|के\\s+लिए)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:whatsapp|message|msg|sms|text)\\s+(?:to\\s+)?([a-zA-Z\\u0900-\\u097F\\s]{2,30}?)(?:\\s+(?:ki|that|saying|pe|par|ko|bhejo|send)|$)", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            val raw = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            val cleaned = cleanContactName(raw)
            if (!cleaned.isNullOrBlank()) return cleaned
        }
        return null
    }

    private fun cleanContactName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val stopWords = setOf(
            "call", "phone", "karo", "kardo", "kar", "do", "please", "ji",
            "whatsapp", "message", "msg", "sms", "bhejo", "send", "to", "ko", "pe", "par",
            "कॉल", "फोन", "करो", "भेजो", "मैसेज"
        )
        val filtered = raw.split(Regex("\\s+"))
            .filter { it.lowercase() !in stopWords }
            .joinToString(" ")
            .trim()
        return filtered.takeIf { it.length >= 2 }
    }

    private fun extractMessagePlatform(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("sms") -> "SMS"
            lower.contains("whatsapp") || lower.contains("व्हाट्सएप") -> "WhatsApp"
            else -> "WhatsApp"
        }
    }

    private fun extractMessageBody(text: String): String? {
        var body = text.trim()

        // 1. Check connector words "ki", "that", "saying", "कि"
        val kiMatch = Regex("(?:\\b(?:ki|that|saying|likho|bolna)\\b|कि|लिखो)\\s+(.+)$", RegexOption.IGNORE_CASE).find(body)
        if (kiMatch != null) {
            val extracted = kiMatch.groupValues[1].trim()
            val cleaned = cleanMessageBodyText(extracted)
            if (!cleaned.isNullOrBlank()) return cleaned
        }

        // 2. Remove recipient prefix e.g. "Mummy ko", "Mumma ko", "मम्मी को"
        body = body.replace(Regex("^.+?\\s+(?:ko|को|ke\\s+liye|के\\s+लिए)\\s*", RegexOption.IGNORE_CASE), "")

        // 3. Remove command prefix e.g. "WhatsApp par", "WhatsApp pe", "WhatsApp me", "message"
        body = body.replace(Regex("^(?:whatsapp\\s+(?:par|per|mein|pe|me|ka|पर|पे|में|का)\\b\\s*|whatsapp\\s+|व्हाट्सएप\\s+(?:पर|पे|में|का)?\\s*|व्हाट्सऐप\\s+(?:पर|पे|में|का)?\\s*|message|msg|sms|sandesh|मैसेज|संदेश)\\s*", RegexOption.IGNORE_CASE), "")

        // 4. Remove command suffixes e.g. "message bhejo", "message bhej do", "bhejo", "bhej do", "send karo"
        body = body.replace(Regex("\\s+(?:message|msg|sms|sandesh|मैसेज|संदेश)?\\s*(?:bhejo|bhej\\s+do|send\\s+karo|send\\s+kardo|send|karo|kardo|kar\\s+do|bolo|bol\\s+do|likho|likh\\s+do|भेजो|भेज\\s+दो|करो|कर\\s+दो|लिखो|लिख\\s+दो|बोलो|बोल\\s+दो)$", RegexOption.IGNORE_CASE), "")

        val cleaned = cleanMessageBodyText(body)
        return cleaned.ifBlank { null }
    }

    private fun cleanMessageBodyText(text: String): String {
        var str = text.trim()
        str = str.replace(Regex("^(?:whatsapp\\s+(?:par|per|mein|pe|me|ka|पर|पे|में|का)\\b\\s*|whatsapp\\s+|message|msg|sms|sandesh|मैसेज|संदेश)\\s*", RegexOption.IGNORE_CASE), "")
        str = str.replace(Regex("\\s+(?:message|msg|sms|sandesh|मैसेज|संदेश)?\\s*(?:bhejo|bhej\\s+do|send\\s+karo|send\\s+kardo|send|karo|kardo|kar\\s+do|bolo|bol\\s+do|likho|likh\\s+do|भेजो|भेज\\s+दो|करो|कर\\s+दो|लिखो|लिख\\s+दो|बोलो|बोल\\s+दो)$", RegexOption.IGNORE_CASE), "")
        str = str.replace(Regex("\\s+(?:message|msg|sms|sandesh|मैसेज|संदेश)$", RegexOption.IGNORE_CASE), "")
        return str.trim()
    }

    private fun extractAppName(text: String): String? {
        val lower = text.lowercase()
        val knownApps = listOf(
            "whatsapp" to "WhatsApp",
            "व्हाट्सएप" to "WhatsApp",
            "youtube" to "YouTube",
            "यूट्यूब" to "YouTube",
            "facebook" to "Facebook",
            "फेसबुक" to "Facebook",
            "camera" to "Camera",
            "कैमरा" to "Camera",
            "photo" to "Camera",
            "phone" to "Phone",
            "messages" to "Messages"
        )
        for ((key, canonical) in knownApps) {
            if (lower.contains(key)) return canonical
        }
        val fallback = Regex("(?:open|launch|start)\\s+([a-zA-Z0-9]+)", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
        return fallback
    }

    private fun extractReminderDetails(text: String, entities: MutableMap<String, String>) {
        val lower = text.lowercase()

        val reminderType = when {
            lower.contains("dawai") || lower.contains("dawa") || lower.contains("medicine") ||
                lower.contains("tablet") || lower.contains("goli") || lower.contains("दवाई") || lower.contains("दवा") ->
                ReminderType.MEDICINE
            lower.contains("doctor") || lower.contains("appointment") || lower.contains("hospital") || lower.contains("डॉक्टर") ->
                ReminderType.APPOINTMENT
            lower.contains("roz") || lower.contains("daily") || lower.contains("everyday") || lower.contains("हर रोज") ->
                ReminderType.DAILY_TASK
            else -> ReminderType.CUSTOM
        }
        entities["reminder_type"] = reminderType.name

        val repeatType = when {
            lower.contains("roz") || lower.contains("rozana") || lower.contains("daily") || lower.contains("every day") ->
                RepeatType.DAILY
            lower.contains("weekly") || lower.contains("hafte") || lower.contains("every week") ->
                RepeatType.WEEKLY
            else -> RepeatType.ONCE
        }
        entities["repeat_type"] = repeatType.name

        val calendar = Calendar.getInstance()
        var hour = -1
        var minute = 0

        val colonMatch = Regex("(\\d{1,2}):(\\d{2})\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(lower)
        val bajeMatch = Regex("(\\d{1,2})\\s*(?:baje|o'clock|am|pm|बजे)", RegexOption.IGNORE_CASE).find(lower)

        if (colonMatch != null) {
            hour = colonMatch.groupValues[1].toIntOrNull() ?: -1
            minute = colonMatch.groupValues[2].toIntOrNull() ?: 0
            val amPm = colonMatch.groupValues[3].lowercase()
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
        } else if (bajeMatch != null) {
            hour = bajeMatch.groupValues[1].toIntOrNull() ?: -1
            val token = bajeMatch.value.lowercase()
            if (token.contains("pm") && hour in 1..11) hour += 12
            if (token.contains("am") && hour == 12) hour = 0
        }

        // Adjust 12-hour value using Hindi time-of-day cues
        if (hour in 1..11 && (lower.contains("shaam") || lower.contains("raat") || lower.contains("dopahar") || lower.contains("शाम") || lower.contains("रात"))) {
            if (!(lower.contains("dopahar") && hour == 12)) {
                hour += 12
            }
        } else if (hour == -1) {
            hour = when {
                lower.contains("subah") || lower.contains("morning") || lower.contains("सुबह") -> 8
                lower.contains("dopahar") || lower.contains("afternoon") -> 13
                lower.contains("shaam") || lower.contains("evening") || lower.contains("शाम") -> 18
                lower.contains("raat") || lower.contains("night") || lower.contains("रात") -> 21
                else -> -1
            }
        }

        if (hour in 0..23) {
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            if (lower.contains("kal") || lower.contains("tomorrow") || calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }
            entities["time_millis"] = calendar.timeInMillis.toString()
            entities["time_display"] = String.format("%02d:%02d", hour, minute)
        } else {
            // Default to 1 hour from now
            calendar.add(Calendar.HOUR_OF_DAY, 1)
            entities["time_millis"] = calendar.timeInMillis.toString()
        }

        val title = when (reminderType) {
            ReminderType.MEDICINE -> if (lower.contains("subah")) "Morning Medicine (Dawai)" else "Medicine Reminder (Dawai)"
            ReminderType.APPOINTMENT -> "Doctor Appointment"
            else -> text.replace(Regex("remind me to|yaad dilao|reminder|set|lagao", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { "Reminder" }
        }
        entities["reminder_title"] = title
    }
}
