from __future__ import annotations

import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

from app.config import BackendSettings
from app.database import MemoryRecord, OmnixDatabaseStore
from app.security import mint_dev_token
from app.service import OmnixBackendService, ServiceHttpError


class FakeAiProvider:
    def __init__(self) -> None:
        self.calls: list[tuple[str, str, int]] = []

    def generate(self, prompt: str, language: str, memories: list[MemoryRecord]) -> str:
        self.calls.append((prompt, language, len(memories)))
        return f"[{language}] Echo with {len(memories)} memories: {prompt}"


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
            ai_model="gemini-3.8-flash",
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

        with self.assertRaises(ServiceHttpError) as ctx:
            self.service.list_memories(None)
        self.assertEqual(ctx.exception.status_code, 401)

        with self.assertRaises(ServiceHttpError) as bad_ctx:
            self.service.list_memories("Bearer invalid.token.sig")
        self.assertEqual(bad_ctx.exception.status_code, 401)

    def test_memory_crud_and_cross_user_isolation(self) -> None:
        saved = self.service.upsert_memory(
            self.alice_header,
            category="PREFERENCE",
            title="Formatting",
            content="Always reply in concise bullets.",
            pinned=True,
        )
        mem_id = saved["id"]

        alice_list = self.service.list_memories(self.alice_header)
        self.assertEqual(len(alice_list), 1)
        self.assertEqual(alice_list[0]["title"], "Formatting")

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

        # Upgrade Alice to Pro and verify expanded quota works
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
