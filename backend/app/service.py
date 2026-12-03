from __future__ import annotations

from dataclasses import asdict
from datetime import datetime, timezone
from typing import Optional

from .ai_provider import AiProviderClient, AiProviderError, ConfigurableAiProvider
from .billing import (
    GooglePlayDeveloperVerifier,
    PlayPurchaseInvalidError,
    PlayPurchaseVerifier,
    PlayVerificationNotConfiguredError,
)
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
        purchase_verifier: Optional[PlayPurchaseVerifier] = None,
    ) -> None:
        self.settings = settings
        self.store = store
        self.ai_client = ai_client or ConfigurableAiProvider(settings)
        self.purchase_verifier = purchase_verifier or GooglePlayDeveloperVerifier(settings)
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
            "play_billing_configured": bool(self.settings.play_service_account_json),
        }

    def get_profile(self, auth_header: Optional[str]) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        return asdict(self.store.get_profile(uid))

    def update_profile(
        self,
        auth_header: Optional[str],
        display_name: Optional[str] = None,
        preferred_language: Optional[str] = None,
        persona_note: Optional[str] = None,
    ) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        updated = self.store.upsert_profile(
            user_id=uid,
            display_name=display_name,
            preferred_language=preferred_language,
            persona_note=persona_note,
        )
        return asdict(updated)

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

    def verify_purchase(
        self,
        auth_header: Optional[str],
        product_id: str,
        purchase_token: str,
        today_iso: Optional[str] = None,
    ) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        clean_product = product_id.strip()
        clean_token = purchase_token.strip()
        if not clean_product or not clean_token:
            raise ServiceHttpError(400, "product_id and purchase_token are required.")
        if clean_product != self.settings.play_pro_product_id:
            raise ServiceHttpError(400, f"Unsupported subscription product: {clean_product}")

        try:
            verified = self.purchase_verifier.verify_subscription(
                package_name=self.settings.play_package_name,
                product_id=clean_product,
                purchase_token=clean_token,
            )
        except PlayVerificationNotConfiguredError as exc:
            raise ServiceHttpError(503, str(exc)) from exc
        except PlayPurchaseInvalidError as exc:
            raise ServiceHttpError(400, str(exc)) from exc
        except Exception as exc:
            raise ServiceHttpError(502, f"Play verification error: {exc}") from exc

        try:
            self.store.record_verified_purchase(
                user_id=uid,
                purchase_token=clean_token,
                product_id=verified.product_id,
                package_name=self.settings.play_package_name,
                order_id=verified.order_id,
                purchase_state=verified.purchase_state,
                expiry_time_ms=verified.expiry_time_ms,
                active=verified.active,
            )
        except PermissionError as exc:
            raise ServiceHttpError(403, str(exc)) from exc

        date_str = today_iso or datetime.now(timezone.utc).strftime("%Y-%m-%d")
        ent = self.store.get_entitlement(
            user_id=uid,
            usage_date=date_str,
            free_limit=self.settings.free_daily_quota,
            pro_limit=self.settings.pro_daily_quota,
        )
        return {
            "verified": verified.active,
            "purchase_state": verified.purchase_state,
            "expiry_time_ms": verified.expiry_time_ms,
            "entitlements": asdict(ent),
        }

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
        client_updated_at_ms: Optional[int] = None,
    ) -> dict:
        uid = self.authenticate_and_limit(auth_header)
        if not title.strip() and not content.strip():
            raise ServiceHttpError(400, "Memory title or content is required.")
        try:
            record, conflict_resolution = self.store.upsert_memory(
                user_id=uid,
                category=category,
                title=title,
                content=content,
                pinned=pinned,
                sensitive=sensitive,
                memory_id=memory_id,
                client_updated_at_ms=client_updated_at_ms,
            )
        except PermissionError as exc:
            raise ServiceHttpError(403, str(exc)) from exc
        payload = asdict(record)
        payload["conflict_resolution"] = conflict_resolution
        return payload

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
