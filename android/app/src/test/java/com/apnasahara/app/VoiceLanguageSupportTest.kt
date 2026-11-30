package com.apnasahara.app

import com.apnasahara.app.service.voice.VoiceLanguageSupport
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceLanguageSupportTest {
    @Test
    fun `all requested language selections map to their expected India locale`() {
        val expected = mapOf(
            "hi" to "hi-IN", "en" to "en-IN", "hi-en" to "hi-IN", "pa" to "pa-IN",
            "bn" to "bn-IN", "mr" to "mr-IN", "gu" to "gu-IN", "ta" to "ta-IN",
            "te" to "te-IN", "kn" to "kn-IN", "ml" to "ml-IN", "or" to "or-IN",
            "as" to "as-IN", "ur" to "ur-IN"
        )
        expected.forEach { (language, locale) ->
            assertEquals(locale, VoiceLanguageSupport.speechLocale(language))
        }
    }

    @Test
    fun `unsupported speech locale chooses a reported Hindi or English fallback`() {
        assertEquals("hi-IN", VoiceLanguageSupport.resolveAvailableLocale("pa-IN", setOf("en-US", "hi-IN")))
        assertEquals("en-US", VoiceLanguageSupport.resolveAvailableLocale("pa-IN", setOf("en-US")))
    }

    @Test
    fun `regional mismatch returns the exact locale the recognizer reported`() {
        assertEquals("en-US", VoiceLanguageSupport.resolveAvailableLocale("en-IN", setOf("en-US")))
        assertEquals("bn-BD", VoiceLanguageSupport.resolveAvailableLocale("bn-IN", setOf("bn-BD")))
    }

    @Test
    fun `empty supported locale list leaves requested locale to engine runtime check`() {
        assertEquals("ta-IN", VoiceLanguageSupport.resolveAvailableLocale("ta-IN", emptySet()))
    }

    @Test
    fun `runtime unavailable locale advances through bounded Hindi and English fallbacks`() {
        assertEquals("hi-IN", VoiceLanguageSupport.nextRuntimeFallback(setOf("pa-IN")))
        assertEquals("en-IN", VoiceLanguageSupport.nextRuntimeFallback(setOf("pa-IN", "hi-IN")))
        assertEquals(null, VoiceLanguageSupport.nextRuntimeFallback(setOf("hi-IN", "en-IN")))
        assertEquals("hi-IN", VoiceLanguageSupport.nextRuntimeFallback(setOf("pa-IN"), setOf("pa-IN")))
    }
}
