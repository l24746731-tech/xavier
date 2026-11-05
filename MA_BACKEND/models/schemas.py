"""
MA Core Data Schemas
Version: 1.0.0

Pydantic models for API request/response contracts, capability items,
robot hardware profiles, and multi-step execution plans.
"""

from typing import Any, Dict, List, Optional
from pydantic import BaseModel, Field
import datetime


class ChatRequest(BaseModel):
    message: str = Field(..., description="User voice or text prompt.")
    context: Optional[Dict[str, Any]] = Field(default=None, description="Optional client-side state/context.")


class ChatResponse(BaseModel):
    reply: str = Field(..., description="Conversational or action response text.")
    route: str = Field(default="chat", description="Primary route identified by Router 2.1.")
    action: Optional[str] = Field(default=None, description="Specific sub-action performed.")
    model: str = Field(default="qwen3:8b", description="Model engine that processed the query.")
    status: str = Field(default="completed", description="Status (success, completed, failed, unreachable).")
    data: Optional[Dict[str, Any]] = Field(default=None, description="Structured execution payload/telemetry.")
    timestamp: str = Field(default_factory=lambda: datetime.datetime.now().isoformat(), description="ISO timestamp.")


class TaskRequest(BaseModel):
    message: str = Field(..., description="Task to execute through MA Core tools.")
    route_override: Optional[str] = Field(default=None, description="Optional manual route bypass.")
    parameters: Optional[Dict[str, Any]] = Field(default=None, description="Optional parameters for tool execution.")


class CapabilitySchema(BaseModel):
    id: str
    category: str
    name: str
    description: str
    safety_level: str
    parameters: List[str]
    examples: List[str]


class PlanStepSchema(BaseModel):
    step_number: int
    description: str
    capability_id: str
    parameters: Dict[str, Any] = Field(default_factory=dict)
    status: str = Field(default="pending") # pending, in_progress, completed, failed
    result: Optional[Dict[str, Any]] = None
    verification: Optional[Dict[str, Any]] = None


class ExecutionPlanSchema(BaseModel):
    goal: str
    steps: List[PlanStepSchema] = Field(default_factory=list)
    is_compound: bool = False
    current_step_index: int = 0
    status: str = Field(default="pending") # pending, executing, completed, failed
    created_at: str = Field(default_factory=lambda: datetime.datetime.now().isoformat())


class CapabilitiesResponseSchema(BaseModel):
    total_capabilities: int
    categories: List[str]
    capabilities: List[CapabilitySchema]

