package com.apnasahara.app

import com.apnasahara.app.domain.model.Language
import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.domain.model.VoiceCommand
import com.apnasahara.app.service.intent.ConversationManager
import com.apnasahara.app.service.intent.ConversationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationManagerSafetyTest {

    @Test
    fun `SOS proposal waits for explicit confirmation before execution`() {
        val manager = ConversationManager()
        val command = VoiceCommand(
            "Emergency SOS",
            Language.ENGLISH,
            UserIntent.EMERGENCY_SOS,
            emptyMap(),
            0.95f
        )

        val proposal = manager.processInput(command, Language.ENGLISH)
        assertFalse(proposal.shouldExecute)
        assertNull(proposal.executedAction)
        assertEquals(ConversationState.AWAITING_CONFIRMATION, proposal.state)

        val confirmed = manager.processInput(
            VoiceCommand("yes", Language.ENGLISH, UserIntent.CONFIRM, emptyMap(), 0.95f),
            Language.ENGLISH
        )
        assertTrue(confirmed.shouldExecute)
        assertEquals(UserIntent.EMERGENCY_SOS, confirmed.executedAction?.intent)
    }
    @Test
    fun `call and WhatsApp proposal do not execute until explicit confirmation`() {
        listOf(UserIntent.MAKE_CALL, UserIntent.SEND_MESSAGE).forEach { intent ->
            val manager = ConversationManager()
            val entities = if (intent == UserIntent.MAKE_CALL) {
                mapOf("contact_name" to "Mumma", "phone_number" to "1234567890")
            } else {
                mapOf("contact_name" to "Mumma", "phone_number" to "1234567890", "message" to "Hello", "platform" to "WhatsApp")
            }
            val initial = manager.processInput(
                VoiceCommand("Mumma", Language.HINGLISH, intent, entities, 0.9f),
                Language.HINGLISH
            )
            assertEquals(ConversationState.AWAITING_CONFIRMATION, initial.state)
            assertFalse(initial.shouldExecute)
            assertEquals(null, initial.executedAction)

            val confirmed = manager.confirm()
            assertTrue(confirmed.shouldExecute)
            assertNotNull(confirmed.executedAction)
        }
    }

    @Test
    fun `denial clears pending contact action without execution`() {
        val manager = ConversationManager()
        manager.processInput(
            VoiceCommand(
                "Call Papa", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("contact_name" to "Papa", "phone_number" to "1234567890"), 0.9f
            ),
            Language.ENGLISH
        )
        val denied = manager.deny()
        assertFalse(denied.shouldExecute)
        assertEquals(null, denied.executedAction)
        assertEquals(null, manager.pendingProposal)
    }

    @Test
    fun `confirmation cannot bypass missing recipient or message details`() {
        val manager = ConversationManager()
        manager.processInput(
            VoiceCommand("send a message", Language.ENGLISH, UserIntent.SEND_MESSAGE, emptyMap(), 0.8f),
            Language.ENGLISH
        )
        val result = manager.confirm()
        assertFalse(result.shouldExecute)
        assertEquals(null, result.executedAction)
        assertNotNull(manager.pendingProposal)
        assertEquals(ConversationState.AWAITING_CONFIRMATION, result.state)
    }

    @Test
    fun `phone-only call confirmation states the destination number`() {
        val manager = ConversationManager()
        val result = manager.processInput(
            VoiceCommand("Call this number", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("phone_number" to "+919876543210"), 0.9f),
            Language.ENGLISH
        )
        assertEquals(ConversationState.AWAITING_CONFIRMATION, result.state)
        assertTrue(result.responseText.contains("+919876543210"))
        assertFalse(result.shouldExecute)
    }

    @Test
    fun `different phone-only recipient cancels a pending named action`() {
        val manager = ConversationManager()
        manager.processInput(
            VoiceCommand("Call Papa", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("contact_name" to "Papa", "phone_number" to "1111111111"), 0.9f),
            Language.ENGLISH
        )
        val substitution = manager.processInput(
            VoiceCommand("Call 2222222222", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("phone_number" to "2222222222"), 0.9f),
            Language.ENGLISH
        )
        assertFalse(substitution.shouldExecute)
        assertEquals(ConversationState.IDLE, substitution.state)
        assertEquals(null, manager.pendingProposal)
        assertFalse(manager.confirm().shouldExecute)
    }

    @Test
    fun `named recipient substitution is re-confirmed with its selected number`() {
        val manager = ConversationManager()
        manager.processInput(
            VoiceCommand("Call Papa", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("contact_name" to "Papa", "phone_number" to "1111111111", "contact_record_id" to "papa-id"), 0.9f),
            Language.ENGLISH
        )
        val changed = manager.processInput(
            VoiceCommand("Call Mumma", Language.ENGLISH, UserIntent.MAKE_CALL,
                mapOf("contact_name" to "Mumma", "phone_number" to "2222222222", "contact_record_id" to "mumma-id"), 0.9f),
            Language.ENGLISH
        )
        assertFalse(changed.shouldExecute)
        assertEquals(ConversationState.AWAITING_CONFIRMATION, changed.state)
        assertEquals("Mumma", changed.proposal?.parameters?.get("contact_name"))
        assertEquals("2222222222", changed.proposal?.parameters?.get("phone_number"))
        assertEquals("mumma-id", changed.proposal?.parameters?.get("contact_record_id"))
    }
}
