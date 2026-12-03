from __future__ import annotations

import json
import os
from dataclasses import dataclass
from datetime import datetime
from typing import Protocol

from .config import BackendSettings


class PlayVerificationNotConfiguredError(Exception):
    """Raised when Google Play Developer API service account credentials are not configured."""


class PlayPurchaseInvalidError(Exception):
    """Raised when a Play Store purchase token fails validation or is inactive."""


@dataclass(frozen=True)
class PlayVerificationResult:
    product_id: str
    order_id: str
    active: bool
    purchase_state: str
    expiry_time_ms: int


class PlayPurchaseVerifier(Protocol):
    def verify_subscription(self, package_name: str, product_id: str, purchase_token: str) -> PlayVerificationResult: ...


class GooglePlayDeveloperVerifier:
    """Server-side verifier calling Google Play Developer API subscriptionsv2 (fail-closed if unconfigured)."""

    _ANDROID_PUBLISHER_SCOPE = ["https://www.googleapis.com/auth/androidpublisher"]

    def __init__(self, settings: BackendSettings) -> None:
        self._settings = settings

    def verify_subscription(
        self,
        package_name: str,
        product_id: str,
        purchase_token: str,
    ) -> PlayVerificationResult:
        raw_cred = self._settings.play_service_account_json
        if not raw_cred:
            raise PlayVerificationNotConfiguredError(
                "Google Play Billing verification is not configured on backend (set OMNIX_PLAY_SERVICE_ACCOUNT_JSON)."
            )
        if not purchase_token.strip():
            raise PlayPurchaseInvalidError("Purchase token is required.")

        try:
            from google.auth.transport.requests import AuthorizedSession
            from google.oauth2 import service_account
        except ImportError as exc:
            raise PlayVerificationNotConfiguredError(
                "google-auth dependency is required on server for Play Developer API verification."
            ) from exc

        try:
            if raw_cred.lstrip().startswith("{"):
                info = json.loads(raw_cred)
                creds = service_account.Credentials.from_service_account_info(
                    info,
                    scopes=self._ANDROID_PUBLISHER_SCOPE,
                )
            elif os.path.isfile(raw_cred):
                creds = service_account.Credentials.from_service_account_file(
                    raw_cred,
                    scopes=self._ANDROID_PUBLISHER_SCOPE,
                )
            else:
                raise PlayVerificationNotConfiguredError("Invalid OMNIX_PLAY_SERVICE_ACCOUNT_JSON value.")
        except PlayVerificationNotConfiguredError:
            raise
        except Exception as exc:
            raise PlayVerificationNotConfiguredError(f"Unable to load Play service account: {exc}") from exc

        session = AuthorizedSession(creds)
        url = (
            f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"
            f"{package_name}/purchases/subscriptionsv2/tokens/{purchase_token}"
        )
        resp = session.get(url, timeout=15)
        if resp.status_code == 404:
            raise PlayPurchaseInvalidError("Subscription purchase token not found in Google Play.")
        if resp.status_code >= 400:
            raise PlayPurchaseInvalidError(f"Google Play verification returned HTTP {resp.status_code}.")

        data = resp.json()
        state = str(data.get("subscriptionState", ""))
        active = state in {"SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"}
        line_items = data.get("lineItems") or []
        matched_item = next((item for item in line_items if item.get("productId") == product_id), None)
        if matched_item is None:
            raise PlayPurchaseInvalidError(f"Purchase token does not grant product '{product_id}'.")

        expiry_iso = str(matched_item.get("expiryTime", ""))
        expiry_ms = 0
        if expiry_iso:
            try:
                expiry_ms = int(datetime.fromisoformat(expiry_iso.replace("Z", "+00:00")).timestamp() * 1000)
            except Exception:
                expiry_ms = 0

        return PlayVerificationResult(
            product_id=product_id,
            order_id=str(data.get("latestOrderId", "")),
            active=active,
            purchase_state=state,
            expiry_time_ms=expiry_ms,
        )
