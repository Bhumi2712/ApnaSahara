package com.apnasahara.app.service.intent

import com.apnasahara.app.domain.model.ActionProposal
import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.UserIntent

class ActionValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null,
        val requiresConfirmation: Boolean = true
    )

    fun isSensitiveAction(intent: UserIntent): Boolean {
        return when (intent) {
            UserIntent.MAKE_CALL,
            UserIntent.SEND_MESSAGE,
            UserIntent.OPEN_APP,
            UserIntent.SET_REMINDER,
            UserIntent.EMERGENCY_SOS -> true
            UserIntent.ASK_QUESTION,
            UserIntent.CANCEL,
            UserIntent.CONFIRM,
            UserIntent.DENY,
            UserIntent.REPEAT,
            UserIntent.CHANGE -> false
        }
    }

    fun validateAction(proposal: ActionProposal, language: Language = Language.HINDI): ValidationResult {
        val isEnglish = language == Language.ENGLISH
        val requiresConfirm = isSensitiveAction(proposal.intent) && proposal.requiresConfirmation

        return when (proposal.intent) {
            UserIntent.MAKE_CALL -> {
                val contact = proposal.parameters["contact_name"].orEmpty().trim()
                val phone = proposal.parameters["phone_number"].orEmpty().trim()
                if (contact.isEmpty() && phone.isEmpty()) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "Whom would you like to call? Please say the contact name."
                        } else {
                            "Aap kisko call karna chahte hain? Kripya naam batayein."
                        },
                        requiresConfirmation = true
                    )
                } else {
                    ValidationResult(isValid = true, requiresConfirmation = requiresConfirm)
                }
            }

            UserIntent.SEND_MESSAGE -> {
                val contact = proposal.parameters["contact_name"].orEmpty().trim()
                val phone = proposal.parameters["phone_number"].orEmpty().trim()
                val message = proposal.parameters["message"].orEmpty().trim()
                val target = contact.ifEmpty { phone }
                if (target.isEmpty()) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "Whom would you like to send a message to?"
                        } else {
                            "Aap kisko message bhejna chahte hain? Kripya naam batayein."
                        },
                        requiresConfirmation = true
                    )
                } else if (message.isEmpty()) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "What message would you like to send to $target?"
                        } else {
                            "$target ko kya message bhejna hai?"
                        },
                        requiresConfirmation = true
                    )
                } else {
                    ValidationResult(isValid = true, requiresConfirmation = requiresConfirm)
                }
            }

            UserIntent.OPEN_APP -> {
                val appName = proposal.parameters["app_name"].orEmpty().trim()
                if (appName.isEmpty()) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "Which app should I open? For example: WhatsApp, YouTube, or Camera."
                        } else {
                            "Kaun sa app kholna hai? Jaise WhatsApp, YouTube, ya Camera."
                        },
                        requiresConfirmation = true
                    )
                } else {
                    ValidationResult(isValid = true, requiresConfirmation = requiresConfirm)
                }
            }

            UserIntent.SET_REMINDER -> {
                val title = proposal.parameters["reminder_title"].orEmpty().trim()
                if (title.isEmpty()) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "What should I remind you about?"
                        } else {
                            "Kis baat ka reminder lagana hai? Kripya batayein."
                        },
                        requiresConfirmation = true
                    )
                } else if (proposal.parameters["reminder_date_known"] != "true") {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "What date should I set it for? Say today, tomorrow, or a date such as 15 December."
                        } else {
                            "Kis din ke liye reminder chahiye? Aaj, kal, ya tareekh batayein."
                        },
                        requiresConfirmation = true
                    )
                } else if (proposal.parameters["reminder_time_needs_period"] == "true") {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "Should I use AM or PM for that time?"
                        } else {
                            "Yeh samay subah (AM) hai ya shaam (PM)?"
                        },
                        requiresConfirmation = true
                    )
                } else if (proposal.parameters["reminder_time_known"] != "true" ||
                    proposal.parameters["time_millis"].isNullOrBlank()
                ) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "What time should I remind you?"
                        } else {
                            "Kis samay yaad dilana hai? Kripya samay batayein."
                        },
                        requiresConfirmation = true
                    )
                } else if (proposal.parameters["reminder_time_past"] == "true" ||
                    (proposal.parameters["time_millis"]?.toLongOrNull() ?: 0L) <= System.currentTimeMillis()
                ) {
                    ValidationResult(
                        isValid = false,
                        errorMessage = if (isEnglish) {
                            "That time has already passed. Please choose a future date and time."
                        } else {
                            "Yeh samay beet chuka hai. Kripya aage ki tareekh aur samay batayein."
                        },
                        requiresConfirmation = true
                    )
                } else {
                    ValidationResult(isValid = true, requiresConfirmation = requiresConfirm)
                }
            }

            UserIntent.EMERGENCY_SOS -> {
                ValidationResult(
                    isValid = true,
                    requiresConfirmation = requiresConfirm
                )
            }

            else -> ValidationResult(isValid = true, requiresConfirmation = false)
        }
    }

    fun generateConfirmationPrompt(
        proposal: ActionProposal,
        language: Language = Language.HINDI
    ): String {
        val isEnglish = language == Language.ENGLISH

        return when (proposal.intent) {
            UserIntent.MAKE_CALL -> {
                val target = proposal.parameters["contact_name"]
                    ?: proposal.parameters["phone_number"]
                    ?: "this contact"
                if (isEnglish) {
                    "Do you want me to call $target? Please say Yes or No."
                } else {
                    "Kya aap $target ko call karna chahte hain? Haan ya Nahi bolein."
                }
            }

            UserIntent.SEND_MESSAGE -> {
                val target = proposal.parameters["contact_name"]
                    ?: proposal.parameters["phone_number"]
                    ?: "contact"
                val message = proposal.parameters["message"].orEmpty().trim()
                val channel = proposal.parameters["platform"] ?: "WhatsApp"
                if (isEnglish) {
                    if (message.isNotEmpty()) {
                        "Should I send \"$message\" to $target on $channel? Say Yes or No."
                    } else {
                        "Should I open $channel to message $target? Say Yes or No."
                    }
                } else {
                    if (message.isNotEmpty()) {
                        "Kya main $target ko $channel par \"$message\" bhej doon? Haan ya Nahi bolein."
                    } else {
                        "Kya main $target ko $channel par message karne ke liye khol doon? Haan ya Nahi bolein."
                    }
                }
            }

            UserIntent.OPEN_APP -> {
                val appName = proposal.parameters["app_name"] ?: "app"
                if (isEnglish) {
                    "Do you want me to open $appName? Please say Yes or No."
                } else {
                    "Kya aap $appName kholna chahte hain? Haan ya Nahi bolein."
                }
            }

            UserIntent.SET_REMINDER -> {
                val title = proposal.parameters["reminder_title"] ?: "Reminder"
                val timeDisplay = proposal.parameters["time_display"].orEmpty()
                if (isEnglish) {
                    val timeSuffix = if (timeDisplay.isNotEmpty()) " at $timeDisplay" else ""
                    "Should I set a reminder for \"$title\"$timeSuffix? Say Yes or No."
                } else {
                    val timeSuffix = if (timeDisplay.isNotEmpty()) " ($timeDisplay)" else ""
                    "Kya main \"$title\"$timeSuffix ka reminder set kar doon? Haan ya Nahi bolein."
                }
            }

            UserIntent.EMERGENCY_SOS -> {
                if (isEnglish) {
                    "Do you want to trigger Emergency SOS now? Say Yes or No."
                } else {
                    "Kya abhi Emergency SOS shuru karoon? Haan ya Nahi bolein."
                }
            }

            else -> proposal.description
        }
    }
}
