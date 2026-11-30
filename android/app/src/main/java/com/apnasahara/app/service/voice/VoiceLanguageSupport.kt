package com.apnasahara.app.service.voice

object VoiceLanguageSupport {
    private val localeTags = mapOf(
        "en" to "en-IN", "hi" to "hi-IN", "hi-en" to "hi-IN",
        "pa" to "pa-IN", "bn" to "bn-IN", "mr" to "mr-IN", "gu" to "gu-IN",
        "ta" to "ta-IN", "te" to "te-IN", "kn" to "kn-IN", "ml" to "ml-IN",
        "or" to "or-IN", "as" to "as-IN", "ur" to "ur-IN"
    )

    fun speechLocale(language: String): String = localeTags[language.lowercase()]
        ?: language.takeIf { it.contains('-') }
        ?: "hi-IN"

    fun resolveAvailableLocale(requested: String, available: Set<String>): String {
        if (available.isEmpty()) return requested
        val reported = available.map { it.replace('_', '-') }
        val exact = reported.firstOrNull { it.equals(requested.replace('_', '-'), ignoreCase = true) }
        if (exact != null) return exact
        val sameLanguage = reported.firstOrNull { matchesLocale(it, requested) }
        if (sameLanguage != null) return sameLanguage
        return listOf("hi", "en").firstNotNullOfOrNull { fallbackLanguage ->
            reported.firstOrNull { it.substringBefore('-').equals(fallbackLanguage, ignoreCase = true) }
        } ?: reported.first()
    }

    /** Runtime fallback order for engines that provide no usable supported-locale list. */
    fun nextRuntimeFallback(attempted: Set<String>, available: Set<String> = emptySet()): String? {
        val normalizedAttempts = attempted.map { it.replace('_', '-').lowercase() }.toSet()
        val reported = available.map { it.replace('_', '-') }
        val preferred = listOf("hi", "en").mapNotNull { language ->
            reported.firstOrNull { it.substringBefore('-').equals(language, ignoreCase = true) }
        }
        val candidates = (preferred + reported + listOf("hi-IN", "en-IN")).distinct()
        return candidates.firstOrNull { it.replace('_', '-').lowercase() !in normalizedAttempts }
    }

    fun matchesLocale(availableTag: String, requestedTag: String): Boolean =
        availableTag.equals(requestedTag, ignoreCase = true) ||
            availableTag.substringBefore('-').equals(requestedTag.substringBefore('-'), ignoreCase = true)
}
