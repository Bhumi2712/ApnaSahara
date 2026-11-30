package com.apnasahara.app.service.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.apnasahara.app.service.voice.VoiceLanguageSupport
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class TextToSpeechService(
    private val context: Context
) {

    private var tts: TextToSpeech? = null
    @Volatile
    var isReady: Boolean = false
        private set

    @Volatile
    var isSpeaking: Boolean = false
        private set

    private var currentSpeed: Float = 1.0f
    private var currentLanguage: String = "hi"
    private val pendingContinuations = ConcurrentHashMap<String, CancellableContinuation<Boolean>>()

    fun init(onInitialized: ((Boolean) -> Unit)? = null) {
        if (tts != null && isReady) {
            onInitialized?.invoke(true)
            return
        }

        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                setLanguage(currentLanguage)
                setSpeed(currentSpeed)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeaking = false
                        utteranceId?.let { id ->
                            pendingContinuations.remove(id)?.let { cont ->
                                if (cont.isActive) cont.resume(true)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                        utteranceId?.let { id ->
                            pendingContinuations.remove(id)?.let { cont ->
                                if (cont.isActive) cont.resume(false)
                            }
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        isSpeaking = false
                        utteranceId?.let { id ->
                            pendingContinuations.remove(id)?.let { cont ->
                                if (cont.isActive) cont.resume(false)
                            }
                        }
                    }
                })
            }
            onInitialized?.invoke(isReady)
        }
    }

    fun setLanguage(language: String): Boolean {
        currentLanguage = language
        val engine = tts ?: return false
        val targetLocale = localeFor(language)

        val result = engine.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallback = engine.setLanguage(Locale.ENGLISH)
            return fallback != TextToSpeech.LANG_MISSING_DATA && fallback != TextToSpeech.LANG_NOT_SUPPORTED
        }
        return true
    }

    fun isLanguageAvailable(language: String): Boolean {
        val engine = tts ?: return false
        val result = engine.isLanguageAvailable(localeFor(language))
        return result >= TextToSpeech.LANG_AVAILABLE
    }

    private fun localeFor(language: String): Locale = Locale.forLanguageTag(
        VoiceLanguageSupport.speechLocale(language)
    )

    fun setSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.5f, 2.0f)
        tts?.setSpeechRate(currentSpeed)
    }

    fun speak(
        text: String,
        language: String = currentLanguage,
        queueMode: Int = TextToSpeech.QUEUE_FLUSH
    ) {
        if (text.isBlank()) return
        if (!isReady) {
            init { initialized ->
                if (initialized) {
                    speakInternal(text, language, queueMode, UUID.randomUUID().toString())
                }
            }
            return
        }
        speakInternal(text, language, queueMode, UUID.randomUUID().toString())
    }

    suspend fun speakAndWait(
        text: String,
        language: String = currentLanguage
    ): Boolean {
        if (text.isBlank()) return true
        if (!isReady) {
            val initialized = suspendCancellableCoroutine<Boolean> { cont ->
                init { ok ->
                    if (cont.isActive) cont.resume(ok)
                }
            }
            if (!initialized) return false
        }

        val utteranceId = UUID.randomUUID().toString()
        return suspendCancellableCoroutine { cont ->
            pendingContinuations[utteranceId] = cont
            cont.invokeOnCancellation {
                pendingContinuations.remove(utteranceId)
                stop()
            }
            val queued = speakInternal(text, language, TextToSpeech.QUEUE_FLUSH, utteranceId)
            if (!queued) {
                pendingContinuations.remove(utteranceId)
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    private fun speakInternal(
        text: String,
        language: String,
        queueMode: Int,
        utteranceId: String
    ): Boolean {
        val engine = tts ?: return false
        setLanguage(language)
        engine.setSpeechRate(currentSpeed)
        isSpeaking = true
        val res = engine.speak(text, queueMode, null, utteranceId)
        if (res != TextToSpeech.SUCCESS) {
            isSpeaking = false
            return false
        }
        return true
    }

    fun stop() {
        isSpeaking = false
        tts?.stop()
        pendingContinuations.values.forEach { cont ->
            if (cont.isActive) cont.resume(false)
        }
        pendingContinuations.clear()
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
