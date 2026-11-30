package com.apnasahara.app

import com.apnasahara.app.domain.model.*
import com.apnasahara.app.service.voice.VoiceCommandProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VoiceCommandProcessorTest {

    private lateinit var processor: VoiceCommandProcessor

    @Before
    fun setUp() {
        processor = VoiceCommandProcessor()
    }

    @Test
    fun `processCommand recognizes Hindi call in Devanagari and extracts contact name`() {
        val result = processor.processCommand("नेहा को कॉल करो")

        assertEquals("नेहा को कॉल करो", result.transcribedText)
        assertEquals(Language.HINDI, result.detectedLanguage)
        assertEquals(UserIntent.MAKE_CALL, result.intent)
        assertEquals("नेहा", result.entities["contact_name"])
        assertTrue(result.confidence > 0.7f)
    }

    @Test
    fun `processCommand recognizes English call and extracts contact name`() {
        val result = processor.processCommand("Call Rahul please")

        assertEquals(Language.ENGLISH, result.detectedLanguage)
        assertEquals(UserIntent.MAKE_CALL, result.intent)
        assertEquals("Rahul", result.entities["contact_name"])
        assertTrue(result.confidence > 0.7f)
    }

    @Test
    fun `processCommand recognizes call with phone number entity`() {
        val result = processor.processCommand("Call +91 98765-43210")

        assertEquals(UserIntent.MAKE_CALL, result.intent)
        assertEquals("+919876543210", result.entities["phone_number"])
        assertTrue(result.confidence > 0.7f)
    }

    @Test
    fun `processCommand recognizes Hinglish WhatsApp message and extracts contact, platform, and body`() {
        val result = processor.processCommand("Neha ko WhatsApp message bhejo ki main ghar pahunch gayi")

        assertEquals(Language.HINGLISH, result.detectedLanguage)
        assertEquals(UserIntent.SEND_MESSAGE, result.intent)
        assertEquals("WhatsApp", result.entities["platform"])
        assertEquals("Neha", result.entities["contact_name"])
        assertEquals("main ghar pahunch gayi", result.entities["message"])
        assertTrue(result.confidence > 0.7f)
    }

    @Test
    fun `processCommand recognizes SMS message command and extracts SMS platform`() {
        val result = processor.processCommand("Rahul ko sms bhejo ki jaldi aao")

        assertEquals(Language.HINGLISH, result.detectedLanguage)
        assertEquals(UserIntent.SEND_MESSAGE, result.intent)
        assertEquals("SMS", result.entities["platform"])
        assertEquals("Rahul", result.entities["contact_name"])
        assertEquals("jaldi aao", result.entities["message"])
    }

    @Test
    fun `processCommand recognizes emergency SOS in Hindi, English, and Hinglish`() {
        val hindiSos = processor.processCommand("मदद करो बचाओ")
        assertEquals(Language.HINDI, hindiSos.detectedLanguage)
        assertEquals(UserIntent.EMERGENCY_SOS, hindiSos.intent)
        assertTrue(hindiSos.confidence >= 0.7f)

        val englishSos = processor.processCommand("Emergency help needed now")
        assertEquals(Language.ENGLISH, englishSos.detectedLanguage)
        assertEquals(UserIntent.EMERGENCY_SOS, englishSos.intent)

        val hinglishSos = processor.processCommand("Madad karo jaldi aao")
        assertEquals(Language.HINGLISH, hinglishSos.detectedLanguage)
        assertEquals(UserIntent.EMERGENCY_SOS, hinglishSos.intent)
    }

    @Test
    fun `processCommand recognizes confirmation utterances across languages`() {
        val hindiConfirm = processor.processCommand("हाँ ठीक है")
        assertEquals(UserIntent.CONFIRM, hindiConfirm.intent)

        val englishConfirm = processor.processCommand("Yes proceed")
        assertEquals(UserIntent.CONFIRM, englishConfirm.intent)

        val hinglishConfirm = processor.processCommand("Haan bilkul kar do")
        assertEquals(Language.HINGLISH, hinglishConfirm.detectedLanguage)
        assertEquals(UserIntent.CONFIRM, hinglishConfirm.intent)
    }

    @Test
    fun `processCommand recognizes deny utterances across languages`() {
        val hindiDeny = processor.processCommand("नहीं रहने दो")
        assertEquals(UserIntent.DENY, hindiDeny.intent)

        val englishDeny = processor.processCommand("No wrong")
        assertEquals(UserIntent.DENY, englishDeny.intent)

        val hinglishDeny = processor.processCommand("Nahi mat karo")
        assertEquals(Language.HINGLISH, hinglishDeny.detectedLanguage)
        assertEquals(UserIntent.DENY, hinglishDeny.intent)
    }

    @Test
    fun `detectLanguage accurately distinguishes Hindi, English, and Hinglish`() {
        assertEquals(Language.HINDI, processor.detectLanguage("सुबह 8 बजे दवाई याद दिलाओ"))
        assertEquals(Language.ENGLISH, processor.detectLanguage("Set a reminder for 8 AM"))
        assertEquals(Language.HINGLISH, processor.detectLanguage("Subah 8 baje dawai ki yaad dilao"))
        assertEquals(Language.HINGLISH, processor.detectLanguage("नेहा please call me now right away"))
        assertEquals(Language.HINDI, processor.detectLanguage("   "))
    }

    @Test
    fun `extractEntities extracts reminder type, repeat type, and time for medicine reminder`() {
        val entities = processor.extractEntities(
            "Subah 8 baje roz dawai yaad dilao",
            UserIntent.SET_REMINDER
        )

        assertEquals(ReminderType.MEDICINE.name, entities["reminder_type"])
        assertEquals(RepeatType.DAILY.name, entities["repeat_type"])
        assertEquals("08:00", entities["time_display"])
        assertEquals("Morning Medicine (Dawai)", entities["reminder_title"])
        assertEquals("true", entities["reminder_time_known"])
        assertFalse(entities.containsKey("time_millis"))
        assertFalse(entities.containsKey("reminder_date_known"))
    }

    @Test
    fun `extractEntities extracts appointment and evening time properly`() {
        val entities = processor.extractEntities(
            "Shaam 6 baje doctor appointment remind me",
            UserIntent.SET_REMINDER
        )

        assertEquals(ReminderType.APPOINTMENT.name, entities["reminder_type"])
        assertEquals("18:00", entities["time_display"])
        assertEquals("Doctor Appointment", entities["reminder_title"])
        assertFalse(entities.containsKey("time_millis"))
    }

    @Test
    fun `reminder parser requires missing date and time instead of inventing defaults`() {
        val missingDate = processor.extractReminderDetails("Subah 8 baje dawai yaad dilao")
        assertEquals("true", missingDate["reminder_time_known"])
        assertFalse(missingDate.containsKey("reminder_date_known"))
        assertFalse(missingDate.containsKey("time_millis"))

        val missingTime = processor.extractReminderDetails("Kal medicine yaad dilana")
        assertEquals("true", missingTime["reminder_date_known"])
        assertFalse(missingTime.containsKey("reminder_time_known"))
        assertFalse(missingTime.containsKey("time_millis"))
    }

    @Test
    fun `reminder parser handles today tomorrow and explicit month date with time`() {
        val tomorrow = processor.extractReminderDetails("Kal subah 8 baje medicine yaad dilana")
        assertEquals("true", tomorrow["reminder_date_known"])
        assertEquals("true", tomorrow["reminder_time_known"])
        assertNotNull(tomorrow["time_millis"])
        assertEquals("08:00", tomorrow["time_display"])

        val todayAtNight = processor.extractReminderDetails("Aaj raat 10 baje dawa ka reminder")
        assertEquals("true", todayAtNight["reminder_date_known"])
        assertEquals("true", todayAtNight["reminder_time_known"])
        assertEquals("22:00", todayAtNight["time_display"])

        val explicitDate = processor.extractReminderDetails("15 December ko 5 baje doctor appointment yaad dilana")
        assertEquals("true", explicitDate["reminder_date_known"])
        assertEquals("true", explicitDate["reminder_time_needs_period"])
        assertFalse(explicitDate.containsKey("time_millis"))
    }

    @Test
    fun `reminder parser asks for AM PM when clock time is ambiguous`() {
        val result = processor.extractReminderDetails("Kal 5 baje doctor appointment")
        assertEquals("true", result["reminder_date_known"])
        assertEquals("true", result["reminder_time_needs_period"])
        assertFalse(result.containsKey("time_millis"))
    }

    @Test
    fun `extractEntities extracts canonical app names for OPEN_APP`() {
        val youtube = processor.extractEntities("YouTube kholo", UserIntent.OPEN_APP)
        assertEquals("YouTube", youtube["app_name"])

        val camera = processor.extractEntities("कैमरा खोलो", UserIntent.OPEN_APP)
        assertEquals("Camera", camera["app_name"])

        val whatsapp = processor.extractEntities("Open WhatsApp", UserIntent.OPEN_APP)
        assertEquals("WhatsApp", whatsapp["app_name"])
    }

    @Test
    fun `processCommand handles unknown and blank commands safely without crashing`() {
        val unknown = processor.processCommand("flibbertigibbet bloopity")
        assertEquals(UserIntent.ASK_QUESTION, unknown.intent)
        assertEquals("flibbertigibbet bloopity", unknown.entities["query"])
        assertTrue(unknown.confidence <= 0.4f)

        val blank = processor.processCommand("   ")
        assertEquals("", blank.transcribedText)
        assertEquals(UserIntent.ASK_QUESTION, blank.intent)
        assertEquals(0.0f, blank.confidence, 0.001f)
        assertFalse(blank.entities.containsKey("contact_name"))
    }
}
