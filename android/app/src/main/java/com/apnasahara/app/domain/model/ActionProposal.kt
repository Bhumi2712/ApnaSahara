package com.apnasahara.app.domain.model

import java.util.UUID

enum class ActionStatus {
    PENDING,
    CONFIRMED,
    DENIED,
    EXECUTED,
    FAILED
}

data class ActionProposal(
    val id: String = UUID.randomUUID().toString(),
    val intent: UserIntent,
    val description: String,
    val parameters: Map<String, String>,
    val requiresConfirmation: Boolean = true,
    val status: ActionStatus = ActionStatus.PENDING
)
