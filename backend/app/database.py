from __future__ import annotations

import sqlite3
import threading
import time
import uuid
from dataclasses import dataclass
from typing import Optional


@dataclass(frozen=True)
class UserProfileRecord:
    user_id: str
    display_name: str
    tier: str
    preferred_language: str
    persona_note: str
    created_at_ms: int
    updated_at_ms: int


@dataclass(frozen=True)
class MemoryRecord:
    id: str
    user_id: str
    category: str
    title: str
    content: str
    pinned: bool
    sensitive: bool
    created_at_ms: int
    updated_at_ms: int


@dataclass(frozen=True)
class EntitlementStatus:
    user_id: str
    tier: str
    daily_limit: int
    used_today: int
    remaining_today: int
    usage_date: str


class OmnixDatabaseStore:
    """Thread-safe SQLite store for OMNIX user profiles, billing receipts, memories, and daily quota."""

    def __init__(self, db_path: str) -> None:
        self._db_path = db_path
        self._lock = threading.RLock()
        self._conn = sqlite3.connect(db_path, check_same_thread=False)
        self._conn.row_factory = sqlite3.Row
        self._init_schema()

    def _init_schema(self) -> None:
        with self._lock, self._conn:
            self._conn.executescript(
                """
                PRAGMA journal_mode = WAL;
                PRAGMA foreign_keys = ON;

                CREATE TABLE IF NOT EXISTS users (
                    user_id TEXT PRIMARY KEY,
                    display_name TEXT NOT NULL DEFAULT 'OMNIX User',
                    tier TEXT NOT NULL DEFAULT 'free',
                    preferred_language TEXT NOT NULL DEFAULT 'en',
                    persona_note TEXT NOT NULL DEFAULT '',
                    created_at_ms INTEGER NOT NULL,
                    updated_at_ms INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS memories (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    content TEXT NOT NULL,
                    pinned INTEGER NOT NULL DEFAULT 0,
                    sensitive INTEGER NOT NULL DEFAULT 0,
                    created_at_ms INTEGER NOT NULL,
                    updated_at_ms INTEGER NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
                );

                CREATE INDEX IF NOT EXISTS idx_memories_user_updated
                    ON memories (user_id, pinned DESC, updated_at_ms DESC);

                CREATE TABLE IF NOT EXISTS daily_usage (
                    user_id TEXT NOT NULL,
                    usage_date TEXT NOT NULL,
                    request_count INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (user_id, usage_date)
                );

                CREATE TABLE IF NOT EXISTS billing_purchases (
                    purchase_token TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    product_id TEXT NOT NULL,
                    package_name TEXT NOT NULL,
                    order_id TEXT NOT NULL DEFAULT '',
                    purchase_state TEXT NOT NULL,
                    expiry_time_ms INTEGER NOT NULL DEFAULT 0,
                    created_at_ms INTEGER NOT NULL,
                    updated_at_ms INTEGER NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
                );
                """
            )
            cols = {r["name"] for r in self._conn.execute("PRAGMA table_info(users)").fetchall()}
            if "display_name" not in cols:
                self._conn.execute("ALTER TABLE users ADD COLUMN display_name TEXT NOT NULL DEFAULT 'OMNIX User'")
            if "persona_note" not in cols:
                self._conn.execute("ALTER TABLE users ADD COLUMN persona_note TEXT NOT NULL DEFAULT ''")

    def ensure_user(self, user_id: str, preferred_language: str = "en") -> None:
        now = int(time.time() * 1000)
        lang = "hi" if preferred_language == "hi" else "en"
        with self._lock, self._conn:
            self._conn.execute(
                """
                INSERT INTO users (user_id, display_name, tier, preferred_language, persona_note, created_at_ms, updated_at_ms)
                VALUES (?, 'OMNIX User', 'free', ?, '', ?, ?)
                ON CONFLICT(user_id) DO NOTHING
                """,
                (user_id, lang, now, now),
            )

    def get_profile(self, user_id: str) -> UserProfileRecord:
        self.ensure_user(user_id)
        with self._lock:
            row = self._conn.execute(
                """
                SELECT user_id, display_name, tier, preferred_language, persona_note, created_at_ms, updated_at_ms
                FROM users WHERE user_id = ?
                """,
                (user_id,),
            ).fetchone()
            return UserProfileRecord(
                user_id=row["user_id"],
                display_name=row["display_name"],
                tier=row["tier"],
                preferred_language=row["preferred_language"],
                persona_note=row["persona_note"],
                created_at_ms=int(row["created_at_ms"]),
                updated_at_ms=int(row["updated_at_ms"]),
            )

    def upsert_profile(
        self,
        user_id: str,
        display_name: Optional[str] = None,
        preferred_language: Optional[str] = None,
        persona_note: Optional[str] = None,
    ) -> UserProfileRecord:
        current = self.get_profile(user_id)
        now = int(time.time() * 1000)
        safe_name = (
            display_name.strip()[:80]
            if display_name is not None and display_name.strip()
            else current.display_name
        )
        safe_lang = (
            ("hi" if preferred_language == "hi" else "en")
            if preferred_language is not None
            else current.preferred_language
        )
        safe_persona = (
            persona_note.strip()[:240]
            if persona_note is not None
            else current.persona_note
        )
        with self._lock, self._conn:
            self._conn.execute(
                """
                UPDATE users
                SET display_name = ?, preferred_language = ?, persona_note = ?, updated_at_ms = ?
                WHERE user_id = ?
                """,
                (safe_name, safe_lang, safe_persona, now, user_id),
            )
        return self.get_profile(user_id)

    def set_user_tier(self, user_id: str, tier: str) -> None:
        self.ensure_user(user_id)
        normalized = "pro" if tier.lower() == "pro" else "free"
        now = int(time.time() * 1000)
        with self._lock, self._conn:
            self._conn.execute(
                "UPDATE users SET tier = ?, updated_at_ms = ? WHERE user_id = ?",
                (normalized, now, user_id),
            )

    def record_verified_purchase(
        self,
        user_id: str,
        purchase_token: str,
        product_id: str,
        package_name: str,
        order_id: str,
        purchase_state: str,
        expiry_time_ms: int,
        active: bool,
    ) -> None:
        self.ensure_user(user_id)
        now = int(time.time() * 1000)
        with self._lock, self._conn:
            existing = self._conn.execute(
                "SELECT user_id, created_at_ms FROM billing_purchases WHERE purchase_token = ?",
                (purchase_token,),
            ).fetchone()
            if existing and existing["user_id"] != user_id:
                raise PermissionError("Purchase token is already linked to a different user account.")
            created = int(existing["created_at_ms"]) if existing else now
            self._conn.execute(
                """
                INSERT INTO billing_purchases (
                    purchase_token, user_id, product_id, package_name, order_id, purchase_state,
                    expiry_time_ms, created_at_ms, updated_at_ms
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(purchase_token) DO UPDATE SET
                    order_id = excluded.order_id,
                    purchase_state = excluded.purchase_state,
                    expiry_time_ms = excluded.expiry_time_ms,
                    updated_at_ms = excluded.updated_at_ms
                """,
                (
                    purchase_token,
                    user_id,
                    product_id,
                    package_name,
                    order_id,
                    purchase_state,
                    expiry_time_ms,
                    created,
                    now,
                ),
            )
            tier = "pro" if active else "free"
            self._conn.execute(
                "UPDATE users SET tier = ?, updated_at_ms = ? WHERE user_id = ?",
                (tier, now, user_id),
            )

    def get_entitlement(
        self, user_id: str, usage_date: str, free_limit: int, pro_limit: int
    ) -> EntitlementStatus:
        self.ensure_user(user_id)
        with self._lock:
            user_row = self._conn.execute(
                "SELECT tier FROM users WHERE user_id = ?", (user_id,)
            ).fetchone()
            tier = user_row["tier"] if user_row else "free"
            limit = pro_limit if tier == "pro" else free_limit
            usage_row = self._conn.execute(
                "SELECT request_count FROM daily_usage WHERE user_id = ? AND usage_date = ?",
                (user_id, usage_date),
            ).fetchone()
            used = int(usage_row["request_count"]) if usage_row else 0
            return EntitlementStatus(
                user_id=user_id,
                tier=tier,
                daily_limit=limit,
                used_today=used,
                remaining_today=max(0, limit - used),
                usage_date=usage_date,
            )

    def consume_quota_if_available(
        self, user_id: str, usage_date: str, free_limit: int, pro_limit: int
    ) -> tuple[bool, EntitlementStatus]:
        with self._lock:
            status = self.get_entitlement(user_id, usage_date, free_limit, pro_limit)
            if status.used_today >= status.daily_limit:
                return False, status
            with self._conn:
                self._conn.execute(
                    """
                    INSERT INTO daily_usage (user_id, usage_date, request_count)
                    VALUES (?, ?, 1)
                    ON CONFLICT(user_id, usage_date)
                    DO UPDATE SET request_count = request_count + 1
                    """,
                    (user_id, usage_date),
                )
            updated = self.get_entitlement(user_id, usage_date, free_limit, pro_limit)
            return True, updated

    def list_memories(self, user_id: str) -> list[MemoryRecord]:
        with self._lock:
            rows = self._conn.execute(
                """
                SELECT id, user_id, category, title, content, pinned, sensitive, created_at_ms, updated_at_ms
                FROM memories
                WHERE user_id = ?
                ORDER BY pinned DESC, updated_at_ms DESC
                """,
                (user_id,),
            ).fetchall()
            return [
                MemoryRecord(
                    id=r["id"],
                    user_id=r["user_id"],
                    category=r["category"],
                    title=r["title"],
                    content=r["content"],
                    pinned=bool(r["pinned"]),
                    sensitive=bool(r["sensitive"]),
                    created_at_ms=int(r["created_at_ms"]),
                    updated_at_ms=int(r["updated_at_ms"]),
                )
                for r in rows
            ]

    def upsert_memory(
        self,
        user_id: str,
        category: str,
        title: str,
        content: str,
        pinned: bool = False,
        sensitive: bool = False,
        memory_id: Optional[str] = None,
        client_updated_at_ms: Optional[int] = None,
    ) -> tuple[MemoryRecord, str]:
        self.ensure_user(user_id)
        now = int(time.time() * 1000)
        valid_categories = {"PREFERENCE", "PERSONAL", "INSTRUCTION", "CONTEXT"}
        safe_category = category if category in valid_categories else "CONTEXT"
        safe_title = title.strip()[:120] or "Memory"
        safe_content = content.strip()[:2000]
        rec_id = memory_id or f"mem_{uuid.uuid4().hex[:16]}"
        with self._lock, self._conn:
            existing = self._conn.execute(
                """
                SELECT id, user_id, category, title, content, pinned, sensitive, created_at_ms, updated_at_ms
                FROM memories WHERE id = ?
                """,
                (rec_id,),
            ).fetchone()
            if existing and existing["user_id"] != user_id:
                raise PermissionError("Cannot modify another user's memory record")
            if (
                existing is not None
                and client_updated_at_ms is not None
                and int(existing["updated_at_ms"]) > client_updated_at_ms
            ):
                return (
                    MemoryRecord(
                        id=existing["id"],
                        user_id=existing["user_id"],
                        category=existing["category"],
                        title=existing["title"],
                        content=existing["content"],
                        pinned=bool(existing["pinned"]),
                        sensitive=bool(existing["sensitive"]),
                        created_at_ms=int(existing["created_at_ms"]),
                        updated_at_ms=int(existing["updated_at_ms"]),
                    ),
                    "server_newer",
                )

            created_at = int(existing["created_at_ms"]) if existing else now
            effective_updated = max(now, client_updated_at_ms) if client_updated_at_ms else now
            self._conn.execute(
                """
                INSERT INTO memories (id, user_id, category, title, content, pinned, sensitive, created_at_ms, updated_at_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    category = excluded.category,
                    title = excluded.title,
                    content = excluded.content,
                    pinned = excluded.pinned,
                    sensitive = excluded.sensitive,
                    updated_at_ms = excluded.updated_at_ms
                """,
                (
                    rec_id,
                    user_id,
                    safe_category,
                    safe_title,
                    safe_content,
                    1 if pinned else 0,
                    1 if sensitive else 0,
                    created_at,
                    effective_updated,
                ),
            )
            return (
                MemoryRecord(
                    id=rec_id,
                    user_id=user_id,
                    category=safe_category,
                    title=safe_title,
                    content=safe_content,
                    pinned=pinned,
                    sensitive=sensitive,
                    created_at_ms=created_at,
                    updated_at_ms=effective_updated,
                ),
                "applied",
            )

    def delete_memory(self, user_id: str, memory_id: str) -> bool:
        with self._lock, self._conn:
            cur = self._conn.execute(
                "DELETE FROM memories WHERE id = ? AND user_id = ?", (memory_id, user_id)
            )
            return cur.rowcount > 0

    def delete_user_all(self, user_id: str) -> None:
        with self._lock, self._conn:
            self._conn.execute("DELETE FROM memories WHERE user_id = ?", (user_id,))
            self._conn.execute("DELETE FROM daily_usage WHERE user_id = ?", (user_id,))
            self._conn.execute("DELETE FROM billing_purchases WHERE user_id = ?", (user_id,))
            self._conn.execute("DELETE FROM users WHERE user_id = ?", (user_id,))

    def close(self) -> None:
        with self._lock:
            self._conn.close()
