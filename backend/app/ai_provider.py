from __future__ import annotations

import json
import urllib.error
import urllib.request
from typing import Protocol

from .config import BackendSettings
from .database import MemoryRecord


class AiProviderError(Exception):
    """Raised when an upstream LLM provider is unconfigured or fails."""


class AiProviderClient(Protocol):
    def generate(
        self,
        prompt: str,
        language: str,
        memories: list[MemoryRecord],
    ) -> str: ...


def build_system_instruction(language: str, memories: list[MemoryRecord]) -> str:
    lang_line = (
        "Respond naturally in Hindi (Devanagari) with clear structure."
        if language == "hi"
        else "Respond clearly in English with concise, actionable structure."
    )
    mem_lines = [
        f"- [{m.category}] {m.title}: {m.content}"
        for m in memories[:8]
    ]
    mem_block = "\n".join(mem_lines) if mem_lines else "None saved."
    return (
        "You are OMNIX, a privacy-first bilingual Personal AI Phone Assistant.\n"
        f"{lang_line}\n"
        "Approved personal memories for context (do not echo back unnecessarily):\n"
        f"{mem_block}"
    )


class ConfigurableAiProvider:
    """Server-side LLM gateway supporting Gemini REST or OpenAI-compatible endpoints via env vars."""

    def __init__(self, settings: BackendSettings) -> None:
        self._settings = settings

    def generate(
        self,
        prompt: str,
        language: str,
        memories: list[MemoryRecord],
    ) -> str:
        if not self._settings.ai_api_key:
            raise AiProviderError(
                "Server AI provider API key is not configured (set OMNIX_AI_API_KEY in backend environment)."
            )

        system_text = build_system_instruction(language, memories)
        if self._settings.ai_provider == "openai":
            return self._call_openai_compatible(system_text, prompt)
        return self._call_gemini_rest(system_text, prompt)

    def _call_gemini_rest(self, system_text: str, prompt: str) -> str:
        url = (
            f"https://generativelanguage.googleapis.com/v1beta/models/"
            f"{self._settings.ai_model}:generateContent"
        )
        payload = {
            "system_instruction": {"parts": [{"text": system_text}]},
            "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        }
        req = urllib.request.Request(
            url,
            data=json.dumps(payload).encode("utf-8"),
            headers={
                "Content-Type": "application/json",
                "x-goog-api-key": self._settings.ai_api_key,
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=25) as resp:
                body = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            raise AiProviderError(f"Upstream Gemini API returned HTTP {exc.code}") from exc
        except Exception as exc:
            raise AiProviderError(f"Upstream Gemini API failed: {exc}") from exc

        candidates = body.get("candidates") or []
        if not candidates:
            raise AiProviderError("Upstream AI provider returned no candidates")
        parts = candidates[0].get("content", {}).get("parts") or []
        text = "".join(p.get("text", "") for p in parts).strip()
        if not text:
            raise AiProviderError("Upstream AI provider returned empty content")
        return text

    def _call_openai_compatible(self, system_text: str, prompt: str) -> str:
        url = "https://api.openai.com/v1/chat/completions"
        payload = {
            "model": self._settings.ai_model,
            "messages": [
                {"role": "system", "content": system_text},
                {"role": "user", "content": prompt},
            ],
        }
        req = urllib.request.Request(
            url,
            data=json.dumps(payload).encode("utf-8"),
            headers={
                "Content-Type": "application/json",
                "Authorization": f"Bearer {self._settings.ai_api_key}",
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=25) as resp:
                body = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            raise AiProviderError(f"Upstream provider returned HTTP {exc.code}") from exc
        except Exception as exc:
            raise AiProviderError(f"Upstream provider failed: {exc}") from exc

        choices = body.get("choices") or []
        if not choices:
            raise AiProviderError("Upstream provider returned empty choices")
        text = choices[0].get("message", {}).get("content", "").strip()
        if not text:
            raise AiProviderError("Upstream provider returned empty message")
        return text
