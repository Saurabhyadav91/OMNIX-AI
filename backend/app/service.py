from __future__ import annotations

from dataclasses import asdict
from datetime import datetime, timezone
from typing import Optional

from .ai_provider import AiProviderClient, AiProviderError, ConfigurableAiProvider
from .config import BackendSettings
from .database import OmnixDatabaseStore
from .security import (
    AuthVerificationError,
    SlidingWindowRateLimiter,
    sanitize_prompt_input,
    verify_bearer_token,
)


class ServiceHttpError(Exception):
    def __init__(self, status_code: int, detail: str) -> None:
        super().__init__(detail)
        self.status_code = status_code
        self.detail = detail


class OmnixBackendService:
    """Framework-agnostic core service backing FastAPI routes and unit tests."""

    def __init__(
        self,
        settings: BackendSettings,
        store: OmnixDatabaseStore,
        ai_client: Optional[AiProviderClient] = None,
    ) -> None:
        self.settings = settings
        self.store = store
        self.ai_client = ai_client or ConfigurableAiProvider(settings)
        self.rate_limiter = SlidingWindowRateLimiter(settings.rate_limit_per_min)

    def authenticate_and_limit(self, auth_header: Optional[str]) -> str:
        try:
            uid = verify_bearer_token(auth_header, self.settings)
        except AuthVerificationError as exc:
            raise ServiceHttpError(401, str(exc)) from exc
        if not self.rate_limiter.allow(uid):
            raise ServiceHttpError(429, "Rate limit exceeded. Please wait before retrying.")
        return uid

    def health(self) -> dict:
        return {
            "status": "ok",
            "service": "omnix-backend",
            "ai_provider": self.settings.ai_provider,
            "ai_model": self.settings.ai_model,
            "provider_configured": bool(self.settings.ai_api_key),
        }

    def get_entitlements(self, auth_header: Optional[str], today_iso: Optional[str] = None) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        date_str = today_iso or datetime.now(timezone.utc).strftime("%Y-%m-%d")
        ent = self.store.get_entitlement(
            user_id=uid,
            usage_date=date_str,
            free_limit=self.settings.free_daily_quota,
            pro_limit=self.settings.pro_daily_quota,
        )
        return asdict(ent)

    def list_memories(self, auth_header: Optional[str]) -> list[dict]:
        uid = self.authenticate_and_limit(auth_header)
        return [asdict(m) for m in self.store.list_memories(uid)]

    def upsert_memory(
        self,
        auth_header: Optional[str],
        category: str,
        title: str,
        content: str,
        pinned: bool = False,
        sensitive: bool = False,
        memory_id: Optional[str] = None,
    ) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        if not title.strip() and not content.strip():
            raise ServiceHttpError(400, "Memory title or content is required.")
        try:
            record = self.store.upsert_memory(
                user_id=uid,
                category=category,
                title=title,
                content=content,
                pinned=pinned,
                sensitive=sensitive,
                memory_id=memory_id,
            )
        except PermissionError as exc:
            raise ServiceHttpError(403, str(exc)) from exc
        return asdict(record)

    def delete_memory(self, auth_header: Optional[str], memory_id: str) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        deleted = self.store.delete_memory(uid, memory_id)
        if not deleted:
            raise ServiceHttpError(404, "Memory record not found")
        return {"deleted": True, "id": memory_id}

    def chat(
        self,
        auth_header: Optional[str],
        prompt: str,
        language: str = "en",
        include_memories: bool = True,
        today_iso: Optional[str] = None,
    ) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        try:
            clean_prompt = sanitize_prompt_input(prompt)
        except ValueError as exc:
            raise ServiceHttpError(400, str(exc)) from exc

        date_str = today_iso or datetime.now(timezone.utc).strftime("%Y-%m-%d")
        allowed, ent = self.store.consume_quota_if_available(
            user_id=uid,
            usage_date=date_str,
            free_limit=self.settings.free_daily_quota,
            pro_limit=self.settings.pro_daily_quota,
        )
        if not allowed:
            raise ServiceHttpError(429, f"Daily quota reached ({ent.daily_limit} requests).")

        memories = self.store.list_memories(uid) if include_memories else []
        safe_lang = "hi" if language == "hi" else "en"
        try:
            reply = self.ai_client.generate(clean_prompt, safe_lang, memories)
        except AiProviderError as exc:
            raise ServiceHttpError(503, str(exc)) from exc

        return {
            "reply": reply,
            "model": self.settings.ai_model,
            "provider": self.settings.ai_provider,
            "entitlements": asdict(ent),
        }
