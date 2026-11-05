"""
MA Multi-Step Task Planner
Version: 1.0.0

Deconstructs compound user requests into ordered, executable plan steps,
coordinates multi-tool workflows, and validates each step's execution
with the Verification Engine.
"""

import re
import datetime
from typing import Dict, List, Optional, Any
from dataclasses import dataclass, field, asdict

from router import analyze_intent, RouteDecision
from core.verifier import verifier


@dataclass
class PlanStep:
    step_number: int
    description: str
    route: str
    capability_id: str
    parameters: Dict[str, Any] = field(default_factory=dict)
    status: str = "pending"  # pending, in_progress, completed, failed, skipped
    result: Optional[Dict[str, Any]] = None
    verification: Optional[Dict[str, Any]] = None

    def to_dict(self) -> Dict[str, Any]:
        return asdict(self)


@dataclass
class ExecutionPlan:
    goal: str
    steps: List[PlanStep] = field(default_factory=list)
    is_compound: bool = False
    current_step_index: int = 0
    status: str = "pending"  # pending, executing, completed, failed
    created_at: str = field(default_factory=lambda: datetime.datetime.now().isoformat())

    def to_dict(self) -> Dict[str, Any]:
        return {
            "goal": self.goal,
            "steps": [s.to_dict() for s in self.steps],
            "is_compound": self.is_compound,
            "current_step_index": self.current_step_index,
            "status": self.status,
            "created_at": self.created_at,
        }


# Map routes to primary capability IDs
ROUTE_TO_CAPABILITY: Dict[str, str] = {
    "system": "system.telemetry",
    "pc": "pc.launch_app",
    "files": "files.search",
    "coding": "coding.run",
    "robot": "robot.command",
    "memory": "memory.recall",
    "web": "web.search",
    "creative": "creative.presentation",
    "vision": "vision.inspect",
    "chat": "chat.conversation",
}


# Regex to split compound clauses
COMPOUND_SPLIT_REGEX = re.compile(
    r"\b(?:and\s+then|then|after\s+that|and\s+also|also|and\s+please|and)\b|[;]",
    re.IGNORECASE
)


class MultiStepPlanner:
    """
    Intelligent planner that decomposes compound instructions into
    executable sub-tasks, runs them sequentially, verifies each step,
    and returns an aggregated result to ZENO and the user.
    """

    def __init__(self):
        pass

    def create_plan(self, message: str) -> ExecutionPlan:
        """
        Analyzes a message and constructs an ExecutionPlan.
        If the message contains multiple actionable clauses, breaks it down.
        """
        text = message.strip()
        if not text:
            return ExecutionPlan(
                goal="",
                steps=[PlanStep(step_number=1, description="", route="chat", capability_id="chat.conversation")]
            )

        # 1. Check if the message contains compound conjunctions
        raw_clauses = COMPOUND_SPLIT_REGEX.split(text)
        clauses = [c.strip(" ,.;") for c in raw_clauses if len(c.strip(" ,.;")) > 2]

        # 2. If only one clause or clauses are too trivial, treat as single-step
        if len(clauses) <= 1:
            decision = analyze_intent(text)
            cap_id = self._resolve_capability(decision.primary_route, text, decision.parameters)
            return ExecutionPlan(
                goal=text,
                is_compound=False,
                steps=[
                    PlanStep(
                        step_number=1,
                        description=text,
                        route=decision.primary_route,
                        capability_id=cap_id,
                        parameters=decision.parameters
                    )
                ]
            )

        # 3. Analyze each candidate clause
        detected_steps: List[PlanStep] = []
        for idx, clause in enumerate(clauses, start=1):
            decision = analyze_intent(clause)
            cap_id = self._resolve_capability(decision.primary_route, clause, decision.parameters)
            detected_steps.append(
                PlanStep(
                    step_number=idx,
                    description=clause,
                    route=decision.primary_route,
                    capability_id=cap_id,
                    parameters=decision.parameters
                )
            )

        # Filter out trailing noun fragments routed to chat (e.g. 'cpu' in 'check battery and cpu')
        meaningful_steps: List[PlanStep] = []
        for s in detected_steps:
            if s.route != "chat":
                meaningful_steps.append(s)
            elif len(s.description.split()) >= 3:
                meaningful_steps.append(s)

        # Compound plan requires at least 2 distinct meaningful steps and at least ONE actionable tool
        has_actionable = any(s.route != "chat" for s in meaningful_steps)
        is_compound = len(meaningful_steps) >= 2 and has_actionable

        # Re-index step numbers
        for i, s in enumerate(meaningful_steps, start=1):
            s.step_number = i

        # If it wasn't really a compound action, fall back to whole sentence routing
        if not is_compound:
            decision = analyze_intent(text)
            cap_id = self._resolve_capability(decision.primary_route, text, decision.parameters)
            return ExecutionPlan(
                goal=text,
                is_compound=False,
                steps=[
                    PlanStep(
                        step_number=1,
                        description=text,
                        route=decision.primary_route,
                        capability_id=cap_id,
                        parameters=decision.parameters
                    )
                ]
            )

        return ExecutionPlan(
            goal=text,
            is_compound=True,
            steps=meaningful_steps
        )

    def _resolve_capability(self, route: str, clause: str, params: Dict[str, Any]) -> str:
        """Maps route + clause context to specific capability ID."""
        clause_lower = clause.lower()
        if route == "pc":
            if any(w in clause_lower for w in ["volume", "mute", "unmute"]):
                return "pc.set_volume"
            elif any(w in clause_lower for w in ["lock", "sleep", "shutdown"]):
                return "pc.lock_screen"
            elif "screenshot" in clause_lower:
                return "pc.screenshot"
            return "pc.launch_app"
        elif route == "coding":
            if any(w in clause_lower for w in ["run", "execute", "test"]):
                return "coding.run"
            elif any(w in clause_lower for w in ["view", "read", "inspect", "show"]):
                return "coding.read"
            elif any(w in clause_lower for w in ["write", "create", "generate"]):
                return "coding.write"
            return "coding.inspect_workspace"
        elif route == "files":
            if any(w in clause_lower for w in ["open", "show in folder", "explore"]):
                return "files.open"
            return "files.search"
        elif route == "web":
            if any(w in clause_lower for w in ["weather", "temperature", "forecast"]):
                return "web.weather"
            return "web.search"
        elif route == "memory":
            if any(w in clause_lower for w in ["remember", "store", "save"]):
                return "memory.store"
            return "memory.recall"
        elif route == "creative":
            if any(w in clause_lower for w in ["spreadsheet", "excel", "sheet", "csv"]):
                return "creative.spreadsheet"
            return "creative.presentation"
        elif route == "vision":
            return "vision.inspect"

        return ROUTE_TO_CAPABILITY.get(route, "chat.conversation")


    def _is_dependent(self, step: PlanStep, failed_step: PlanStep, plan: ExecutionPlan) -> bool:
        """
        Determines whether 'step' logically depends on 'failed_step'.
        If dependent, 'step' must not execute blindly when 'failed_step' failed verification.
        """
        if step.step_number <= failed_step.step_number:
            return False

        failed_desc = failed_step.description.lower()
        step_desc = step.description.lower()

        # 1. Coding actions depend on prior editor/IDE launch in compound workflows
        # e.g. "open vs code and write a simple code and execute it"
        if failed_step.route == "pc" and any(k in failed_desc for k in ["code", "vscode", "vs code", "studio", "editor", "ide", "notepad"]):
            if step.route in ("coding", "files"):
                return True

        # 2. coding.run depends on coding.write, files.open, or editor launch
        if step.capability_id == "coding.run":
            if failed_step.capability_id in ("coding.write", "files.open", "files.search"):
                return True
            if failed_step.route in ("pc", "coding"):
                return True

        # 3. Anaphoric pronoun references: 'it', 'this', 'that', 'the code', 'the script', 'the file'
        if re.search(r"\b(it|this|that|the\s+code|the\s+file|the\s+script)\b", step_desc):
            return True

        # 4. Chained coding sequence (Step N depends on Step N-1 if both are coding)
        if failed_step.route in ("pc", "coding") and step.route == "coding":
            return True

        return False

    async def execute_plan(
        self,
        plan: ExecutionPlan,
        executor_instance,
        confirmed: bool = False,
    ) -> Dict[str, Any]:
        """
        Executes all steps of an ExecutionPlan in order.
        Verifies each step upon completion and aggregates the outcome.
        Halts dependent steps if a prerequisite step fails verification.
        """
        plan.status = "executing"
        step_outputs = []
        overall_success = True
        failed_prerequisite: Optional[PlanStep] = None

        for i, step in enumerate(plan.steps):
            plan.current_step_index = i

            # If an earlier prerequisite failed, check if this step depends on it
            if failed_prerequisite and self._is_dependent(step, failed_prerequisite, plan):
                step.status = "skipped"
                step.result = {
                    "status": "skipped",
                    "message": f"Skipped: Prerequisite Step {failed_prerequisite.step_number} ('{failed_prerequisite.description}') failed.",
                    "data": {"prerequisite_step": failed_prerequisite.step_number}
                }
                step_outputs.append(
                    f"**Step {step.step_number}** ({step.route.upper()}): ⏭️ Skipped (prerequisite Step {failed_prerequisite.step_number} failed)"
                )
                continue

            step.status = "in_progress"
            # Confirmation is request-scoped and must survive task decomposition.
            step.parameters = {**step.parameters, "confirmed": confirmed}

            try:
                # 1. Execute tool step or chat sub-query
                if step.route == "chat":
                    try:
                        from main import ask_ollama
                        chat_reply = await ask_ollama(step.description)
                        res = {"status": "success", "message": chat_reply, "data": {}}
                    except Exception as e:
                        res = {"status": "error", "message": f"Chat sub-query failed: {e}", "data": {}}
                else:
                    res = await executor_instance.execute(
                        route=step.route,
                        message=step.description,
                        parameters=step.parameters
                    )
                step.result = res

                # 2. Run post-execution verification
                verification = self._verify_step(step, res)
                step.verification = verification.to_dict() if verification else None

                is_step_verified = True
                if verification is not None:
                    is_step_verified = verification.verified

                is_executor_ok = res.get("status") in ("success", "completed", "ready")

                if is_executor_ok and is_step_verified:
                    step.status = "completed"
                    step_msg = res.get("message", "Executed.")
                    step_outputs.append(f"**Step {step.step_number}** ({step.route.upper()}): {step_msg}")
                else:
                    step.status = "failed"
                    overall_success = False
                    if not failed_prerequisite:
                        failed_prerequisite = step

                    err_detail = res.get("message", "Failed.")
                    if is_executor_ok and not is_step_verified and verification:
                        err_detail = f"Verification failed: {verification.message}"
                        res["status"] = "failed"
                        res["message"] = err_detail

                    step_outputs.append(f"**Step {step.step_number}** ({step.route.upper()}): ❌ {err_detail}")

            except Exception as e:
                step.status = "failed"
                overall_success = False
                if not failed_prerequisite:
                    failed_prerequisite = step
                step.result = {"status": "error", "message": str(e)}
                step_outputs.append(f"**Step {step.step_number}** ({step.route.upper()}): ❌ Failed ({str(e)})")

        plan.status = "completed" if overall_success else "failed"

        # Generate cohesive combined response
        if plan.is_compound:
            header = "📋 **Multi-Step Plan Executed:**\n" if overall_success else "⚠️ **Multi-Step Plan Failed / Halted:**\n"
            summary_reply = header + "\n\n".join(step_outputs)
        else:
            summary_reply = step_outputs[0] if step_outputs else "Completed."

        return {
            "reply": summary_reply,
            "route": "planner" if plan.is_compound else plan.steps[0].route,
            "status": "completed" if overall_success else "failed",
            "action": "multi_step_plan" if plan.is_compound else plan.steps[0].capability_id,
            "data": {
                "plan": plan.to_dict(),
                "step_count": len(plan.steps),
                "overall_success": overall_success,
            }
        }

    def _verify_step(self, step: PlanStep, result: Dict[str, Any]):
        """Runs targeted verification on step output."""
        try:
            if step.route == "system":
                return verifier.verify_telemetry(result.get("data"))
            elif step.route == "pc" and step.capability_id == "pc.launch_app":
                if result.get("data", {}).get("verification"):
                    from core.verifier import VerificationResult
                    return VerificationResult(**result["data"]["verification"])
                target = step.parameters.get("target_app") or step.description
                return verifier.verify_app_running(target)
            elif step.route == "coding":
                if step.capability_id == "coding.write" and result.get("data", {}).get("path"):
                    return verifier.verify_file_saved(result["data"]["path"])
                elif step.capability_id == "coding.run":
                    data = result.get("data", {})
                    if data.get("verification"):
                        from core.verifier import VerificationResult
                        return VerificationResult(**data["verification"])
                    return verifier.verify_script_result(
                        data.get("returncode", 0),
                        data.get("stdout", ""),
                        data.get("stderr", "")
                    )
            elif step.route == "files" and step.capability_id in ("files.open", "files.search"):
                if result.get("data", {}).get("verification"):
                    from core.verifier import VerificationResult
                    return VerificationResult(**result["data"]["verification"])
            elif step.route == "creative":
                if result.get("data", {}).get("verification"):
                    from core.verifier import VerificationResult
                    return VerificationResult(**result["data"]["verification"])
                if result.get("data", {}).get("path"):
                    return verifier.verify_file_saved(result["data"]["path"])
        except Exception:
            return None
        return None


# Export singleton
planner = MultiStepPlanner()
