from __future__ import annotations

import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

from app.billing import PlayVerificationResult
from app.config import BackendSettings
from app.database import MemoryRecord, OmnixDatabaseStore
from app.security import AuthVerificationError, mint_dev_token, verify_bearer_token
from app.service import OmnixBackendService, ServiceHttpError


class FakeAiProvider:
    def __init__(self) -> None:
        self.calls: list[tuple[str, str, int]] = []

    def generate(self, prompt: str, language: str, memories: list[MemoryRecord]) -> str:
        self.calls.append((prompt, language, len(memories)))
        return f"[{language}] Echo with {len(memories)} memories: {prompt}"


class FakePlayVerifier:
    def verify_subscription(self, package_name: str, product_id: str, purchase_token: str) -> PlayVerificationResult:
        return PlayVerificationResult(
            product_id=product_id,
            order_id="GPA.1234-5678-9012",
            active=True,
            purchase_state="SUBSCRIPTION_STATE_ACTIVE",
            expiry_time_ms=1900000000000,
        )


class OmnixBackendTestSuite(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.NamedTemporaryFile(suffix=".db", delete=False)
        self._tmp.close()
        self.secret = "test_only_ephemeral_hmac_secret"
        self.settings = BackendSettings(
            env="test",
            db_path=self._tmp.name,
            cors_origins=("https://example.com",),
            firebase_project_id="demo-omnix",
            dev_bearer_secret=self.secret,
            ai_provider="gemini",
            ai_api_key="configured-in-test",
            ai_model="gemini-4-hydrogen",
            rate_limit_per_min=20,
            free_daily_quota=2,
            pro_daily_quota=10,
        )
        self.store = OmnixDatabaseStore(self._tmp.name)
        self.fake_ai = FakeAiProvider()
        self.service = OmnixBackendService(
            settings=self.settings,
            store=self.store,
            ai_client=self.fake_ai,
        )
        self.alice_header = f"Bearer {mint_dev_token('alice_uid', self.secret)}"
        self.bob_header = f"Bearer {mint_dev_token('bob_uid', self.secret)}"

    def tearDown(self) -> None:
        self.store.close()
        if os.path.exists(self._tmp.name):
            os.remove(self._tmp.name)

    def test_health_and_unauthenticated_rejection(self) -> None:
        health = self.service.health()
        self.assertEqual(health["status"], "ok")
        self.assertTrue(health["provider_configured"])
        self.assertFalse(health["play_billing_configured"])

        with self.assertRaises(ServiceHttpError) as ctx:
            self.service.list_memories(None)
        self.assertEqual(ctx.exception.status_code, 401)

        with self.assertRaises(ServiceHttpError) as bad_ctx:
            self.service.list_memories("Bearer invalid.token.sig")
        self.assertEqual(bad_ctx.exception.status_code, 401)

    def test_production_env_rejects_dev_hmac_secret(self) -> None:
        prod_settings = BackendSettings(
            env="production",
            db_path=self._tmp.name,
            cors_origins=("https://example.com",),
            firebase_project_id="demo-omnix",
            dev_bearer_secret=self.secret,
            ai_provider="gemini",
            ai_api_key="",
            ai_model="gemini-4-hydrogen",
            rate_limit_per_min=20,
            free_daily_quota=30,
            pro_daily_quota=500,
        )
        with self.assertRaises(AuthVerificationError):
            verify_bearer_token(self.alice_header, prod_settings)

    def test_profile_crud_isolation(self) -> None:
        initial = self.service.get_profile(self.alice_header)
        self.assertEqual(initial["user_id"], "alice_uid")
        self.assertEqual(initial["tier"], "free")

        updated = self.service.update_profile(
            self.alice_header,
            display_name="Saurabh",
            preferred_language="hi",
            persona_note="Keep replies direct in Hindi",
        )
        self.assertEqual(updated["display_name"], "Saurabh")
        self.assertEqual(updated["preferred_language"], "hi")
        self.assertEqual(updated["persona_note"], "Keep replies direct in Hindi")

        bob_profile = self.service.get_profile(self.bob_header)
        self.assertEqual(bob_profile["user_id"], "bob_uid")
        self.assertEqual(bob_profile["persona_note"], "")

    def test_memory_crud_conflict_lww_and_cross_user_isolation(self) -> None:
        saved = self.service.upsert_memory(
            self.alice_header,
            category="PREFERENCE",
            title="Formatting",
            content="Always reply in concise bullets.",
            pinned=True,
        )
        mem_id = saved["id"]
        newer_ts = saved["updated_at_ms"]

        # Stale client timestamp should NOT clobber newer server record
        stale_attempt = self.service.upsert_memory(
            self.alice_header,
            category="PREFERENCE",
            title="Old overwrite",
            content="Old text",
            memory_id=mem_id,
            client_updated_at_ms=newer_ts - 5000,
        )
        self.assertEqual(stale_attempt["conflict_resolution"], "server_newer")
        self.assertEqual(stale_attempt["title"], "Formatting")

        # Bob cannot see or overwrite or delete Alice's memory
        self.assertEqual(len(self.service.list_memories(self.bob_header)), 0)
        with self.assertRaises(ServiceHttpError) as overwrite_ctx:
            self.service.upsert_memory(
                self.bob_header,
                category="CONTEXT",
                title="Hijack",
                content="Nope",
                memory_id=mem_id,
            )
        self.assertEqual(overwrite_ctx.exception.status_code, 403)

        with self.assertRaises(ServiceHttpError) as del_ctx:
            self.service.delete_memory(self.bob_header, mem_id)
        self.assertEqual(del_ctx.exception.status_code, 404)

        self.assertTrue(self.service.delete_memory(self.alice_header, mem_id)["deleted"])
        self.assertEqual(len(self.service.list_memories(self.alice_header)), 0)

    def test_play_billing_fails_closed_when_unconfigured_and_upgrades_when_verified(self) -> None:
        # Without Play Developer service account JSON configured, endpoint MUST fail closed with 503
        with self.assertRaises(ServiceHttpError) as unconfigured_ctx:
            self.service.verify_purchase(
                self.alice_header,
                product_id="omnix_pro_monthly",
                purchase_token="tok_unverified_1",
            )
        self.assertEqual(unconfigured_ctx.exception.status_code, 503)
        self.assertEqual(self.service.get_entitlements(self.alice_header)["tier"], "free")

        # With configured Play verifier confirming active subscription, upgrade succeeds
        verified_service = OmnixBackendService(
            settings=self.settings,
            store=self.store,
            ai_client=self.fake_ai,
            purchase_verifier=FakePlayVerifier(),
        )
        result = verified_service.verify_purchase(
            self.alice_header,
            product_id="omnix_pro_monthly",
            purchase_token="tok_valid_alice",
            today_iso="2026-12-03",
        )
        self.assertTrue(result["verified"])
        self.assertEqual(result["entitlements"]["tier"], "pro")
        self.assertEqual(result["entitlements"]["daily_limit"], 10)

        # Replay of Alice's purchase token by Bob must be blocked with 403
        with self.assertRaises(ServiceHttpError) as replay_ctx:
            verified_service.verify_purchase(
                self.bob_header,
                product_id="omnix_pro_monthly",
                purchase_token="tok_valid_alice",
            )
        self.assertEqual(replay_ctx.exception.status_code, 403)

    def test_chat_injects_memories_and_enforces_daily_quota(self) -> None:
        self.service.upsert_memory(
            self.alice_header,
            category="PERSONAL",
            title="City",
            content="User lives in Bengaluru",
        )
        res1 = self.service.chat(self.alice_header, "Plan my evening", language="en", today_iso="2026-12-02")
        self.assertIn("1 memories", res1["reply"])
        self.assertEqual(res1["entitlements"]["remaining_today"], 1)

        res2 = self.service.chat(self.alice_header, "हिंदी में बताओ", language="hi", today_iso="2026-12-02")
        self.assertTrue(res2["reply"].startswith("[hi]"))
        self.assertEqual(res2["entitlements"]["remaining_today"], 0)

        with self.assertRaises(ServiceHttpError) as quota_ctx:
            self.service.chat(self.alice_header, "Third call", language="en", today_iso="2026-12-02")
        self.assertEqual(quota_ctx.exception.status_code, 429)

        self.store.set_user_tier("alice_uid", "pro")
        res3 = self.service.chat(self.alice_header, "Pro call", language="en", today_iso="2026-12-02")
        self.assertEqual(res3["entitlements"]["tier"], "pro")
        self.assertEqual(res3["entitlements"]["daily_limit"], 10)

    def test_blank_prompt_rejected(self) -> None:
        with self.assertRaises(ServiceHttpError) as ctx:
            self.service.chat(self.alice_header, "   ")
        self.assertEqual(ctx.exception.status_code, 400)


if __name__ == "__main__":
    unittest.main()
