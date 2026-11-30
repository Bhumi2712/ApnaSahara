"""Voice & AI routes – text/voice processing, response generation, and WebSocket stream."""

from __future__ import annotations

import json
import logging
from typing import Any, Optional

from fastapi import APIRouter, WebSocket, WebSocketDisconnect
from pydantic import BaseModel

from models.schemas import VoiceProcessRequest, VoiceProcessResponse
from services.ai_service import ai_service

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/api/voice", tags=["Voice"])


class VoiceResponseRequest(BaseModel):
    """Payload for generating a conversational or confirmation response."""

    intent: str = "GENERAL"
    entities: dict[str, Any] = {}
    language: str = "hi"
    confirmed: Optional[bool] = None
    text: Optional[str] = None
    use_llm: bool = False


@router.post("/process", response_model=VoiceProcessResponse)
async def process_voice(payload: VoiceProcessRequest) -> VoiceProcessResponse:
    """Process a transcribed voice or text command through the AI pipeline."""
    result = await ai_service.process_voice_input(
        text=payload.text,
        language=payload.language,
        context=payload.context,
    )

    if result["intent"] == "GENERAL":
        llm_reply = await ai_service.call_llm(payload.text)
        if llm_reply:
            result["response_text"] = llm_reply

    return VoiceProcessResponse(**result)


@router.post("/response")
async def generate_voice_response(payload: VoiceResponseRequest) -> dict[str, Any]:
    """Generate a response for a given intent, confirmation state, or prompt."""
    intent = payload.intent
    entities = dict(payload.entities)
    language = payload.language

    if payload.text and intent == "GENERAL" and payload.confirmed is None:
        processed = await ai_service.process_voice_input(
            text=payload.text,
            language=language,
        )
        return {
            "intent": processed["intent"],
            "entities": processed["entities"],
            "response_text": processed["response_text"],
            "language": language,
            "action": processed["action"],
        }

    if payload.confirmed is True:
        effective_intent = intent if intent != "GENERAL" else "CONFIRM"
    elif payload.confirmed is False:
        effective_intent = "DENY"
    else:
        effective_intent = intent

    action_intent = effective_intent if isinstance(effective_intent, str) else str(effective_intent)
    proposal_response = ai_service.action_proposal_response(
        intent=action_intent,
        entities=entities,
        language=language,
        confirmed=payload.confirmed is True,
    )
    response_text = proposal_response or ai_service.generate_response(
        intent=effective_intent,
        entities=entities,
        language=language,
    )

    if payload.use_llm and payload.text and proposal_response is None:
        llm_reply = await ai_service.call_llm(payload.text)
        if llm_reply:
            response_text = llm_reply

    return {
        "intent": effective_intent,
        "entities": entities,
        "response_text": response_text,
        "language": language,
    }


@router.websocket("/stream")
async def voice_stream(websocket: WebSocket) -> None:
    """Bidirectional WebSocket stream for real-time voice transcript processing."""
    await websocket.accept()
    try:
        while True:
            raw_data = await websocket.receive_text()
            language = "hi"
            context: Optional[dict] = None
            text = raw_data

            try:
                parsed = json.loads(raw_data)
                if isinstance(parsed, dict):
                    text = parsed.get("text", "")
                    language = parsed.get("language", "hi")
                    context = parsed.get("context")
            except json.JSONDecodeError:
                pass

            if not text.strip():
                await websocket.send_json({"error": "Empty transcript"})
                continue

            result = await ai_service.process_voice_input(
                text=text,
                language=language,
                context=context,
            )
            await websocket.send_json(result)
    except WebSocketDisconnect:
        logger.info("Voice WebSocket client disconnected.")
