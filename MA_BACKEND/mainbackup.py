from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
import urllib.request
import urllib.error
import json

from router import route_message

app = FastAPI(title="MA Backend")

OLLAMA_URL = "http://127.0.0.1:11434/api/chat"
MODEL = "qwen3:8b"


class ChatRequest(BaseModel):
    message: str


@app.get("/")
def root():
    return {
        "status": "online",
        "assistant": "MA",
        "engine": "MA Router + Ollama + Qwen3:8b"
    }


@app.post("/chat")
def chat(request: ChatRequest):
    message = request.message.strip()

    if not message:
        return {"reply": "Please say something.", "route": "chat"}

    # Ask MA Router what type of request this is
    try:
        route = route_message(message)
    except Exception:
        route = "chat"

    # -----------------------------------------
    # NORMAL CHAT → QWEN3
    # -----------------------------------------
    if route == "chat":
        payload = {
            "model": MODEL,
            "stream": False,
            "messages": [
                {
                    "role": "system",
                    "content": (
                        "You are MA, My Assistant. "
                        "You are the user's personal AI assistant. "
                        "Be helpful, clear and concise. "
                        "Do not claim to control devices unless a tool actually "
                        "provides that capability."
                    )
                },
                {
                    "role": "user",
                    "content": message
                }
            ]
        }

        data = json.dumps(payload).encode("utf-8")

        request_obj = urllib.request.Request(
            OLLAMA_URL,
            data=data,
            headers={"Content-Type": "application/json"},
            method="POST"
        )

        try:
            with urllib.request.urlopen(request_obj, timeout=120) as response:
                result = json.loads(
                    response.read().decode("utf-8")
                )

            reply = result.get("message", {}).get("content", "").strip()

            if not reply:
                raise HTTPException(
                    status_code=502,
                    detail="Ollama returned an empty response."
                )

            return {
                "reply": reply,
                "route": "chat",
                "model": MODEL
            }

        except urllib.error.URLError:
            raise HTTPException(
                status_code=503,
                detail="MA cannot connect to Ollama. Make sure Ollama is running."
            )

        except Exception as e:
            raise HTTPException(
                status_code=500,
                detail=f"MA Backend error: {str(e)}"
            )

    # -----------------------------------------
    # ROBOT
    # -----------------------------------------
    if route == "robot":
        return {
            "reply": "I routed this request to the robot system. Robot control will be connected next.",
            "route": "robot"
        }

    # -----------------------------------------
    # WEB
    # -----------------------------------------
    if route == "web":
        return {
            "reply": "I routed this request to the web system. Web tools will be connected next.",
            "route": "web"
        }

    # -----------------------------------------
    # PC CONTROL
    # -----------------------------------------
    if route == "pc":
        return {
            "reply": "I routed this request to the PC control system. PC control will be connected next.",
            "route": "pc"
        }

    # -----------------------------------------
    # MEMORY
    # -----------------------------------------
    if route == "memory":
        return {
            "reply": "I routed this request to the memory system. Persistent memory will be connected next.",
            "route": "memory"
        }

    # -----------------------------------------
    # FALLBACK
    # -----------------------------------------
    return {
        "reply": "I received your request.",
        "route": route
    }