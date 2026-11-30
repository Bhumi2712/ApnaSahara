package com.apnasahara.app

import com.apnasahara.app.domain.model.UserIntent
import com.apnasahara.app.service.intent.IntentClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IntentClassifierTest {

    private lateinit var classifier: IntentClassifier

    @Before
    fun setUp() {
        classifier = IntentClassifier()
    }

    @Test
    fun `classify handles EMERGENCY_SOS across English, Hindi, and Hinglish`() {
        val inputs = listOf(
            "Madad karo!",
            "Emergency! Help me",
            "बचाओ खतरा है",
            "Chakkar aa raha hai hospital"
        )
        for (input in inputs) {
            val result = classifier.classify(input)
            assertEquals("Failed for input: $input", UserIntent.EMERGENCY_SOS, result.intent)
            assertTrue("Expected high confidence for $input", result.confidence >= 0.7f)
            assertTrue("Expected matched keywords for $input", result.matchedKeywords.isNotEmpty())
        }
    }

    @Test
    fun `classify handles MAKE_CALL intent`() {
        assertEquals(UserIntent.MAKE_CALL, classifier.classifyIntent("Call Neha"))
        assertEquals(UserIntent.MAKE_CALL, classifier.classifyIntent("Rahul ko phone lagao"))
        assertEquals(UserIntent.MAKE_CALL, classifier.classifyIntent("बेटी से बात कराओ"))
    }

    @Test
    fun `classify handles SEND_MESSAGE intent and disambiguates WhatsApp messaging from opening app`() {
        assertEquals(UserIntent.SEND_MESSAGE, classifier.classifyIntent("Send message to Priya"))
        assertEquals(UserIntent.SEND_MESSAGE, classifier.classifyIntent("Neha ko whatsapp pe message bhejo"))
        assertEquals(UserIntent.SEND_MESSAGE, classifier.classifyIntent("राहुल को व्हाट्सएप संदेश भेजो"))
    }

    @Test
    fun `classify handles OPEN_APP intent`() {
        assertEquals(UserIntent.OPEN_APP, classifier.classifyIntent("Open Camera"))
        assertEquals(UserIntent.OPEN_APP, classifier.classifyIntent("YouTube kholo"))
        assertEquals(UserIntent.OPEN_APP, classifier.classifyIntent("WhatsApp kholo"))
        assertEquals(UserIntent.OPEN_APP, classifier.classifyIntent("फेसबुक खोल दो"))
    }

    @Test
    fun `classify handles SET_REMINDER intent`() {
        assertEquals(UserIntent.SET_REMINDER, classifier.classifyIntent("Remind me at 8 AM for medicine"))
        assertEquals(UserIntent.SET_REMINDER, classifier.classifyIntent("Subah 8 baje dawai yaad dilao"))
        assertEquals(UserIntent.SET_REMINDER, classifier.classifyIntent("डॉक्टर अपॉइंटमेंट रिमाइंडर"))
    }

    @Test
    fun `classify handles ASK_QUESTION intent`() {
        assertEquals(UserIntent.ASK_QUESTION, classifier.classifyIntent("What is the weather today?"))
        assertEquals(UserIntent.ASK_QUESTION, classifier.classifyIntent("Aaj kya taarikh hai batao"))
        assertEquals(UserIntent.ASK_QUESTION, classifier.classifyIntent("अभी समय क्या हुआ है बताइए"))
    }

    @Test
    fun `classify handles control intents CONFIRM, DENY, CANCEL, REPEAT, CHANGE`() {
        assertEquals(UserIntent.CONFIRM, classifier.classifyIntent("Haan theek hai"))
        assertEquals(UserIntent.CONFIRM, classifier.classifyIntent("Yes okay"))
        assertEquals(UserIntent.CONFIRM, classifier.classifyIntent("हाँ बिल्कुल"))

        assertEquals(UserIntent.DENY, classifier.classifyIntent("Nahi mat karo"))
        assertEquals(UserIntent.DENY, classifier.classifyIntent("No wrong"))
        assertEquals(UserIntent.DENY, classifier.classifyIntent("नहीं रहने दो"))

        assertEquals(UserIntent.CANCEL, classifier.classifyIntent("Cancel band karo"))
        assertEquals(UserIntent.CANCEL, classifier.classifyIntent("रद्द करो"))

        assertEquals(UserIntent.REPEAT, classifier.classifyIntent("Dobara bataiye"))
        assertEquals(UserIntent.REPEAT, classifier.classifyIntent("Please say again"))

        assertEquals(UserIntent.CHANGE, classifier.classifyIntent("Time badlo"))
        assertEquals(UserIntent.CHANGE, classifier.classifyIntent("Change it"))
    }

    @Test
    fun `classify confidence increases when multiple intent keywords match`() {
        val singleMatch = classifier.classify("call")
        val multiMatch = classifier.classify("Neha ko phone call lagao baat karo")

        assertEquals(UserIntent.MAKE_CALL, singleMatch.intent)
        assertEquals(UserIntent.MAKE_CALL, multiMatch.intent)
        assertTrue(
            "Expected multi-keyword match confidence (${multiMatch.confidence}) >= single-keyword (${singleMatch.confidence})",
            multiMatch.confidence >= singleMatch.confidence
        )
        assertTrue(multiMatch.confidence <= 0.98f)
    }

    @Test
    fun `classify handles mixed-language utterances and prioritizes SOS over other actions`() {
        val mixedSos = classifier.classify("Please call doctor jaldi madad karo emergency")
        assertEquals(UserIntent.EMERGENCY_SOS, mixedSos.intent)
        assertTrue(mixedSos.confidence >= 0.8f)

        val mixedReminder = classifier.classify("Kal morning 9 baje दवाई tablet remind karo")
        assertEquals(UserIntent.SET_REMINDER, mixedReminder.intent)
    }

    @Test
    fun `classify handles empty and unknown input gracefully`() {
        val emptyResult = classifier.classify("")
        assertEquals(UserIntent.ASK_QUESTION, emptyResult.intent)
        assertEquals(0.1f, emptyResult.confidence, 0.001f)
        assertTrue(emptyResult.matchedKeywords.isEmpty())

        val whitespaceResult = classifier.classify("   ")
        assertEquals(UserIntent.ASK_QUESTION, whitespaceResult.intent)
        assertEquals(0.1f, whitespaceResult.confidence, 0.001f)

        val unknownResult = classifier.classify("zqxwvu plmokn ijbuvy")
        assertEquals(UserIntent.ASK_QUESTION, unknownResult.intent)
        assertEquals(0.35f, unknownResult.confidence, 0.001f)
        assertFalse(unknownResult.matchedKeywords.isNotEmpty())
    }
}
