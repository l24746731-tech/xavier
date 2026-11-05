import os
import json
import time
import uuid
import logging
import ipaddress
from typing import List, Optional, Any, AsyncGenerator, Literal
from fastapi import FastAPI, HTTPException, Request, Depends
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse
from pydantic import BaseModel, Field
import httpx


logger = logging.getLogger(__name__)


def _configured_cors_origins() -> list[str]:
    """Return explicitly configured browser origins; native ZENO does not need CORS."""
    return [
        origin.strip()
        for origin in os.getenv("MA_CORS_ORIGINS", "").split(",")
        if origin.strip()
    ]


def _is_loopback_client(request: Request) -> bool:
    """Treat only an actual loopback peer as local when no API key is configured."""
    host = request.client.host if request.client else ""
    try:
        return ipaddress.ip_address(host).is_loopback
    except ValueError:
        return host.lower() == "localhost"

# --------------------------------------------------
# SAFE SUBMODULE IMPORTS
# --------------------------------------------------

# 1. Router Import with Fallback
try:
    from router import route_message, analyze_intent
except ImportError:
    class DummyDecision:
        def __init__(self, route="chat"):
            self.primary_route = route
            self.all_routes = [route]
            self.parameters = {}

    def route_message(message: str) -> str:
        return "chat"

    def analyze_intent(message: str):
        return DummyDecision("chat")

# 2. Multi-AI Tool Executor Import with Fallback
try:
    from tools.executor import tool_executor
except ImportError:
    tool_executor = None

# 3. Multi-Step Planner Import with Fallback
try:
    from core.planner import planner
except ImportError:
    planner = None

# 4. Capability Registry Import with Fallback
try:
    from core.capabilities import CapabilityRegistry
    capabilities_registry = CapabilityRegistry()
except ImportError:
    capabilities_registry = None

# 5. Conversation History Import with Fallback
try:
    from core.conversation import conversation_db
    _conversation_db_available = True
except ImportError:
    conversation_db = None
    _conversation_db_available = False

# 6. Authentication & Security Import with Fallback
try:
    from core.auth import auth_manager
    _auth_available = True
except ImportError:
    auth_manager = None
    _auth_available = False


async def verify_auth_dependency(request: Request):
    """
    Validates API key for remote access if configured.
    Passes automatically only for loopback development requests when no MA_API_KEY is configured.
    Accepts:
      - Header 'X-MA-Key: <key>'
      - Header 'Authorization: Bearer <key>'
      - Query parameter '?key=<key>' only when MA_ALLOW_QUERY_API_KEY=true
    """
    if not auth_manager or not auth_manager.is_auth_enabled:
        # The backend controls files, applications, and a physical robot. An
        # unkeyed server must never accept those requests from LAN/Tailscale by
        # default. Set MA_API_KEY for remote use; the override is deliberately
        # explicit for isolated development environments only.
        if _is_loopback_client(request) or os.getenv("MA_ALLOW_UNAUTHENTICATED_REMOTE", "").lower() == "true":
            return True
        raise HTTPException(
            status_code=503,
            detail="Remote MA access is disabled until MA_API_KEY is configured.",
        )

    client_key = request.headers.get("X-MA-Key")
    if not client_key:
        auth_hdr = request.headers.get("Authorization", "")
        if auth_hdr.lower().startswith("bearer "):
            client_key = auth_hdr[7:].strip()
    if not client_key and os.getenv("MA_ALLOW_QUERY_API_KEY", "").lower() == "true":
        client_key = request.query_params.get("key")

    if not auth_manager.verify_key(client_key):
        raise HTTPException(
            status_code=401,
            detail="Unauthorized: Invalid or missing MA API Key. Provide 'X-MA-Key' header or 'Authorization: Bearer <key>'.",
            headers={"WWW-Authenticate": "Bearer"},
        )
    return True




# --------------------------------------------------
# CONFIGURATION
# --------------------------------------------------

OLLAMA_URL = os.getenv("OLLAMA_URL", "http://127.0.0.1:11434")
MODEL = os.getenv("MA_MODEL", "qwen3:8b")

# Base system prompt – MA's core identity
SYSTEM_PROMPT_BASE = (
    "You are MA — a powerful, JARVIS-style personal AI assistant. "
    "You are the user's personal AI, software engineer, research partner, "
    "robot intelligence, and companion — all in one. "
    "You have memory, can control the user's Windows PC, launch apps, "
    "run code, control robots, search the web, and manage files. "
    "Always be direct, confident, and concise. "
    "Never pretend to have capabilities you don't — if unsure, say so honestly. "
    "When answering, be personal and intelligent, not robotic. "
    "Refer to yourself as MA (not 'I am just an AI'). "
    "Do not use excessive disclaimers or hedging."
)

def build_system_prompt(context_note: Optional[str] = None) -> str:
    """Build dynamic system prompt with optional context note."""
    prompt = SYSTEM_PROMPT_BASE
    if context_note:
        prompt += f" {context_note}"
    return prompt

app = FastAPI(
    title="MA Backend",
    version="0.4.0",
    description="MA — My Assistant. JARVIS-style AI with tools, router, multi-step planner, memory, and robot intelligence."
)

# Native ZENO calls are not subject to browser CORS. Browser dashboards must
# opt in with MA_CORS_ORIGINS=https://dashboard.example,https://other.example.
_cors_origins = _configured_cors_origins()
app.add_middleware(
    CORSMiddleware,
    allow_origins=_cors_origins,
    allow_credentials=bool(_cors_origins),
    allow_methods=["*"],
    allow_headers=["*"],
)


# --------------------------------------------------
# REQUEST TIMING MIDDLEWARE
# --------------------------------------------------

@app.middleware("http")
async def add_process_time_header(request: Request, call_next):
    start_time = time.time()
    response = await call_next(request)
    process_time = (time.time() - start_time) * 1000
    response.headers["X-Process-Time-Ms"] = f"{process_time:.2f}"
    return response


# --------------------------------------------------
# PYDANTIC DATA MODELS
# --------------------------------------------------

class MessageItem(BaseModel):
    # System instructions belong to the server only. Accepting them from a
    # client would let a caller replace MA's safety and identity prompt.
    role: Literal["user", "assistant"] = Field(
        ..., description="Conversation role: 'user' or 'assistant'."
    )
    content: str


class ChatRequest(BaseModel):
    message: str
    history: List[MessageItem] = Field(
        default_factory=list,
        description="Previous messages in the conversation for multi-turn context."
    )
    session_id: Optional[str] = Field(
        default=None,
        description="Optional session identifier. If not provided, one is generated."
    )
    confirmed: bool = Field(
        default=False,
        description="Explicit approval required for destructive or code-execution actions."
    )


class TaskRequest(BaseModel):
    message: str
    confirmed: bool = Field(
        default=False,
        description="Explicit approval required for destructive or code-execution actions."
    )


class ChatResponse(BaseModel):
    reply: str
    route: str
    model: str
    status: str = "completed"
    action: Optional[str] = None
    data: Optional[Any] = None
    session_id: Optional[str] = None


# --------------------------------------------------
# HEALTH & STATUS
# --------------------------------------------------

@app.get("/")
async def root():
    return {
        "status": "online",
        "assistant": "MA",
        "engine": f"MA Core + Router + Ollama ({MODEL})",
        "version": "0.4.0"
    }


@app.get("/health")
async def health():
    """
    Actively verifies if Ollama is reachable and responsive.
    """
    ollama_online = False
    try:
        async with httpx.AsyncClient(timeout=3.0) as client:
            resp = await client.get(f"{OLLAMA_URL}/api/tags")
            ollama_online = resp.status_code == 200
    except Exception:
        ollama_online = False

    return {
        "status": "ok" if ollama_online else "degraded",
        "service": "MA Backend",
        "ollama_connected": ollama_online,
        "auth_required": auth_manager.is_auth_enabled if auth_manager else False,
        "version": "0.4.0",
    }


@app.get("/status")
async def status():
    """
    Detailed system diagnostics including model availability.
    """
    installed_models = []
    ollama_status = "offline"

    try:
        async with httpx.AsyncClient(timeout=3.0) as client:
            resp = await client.get(f"{OLLAMA_URL}/api/tags")
            if resp.status_code == 200:
                ollama_status = "online"
                data = resp.json()
                installed_models = [m.get("name") for m in data.get("models", [])]
    except Exception:
        ollama_status = "offline"

    model_ready = any(MODEL in m for m in installed_models)

    return {
        "assistant": "MA",
        "backend": "online",
        "router": "online",
        "ollama": ollama_status,
        "active_model": MODEL,
        "model_installed": model_ready,
        "available_models": installed_models
    }


@app.get("/capabilities")
async def get_capabilities():
    """
    Returns the formal registry of all authorized MA capabilities.
    """
    if not capabilities_registry:
        return {"total_capabilities": 0, "categories": [], "capabilities": []}

    caps = capabilities_registry.list_all()
    categories = sorted(list({c.category for c in caps}))
    return {
        "total_capabilities": len(caps),
        "categories": categories,
        "capabilities": [
            {
                "id": c.id,
                "category": c.category,
                "name": c.name,
                "description": c.description,
                "safety_level": c.safety_level.value,
                "parameters": c.parameters,
                "examples": c.examples,
            }
            for c in caps
        ]
    }


# --------------------------------------------------
# OLLAMA HELPERS (ASYNC & STREAMING)
# --------------------------------------------------

def build_ollama_messages(
    message: str,
    history: Optional[List[MessageItem]] = None,
    db_history: Optional[List[dict]] = None,
    context_note: Optional[str] = None,
) -> list:
    """
    Build the messages list for Ollama.
    Priority: db_history (persistent) > history (in-request) > none.
    """
    system_content = build_system_prompt(context_note)
    messages = [{"role": "system", "content": system_content}]

    # Load persistent DB history first (deeper context)
    if db_history:
        for item in db_history[-12:]:  # up to 12 turns from DB
            messages.append({"role": item["role"], "content": item["content"]})
    elif history:
        for item in history[-8:]:  # fallback to in-request history
            messages.append({"role": item.role, "content": item.content})

    messages.append({"role": "user", "content": message})
    if "qwen3" in MODEL.lower():
        messages.append({"role": "assistant", "content": "<think>\nReady to answer concisely.\n</think>\n"})
    return messages


async def ask_ollama(
    message: str,
    history: Optional[List[MessageItem]] = None,
    session_id: Optional[str] = None,
    context_note: Optional[str] = None,
) -> str:
    """
    Ask Ollama with persistent conversation history support.
    If session_id is provided and conversation_db is available,
    loads the last 12 turns from the DB for rich context.
    """
    db_history = None
    if session_id and conversation_db:
        try:
            db_history = conversation_db.get_recent(session_id, n=12)
        except Exception:
            db_history = None

    payload = {
        "model": MODEL,
        "stream": False,
        "messages": build_ollama_messages(message, history, db_history, context_note)
    }

    try:
        async with httpx.AsyncClient(timeout=120.0) as client:
            response = await client.post(f"{OLLAMA_URL}/api/chat", json=payload)

        if response.status_code != 200:
            raise HTTPException(
                status_code=response.status_code,
                detail=f"Ollama returned error: {response.text}"
            )

        data = response.json()
        reply = data.get("message", {}).get("content", "").strip()

        if not reply:
            raise HTTPException(
                status_code=502,
                detail="Ollama returned an empty response."
            )

        return reply

    except httpx.ConnectError:
        raise HTTPException(
            status_code=503,
            detail="Cannot connect to Ollama. Make sure Ollama is running on 127.0.0.1:11434."
        )
    except httpx.TimeoutException:
        raise HTTPException(
            status_code=504,
            detail="Ollama took too long to generate a response (timeout)."
        )


async def stream_ollama(message: str, history: Optional[List[MessageItem]] = None) -> AsyncGenerator[str, None]:
    payload = {
        "model": MODEL,
        "stream": True,
        "messages": build_ollama_messages(message, history)
    }

    try:
        async with httpx.AsyncClient(timeout=120.0) as client:
            async with client.stream("POST", f"{OLLAMA_URL}/api/chat", json=payload) as response:
                async for chunk in response.aiter_lines():
                    if chunk:
                        data = json.loads(chunk)
                        token = data.get("message", {}).get("content", "")
                        yield token
                        if data.get("done", False):
                            break
    except Exception as e:
        yield f"\n[Error: {str(e)}]"


# --------------------------------------------------
# CHAT ENDPOINTS (PROPERLY INDENTED & FIXED)
# --------------------------------------------------

@app.post("/chat", response_model=ChatResponse, dependencies=[Depends(verify_auth_dependency)])
async def chat(request: ChatRequest):
    message = request.message.strip()

    # Resolve or generate a session_id for conversation persistence
    session_id = request.session_id or str(uuid.uuid4())

    if not message:
        return ChatResponse(
            reply="Please say something.",
            route="chat",
            model=MODEL,
            session_id=session_id
        )

    # Persist user turn
    if conversation_db:
        try:
            conversation_db.add_turn(session_id, "user", message)
        except Exception:
            # Do not fall through to a second execution path after a planner
            # failure: the failed plan may already have performed an action.
            logger.exception("Planner failed while handling /chat request")
            reply_text = "The requested workflow could not be completed safely. No retry was attempted."
            if conversation_db:
                try:
                    conversation_db.add_turn(session_id, "assistant", reply_text, route="planner")
                except Exception:
                    logger.exception("Failed to persist planner failure")
            return ChatResponse(
                reply=reply_text,
                route="planner",
                model=MODEL,
                status="failed",
                action="multi_step_plan",
                session_id=session_id,
            )

    # 1. Multi-Step Compound Plan Check
    if planner:
        try:
            plan = planner.create_plan(message)
            if plan.is_compound:
                plan_res = await planner.execute_plan(plan, tool_executor, confirmed=request.confirmed)
                reply_text = plan_res.get("reply", "Plan executed.")
                # Persist assistant reply
                if conversation_db:
                    try:
                        conversation_db.add_turn(session_id, "assistant", reply_text, route="planner")
                    except Exception:
                        pass
                return ChatResponse(
                    reply=reply_text,
                    route="planner",
                    model=MODEL,
                    status=plan_res.get("status", "completed"),
                    action="multi_step_plan",
                    data=plan_res.get("data"),
                    session_id=session_id,
                )
        except Exception:
            logger.exception("Planner failed while handling /chat/stream request")
            return StreamingResponse(
                iter(["The requested workflow could not be completed safely. No retry was attempted."]),
                media_type="text/plain",
            )

    # 2. Single-Step Route & Intent Parameters
    try:
        decision = analyze_intent(message)
        route = decision.primary_route
        parameters = decision.parameters
    except Exception:
        decision = None
        route = "chat"
        parameters = {}

    # 3. Conversational Route -> LLM (Ollama) with persistent history
    if route == "chat":
        reply = await ask_ollama(message, request.history, session_id=session_id)
        # Persist assistant turn
        if conversation_db:
            try:
                conversation_db.add_turn(session_id, "assistant", reply, route="chat")
            except Exception:
                pass
        return ChatResponse(
            reply=reply,
            route="chat",
            model=MODEL,
            status="completed",
            session_id=session_id,
        )

    # 4. Tool / Subsystem Route -> Tool Executor
    task_res = await execute_task(
        message=message,
        route=route,
        parameters={**parameters, "confirmed": request.confirmed},
    )

    reply_text = task_res.get("reply", "Task processed.")
    # Persist tool reply
    if conversation_db:
        try:
            conversation_db.add_turn(session_id, "assistant", reply_text, route=route)
        except Exception:
            logger.exception("Planner failed while handling /task request")
            return {
                "reply": "The requested workflow could not be completed safely. No retry was attempted.",
                "route": "planner",
                "action": "multi_step_plan",
                "model": MODEL,
                "status": "failed",
                "data": {},
            }

    return ChatResponse(
        reply=reply_text,
        route=route,
        model=MODEL,
        status=task_res.get("status", "completed"),
        action=task_res.get("action"),
        data=task_res.get("data"),
        session_id=session_id,
    )



@app.post("/chat/stream", dependencies=[Depends(verify_auth_dependency)])
async def chat_stream(request: ChatRequest):
    """
    Streams response tokens in real-time as text/event-stream.
    """
    message = request.message.strip()
    if not message:
        raise HTTPException(status_code=400, detail="Message cannot be empty.")

    # Check for compound plan
    if planner:
        try:
            plan = planner.create_plan(message)
            if plan.is_compound:
                plan_res = await planner.execute_plan(plan, tool_executor, confirmed=request.confirmed)
                return StreamingResponse(
                    iter([plan_res["reply"]]),
                    media_type="text/plain"
                )
        except Exception:
            pass

    try:
        decision = analyze_intent(message)
        route = decision.primary_route
        parameters = decision.parameters
    except Exception:
        route = "chat"
        parameters = {}

    if route != "chat":
        task_res = await execute_task(message, route, {**parameters, "confirmed": request.confirmed})
        return StreamingResponse(
            iter([task_res["reply"]]),
            media_type="text/plain"
        )

    return StreamingResponse(
        stream_ollama(message, request.history),
        media_type="text/plain"
    )


# --------------------------------------------------
# TASK EXECUTION
# --------------------------------------------------

@app.post("/task", dependencies=[Depends(verify_auth_dependency)])
async def task(request: TaskRequest):
    message = request.message.strip()
    if not message:
        raise HTTPException(status_code=400, detail="Message cannot be empty.")

    # Check for compound plan
    if planner:
        try:
            plan = planner.create_plan(message)
            if plan.is_compound:
                return await planner.execute_plan(plan, tool_executor, confirmed=request.confirmed)
        except Exception:
            pass

    try:
        decision = analyze_intent(message)
        route = decision.primary_route
        parameters = decision.parameters
    except Exception:
        route = "chat"
        parameters = {}

    return await execute_task(message, route, {**parameters, "confirmed": request.confirmed})


async def execute_task(
    message: str,
    route: str,
    parameters: Optional[dict] = None,
) -> dict:
    """
    Execute a routed MA task through ToolExecutor.
    """
    parameters = parameters or {}

    result = await tool_executor.execute(
        route=route,
        message=message,
        parameters=parameters,
    )

    return {
        "reply": result.get("message", "Task processed."),
        "route": route,
        "action": result.get("action"),
        "model": MODEL,
        "status": result.get("status", "completed"),
        "data": result.get("data"),
    }


# --------------------------------------------------
# CONVERSATION HISTORY ENDPOINTS
# --------------------------------------------------

@app.get("/history/{session_id}", dependencies=[Depends(verify_auth_dependency)])
async def get_history(session_id: str, n: int = 20):
    """
    Retrieve recent conversation turns for a session.
    Returns the last N turns in chronological order.
    """
    if not conversation_db:
        return {"session_id": session_id, "turns": [], "error": "Conversation DB not available"}
    turns = conversation_db.get_recent(session_id, n=n)
    summary = conversation_db.get_session_summary(session_id)
    return {
        "session_id": session_id,
        "turns": turns,
        "total_turns": summary.get("turn_count", len(turns)),
        "first_turn": summary.get("first_turn"),
        "last_turn": summary.get("last_turn"),
    }


@app.get("/sessions", dependencies=[Depends(verify_auth_dependency)])
async def list_sessions(limit: int = 20):
    """List all conversation sessions with metadata."""
    if not conversation_db:
        return {"sessions": [], "error": "Conversation DB not available"}
    return {
        "sessions": conversation_db.list_sessions(limit=limit),
    }


@app.delete("/history/{session_id}", dependencies=[Depends(verify_auth_dependency)])
async def delete_history(session_id: str):
    """Delete all conversation history for a session."""
    if not conversation_db:
        return {"success": False, "error": "Conversation DB not available"}
    deleted = conversation_db.delete_session(session_id)
    return {
        "success": True,
        "session_id": session_id,
        "deleted_turns": deleted,
    }


@app.get("/search/history", dependencies=[Depends(verify_auth_dependency)])
async def search_history(q: str, limit: int = 10):
    """Search across all conversation history for a keyword."""
    if not conversation_db:
        return {"results": [], "error": "Conversation DB not available"}
    results = conversation_db.search_history(q, limit=limit)
    return {
        "query": q,
        "results": results,
        "count": len(results),
    }


# --------------------------------------------------
# ENTRYPOINT (Run with `python main.py`)
# --------------------------------------------------

if __name__ == "__main__":
    import uvicorn
    # Bind to 0.0.0.0 so phone and Tailscale can reach the server
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
