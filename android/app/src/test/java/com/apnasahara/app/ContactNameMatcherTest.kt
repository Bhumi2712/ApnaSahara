package com.apnasahara.app

import com.apnasahara.app.service.integration.ContactMatch
import com.apnasahara.app.service.integration.ContactMatchKind
import com.apnasahara.app.service.integration.ContactNameMatcher
import com.apnasahara.app.service.integration.ContactResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactNameMatcherTest {
    @Test
    fun `normalizes decoration case punctuation and spacing for comparison`() {
        assertEquals("maa devi", ContactNameMatcher.normalize("  ❤️ Maa   Devi!!! 🥰 "))
        assertEquals(1f, ContactNameMatcher.score("MAA", "❤️ Maa ❤️"), 0.001f)
        assertEquals(1f, ContactNameMatcher.score("\u0928\u0947\u0939\u093e", "❤️ \u0928\u0947\u0939\u093e ❤️"), 0.001f)
    }

    @Test
    fun `mumma and mummy are safe aliases but mama is distinct`() {
        assertTrue(ContactNameMatcher.score("Mummy", "👩 Mumma") >= 0.9f)
        assertTrue(ContactNameMatcher.score("मम्मी", "Mumma") >= 0.9f)
        assertEquals(0f, ContactNameMatcher.score("Mumma", "Mama"), 0.001f)
        assertEquals(0f, ContactNameMatcher.score("Mama", "Mummy"), 0.001f)
    }

    @Test
    fun `spelling variation is a suggestion and not an exact match`() {
        val candidates = listOf(ContactMatch("Anya", "1111111111", 0f))
        val result = ContactResolver.matchCandidates("Aanya", candidates)
        assertEquals(ContactMatchKind.CLOSE_SUGGESTION, result.kind)
        assertTrue(result.uniqueMatch == null)
    }

    @Test
    fun `two plausible phone numbers stay ambiguous until exact name is given`() {
        val candidates = listOf(
            ContactMatch("Mumma", "1111111111", 0f),
            ContactMatch("Mummy", "2222222222", 0f)
        )
        assertEquals(ContactMatchKind.AMBIGUOUS, ContactResolver.matchCandidates("Mumma", candidates).kind)
        val exactSelection = ContactResolver.matchCandidates("Mummy", candidates, preferExact = true)
        assertEquals(ContactMatchKind.EXACT, exactSelection.kind)
        assertEquals("2222222222", exactSelection.uniqueMatch?.phoneNumber)
    }

    @Test
    fun `distinct contact records sharing one number remain ambiguous`() {
        val candidates = listOf(
            ContactMatch("Maa", "1111111111", 0f, "record-a"),
            ContactMatch("Maa Devi", "1111111111", 0f, "record-b")
        )
        assertEquals(ContactMatchKind.AMBIGUOUS, ContactResolver.matchCandidates("Maa", candidates).kind)
        assertEquals(2, ContactResolver.matchCandidates("Maa", candidates).matches.size)
    }

    @Test
    fun `name and supplied number must match after Indian number formatting normalization`() {
        assertTrue(ContactResolver.phoneNumbersMatch("+91 98765-43210", "09876543210"))
        assertEquals(false, ContactResolver.phoneNumbersMatch("9876543210", "9123456789"))
    }

    @Test
    fun `named recipient accepts matching number and marks mismatch for clarification`() {
        val candidates = listOf(ContactMatch("Papa", "9876543210", 0f, "papa-record"))
        assertEquals(
            ContactMatchKind.EXACT,
            ContactResolver.resolveNamedRecipient("Papa", candidates, "+91 9876543210").kind
        )
        assertEquals(
            ContactMatchKind.PHONE_MISMATCH,
            ContactResolver.resolveNamedRecipient("Papa", candidates, "9123456789").kind
        )
    }

    @Test
    fun `name ambiguity remains unresolved even when a number is also supplied`() {
        val candidates = listOf(
            ContactMatch("Mumma", "1111111111", 0f, "mumma-a"),
            ContactMatch("Mumma Devi", "2222222222", 0f, "mumma-b")
        )
        assertEquals(
            ContactMatchKind.AMBIGUOUS,
            ContactResolver.resolveNamedRecipient("Mumma", candidates, "1111111111").kind
        )
    }

    @Test
    fun `missing names return no match`() {
        val result = ContactResolver.matchCandidates(
            "Nana",
            listOf(ContactMatch("Papa", "1111111111", 0f))
        )
        assertEquals(ContactMatchKind.NONE, result.kind)
    }
}
