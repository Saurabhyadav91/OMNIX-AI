from __future__ import annotations

import os
from dataclasses import dataclass


@dataclass(frozen=True)
class BackendSettings:
    env: str
    db_path: str
    cors_origins: tuple[str, ...]
    firebase_project_id: str
    dev_bearer_secret: str
    ai_provider: str
    ai_api_key: str
    ai_model: str
    rate_limit_per_min: int
    free_daily_quota: int
    pro_daily_quota: int

    @classmethod
    def from_env(cls) -> "BackendSettings":
        origins_raw = os.getenv(
            "OMNIX_CORS_ORIGINS",
            "https://ais-pre-3kuyasgu7hemwraqh6ufg5-523627085615.asia-southeast1.run.app",
        )
        origins = tuple(o.strip() for o in origins_raw.split(",") if o.strip())
        return cls(
            env=os.getenv("OMNIX_ENV", "development").strip(),
            db_path=os.getenv("OMNIX_DB_PATH", "omnix_backend.db").strip(),
            cors_origins=origins,
            firebase_project_id=os.getenv("OMNIX_FIREBASE_PROJECT_ID", "gen-lang-client-0174689444").strip(),
            dev_bearer_secret=os.getenv("OMNIX_DEV_BEARER_SECRET", "").strip(),
            ai_provider=os.getenv("OMNIX_AI_PROVIDER", "gemini").strip().lower(),
            ai_api_key=os.getenv("OMNIX_AI_API_KEY", "").strip(),
            ai_model=os.getenv("OMNIX_AI_MODEL", "gemini-3.8-flash").strip(),
            rate_limit_per_min=max(1, int(os.getenv("OMNIX_RATE_LIMIT_PER_MIN", "30"))),
            free_daily_quota=max(1, int(os.getenv("OMNIX_FREE_DAILY_QUOTA", "30"))),
            pro_daily_quota=max(1, int(os.getenv("OMNIX_PRO_DAILY_QUOTA", "500"))),
        )
