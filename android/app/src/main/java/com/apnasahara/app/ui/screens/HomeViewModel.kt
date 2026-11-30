package com.apnasahara.app.ui.screens

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apnasahara.app.data.local.database.ApnaSaharaDatabase
import com.apnasahara.app.data.remote.RetrofitClient
import com.apnasahara.app.data.remote.VoiceProcessRequest
import com.apnasahara.app.data.repository.ChatRepository
import com.apnasahara.app.data.repository.EmergencyContactRepository
import com.apnasahara.app.data.repository.ReminderRepository
import com.apnasahara.app.data.repository.UserPreferencesRepository
import com.apnasahara.app.domain.model.ActionProposal
import com.apnasahara.app.domain.model.ChatMessage
import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.domain.model.UserPreferences
import com.apnasahara.app.domain.model.VoiceCommand
import com.apnasahara.app.service.integration.AppIntegrationService
import com.apnasahara.app.service.integration.ContactMatch
import com.apnasahara.app.service.integration.ContactMatchKind
import com.apnasahara.app.service.integration.ContactResolver
import com.apnasahara.app.service.intent.ConversationManager
import com.apnasahara.app.service.intent.ConversationState
import com.apnasahara.app.service.notification.ReminderScheduler
import com.apnasahara.app.service.notification.NotificationService
import com.apnasahara.app.service.sos.SOSService
import com.apnasahara.app.service.tts.TextToSpeechService
import com.apnasahara.app.service.voice.SpeechRecognitionService
import com.apnasahara.app.service.voice.VoiceLanguageSupport
import com.apnasahara.app.service.voice.VoiceCommandProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AssistantStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    AWAITING_CONFIRMATION,
    SPEAKING,
    ERROR
}

private data class PendingContactClarification(
    val command: VoiceCommand,
    val candidates: List<ContactMatch>,
    val suggested: ContactMatch? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApnaSaharaDatabase.getInstance(application)
    private val chatRepository = ChatRepository(database.chatMessageDao())
    private val reminderRepository = ReminderRepository(database.reminderDao())
    private val emergencyContactRepository = EmergencyContactRepository(database.emergencyContactDao())
    private val userPreferencesRepository = UserPreferencesRepository(application)

    private val speechRecognitionService = SpeechRecognitionService(application)
    private val ttsService = TextToSpeechService(application)
    private val voiceCommandProcessor = VoiceCommandProcessor()
    private val conversationManager = ConversationManager()
    private val appIntegrationService = AppIntegrationService(application)
    private val contactResolver = ContactResolver(application)
    private val reminderScheduler = ReminderScheduler(application)
    private val sosService = SOSService(
        context = application,
        emergencyContactRepository = emergencyContactRepository,
        userPreferencesRepository = userPreferencesRepository
    )
    private val voiceHandler = Handler(Looper.getMainLooper())
    private var voiceSessionGeneration = 0
    private var noSpeechRetries = 0
    private var activeSpeechLocale = "hi-IN"
    private var activeSelectedLanguage = "hi"
    private var supportedSpeechLocales: Set<String> = emptySet()
    private val attemptedSpeechLocales = mutableSetOf<String>()
    private var pendingContactClarification: PendingContactClarification? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _voiceSessionActive = MutableStateFlow(false)
    val voiceSessionActive: StateFlow<Boolean> = _voiceSessionActive.asStateFlow()

    private val _contactQuestion = MutableStateFlow<String?>(null)
    val contactQuestion: StateFlow<String?> = _contactQuestion.asStateFlow()

    private val _languageNotice = MutableStateFlow<String?>(null)
    val languageNotice: StateFlow<String?> = _languageNotice.asStateFlow()

    private val _status = MutableStateFlow(AssistantStatus.IDLE)
    val status: StateFlow<AssistantStatus> = _status.asStateFlow()

    private val _pendingAction = MutableStateFlow<ActionProposal?>(null)
    val pendingAction: StateFlow<ActionProposal?> = _pendingAction.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _statusMessage = MutableStateFlow("Tap mic and speak")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    val messages: StateFlow<List<ChatMessage>> = chatRepository.getRecentMessages(50)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    init {
        ttsService.init { ready ->
            if (ready) {
                viewModelScope.launch {
                    val prefs = userPreferencesRepository.getPreferences()
                    ttsService.setLanguage(prefs.language)
                    ttsService.setSpeed(prefs.voiceSpeed)
                }
            }
        }
    }

    fun startListening() {
        ttsService.stop()
        _errorMessage.value = null
        _partialTranscript.value = ""
        _voiceSessionActive.value = true
        noSpeechRetries = 0
        val generation = ++voiceSessionGeneration
        viewModelScope.launch {
            val prefs = userPreferencesRepository.getPreferences()
            val requestedLocale = VoiceLanguageSupport.speechLocale(prefs.language)
            _languageNotice.value = null
            speechRecognitionService.getSupportedLanguages { available ->
                if (!_voiceSessionActive.value || generation != voiceSessionGeneration) return@getSupportedLanguages
                val resolvedLocale = VoiceLanguageSupport.resolveAvailableLocale(requestedLocale, available)
                supportedSpeechLocales = available
                attemptedSpeechLocales.clear()
                attemptedSpeechLocales += resolvedLocale.lowercase()
                if (!resolvedLocale.equals(requestedLocale, ignoreCase = true)) {
                    _languageNotice.value = "Speech recognition locale $requestedLocale is unavailable. Using reported locale $resolvedLocale for this session; your language preference is unchanged."
                }
                activeSpeechLocale = resolvedLocale
                activeSelectedLanguage = prefs.language
                beginRecognitionCycle(generation, resolvedLocale, prefs.language)
            }
        }
    }

    fun stopListening() {
        _voiceSessionActive.value = false
        voiceSessionGeneration++
        voiceHandler.removeCallbacksAndMessages(null)
        speechRecognitionService.cancel()
        ttsService.stop()
        _isListening.value = false
        _partialTranscript.value = ""
        if (_status.value == AssistantStatus.LISTENING) {
            _status.value = if (_pendingAction.value != null) {
                AssistantStatus.AWAITING_CONFIRMATION
            } else {
                AssistantStatus.IDLE
            }
        }
    }

    private fun pauseRecognitionCycle() {
        voiceSessionGeneration++
        voiceHandler.removeCallbacksAndMessages(null)
        speechRecognitionService.cancel()
        _isListening.value = false
        _partialTranscript.value = ""
    }

    fun onHostStopped() {
        if (_voiceSessionActive.value || _isListening.value) stopListening()
    }

    private fun beginRecognitionCycle(generation: Int, locale: String, selectedLanguage: String) {
        if (!_voiceSessionActive.value || generation != voiceSessionGeneration) return
        _isListening.value = true
        _status.value = AssistantStatus.LISTENING
        _statusMessage.value = if (selectedLanguage == "en") "Listening..." else "Sun raha hoon..."
        speechRecognitionService.startListening(
            language = locale,
            onReadyForSpeech = {
                if (generation == voiceSessionGeneration && _voiceSessionActive.value) {
                    _isListening.value = true
                    _status.value = AssistantStatus.LISTENING
                }
            },
            onPartialResult = { partial ->
                if (generation == voiceSessionGeneration) _partialTranscript.value = partial
            },
            onResult = { resultText ->
                if (generation != voiceSessionGeneration || !_voiceSessionActive.value) return@startListening
                _isListening.value = false
                _partialTranscript.value = ""
                noSpeechRetries = 0
                processVoiceResult(resultText, fromRecognition = true)
            },
            onError = { error ->
                if (generation != voiceSessionGeneration || !_voiceSessionActive.value) return@startListening
                _isListening.value = false
                _partialTranscript.value = ""
                _status.value = if (_pendingAction.value != null) AssistantStatus.AWAITING_CONFIRMATION else AssistantStatus.ERROR
                _errorMessage.value = error
                _statusMessage.value = error
            },
            onErrorCode = { errorCode ->
                if (generation != voiceSessionGeneration || !_voiceSessionActive.value) return@startListening
                if (errorCode == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
                    val fallback = VoiceLanguageSupport.nextRuntimeFallback(
                        attemptedSpeechLocales,
                        supportedSpeechLocales
                    )
                    if (fallback != null) {
                        attemptedSpeechLocales += fallback.lowercase()
                        activeSpeechLocale = fallback
                        _languageNotice.value = "The recognizer rejected a requested locale. Trying $fallback; the saved language and pending action are unchanged."
                        _errorMessage.value = null
                        beginRecognitionCycle(generation, fallback, selectedLanguage)
                    } else {
                        _voiceSessionActive.value = false
                        _isListening.value = false
                        val message = "Speech recognition is unavailable for this locale and Hindi/English fallback on this device. Check recognizer language data or select Hindi or English."
                        _languageNotice.value = message
                        _errorMessage.value = message
                        _statusMessage.value = message
                        _status.value = AssistantStatus.ERROR
                    }
                    return@startListening
                }
                val recoverable = errorCode == SpeechRecognizer.ERROR_NO_MATCH ||
                    errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    errorCode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                if (recoverable && noSpeechRetries < MAX_NO_SPEECH_RETRIES) {
                    noSpeechRetries++
                    voiceHandler.postDelayed({
                        if (_voiceSessionActive.value && generation == voiceSessionGeneration) {
                            beginRecognitionCycle(generation, locale, selectedLanguage)
                        }
                    }, RECOGNITION_RETRY_DELAY_MS)
                } else {
                    _voiceSessionActive.value = false
                }
            }
        )
    }

    fun processVoiceResult(transcribedText: String, fromRecognition: Boolean = false) {
        val cleaned = transcribedText.trim()
        if (cleaned.isEmpty()) return
        if (!fromRecognition && _isListening.value) pauseRecognitionCycle()

        viewModelScope.launch {
            _status.value = AssistantStatus.PROCESSING
            _errorMessage.value = null
            val prefs = userPreferencesRepository.getPreferences()
            var command = voiceCommandProcessor.processCommand(cleaned)
            val pendingReminder = conversationManager.pendingProposal
                ?.takeIf { it.intent == UserIntent.SET_REMINDER }
            if (pendingReminder != null && command.intent !in setOf(
                    UserIntent.CONFIRM, UserIntent.DENY, UserIntent.CANCEL, UserIntent.REPEAT
                )
            ) {
                val accumulatedText = "${pendingReminder.parameters["reminder_source_text"].orEmpty()} $cleaned".trim()
                val updatedEntities = voiceCommandProcessor.extractReminderDetails(accumulatedText).toMutableMap()
                updatedEntities["reminder_date_known"] = updatedEntities["reminder_date_known"] ?: "false"
                updatedEntities["reminder_time_known"] = updatedEntities["reminder_time_known"] ?: "false"
                updatedEntities["reminder_time_needs_period"] = updatedEntities["reminder_time_needs_period"] ?: "false"
                updatedEntities["reminder_time_past"] = updatedEntities["reminder_time_past"] ?: "false"
                pendingReminder.parameters["reminder_title"]?.let { updatedEntities["reminder_title"] = it }
                command = command.copy(intent = UserIntent.SET_REMINDER, entities = updatedEntities)
            }

            val awaitingRecipient = conversationManager.pendingProposal?.takeIf {
                it.intent in setOf(UserIntent.MAKE_CALL, UserIntent.SEND_MESSAGE) &&
                    it.parameters["contact_name"].isNullOrBlank() && it.parameters["phone_number"].isNullOrBlank()
            }
            if (awaitingRecipient != null && command.intent !in setOf(
                    UserIntent.CONFIRM, UserIntent.DENY, UserIntent.CANCEL, UserIntent.REPEAT
                )
            ) {
                command = VoiceCommand(
                    transcribedText = cleaned,
                    detectedLanguage = command.detectedLanguage,
                    intent = awaitingRecipient.intent,
                    entities = awaitingRecipient.parameters + ("contact_name" to cleaned),
                    confidence = command.confidence
                )
            }

            val clarification = pendingContactClarification
            val spokenDigits = cleaned.filter(Char::isDigit)
            if (clarification != null && spokenDigits.length >= 4) {
                val phoneChoices = clarification.candidates.filter { candidate ->
                    candidate.phoneNumber.filter(Char::isDigit).endsWith(spokenDigits)
                }
                if (phoneChoices.size == 1) {
                    pendingContactClarification = null
                    _contactQuestion.value = null
                    command = withResolvedRecipient(clarification.command, phoneChoices.single())
                } else if (phoneChoices.size > 1) {
                    val prompt = contactChoicePrompt(phoneChoices, prefs.language)
                    pendingContactClarification = clarification.copy(candidates = phoneChoices, suggested = null)
                    _contactQuestion.value = prompt
                    respondWithoutAction(prompt, prefs.language)
                    return@launch
                }
            }
            val pending = pendingContactClarification
            val currentRecipientProposal = conversationManager.pendingProposal?.takeIf {
                it.intent in setOf(UserIntent.MAKE_CALL, UserIntent.SEND_MESSAGE)
            }
            val requestedName = command.entities["contact_name"]
            val rawPhone = command.entities["phone_number"]
            if (pending == null && command.intent in setOf(UserIntent.MAKE_CALL, UserIntent.SEND_MESSAGE) &&
                requestedName.isNullOrBlank() && !rawPhone.isNullOrBlank() &&
                !currentRecipientProposal?.parameters?.get("contact_name").isNullOrBlank() &&
                !ContactResolver.phoneNumbersMatch(
                    rawPhone,
                    currentRecipientProposal?.parameters?.get("phone_number").orEmpty()
                )
            ) {
                val name = currentRecipientProposal?.parameters?.get("contact_name").orEmpty()
                conversationManager.cancel()
                _pendingAction.value = null
                val prompt = if (prefs.language == "en") {
                    "I cancelled the pending action for $name because a different number was heard. Please repeat the full call or message request with the saved contact name."
                } else {
                    "$name ke liye pending action cancel kar diya, kyunki alag number suna. Kripya saved contact name ke saath poora call ya message request dobara bolein."
                }
                respondWithoutAction(prompt, prefs.language)
                return@launch
            }

            if (pending != null) {
                if (command.intent == UserIntent.CANCEL ||
                    (command.intent == UserIntent.DENY && pending.suggested == null)
                ) {
                    pendingContactClarification = null
                    _contactQuestion.value = null
                    respondWithoutAction(if (prefs.language == "en") "Okay, I cancelled the contact selection." else "Theek hai, contact chunne ka kaam radd kar diya.", prefs.language)
                    return@launch
                }
                if (pending.suggested != null && command.intent == UserIntent.CONFIRM) {
                    pendingContactClarification = null
                    _contactQuestion.value = null
                    command = withResolvedRecipient(pending.command, pending.suggested)
                } else {
                    val query = if (pending.suggested != null && command.intent == UserIntent.DENY) "" else cleaned
                    if (query.isBlank()) {
                        pendingContactClarification = pending.copy(suggested = null)
                        val prompt = contactChoicePrompt(pending.candidates, prefs.language)
                        _contactQuestion.value = prompt
                        respondWithoutAction(prompt, prefs.language)
                        return@launch
                    }
                    val resolution = contactResolver.resolveCandidates(query, pending.candidates, preferExact = true)
                    when (resolution.kind) {
                        ContactMatchKind.EXACT, ContactMatchKind.HIGH_CONFIDENCE -> {
                            val selected = resolution.uniqueMatch
                            if (selected == null) {
                                val prompt = contactChoicePrompt(resolution.matches, prefs.language)
                                pendingContactClarification = pending.copy(candidates = resolution.matches, suggested = null)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                            val suppliedPhone = pending.command.entities["phone_number"]
                            if (!suppliedPhone.isNullOrBlank() && !ContactResolver.phoneNumbersMatch(suppliedPhone, selected.phoneNumber)) {
                                val prompt = savedContactNumberPrompt(selected, prefs.language)
                                pendingContactClarification = pending.copy(suggested = selected)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                            pendingContactClarification = null
                            _contactQuestion.value = null
                            command = withResolvedRecipient(pending.command, selected)
                        }
                        ContactMatchKind.CLOSE_SUGGESTION -> {
                            val suggestion = resolution.matches.single()
                            val prompt = recipientSuggestionPrompt(pending.command, suggestion, prefs.language)
                            pendingContactClarification = pending.copy(suggested = suggestion)
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                        ContactMatchKind.AMBIGUOUS -> {
                            val prompt = contactChoicePrompt(resolution.matches, prefs.language)
                            pendingContactClarification = pending.copy(candidates = resolution.matches, suggested = null)
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                        ContactMatchKind.PHONE_MISMATCH -> {
                            val selected = resolution.matches.singleOrNull()
                            if (selected != null) {
                                val prompt = savedContactNumberPrompt(selected, prefs.language)
                                pendingContactClarification = pending.copy(suggested = selected)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                        }
                        ContactMatchKind.NONE -> {
                            val prompt = if (pending.candidates.isEmpty()) {
                                if (prefs.language == "en") "No contacts with phone numbers are available. Grant Contacts permission or add a contact first." else "Phone number wala contact nahi mila. Pehle Contacts permission dein ya contact add karein."
                            } else {
                                if (prefs.language == "en") "I could not match that name. Please say the saved contact name clearly, or say Cancel." else "Yeh naam nahi mila. Saved contact ka naam saaf bolein, ya Cancel kahein."
                            }
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                    }
                }
            } else if (command.intent == UserIntent.MAKE_CALL || command.intent == UserIntent.SEND_MESSAGE) {
                if (!requestedName.isNullOrBlank()) {
                    val savedContacts = runCatching { emergencyContactRepository.getAllByPriority().first() }
                        .getOrDefault(emptyList())
                    val candidates = contactResolver.availableContacts(savedContacts)
                    val resolution = ContactResolver.resolveNamedRecipient(requestedName, candidates, rawPhone)
                    when (resolution.kind) {
                        ContactMatchKind.EXACT, ContactMatchKind.HIGH_CONFIDENCE -> {
                            val selected = resolution.uniqueMatch
                            if (selected == null) {
                                val prompt = contactChoicePrompt(resolution.matches, prefs.language)
                                pendingContactClarification = PendingContactClarification(command, resolution.matches)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                            if (!rawPhone.isNullOrBlank() && !ContactResolver.phoneNumbersMatch(rawPhone, selected.phoneNumber)) {
                                val prompt = savedContactNumberPrompt(selected, prefs.language)
                                pendingContactClarification = PendingContactClarification(command, candidates, selected)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                            command = withResolvedRecipient(command, selected)
                        }
                        ContactMatchKind.CLOSE_SUGGESTION -> {
                            val suggestion = resolution.matches.single()
                            val prompt = recipientSuggestionPrompt(command, suggestion, prefs.language)
                            pendingContactClarification = PendingContactClarification(command, candidates, suggestion)
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                        ContactMatchKind.AMBIGUOUS -> {
                            val prompt = contactChoicePrompt(resolution.matches, prefs.language)
                            pendingContactClarification = PendingContactClarification(command, resolution.matches)
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                        ContactMatchKind.PHONE_MISMATCH -> {
                            val selected = resolution.matches.singleOrNull()
                            if (selected != null) {
                                val prompt = savedContactNumberPrompt(selected, prefs.language)
                                pendingContactClarification = PendingContactClarification(command, candidates, selected)
                                _contactQuestion.value = prompt
                                respondWithoutAction(prompt, prefs.language)
                                return@launch
                            }
                        }
                        ContactMatchKind.NONE -> {
                            val prompt = if (!contactResolver.hasContactsPermission() && savedContacts.isEmpty()) {
                                if (prefs.language == "en") "Contacts permission is needed to find that person. You can grant it in Permissions." else "Us vyakti ko dhoondhne ke liye Contacts permission chahiye. Permissions mein ise dein."
                            } else if (prefs.language == "en") {
                                "I could not find ${requestedName} with a phone number. Please say the saved contact name, or say Cancel."
                            } else {
                                "${requestedName} ka phone number nahi mila. Saved contact ka naam bolein, ya Cancel kahein."
                            }
                            pendingContactClarification = PendingContactClarification(command, candidates)
                            _contactQuestion.value = prompt
                            respondWithoutAction(prompt, prefs.language)
                            return@launch
                        }
                    }
                }
            }

            val msgLang = prefs.language
            chatRepository.insertMessage(
                ChatMessage(
                    text = cleaned,
                    isUser = true,
                    timestamp = System.currentTimeMillis(),
                    language = msgLang
                )
            )
            val preferredLang = when (prefs.language.lowercase()) {
                "en" -> Language.ENGLISH
                "hi-en", "hinglish" -> Language.HINGLISH
                else -> Language.HINDI
            }
            val result = conversationManager.processInput(command, preferredLang)
            if (result.shouldExecute && result.executedAction != null) {
                _pendingAction.value = null
                executeAction(result.executedAction, msgLang, result.responseText)
                return@launch
            }

            var responseText = result.responseText
            if (command.intent == UserIntent.ASK_QUESTION && result.state == ConversationState.IDLE) {
                responseText = tryRemoteAssistant(cleaned, prefs.language, prefs.userName) ?: result.responseText
            }
            _pendingAction.value = result.proposal
            _status.value = when (result.state) {
                ConversationState.AWAITING_CONFIRMATION -> AssistantStatus.AWAITING_CONFIRMATION
                ConversationState.ERROR -> AssistantStatus.ERROR
                else -> AssistantStatus.IDLE
            }
            _statusMessage.value = responseText
            addAssistantMessageAndSpeak(responseText, msgLang)
        }
    }

    private fun withResolvedRecipient(command: VoiceCommand, contact: ContactMatch): VoiceCommand = command.copy(
        entities = command.entities + mapOf(
            "contact_name" to contact.name,
            "phone_number" to contact.phoneNumber,
            "contact_record_id" to contact.recordId
        )
    )

    private fun suggestionPrompt(contact: ContactMatch, language: String): String = if (language == "en") {
        "Did you mean ${contact.name}? Say Yes or No."
    } else {
        "Kya aapka matlab ${contact.name} hai? Haan ya Nahi bolein."
    }

    private fun savedContactNumberPrompt(contact: ContactMatch, language: String): String = if (language == "en") {
        "The number you said does not match the saved number for ${contact.name}. Should I use this saved contact instead? Say Yes or No."
    } else {
        "Aapka bataya number ${contact.name} ke saved number se match nahi karta. Kya main saved contact use karoon? Haan ya Nahi bolein."
    }

    private fun recipientSuggestionPrompt(command: VoiceCommand, contact: ContactMatch, language: String): String {
        val suppliedPhone = command.entities["phone_number"]
        return if (!suppliedPhone.isNullOrBlank() && !ContactResolver.phoneNumbersMatch(suppliedPhone, contact.phoneNumber)) {
            savedContactNumberPrompt(contact, language)
        } else {
            suggestionPrompt(contact, language)
        }
    }

    private fun contactChoicePrompt(matches: List<ContactMatch>, language: String): String {
        val names = matches.take(4).joinToString(", ") { contact ->
            "${contact.name} (number ending ${contact.phoneNumber.filter(Char::isDigit).takeLast(4)})"
        }
        return if (language == "en") "More than one contact matches: $names. Say the exact saved name or the last four digits." else "Kai contacts mile: $names. Saved naam ya number ke aakhri chaar ank bolein."
    }

    private suspend fun respondWithoutAction(text: String, language: String) {
        _pendingAction.value = null
        _statusMessage.value = text
        _status.value = AssistantStatus.SPEAKING
        addAssistantMessageAndSpeak(text, language)
    }
    fun confirmAction() {
        if (_isListening.value) pauseRecognitionCycle()
        viewModelScope.launch {
            val result = conversationManager.confirm()
            val lang = userPreferences.value.language
            val action = result.executedAction
            if (result.shouldExecute && action != null) {
                _pendingAction.value = null
                executeAction(action, lang, result.responseText)
            } else {
                _pendingAction.value = result.proposal
                _status.value = if (result.state == ConversationState.AWAITING_CONFIRMATION) {
                    AssistantStatus.AWAITING_CONFIRMATION
                } else {
                    AssistantStatus.IDLE
                }
                _statusMessage.value = result.responseText
                addAssistantMessageAndSpeak(result.responseText, lang)
            }
        }
    }

    fun denyAction() {
        if (_isListening.value) pauseRecognitionCycle()
        viewModelScope.launch {
            val result = conversationManager.deny()
            _pendingAction.value = null
            _status.value = AssistantStatus.IDLE
            _statusMessage.value = result.responseText
            addAssistantMessageAndSpeak(result.responseText, userPreferences.value.language)
        }
    }

    fun cancelCurrentFlow() {
        stopListening()
        ttsService.stop()
        pendingContactClarification = null
        _contactQuestion.value = null
        val result = conversationManager.cancel()
        _pendingAction.value = null
        _status.value = AssistantStatus.IDLE
        _statusMessage.value = result.responseText
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            chatRepository.deleteAllMessages()
        }
    }

    private suspend fun executeAction(
        proposal: ActionProposal,
        language: String,
        initialResponse: String
    ) {
        _status.value = AssistantStatus.PROCESSING
        val finalMessage = when (proposal.intent) {
            UserIntent.MAKE_CALL -> {
                val rawPhone = proposal.parameters["phone_number"]
                val contactName = proposal.parameters["contact_name"]
                val resolvedPhone = resolveActionPhone(proposal.parameters)

                if (resolvedPhone != null) {
                    val res = appIntegrationService.makePhoneCall(resolvedPhone)
                    res.message
                } else {
                    if (language == "en") {
                        "I could not find ${contactName ?: "that contact"} in your contacts."
                    } else {
                        "${contactName ?: "Yeh contact"} aapke phone mein nahi mila."
                    }
                }
            }

            UserIntent.SEND_MESSAGE -> {
                val contactName = proposal.parameters["contact_name"]
                val messageBody = proposal.parameters["message"].orEmpty()
                val platform = proposal.parameters["platform"] ?: "WhatsApp"

                val resolvedPhone = resolveActionPhone(proposal.parameters)

                if (resolvedPhone != null) {
                    val res = if (platform.equals("SMS", ignoreCase = true)) {
                        appIntegrationService.sendSMS(resolvedPhone, messageBody)
                    } else {
                        appIntegrationService.openWhatsApp(resolvedPhone, messageBody)
                    }
                    res.message
                } else {
                    if (language == "en") {
                        "I could not safely identify ${contactName ?: "the recipient"}. No app was opened."
                    } else {
                        "${contactName ?: "Recipient"} ki sahi pehchan nahi hui. Koi app nahi khola gaya."
                    }
                }
            }

            UserIntent.OPEN_APP -> {
                val appName = proposal.parameters["app_name"].orEmpty()
                appIntegrationService.openAppByName(appName, proposal.parameters).message
            }

            UserIntent.SET_REMINDER -> {
                val title = proposal.parameters["reminder_title"] ?: "Reminder"
                val type = runCatching {
                    ReminderType.valueOf(proposal.parameters["reminder_type"] ?: ReminderType.CUSTOM.name)
                }.getOrDefault(ReminderType.CUSTOM)
                val repeat = runCatching {
                    RepeatType.valueOf(proposal.parameters["repeat_type"] ?: RepeatType.ONCE.name)
                }.getOrDefault(RepeatType.ONCE)
                val dateTime = proposal.parameters["time_millis"]?.toLongOrNull()
                if (dateTime == null || dateTime <= System.currentTimeMillis()) {
                    if (language == "en") {
                        "Please provide a future date and time before I set this reminder."
                    } else {
                        "Reminder ke liye aage ki tareekh aur samay batayein."
                    }
                } else {
                    try {
                        val reminder = Reminder(
                            title = title,
                            description = proposal.description,
                            type = type,
                            dateTime = dateTime,
                            repeatType = repeat,
                            isCompleted = false,
                            isActive = true,
                            createdAt = System.currentTimeMillis()
                        )
                        val insertedId = reminderRepository.insertReminderIfNoActiveDuplicate(reminder)
                        if (insertedId < 0L) {
                            if (language == "en") "That reminder is already set for this time." else "Yeh reminder isi samay ke liye pehle se laga hai."
                        } else {
                            try {
                                val exactAlarm = reminderScheduler.scheduleReminder(reminder.copy(id = insertedId))
                                val notificationsEnabled = NotificationService(getApplication()).canPostNotifications()
                                when {
                                    !notificationsEnabled -> if (language == "en") {
                                        "Reminder saved, but notifications are disabled in phone settings."
                                    } else {
                                        "Reminder save ho gaya, lekin phone Settings mein notifications band hain."
                                    }
                                    !exactAlarm -> if (language == "en") {
                                        "Reminder saved. Exact alarm access is off; delivery may be delayed and background ringing may be restricted."
                                    } else {
                                        "Reminder save ho gaya. Exact alarm access band hai, isliye Android der kar sakta hai."
                                    }
                                    else -> if (language == "en") "Reminder saved and ringing scheduled." else "Reminder save ho gaya aur ringing schedule ho gayi."
                                }
                            } catch (_: Exception) {
                                if (language == "en") "Reminder was saved, but its notification could not be scheduled." else "Reminder save ho gaya, lekin notification schedule nahi ho saka."
                            }
                        }
                    } catch (_: Exception) {
                        if (language == "en") "Reminder could not be saved. Please try again." else "Reminder save nahi ho saka. Dobara koshish karein."
                    }
                }
            }

            UserIntent.EMERGENCY_SOS -> {
                val sosResult = sosService.triggerSOS()
                sosResult.message
            }

            else -> initialResponse
        }

        _status.value = AssistantStatus.IDLE
        _statusMessage.value = finalMessage
        addAssistantMessageAndSpeak(finalMessage, language)
    }

    private suspend fun resolveActionPhone(parameters: Map<String, String>): String? {
        val rawPhone = parameters["phone_number"]
        val contactName = parameters["contact_name"]
        if (contactName.isNullOrBlank()) return rawPhone

        val savedContacts = runCatching { emergencyContactRepository.getAllByPriority().first() }
            .getOrDefault(emptyList())
        val candidates = contactResolver.availableContacts(savedContacts)
        val recordId = parameters["contact_record_id"]
        val selected = if (!recordId.isNullOrBlank()) {
            candidates.singleOrNull { it.recordId == recordId }
        } else {
            contactResolver.resolveCandidates(contactName, candidates).uniqueMatch
        } ?: return null
        if (!ContactResolver.phoneNumbersMatch(selected.phoneNumber, rawPhone.orEmpty())) return null
        return selected.phoneNumber
    }

    private suspend fun tryRemoteAssistant(
        text: String,
        language: String,
        userName: String
    ): String? {
        return try {
            val response = RetrofitClient.apiService.processVoice(
                VoiceProcessRequest(
                    text = text,
                    language = language,
                    userId = userName.ifBlank { "default_user" }
                )
            )
            if (response.isSuccessful) {
                response.body()?.responseText?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun addAssistantMessageAndSpeak(text: String, language: String) {
        chatRepository.insertMessage(
            ChatMessage(
                text = text,
                isUser = false,
                timestamp = System.currentTimeMillis(),
                language = language
            )
        )
        _status.value = AssistantStatus.SPEAKING
        ttsService.speakAndWait(text, language)
        if (!ttsService.isLanguageAvailable(language)) {
            _languageNotice.value = "The selected text-to-speech voice is unavailable. Check the device's text-to-speech voice data."
        }
        _status.value = if (_pendingAction.value != null) {
            AssistantStatus.AWAITING_CONFIRMATION
        } else {
            AssistantStatus.IDLE
        }
        if (_voiceSessionActive.value) {
            val generation = voiceSessionGeneration
            voiceHandler.postDelayed({
                if (_voiceSessionActive.value && generation == voiceSessionGeneration) {
                    beginRecognitionCycle(generation, activeSpeechLocale, activeSelectedLanguage)
                }
            }, SPEECH_RESUME_DELAY_MS)
        }
    }

    override fun onCleared() {
        _voiceSessionActive.value = false
        voiceHandler.removeCallbacksAndMessages(null)
        speechRecognitionService.destroy()
        ttsService.shutdown()
        super.onCleared()
    }

    private companion object {
        const val MAX_NO_SPEECH_RETRIES = 2
        const val RECOGNITION_RETRY_DELAY_MS = 600L
        const val SPEECH_RESUME_DELAY_MS = 300L
    }
}
