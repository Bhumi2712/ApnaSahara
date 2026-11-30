package com.apnasahara.app.ui.screens

import android.app.Application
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
import com.apnasahara.app.domain.model.ActionStatus
import com.apnasahara.app.domain.model.ChatMessage
import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.Reminder
import com.apnasahara.app.domain.model.ReminderType
import com.apnasahara.app.domain.model.RepeatType
import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.domain.model.UserPreferences
import com.apnasahara.app.service.integration.AppIntegrationService
import com.apnasahara.app.service.integration.ContactResolver
import com.apnasahara.app.service.intent.ConversationManager
import com.apnasahara.app.service.intent.ConversationState
import com.apnasahara.app.service.notification.ReminderScheduler
import com.apnasahara.app.service.notification.NotificationService
import com.apnasahara.app.service.sos.SOSService
import com.apnasahara.app.service.tts.TextToSpeechService
import com.apnasahara.app.service.voice.SpeechRecognitionService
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

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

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

        val prefs = userPreferences.value
        val languageCode = when (prefs.language.lowercase()) {
            "en" -> "en-IN"
            else -> "hi-IN"
        }

        _isListening.value = true
        _status.value = AssistantStatus.LISTENING
        _statusMessage.value = if (prefs.language == "en") "Listening..." else "Sun raha hoon..."

        speechRecognitionService.startListening(
            language = languageCode,
            onReadyForSpeech = {
                _isListening.value = true
                _status.value = AssistantStatus.LISTENING
            },
            onPartialResult = { partial ->
                _partialTranscript.value = partial
            },
            onResult = { resultText ->
                _isListening.value = false
                _partialTranscript.value = ""
                processVoiceResult(resultText)
            },
            onError = { error ->
                _isListening.value = false
                _partialTranscript.value = ""
                _status.value = if (_pendingAction.value != null) {
                    AssistantStatus.AWAITING_CONFIRMATION
                } else {
                    AssistantStatus.ERROR
                }
                _errorMessage.value = error
                _statusMessage.value = error
            }
        )
    }

    fun stopListening() {
        speechRecognitionService.stopListening()
        _isListening.value = false
        if (_status.value == AssistantStatus.LISTENING) {
            _status.value = if (_pendingAction.value != null) {
                AssistantStatus.AWAITING_CONFIRMATION
            } else {
                AssistantStatus.IDLE
            }
        }
    }

    fun processVoiceResult(transcribedText: String) {
        val cleaned = transcribedText.trim()
        if (cleaned.isEmpty()) return

        viewModelScope.launch {
            _status.value = AssistantStatus.PROCESSING
            _errorMessage.value = null

            val prefs = userPreferencesRepository.getPreferences()
            var command = voiceCommandProcessor.processCommand(cleaned)
            val pendingReminder = conversationManager.pendingProposal
                ?.takeIf { it.intent == UserIntent.SET_REMINDER }
            if (pendingReminder != null && command.intent !in setOf(
                    UserIntent.CONFIRM,
                    UserIntent.DENY,
                    UserIntent.CANCEL,
                    UserIntent.REPEAT
                )
            ) {
                val priorText = pendingReminder.parameters["reminder_source_text"].orEmpty()
                val accumulatedText = "$priorText $cleaned".trim()
                val updatedEntities = voiceCommandProcessor.extractReminderDetails(accumulatedText).toMutableMap()
                updatedEntities["reminder_date_known"] = updatedEntities["reminder_date_known"] ?: "false"
                updatedEntities["reminder_time_known"] = updatedEntities["reminder_time_known"] ?: "false"
                updatedEntities["reminder_time_needs_period"] = updatedEntities["reminder_time_needs_period"] ?: "false"
                updatedEntities["reminder_time_past"] = updatedEntities["reminder_time_past"] ?: "false"
                pendingReminder.parameters["reminder_title"]?.let { updatedEntities["reminder_title"] = it }
                command = command.copy(intent = UserIntent.SET_REMINDER, entities = updatedEntities)
            }
            val msgLang = when (command.detectedLanguage) {
                Language.ENGLISH -> "en"
                else -> "hi"
            }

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
                "hinglish" -> Language.HINGLISH
                else -> command.detectedLanguage
            }

            val result = conversationManager.processInput(command, preferredLang)

            if (result.shouldExecute && result.executedAction != null) {
                _pendingAction.value = null
                executeAction(result.executedAction, msgLang, result.responseText)
                return@launch
            }

            var responseText = result.responseText
            if (command.intent == UserIntent.ASK_QUESTION &&
                result.state == ConversationState.IDLE
            ) {
                responseText = tryRemoteAssistant(cleaned, prefs.language, prefs.userName)
                    ?: result.responseText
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

    fun confirmAction() {
        viewModelScope.launch {
            val result = conversationManager.confirm()
            val action = result.executedAction ?: _pendingAction.value?.copy(status = ActionStatus.CONFIRMED)
            _pendingAction.value = null

            val lang = userPreferences.value.language
            if (action != null) {
                executeAction(action, lang, result.responseText)
            } else {
                _status.value = AssistantStatus.IDLE
                addAssistantMessageAndSpeak(result.responseText, lang)
            }
        }
    }

    fun denyAction() {
        viewModelScope.launch {
            val result = conversationManager.deny()
            _pendingAction.value = null
            _status.value = AssistantStatus.IDLE
            _statusMessage.value = result.responseText
            addAssistantMessageAndSpeak(result.responseText, userPreferences.value.language)
        }
    }

    fun cancelCurrentFlow() {
        speechRecognitionService.cancel()
        ttsService.stop()
        _isListening.value = false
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
                val resolvedPhone = if (!rawPhone.isNullOrBlank()) {
                    rawPhone
                } else if (!contactName.isNullOrBlank()) {
                    val savedContacts = runCatching {
                        emergencyContactRepository.getAllByPriority().first()
                    }.getOrDefault(emptyList())
                    contactResolver.resolveContact(contactName, savedContacts)?.phoneNumber
                } else {
                    null
                }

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
                val rawPhone = proposal.parameters["phone_number"]
                val contactName = proposal.parameters["contact_name"]
                val messageBody = proposal.parameters["message"].orEmpty()
                val platform = proposal.parameters["platform"] ?: "WhatsApp"

                val resolvedPhone = if (!rawPhone.isNullOrBlank()) {
                    rawPhone
                } else if (!contactName.isNullOrBlank()) {
                    val savedContacts = runCatching {
                        emergencyContactRepository.getAllByPriority().first()
                    }.getOrDefault(emptyList())
                    contactResolver.resolveContact(contactName, savedContacts)?.phoneNumber
                } else {
                    null
                }

                if (resolvedPhone != null) {
                    val res = if (platform.equals("SMS", ignoreCase = true)) {
                        appIntegrationService.sendSMS(resolvedPhone, messageBody)
                    } else {
                        appIntegrationService.openWhatsApp(resolvedPhone, messageBody)
                    }
                    res.message
                } else {
                    if (language == "en") {
                        "Contact ${contactName ?: ""} was not found. Opening $platform instead."
                    } else {
                        "${contactName ?: "Contact"} nahi mila. $platform khol raha hoon."
                    }.also {
                        if (!platform.equals("SMS", ignoreCase = true)) {
                            appIntegrationService.openWhatsApp()
                        }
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
        _status.value = if (_pendingAction.value != null) {
            AssistantStatus.AWAITING_CONFIRMATION
        } else {
            AssistantStatus.IDLE
        }
    }

    override fun onCleared() {
        speechRecognitionService.destroy()
        ttsService.shutdown()
        super.onCleared()
    }
}
