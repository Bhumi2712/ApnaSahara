package com.apnasahara.app.service.intent

import com.apnasahara.app.domain.model.ActionProposal
import com.apnasahara.app.domain.model.ActionStatus
import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.domain.model.VoiceCommand
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ConversationState {
    IDLE,
    LISTENING,
    PROCESSING,
    AWAITING_CONFIRMATION,
    EXECUTING,
    SPEAKING,
    ERROR
}

data class ConversationResult(
    val state: ConversationState,
    val responseText: String,
    val proposal: ActionProposal? = null,
    val executedAction: ActionProposal? = null,
    val shouldExecute: Boolean = false
)

class ConversationManager(
    private val actionValidator: ActionValidator = ActionValidator()
) {

    var currentState: ConversationState = ConversationState.IDLE
        private set

    var pendingProposal: ActionProposal? = null
        private set

    var lastResponseText: String = ""
        private set

    var lastLanguage: Language = Language.HINDI
        private set

    fun processInput(
        command: VoiceCommand,
        preferredLanguage: Language = command.detectedLanguage
    ): ConversationResult {
        lastLanguage = preferredLanguage

        // Handle confirmation flow if waiting for user response
        if (currentState == ConversationState.AWAITING_CONFIRMATION && pendingProposal != null) {
            val currentProposal = pendingProposal!!
            return when (command.intent) {
                UserIntent.CONFIRM -> confirm()
                UserIntent.DENY -> deny()
                UserIntent.CANCEL -> cancel()
                UserIntent.REPEAT -> repeat()
                UserIntent.CHANGE -> {
                    pendingProposal = null
                    currentState = ConversationState.IDLE
                    val msg = if (preferredLanguage == Language.ENGLISH) {
                        "Okay, tell me what you would like to change."
                    } else {
                        "Theek hai, batayein aap kya badalna chahte hain?"
                    }
                    lastResponseText = msg
                    ConversationResult(state = currentState, responseText = msg)
                }
                else -> {
                    val currentName = currentProposal.parameters["contact_name"].orEmpty().trim()
                    val incomingName = command.entities["contact_name"].orEmpty().trim()
                    val incomingPhone = command.entities["phone_number"].orEmpty()
                    val currentPhone = currentProposal.parameters["phone_number"].orEmpty()
                    if (currentProposal.intent in setOf(UserIntent.MAKE_CALL, UserIntent.SEND_MESSAGE) &&
                        currentName.isNotEmpty() && incomingName.isEmpty() && incomingPhone.isNotEmpty() &&
                        incomingPhone.filter(Char::isDigit) != currentPhone.filter(Char::isDigit)
                    ) {
                        val message = if (preferredLanguage == Language.ENGLISH) {
                            "I cancelled the pending action because that number differs from the named contact. Please repeat the full request with the saved contact name."
                        } else {
                            "Named contact se number alag hai, isliye pending action cancel kar diya. Kripya saved contact name ke saath poora request dobara bolein."
                        }
                        lastResponseText = message
                        pendingProposal = null
                        currentState = ConversationState.IDLE
                        return ConversationResult(
                            state = ConversationState.IDLE,
                            responseText = message,
                            shouldExecute = false
                        )
                    }

                    val updatedParams = currentProposal.parameters.toMutableMap()
                    command.entities.forEach { (k, v) ->
                        if (v.isNotBlank()) updatedParams[k] = v
                    }
                    if (currentName.isNotEmpty() && incomingName.isNotEmpty() &&
                        !currentName.equals(incomingName, ignoreCase = true) &&
                        command.entities["contact_record_id"].isNullOrBlank()
                    ) {
                        updatedParams.remove("phone_number")
                        updatedParams.remove("contact_record_id")
                    }

                    val rawText = command.transcribedText.trim()
                    when (currentProposal.intent) {
                        UserIntent.SEND_MESSAGE -> {
                            if (!updatedParams.containsKey("contact_name") && command.entities.containsKey("contact_name")) {
                                updatedParams["contact_name"] = command.entities["contact_name"]!!
                            }
                            if (updatedParams["message"].isNullOrBlank() && rawText.isNotBlank() && !command.entities.containsKey("contact_name")) {
                                updatedParams["message"] = rawText
                            }
                        }
                        UserIntent.MAKE_CALL -> {
                            if (updatedParams["contact_name"].isNullOrBlank() && rawText.isNotBlank()) {
                                updatedParams["contact_name"] = command.entities["contact_name"] ?: rawText
                            }
                        }
                        UserIntent.OPEN_APP -> {
                            if (updatedParams["app_name"].isNullOrBlank() && rawText.isNotBlank()) {
                                updatedParams["app_name"] = command.entities["app_name"] ?: rawText
                            }
                        }
                        UserIntent.SET_REMINDER -> {
                            if (updatedParams["reminder_title"].isNullOrBlank() && rawText.isNotBlank()) {
                                updatedParams["reminder_title"] = rawText
                            }
                        }
                        else -> Unit
                    }

                    val updatedProposal = currentProposal.copy(parameters = updatedParams)
                    val validation = actionValidator.validateAction(updatedProposal, preferredLanguage)

                    if (validation.isValid) {
                        pendingProposal = updatedProposal
                        currentState = ConversationState.AWAITING_CONFIRMATION
                        val prompt = actionValidator.generateConfirmationPrompt(updatedProposal, preferredLanguage)
                        lastResponseText = prompt
                        ConversationResult(
                            state = ConversationState.AWAITING_CONFIRMATION,
                            responseText = prompt,
                            proposal = updatedProposal
                        )
                    } else {
                        pendingProposal = updatedProposal
                        currentState = ConversationState.AWAITING_CONFIRMATION
                        val err = validation.errorMessage ?: "Please provide details."
                        lastResponseText = err
                        ConversationResult(
                            state = ConversationState.AWAITING_CONFIRMATION,
                            responseText = err,
                            proposal = updatedProposal
                        )
                    }
                }
            }
        }

        // Normal IDLE / PROCESSING flow
        return when (command.intent) {
            UserIntent.MAKE_CALL,
            UserIntent.SEND_MESSAGE,
            UserIntent.OPEN_APP,
            UserIntent.SET_REMINDER,
            UserIntent.EMERGENCY_SOS -> {
                val proposal = ActionProposal(
                    id = UUID.randomUUID().toString(),
                    intent = command.intent,
                    description = buildDescription(command),
                    parameters = command.entities,
                    requiresConfirmation = actionValidator.isSensitiveAction(command.intent),
                    status = ActionStatus.PENDING
                )
                val validation = actionValidator.validateAction(proposal, preferredLanguage)
                if (!validation.isValid) {
                    pendingProposal = proposal
                    currentState = ConversationState.AWAITING_CONFIRMATION
                    val err = validation.errorMessage ?: "Please provide more details."
                    lastResponseText = err
                    ConversationResult(
                        state = currentState,
                        responseText = err,
                        proposal = proposal
                    )
                } else if (validation.requiresConfirmation) {
                    pendingProposal = proposal
                    currentState = ConversationState.AWAITING_CONFIRMATION
                    val prompt = actionValidator.generateConfirmationPrompt(proposal, preferredLanguage)
                    lastResponseText = prompt
                    ConversationResult(
                        state = currentState,
                        responseText = prompt,
                        proposal = proposal,
                        shouldExecute = false
                    )
                } else {
                    val confirmed = proposal.copy(status = ActionStatus.CONFIRMED)
                    currentState = ConversationState.EXECUTING
                    val msg = buildExecutionMessage(confirmed, preferredLanguage)
                    lastResponseText = msg
                    ConversationResult(
                        state = currentState,
                        responseText = msg,
                        executedAction = confirmed,
                        shouldExecute = true
                    )
                }
            }

            UserIntent.REPEAT -> repeat()
            UserIntent.CANCEL -> cancel()
            UserIntent.CONFIRM -> {
                val msg = if (preferredLanguage == Language.ENGLISH) {
                    "Nothing is waiting for confirmation. How can I help you?"
                } else {
                    "Abhi koi kaam baaki nahi hai. Batayein main aapki kya madad karoon?"
                }
                lastResponseText = msg
                ConversationResult(state = ConversationState.IDLE, responseText = msg)
            }
            UserIntent.DENY, UserIntent.CHANGE -> {
                val msg = if (preferredLanguage == Language.ENGLISH) {
                    "Okay. Tell me what you would like to do."
                } else {
                    "Theek hai. Batayein aap kya karna chahte hain?"
                }
                lastResponseText = msg
                ConversationResult(state = ConversationState.IDLE, responseText = msg)
            }
            UserIntent.ASK_QUESTION -> {
                val answer = generateOfflineAnswer(command.transcribedText, preferredLanguage)
                currentState = ConversationState.IDLE
                lastResponseText = answer
                ConversationResult(state = currentState, responseText = answer)
            }
        }
    }

    fun confirm(): ConversationResult {
        val proposal = pendingProposal
        if (proposal == null) {
            currentState = ConversationState.IDLE
            val msg = if (lastLanguage == Language.ENGLISH) {
                "There is no pending action to confirm."
            } else {
                "Koi pending kaam nahi hai."
            }
            lastResponseText = msg
            return ConversationResult(state = currentState, responseText = msg)
        }

        val validation = actionValidator.validateAction(proposal, lastLanguage)
        if (!validation.isValid) {
            currentState = ConversationState.AWAITING_CONFIRMATION
            val message = validation.errorMessage ?: if (lastLanguage == Language.ENGLISH) {
                "Please provide the missing details before I continue."
            } else {
                "Aage badhne se pehle zaroori jaankari batayein."
            }
            lastResponseText = message
            return ConversationResult(
                state = currentState,
                responseText = message,
                proposal = proposal,
                shouldExecute = false
            )
        }

        val confirmed = proposal.copy(status = ActionStatus.CONFIRMED)
        pendingProposal = null
        currentState = ConversationState.EXECUTING
        val msg = buildExecutionMessage(confirmed, lastLanguage)
        lastResponseText = msg
        return ConversationResult(
            state = currentState,
            responseText = msg,
            executedAction = confirmed,
            shouldExecute = true
        )
    }

    fun deny(): ConversationResult {
        pendingProposal = pendingProposal?.copy(status = ActionStatus.DENIED)
        pendingProposal = null
        currentState = ConversationState.IDLE
        val msg = if (lastLanguage == Language.ENGLISH) {
            "Okay, I have cancelled that action."
        } else {
            "Theek hai, maine woh kaam radd kar diya hai."
        }
        lastResponseText = msg
        return ConversationResult(state = currentState, responseText = msg)
    }

    fun repeat(): ConversationResult {
        val msg = if (lastResponseText.isNotBlank()) {
            lastResponseText
        } else if (lastLanguage == Language.ENGLISH) {
            "How can I help you today? You can ask me to call someone, set a reminder, or send a message."
        } else {
            "Main aapki kya madad kar sakta hoon? Aap call karne, reminder lagane, ya message bhejne ke liye bol sakte hain."
        }
        return ConversationResult(
            state = currentState,
            responseText = msg,
            proposal = pendingProposal
        )
    }

    fun cancel(): ConversationResult {
        pendingProposal = null
        currentState = ConversationState.IDLE
        val msg = if (lastLanguage == Language.ENGLISH) {
            "Cancelled. Let me know whenever you need help."
        } else {
            "Sab radd kar diya gaya hai. Jab zaroorat ho tab bolein."
        }
        lastResponseText = msg
        return ConversationResult(state = currentState, responseText = msg)
    }

    fun reset() {
        pendingProposal = null
        currentState = ConversationState.IDLE
        lastResponseText = ""
    }

    private fun buildDescription(command: VoiceCommand): String {
        return when (command.intent) {
            UserIntent.MAKE_CALL -> "Call ${command.entities["contact_name"] ?: command.entities["phone_number"] ?: "contact"}"
            UserIntent.SEND_MESSAGE -> "Message ${command.entities["contact_name"] ?: "contact"}"
            UserIntent.OPEN_APP -> "Open ${command.entities["app_name"] ?: "app"}"
            UserIntent.SET_REMINDER -> "Reminder: ${command.entities["reminder_title"] ?: "Reminder"}"
            UserIntent.EMERGENCY_SOS -> "Emergency SOS"
            else -> command.transcribedText
        }
    }

    private fun buildExecutionMessage(proposal: ActionProposal, language: Language): String {
        val isEnglish = language == Language.ENGLISH
        return when (proposal.intent) {
            UserIntent.MAKE_CALL -> {
                val target = proposal.parameters["contact_name"] ?: proposal.parameters["phone_number"] ?: ""
                if (isEnglish) "Calling $target now." else "Abhi $target ko call laga raha hoon."
            }
            UserIntent.SEND_MESSAGE -> {
                val target = proposal.parameters["contact_name"] ?: ""
                if (isEnglish) "Opening message for $target." else "$target ke liye message khol raha hoon."
            }
            UserIntent.OPEN_APP -> {
                val app = proposal.parameters["app_name"] ?: "app"
                if (isEnglish) "Opening $app." else "$app khol raha hoon."
            }
            UserIntent.SET_REMINDER -> {
                val title = proposal.parameters["reminder_title"] ?: "Reminder"
                if (isEnglish) "Reminder set for $title." else "$title ka reminder set kar diya hai."
            }
            else -> if (isEnglish) "Done." else "Ho gaya."
        }
    }

    private fun generateOfflineAnswer(text: String, language: Language): String {
        val lower = text.lowercase()
        val isEnglish = language == Language.ENGLISH
        val now = Date()

        return when {
            lower.contains("time") || lower.contains("samay") || lower.contains("baje") || lower.contains("समय") -> {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
                if (isEnglish) "The current time is $timeStr." else "Abhi $timeStr baj rahe hain."
            }
            lower.contains("date") || lower.contains("taarikh") || lower.contains("din") || lower.contains("तारीख") -> {
                val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(now)
                if (isEnglish) "Today is $dateStr." else "Aaj $dateStr hai."
            }
            else -> {
                if (isEnglish) {
                    "I heard: \"$text\". You can ask me to call family, set medicine reminders, open WhatsApp or YouTube, or trigger SOS."
                } else {
                    "Maine suna: \"$text\". Aap mujhse kisi ko call karne, dawai ka reminder lagane, WhatsApp ya YouTube kholne, ya SOS bhejne ko bol sakte hain."
                }
            }
        }
    }
}
