package com.apnasahara.app.service.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechRecognitionService(
    private val context: Context
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    var isListening: Boolean = false
        private set

    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context.applicationContext)
    }

    fun startListening(
        language: String = "hi-IN",
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onReadyForSpeech: (() -> Unit)? = null,
        onPartialResult: ((String) -> Unit)? = null,
        onRmsChanged: ((Float) -> Unit)? = null
    ) {
        runOnMainThread {
            if (!isAvailable()) {
                onError("Speech recognition is not available on this device.")
                return@runOnMainThread
            }

            cleanupRecognizer()

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onReadyForSpeech?.invoke()
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    onRmsChanged?.invoke(rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    onError(mapErrorMessage(error, language))
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val bestResult = matches?.firstOrNull()?.trim()
                    if (!bestResult.isNullOrEmpty()) {
                        onResult(bestResult)
                    } else {
                        onError(mapErrorMessage(SpeechRecognizer.ERROR_NO_MATCH, language))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrEmpty()) {
                        onPartialResult?.invoke(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val localeTag = resolveLanguageTag(language)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                isListening = false
                onError("Could not start listening: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun stopListening() {
        runOnMainThread {
            isListening = false
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    fun cancel() {
        runOnMainThread {
            isListening = false
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    fun destroy() {
        runOnMainThread {
            cleanupRecognizer()
        }
    }

    private fun cleanupRecognizer() {
        isListening = false
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun resolveLanguageTag(language: String): String {
        return when (language.lowercase()) {
            "en", "en-in", "en-us", "english" -> "en-IN"
            "hi", "hi-in", "hindi", "hinglish" -> "hi-IN"
            else -> language
        }
    }

    private fun mapErrorMessage(errorCode: Int, language: String): String {
        val isEnglish = language.lowercase().startsWith("en")
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> if (isEnglish) {
                "Microphone audio error. Please try again."
            } else {
                "Microphone mein samasya hai. Dobara koshish karein."
            }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (isEnglish) {
                "Microphone permission is required."
            } else {
                "Awaaz sunne ke liye microphone permission zaroori hai."
            }
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> if (isEnglish) {
                "Network issue while recognizing speech."
            } else {
                "Internet connection kamzor hai. Dobara bolein."
            }
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (isEnglish) {
                "I couldn't hear clearly. Please speak again."
            } else {
                "Mujhe saaf sunai nahi diya. Kripya dobara bolein."
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (isEnglish) {
                "Voice service is busy. Please wait a moment."
            } else {
                "Voice seva abhi vyast hai. Ek pal baad bolein."
            }
            else -> if (isEnglish) {
                "Could not understand. Please try again."
            } else {
                "Samajh nahi aaya. Kripya dobara bolein."
            }
        }
    }

    private fun runOnMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }
}
