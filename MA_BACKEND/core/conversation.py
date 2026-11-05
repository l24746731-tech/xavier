"""
MA Conversation Memory
Version: 1.0.0

Persistent cross-session conversation history stored in SQLite.
Supports per-session context windows for the LLM, and a full
searchable history of all prior interactions.

Usage:
    from core.conversation import conversation_db
    conversation_db.add_turn(session_id, "user", "hello ma")
    conversation_db.add_turn(session_id, "assistant", "Hello!")
    history = conversation_db.get_recent(session_id, n=8)
"""

import sqlite3
import datetime
from pathlib import Path
from typing import List, Dict, Optional, Any
import threading


CONV_DB_PATH = Path(__file__).resolve().parent.parent / "ma_conversations.db"
_lock = threading.Lock()


class ConversationDB:
    """
    Thread-safe SQLite-backed conversation history for MA.
    Each turn has a session_id so we can maintain multiple sessions
    (e.g. ZENO app session, desktop session) independently.
    """

    def __init__(self, db_path: Path = CONV_DB_PATH):
        self.db_path = db_path
        self._init_schema()

    def _init_schema(self):
        """Create the conversations table if not exists."""
        try:
            self.db_path.parent.mkdir(parents=True, exist_ok=True)
            with sqlite3.connect(self.db_path) as conn:
                conn.execute("""
                    CREATE TABLE IF NOT EXISTS conversations (
                        id          INTEGER PRIMARY KEY AUTOINCREMENT,
                        session_id  TEXT    NOT NULL,
                        role        TEXT    NOT NULL CHECK(role IN ('user','assistant','system')),
                        content     TEXT    NOT NULL,
                        route       TEXT    DEFAULT NULL,
                        created_at  TEXT    NOT NULL
                    )
                """)
                conn.execute("""
                    CREATE INDEX IF NOT EXISTS idx_session_created
                    ON conversations (session_id, created_at)
                """)
                conn.commit()
        except Exception as e:
            print(f"[ConversationDB] Schema init error: {e}")

    def add_turn(
        self,
        session_id: str,
        role: str,
        content: str,
        route: Optional[str] = None,
    ) -> None:
        """Persist one conversation turn."""
        now = datetime.datetime.now().isoformat()
        try:
            with _lock:
                with sqlite3.connect(self.db_path) as conn:
                    conn.execute(
                        """INSERT INTO conversations
                           (session_id, role, content, route, created_at)
                           VALUES (?, ?, ?, ?, ?)""",
                        (session_id, role, content, route, now),
                    )
                    conn.commit()
        except Exception as e:
            print(f"[ConversationDB] add_turn error: {e}")

    def get_recent(
        self,
        session_id: str,
        n: int = 10,
    ) -> List[Dict[str, str]]:
        """
        Return the N most recent turns for a session as
        [{"role": "user"|"assistant", "content": "..."}, ...]
        ordered oldest → newest (suitable for LLM context).
        """
        try:
            with sqlite3.connect(self.db_path) as conn:
                cursor = conn.execute(
                    """SELECT role, content FROM conversations
                       WHERE session_id = ?
                       ORDER BY created_at DESC
                       LIMIT ?""",
                    (session_id, n),
                )
                rows = cursor.fetchall()
            # Reverse so oldest first (LLM expects chronological order)
            return [{"role": r[0], "content": r[1]} for r in reversed(rows)]
        except Exception:
            return []

    def get_session_summary(self, session_id: str) -> Dict[str, Any]:
        """Return metadata about a session."""
        try:
            with sqlite3.connect(self.db_path) as conn:
                cursor = conn.execute(
                    """SELECT COUNT(*), MIN(created_at), MAX(created_at)
                       FROM conversations WHERE session_id = ?""",
                    (session_id,),
                )
                row = cursor.fetchone()
            if row and row[0]:
                return {
                    "session_id": session_id,
                    "turn_count": row[0],
                    "first_turn": row[1],
                    "last_turn": row[2],
                }
        except Exception:
            pass
        return {"session_id": session_id, "turn_count": 0}

    def list_sessions(self, limit: int = 20) -> List[Dict[str, Any]]:
        """Return the most recent sessions with metadata."""
        try:
            with sqlite3.connect(self.db_path) as conn:
                cursor = conn.execute(
                    """SELECT session_id, COUNT(*) as turns,
                              MIN(created_at) as started, MAX(created_at) as last_active
                       FROM conversations
                       GROUP BY session_id
                       ORDER BY last_active DESC
                       LIMIT ?""",
                    (limit,),
                )
                rows = cursor.fetchall()
            return [
                {
                    "session_id": r[0],
                    "turns": r[1],
                    "started": r[2],
                    "last_active": r[3],
                }
                for r in rows
            ]
        except Exception:
            return []

    def delete_session(self, session_id: str) -> int:
        """Delete all turns for a session. Returns deleted count."""
        try:
            with _lock:
                with sqlite3.connect(self.db_path) as conn:
                    cursor = conn.execute(
                        "DELETE FROM conversations WHERE session_id = ?",
                        (session_id,),
                    )
                    conn.commit()
                    return cursor.rowcount
        except Exception:
            return 0

    def search_history(self, query: str, limit: int = 10) -> List[Dict[str, Any]]:
        """Full-text search across all conversation content."""
        try:
            with sqlite3.connect(self.db_path) as conn:
                cursor = conn.execute(
                    """SELECT session_id, role, content, created_at
                       FROM conversations
                       WHERE content LIKE ?
                       ORDER BY created_at DESC
                       LIMIT ?""",
                    (f"%{query}%", limit),
                )
                rows = cursor.fetchall()
            return [
                {
                    "session_id": r[0],
                    "role": r[1],
                    "content": r[2],
                    "created_at": r[3],
                }
                for r in rows
            ]
        except Exception:
            return []


# Singleton exported for use across MA
conversation_db = ConversationDB()
