import json
from pathlib import Path
from datetime import datetime, timezone
from uuid import uuid4


BASE_DIR = Path(__file__).resolve().parent.parent
TASKS_DIR = BASE_DIR / "data" / "tasks"

TASKS_DIR.mkdir(parents=True, exist_ok=True)


class TaskManager:

    def create_task(self, goal: str) -> dict:
        task_id = f"task_{uuid4().hex[:8]}"

        task = {
            "task_id": task_id,
            "goal": goal,
            "status": "created",
            "current_phase": "planning",
            "current_step": 0,
            "completed": [],
            "current_work": {},
            "remaining": [],
            "decisions": [],
            "sources": [],
            "files": [],
            "errors": [],
            "next_action": "",
            "active_model": None,
            "model_history": [],
            "created_at": self._now(),
            "updated_at": self._now()
        }

        self.save_task(task)

        return task

    def save_task(self, task: dict) -> None:
        task["updated_at"] = self._now()

        path = TASKS_DIR / f"{task['task_id']}.json"

        with path.open("w", encoding="utf-8") as file:
            json.dump(
                task,
                file,
                indent=2,
                ensure_ascii=False
            )

    def load_task(self, task_id: str) -> dict:
        path = TASKS_DIR / f"{task_id}.json"

        if not path.exists():
            raise FileNotFoundError(
                f"Task not found: {task_id}"
            )

        with path.open("r", encoding="utf-8") as file:
            return json.load(file)

    def update_task(self, task_id: str, **updates) -> dict:
        task = self.load_task(task_id)
sss
        for key, value in updates.items():
            if key in task:
                task[key] = value

        self.save_task(task)

        return task

    @staticmethod
    def _now() -> str:
        return datetime.now(timezone.utc).isoformat()