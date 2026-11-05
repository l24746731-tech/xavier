"""
MA Authentication & Security Module
Version: 1.0.0

Lightweight, secure API key authentication designed for personal private AI servers.
- Supports environment variable MA_API_KEY or persistent key file ma_auth.key
- Constant-time secret comparison via secrets.compare_digest
- Defaults to open development mode if no key is configured
"""

import os
import secrets
from pathlib import Path
from typing import Optional

AUTH_KEY_FILE = Path(__file__).resolve().parent.parent / "ma_auth.key"


class AuthManager:
    """Manages API key authentication for MA Backend."""

    def __init__(self):
        self._key: Optional[str] = None
        self._key = self._resolve_api_key()

    def _resolve_api_key(self) -> Optional[str]:
        """
        Resolves the API key from:
        1. In-memory override (if set via set_key)
        2. Environment variable MA_API_KEY
        3. ma_auth.key file if present and non-empty
        Returns None if authentication is disabled (open development mode).
        """
        if self._key:
            return self._key

        env_key = os.getenv("MA_API_KEY", "").strip()
        if env_key:
            return env_key

        if AUTH_KEY_FILE.exists():
            try:
                file_key = AUTH_KEY_FILE.read_text(encoding="utf-8").strip()
                if file_key:
                    return file_key
            except Exception:
                pass

        return None

    @property
    def is_auth_enabled(self) -> bool:
        """Returns True if an API key is configured and required."""
        return bool(self._resolve_api_key())

    @property
    def key(self) -> Optional[str]:
        """Returns the configured key (for inspection / tests only)."""
        return self._resolve_api_key()

    def verify_key(self, client_key: Optional[str]) -> bool:
        """
        Verifies client key using constant-time string comparison.
        If authentication is disabled, all requests are permitted.
        """
        current_key = self._resolve_api_key()
        if not current_key:
            return True

        if not client_key:
            return False

        # Normalize Bearer token if passed
        clean_key = client_key.strip()
        if clean_key.lower().startswith("bearer "):
            clean_key = clean_key[7:].strip()

        return secrets.compare_digest(clean_key, current_key)

    def set_key(self, new_key: str, persist: bool = True) -> str:
        """Sets a new API key and optionally writes it to ma_auth.key."""
        self._key = new_key.strip()
        if persist and self._key:
            try:
                AUTH_KEY_FILE.write_text(self._key, encoding="utf-8")
            except Exception as e:
                print(f"[AuthManager] Warning: failed to write key file: {e}")
        return self._key

    def remove_key(self) -> None:
        """Disables authentication (reverts to open mode)."""
        self._key = None
        if AUTH_KEY_FILE.exists():
            try:
                AUTH_KEY_FILE.unlink()
            except Exception:
                pass


# Global singleton
auth_manager = AuthManager()
