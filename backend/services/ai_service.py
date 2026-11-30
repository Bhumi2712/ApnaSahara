"""AI / NLP service for ApnaSahara voice assistant.

Provides rule-based intent classification, entity extraction, and
response generation for Hindi, English, and Hinglish inputs.  Optionally
calls an external LLM API for richer responses.
"""

from __future__ import annotations

import logging
import re
from typing import Any, Optional

import httpx

from config.settings import settings

logger = logging.getLogger(__name__)


class AIService:
    """Voice / text processing pipeline."""

    # ------------------------------------------------------------------
    # Intent keyword maps
    # ------------------------------------------------------------------

    INTENT_KEYWORDS: dict[str, list[str]] = {
        "MAKE_CALL": [
            "call karo", "phone karo", "baat karo", "call", "ring", "dial",
            "phone", "फ़ोन करो", "कॉल करो",
        ],
        "SEND_MESSAGE": [
            "message bhejo", "whatsapp", "likho", "send", "msg",
            "sms", "text", "भेजो", "लिखो", "मैसेज",
        ],
        "SET_REMINDER": [
            "yaad dilao", "reminder", "dawai", "medicine", "doctor",
            "याद दिलाओ", "दवाई", "रिमाइंडर",
        ],
        "EMERGENCY": [
            "madad", "help", "emergency", "bachao", "sos",
            "मदद", "बचाओ", "इमरजेंसी",
        ],
        "OPEN_APP": [
            "kholo", "open", "chalao", "dikhao",
            "खोलो", "चलाओ", "दिखाओ",
        ],
        "CONFIRM": [
            "haan", "yes", "theek", "bilkul", "sahi", "ok", "okay",
            "हाँ", "ठीक", "बिलकुल", "सही",
        ],
        "DENY": [
            "nahi", "no", "mat", "ruko", "cancel", "band",
            "नहीं", "मत", "रुको", "बंद",
        ],
        "REPEAT": [
            "dobara", "phir se", "repeat", "again",
            "दोबारा", "फिर से",
        ],
    }

    # Hindi response templates per intent
    HINDI_RESPONSES: dict[str, str] = {
        "MAKE_CALL": "ठीक है, {name} को कॉल कर रहा हूँ।",
        "SEND_MESSAGE": "ठीक है, {name} को मैसेज भेज रहा हूँ।",
        "SET_REMINDER": "रिमाइंडर सेट कर दिया – {detail}।",
        "EMERGENCY": "SOS भेज रहा हूँ! आपके परिवार को सूचित कर रहा हूँ।",
        "OPEN_APP": "{app} खोल रहा हूँ।",
        "CONFIRM": "ठीक है, कर रहा हूँ।",
        "DENY": "ठीक है, रद्द कर दिया।",
        "REPEAT": "दोबारा बता रहा हूँ।",
        "GENERAL": "मैं समझ नहीं पाया। कृपया दोबारा बोलिए।",
    }

    ENGLISH_RESPONSES: dict[str, str] = {
        "MAKE_CALL": "Okay, calling {name} now.",
        "SEND_MESSAGE": "Okay, sending message to {name}.",
        "SET_REMINDER": "Reminder set – {detail}.",
        "EMERGENCY": "Sending SOS! Notifying your family now.",
        "OPEN_APP": "Opening {app}.",
        "CONFIRM": "Okay, proceeding.",
        "DENY": "Okay, cancelled.",
        "REPEAT": "Let me repeat that for you.",
        "GENERAL": "I didn't understand. Could you please repeat?",
    }

    # Common app name aliases
    APP_ALIASES: dict[str, str] = {
        "whatsapp": "WhatsApp",
        "youtube": "YouTube",
        "camera": "Camera",
        "gallery": "Gallery",
        "phone": "Phone",
        "settings": "Settings",
        "maps": "Google Maps",
        "google": "Google",
        "chrome": "Chrome",
        "कैमरा": "Camera",
        "गैलरी": "Gallery",
        "फ़ोन": "Phone",
        "सेटिंग्स": "Settings",
    }

    # ------------------------------------------------------------------
    # Public API
    # ------------------------------------------------------------------

    async def process_voice_input(
        self,
        text: str,
        language: str = "hi",
        context: Optional[dict] = None,
    ) -> dict:
        """Full processing pipeline: detect → classify → extract → respond."""
        detected_lang = self.detect_language(text)
        lang = detected_lang or language

        intent, confidence = self.classify_intent(text, lang)
        entities = self.extract_entities(text, intent)
        response_text = self.generate_response(intent, entities, lang)

        response_text = self.action_proposal_response(intent, entities, lang) or response_text

        # Build action payload
        action = self._build_action(intent, entities)

        # Determine whether we need user confirmation
        requires_confirmation = intent in {
            "MAKE_CALL", "SEND_MESSAGE", "OPEN_APP", "SET_REMINDER", "EMERGENCY"
        }

        return {
            "intent": intent,
            "entities": entities,
            "response_text": response_text,
            "action": action,
            "confidence": confidence,
            "requires_confirmation": requires_confirmation,
        }

    @staticmethod
    def action_proposal_response(intent: str, entities: dict, language: str, confirmed: bool = False) -> Optional[str]:
        """Describe proposed actions without claiming this API executed them."""
        is_hindi = language == "hi"
        is_hinglish = language == "hinglish"
        if intent not in {"MAKE_CALL", "SEND_MESSAGE", "OPEN_APP", "SET_REMINDER", "EMERGENCY"}:
            return None

        if confirmed:
            if is_hindi:
                return "पुष्टि मिली, लेकिन यह API फ़ोन पर कार्रवाई नहीं करती। इसे Android ऐप में पूरा करें।"
            return "Confirmation received, but this API does not execute device actions. Complete it in the Android app."

        responses = {
            "MAKE_CALL": (
                "Call request pehchana. Yeh API call nahi karti; Android app mein recipient confirm karein."
                if is_hinglish else "मैंने कॉल का अनुरोध पहचाना। यह API कॉल नहीं करती; Android ऐप में व्यक्ति की पुष्टि करें।"
                if is_hindi else "I recognized a call request. No call was placed by this API; confirm the recipient in the Android app."
            ),
            "SEND_MESSAGE": (
                "Message request pehchana. Yeh API message nahi bhejti; recipient confirm karke app handoff use karein."
                if is_hinglish else "मैंने संदेश का अनुरोध पहचाना। यह API संदेश नहीं भेजती; ऐप में व्यक्ति की पुष्टि करें।"
                if is_hindi else "I recognized a message request. This API does not send messages; confirm the recipient and use the app handoff."
            ),
            "OPEN_APP": (
                "App kholne ka request pehchana. Yeh API phone par app nahi kholti; Android app mein confirm karein."
                if is_hinglish else "ऐप खोलने का अनुरोध पहचाना। यह API फ़ोन पर ऐप नहीं खोलती; Android ऐप में पुष्टि करें।"
                if is_hindi else "I recognized an app-opening request. This API cannot open phone apps; confirm in the Android app."
            ),
            "SET_REMINDER": (
                "Reminder request pehchana. Yeh API alarm save nahi karti; Android app mein date aur time confirm karein."
                if is_hinglish else "रिमाइंडर का अनुरोध पहचाना। यह API अलार्म सेव नहीं करती; Android ऐप में तारीख़ और समय की पुष्टि करें।"
                if is_hindi else "I recognized a reminder request. This API does not save alarms; confirm the date and time in the Android app."
            ),
            "EMERGENCY": (
                "Emergency request pehchani. Is endpoint ne SOS nahi bheja; confirmed Android SOS flow use karein."
                if is_hinglish else "आपातकालीन अनुरोध पहचाना। इस API ने SOS नहीं भेजा; Android ऐप में पुष्टि करके SOS शुरू करें।"
                if is_hindi else "I recognized an emergency request. This voice endpoint did not send an SOS alert; use the confirmed Android SOS flow."
            ),
        }
        return responses[intent]

    # ------------------------------------------------------------------
    # Language detection
    # ------------------------------------------------------------------

    @staticmethod
    def detect_language(text: str) -> str:
        """Heuristic language detection.

        Returns ``"hi"`` if Devanagari characters are dominant,
        ``"en"`` for pure ASCII, or ``"hinglish"`` for a mix.
        """
        devanagari_pattern = re.compile(r"[\u0900-\u097F]")
        devanagari_chars = devanagari_pattern.findall(text)
        ascii_alpha = re.findall(r"[a-zA-Z]", text)

        if not devanagari_chars and not ascii_alpha:
            return "hi"  # default

        total = len(devanagari_chars) + len(ascii_alpha)
        if total == 0:
            return "hi"

        ratio = len(devanagari_chars) / total

        if ratio > 0.6:
            return "hi"
        elif ratio < 0.1:
            return "en"
        else:
            return "hinglish"

    # ------------------------------------------------------------------
    # Intent classification
    # ------------------------------------------------------------------

    def classify_intent(self, text: str, language: str = "hi") -> tuple[str, float]:
        """Rule-based intent classification.

        Returns ``(intent, confidence)``.
        """
        text_lower = text.lower().strip()

        best_intent = "GENERAL"
        best_score = 0.0

        for intent, keywords in self.INTENT_KEYWORDS.items():
            for keyword in keywords:
                if keyword.lower() in text_lower:
                    # Longer keyword matches are weighted higher.
                    score = len(keyword) / max(len(text_lower), 1)
                    # Exact match bonus
                    if text_lower == keyword.lower():
                        score = 1.0
                    if score > best_score:
                        best_score = score
                        best_intent = intent

        # Minimum confidence floor
        confidence = max(best_score, 0.3) if best_intent != "GENERAL" else 0.2
        return best_intent, round(min(confidence, 1.0), 2)

    # ------------------------------------------------------------------
    # Entity extraction
    # ------------------------------------------------------------------

    def extract_entities(self, text: str, intent: str) -> dict:
        """Simple rule-based entity extraction."""
        entities: dict[str, Any] = {}
        text_lower = text.lower()

        # --- Name extraction (after action verbs) ---
        name_patterns = [
            r"(?:call|phone|ring|dial|कॉल|फ़ोन)\s+(?:karo\s+)?(.+?)(?:\s+ko|\s*$)",
            r"(?:message|msg|sms|मैसेज)\s+(?:bhejo\s+)?(.+?)(?:\s+ko|\s*$)",
            r"(?:send|भेजो)\s+(?:to\s+)?(.+?)(?:\s*$)",
        ]
        for pattern in name_patterns:
            match = re.search(pattern, text_lower, re.IGNORECASE)
            if match:
                name = match.group(1).strip()
                if name and len(name) < 50:
                    entities["name"] = name.title()
                    break

        if "name" not in entities and intent in {"MAKE_CALL", "SEND_MESSAGE"}:
            # Fallback: take the last significant word
            words = [w for w in text.split() if len(w) > 2]
            if words:
                entities["name"] = words[-1].title()

        # --- App name extraction ---
        if intent == "OPEN_APP":
            for alias, canonical in self.APP_ALIASES.items():
                if alias in text_lower:
                    entities["app"] = canonical
                    break
            if "app" not in entities:
                words = text.split()
                if words:
                    entities["app"] = words[-1].title()

        # --- Time / date extraction ---
        time_match = re.search(
            r"(\d{1,2})\s*(?::|\s*बजे|\s*baje)\s*(\d{0,2})\s*(am|pm|सुबह|शाम|रात)?",
            text_lower,
        )
        if time_match:
            entities["time"] = time_match.group(0).strip()

        date_keywords = {
            "aaj": "today", "kal": "tomorrow", "parso": "day_after_tomorrow",
            "today": "today", "tomorrow": "tomorrow",
            "आज": "today", "कल": "tomorrow", "परसो": "day_after_tomorrow",
        }
        for keyword, value in date_keywords.items():
            if keyword in text_lower:
                entities["date"] = value
                break

        # --- Medicine / reminder detail ---
        if intent == "SET_REMINDER":
            med_match = re.search(
                r"(?:dawai|medicine|दवाई|गोली)\s+(.+?)(?:\s+ka|\s+ki|\s*$)",
                text_lower,
            )
            if med_match:
                entities["medicine"] = med_match.group(1).strip()
            entities["detail"] = entities.get("medicine", entities.get("time", "scheduled"))

        return entities

    # ------------------------------------------------------------------
    # Response generation
    # ------------------------------------------------------------------

    def generate_response(
        self,
        intent: str,
        entities: dict,
        language: str = "hi",
    ) -> str:
        """Build a user-facing response string."""
        templates = self.HINDI_RESPONSES if language in ("hi", "hinglish") else self.ENGLISH_RESPONSES
        template = templates.get(intent, templates["GENERAL"])

        # Safe-format: replace known placeholders, ignore missing ones.
        try:
            return template.format(
                name=entities.get("name", ""),
                app=entities.get("app", ""),
                detail=entities.get("detail", ""),
            )
        except KeyError:
            return template

    # ------------------------------------------------------------------
    # LLM fallback
    # ------------------------------------------------------------------

    async def call_llm(self, prompt: str) -> Optional[str]:
        """Call an external LLM API if configured.

        Returns the response text, or ``None`` if the API is not set up or
        the request fails.
        """
        if not settings.LLM_API_URL or not settings.LLM_API_KEY:
            logger.debug("LLM API not configured – skipping.")
            return None

        try:
            async with httpx.AsyncClient(timeout=30.0) as client:
                response = await client.post(
                    settings.LLM_API_URL,
                    headers={
                        "Authorization": f"Bearer {settings.LLM_API_KEY}",
                        "Content-Type": "application/json",
                    },
                    json={
                        "model": settings.LLM_MODEL,
                        "messages": [{"role": "user", "content": prompt}],
                        "temperature": 0.7,
                        "max_tokens": 256,
                    },
                )
                response.raise_for_status()
                data = response.json()
                # OpenAI-compatible response shape
                return data.get("choices", [{}])[0].get("message", {}).get("content")
        except Exception as exc:
            logger.error("LLM API call failed: %s", exc)
            return None

    # ------------------------------------------------------------------
    # Helpers
    # ------------------------------------------------------------------

    @staticmethod
    def _build_action(intent: str, entities: dict) -> Optional[dict]:
        """Translate an intent + entities into an action payload the client
        can execute."""
        if intent == "MAKE_CALL":
            return {"type": "call", "target": entities.get("name", "")}
        if intent == "SEND_MESSAGE":
            return {"type": "message", "target": entities.get("name", "")}
        if intent == "SET_REMINDER":
            return {
                "type": "set_reminder",
                "detail": entities.get("detail", ""),
                "time": entities.get("time"),
                "date": entities.get("date"),
            }
        if intent == "EMERGENCY":
            return {"type": "sos"}
        if intent == "OPEN_APP":
            return {"type": "open_app", "app": entities.get("app", "")}
        return None


# Module-level singleton
ai_service = AIService()
