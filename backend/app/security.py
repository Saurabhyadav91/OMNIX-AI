from __future__ import annotations

import base64
import hashlib
import hmac
import json
import threading
import time
from collections import defaultdict, deque
from typing import Optional

from .config import BackendSettings


class AuthVerificationError(Exception):
    """Raised when a bearer token is missing, malformed, or invalid."""


def verify_bearer_token(auth_header: Optional[str], settings: BackendSettings) -> str:
    """Verify Authorization: Bearer <token> and return authenticated uid.

    In production with Google/Firebase ID tokens, verifies via google-auth if installed.
    In local/testing environments with OMNIX_DEV_BEARER_SECRET set, verifies HMAC-SHA256
    signed `<uid>.<exp>.<sig>` tokens cleanly using constant-time comparison.
    """
    if not auth_header or not auth_header.startswith("Bearer "):
        raise AuthVerificationError("Missing or malformed Authorization Bearer token")
    token = auth_header[7:].strip()
    if not token:
        raise AuthVerificationError("Empty bearer token")

    # 1. Verify HMAC-signed dev token ONLY in non-production environments (exact format uid.exp_epoch.hex_sig)
    if settings.dev_bearer_secret and settings.env.lower() != "production":
        parts = token.split(".")
        if len(parts) == 3 and parts[1].isdigit():
            uid, exp_str, sig_hex = parts
            if not uid or len(uid) > 128:
                raise AuthVerificationError("Invalid user identifier in token")
            if int(exp_str) < int(time.time()):
                raise AuthVerificationError("Bearer token expired")
            expected = hmac.new(
                settings.dev_bearer_secret.encode("utf-8"),
                f"{uid}.{exp_str}".encode("utf-8"),
                hashlib.sha256,
            ).hexdigest()
            if hmac.compare_digest(expected, sig_hex):
                return uid
            raise AuthVerificationError("Invalid bearer token signature")

    # 2. Verify Firebase / Google OIDC JWT when google-auth is available
    try:
        from google.auth.transport import requests as google_requests
        from google.oauth2 import id_token

        claims = id_token.verify_firebase_token(
            token,
            google_requests.Request(),
            audience=settings.firebase_project_id,
        )
        uid = claims.get("user_id") or claims.get("sub")
        if not uid:
            raise AuthVerificationError("Token missing subject/uid")
        return str(uid)
    except ImportError as exc:
        raise AuthVerificationError(
            "Server authentication verifier is not configured (install google-auth or configure OMNIX_DEV_BEARER_SECRET)"
        ) from exc
    except Exception as exc:
        raise AuthVerificationError(f"Token verification failed: {exc}") from exc


def mint_dev_token(uid: str, secret: str, ttl_seconds: int = 3600) -> str:
    """Helper to mint an HMAC-signed token for local integration tests."""
    exp = int(time.time()) + ttl_seconds
    sig = hmac.new(
        secret.encode("utf-8"),
        f"{uid}.{exp}".encode("utf-8"),
        hashlib.sha256,
    ).hexdigest()
    return f"{uid}.{exp}.{sig}"


class SlidingWindowRateLimiter:
    """In-memory per-user sliding-window rate limiter (requests per 60 seconds)."""

    def __init__(self, max_per_minute: int) -> None:
        self._max = max(1, max_per_minute)
        self._events: dict[str, deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()

    def allow(self, key: str, now: Optional[float] = None) -> bool:
        ts = now if now is not None else time.monotonic()
        cutoff = ts - 60.0
        with self._lock:
            q = self._events[key]
            while q and q[0] <= cutoff:
                q.popleft()
            if len(q) >= self._max:
                return False
            q.append(ts)
            return True


def sanitize_prompt_input(prompt: str, max_chars: int = 6000) -> str:
    cleaned = prompt.strip()
    if not cleaned:
        raise ValueError("Prompt cannot be blank")
    if len(cleaned) > max_chars:
        raise ValueError(f"Prompt exceeds maximum length ({max_chars} characters)")
    return cleaned


def decode_unverified_jwt_sub_for_audit(token: str) -> Optional[str]:
    """Read JWT payload subject strictly for non-security log correlation."""
    parts = token.split(".")
    if len(parts) != 3:
        return None
    try:
        padded = parts[1] + "=" * (-len(parts[1]) % 4)
        payload = json.loads(base64.urlsafe_b64decode(padded.encode("ascii")))
        return payload.get("sub")
    except Exception:
        return None
