"""
MA Router 2.0

Upgrades in 2.0:
- Adds 'coding', 'vision', 'files', and 'creative' to match the Zeno Android UI.
- Context-aware: Distinguishes between informational questions ("What is a robot?") 
  and direct action commands ("Drive robot forward").
- Fixes false-positive triggers (e.g. 'today', 'current', 'recent').
- Extracts target entities/parameters (e.g. app name, memory text, search query).
- Precompiled regex for low latency.
- 100% backward-compatible with existing main.py (`route_message(message)`).
"""

import re
from typing import Dict, List, Optional, Any
from dataclasses import dataclass, field


# ============================================================
# DATA MODELS
# ============================================================

@dataclass
class RouteDecision:
    primary_route: str
    all_routes: List[str]
    is_actionable: bool
    confidence: float
    parameters: Dict[str, Any] = field(default_factory=dict)


# ============================================================
# COMPILED PATTERNS
# ============================================================

# Informational questions that should go to LLM chat instead of physical tools
INFO_OVERRIDE_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"^what\s+(is|are|does|was|were)\b",
        r"^who\s+(is|was|were)\b",
        r"^how\s+(does|do|can|to|is|did)\b",
        r"^where\s+(did|can|do|is|are|was|were)\b",
        r"^why\s+(did|is|are|do|does|was|were)\b",
        r"^tell\s+me\s+about\b",
        r"^explain\b",
        r"^describe\b",
        r"^can\s+you\s+(explain|tell\s+me)\b",
    ]
]

# System Intelligence / Laptop Diagnostics
SYSTEM_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(laptop|pc|computer|system)\s+(status|health|diagnostics|specs|info|performance)\b",
        r"\b(how\s+is|how'?s)\s+(my\s+|the\s+)?(laptop|pc|computer|system)\s+(doing|performing|running)?\b",
        r"\b(check|show|get|display)\s+(my\s+|the\s+)?(laptop|pc|system|battery|ram|cpu|gpu|storage|disk)\s*(status|usage|info|level)?\b",
        r"\b(battery|cpu|ram|memory|gpu|disk|storage)\s+(status|level|usage|percentage|stats)\b",
        r"\b(why\s+is\s+(my\s+|the\s+)?(laptop|pc|computer)\s+(slow|lagging|hot|freezing))\b",
        r"\b(what('?s|\s+is)\s+(running|using\s+ram|eating\s+memory)\b)",
    ]
]


# Physical Robot Controls (ESP32 / Motors / Telemetry)
ROBOT_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(move|go|drive)\s+(the\s+)?(robot\s+)?(forward|backward|ahead|back)\b",
        r"\b(move|go|drive)\s+(my\s+)?robot\s+(forward|backward|ahead|back)\b",
        r"\bturn\s+(the\s+)?(robot\s+)?(left|right)\b",
        r"\b(stop|halt|freeze)\s+(the\s+)?(robot|moving|motors|drive)?\b",
        r"\b(follow|come\s+to)\s+me\b",
        r"\b(robot\s+telemetry|esp32|battery\s+level|robot\s+status)\b",
        r"\b(start|dock|park)\s+(the\s+)?robot\b",
        r"\b(arm|claw|gripper)\s+(open|close|lift|lower)\b",
    ]
]

# PC Automation & Windows Control
PC_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(open|launch|start|close|quit|kill)\s+(the\s+)?(app|application|program|software|chrome|browser|notepad|calculator|spotify|discord|vs\s*code|vscode|code|visual\s+studio\s+code|terminal|cmd)\b",
        r"\b(shut\s*down|restart|reboot|lock|sleep|hibernate)\s+(the\s+)?(computer|pc|laptop|windows|system)\b",
        r"\b(volume\s+(up|down|mute|unmute|max)|mute\s+(the\s+)?(audio|sound|volume|pc)|unmute\s+(the\s+)?(audio|sound|volume|pc)|(^|\s)mute\b|(^|\s)unmute\b)\b",
        r"\btake\s+(a\s+)?screenshot\b",
        r"\b(minimize|maximize)\s+(the\s+)?(window|all)\b",
        r"\b(play|pause|resume|next|previous)\s+(the\s+)?(music|song|track|media|audio)\b",
        r"\b(show\s+desktop|minimize\s+all|restore\s+windows|unminimize)\b",
        r"\btype\s+(text\s+)?(['\"].+['\"])\b",
    ]
]


# Real-time Web Search / Weather / News
WEB_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(weather|temperature|forecast)\b",
        r"\b(latest|breaking)\s+(news|headlines)\b",
        r"\b(stock|crypto|bitcoin|ethereum)\s+price\b",
        r"\b(search\s+(the\s+web|online|google|bing|for))\b",
        r"\b(look\s+up(\s+online)?)\b",
        r"\b(who\s+won|score\s+of|match\s+result)\b",
        r"\bwhat\s+is\s+the\s+(latest|current|price|cost)\b",
        r"\bsearch\s+for\b",
        r"\bfind\s+information\s+(on|about)\b",
        r"\b(news\s+about|tell\s+me\s+about\s+the\s+(latest|recent))\b",
    ]
]

# Persistent Memory & Personal Profile
MEMORY_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\bremember\s+(that|this)?\b",
        r"\b(don'?t|do\s+not)\s+forget\b",
        r"\bdo\s+you\s+remember\b",
        r"\bwhat\s+is\s+my\s+(name|birthday|email|address|favorite)\b",
        r"\b(save|store)\s+this\s+in\s+memory\b",
        r"\bforget\s+(that|this|everything)\b",
        r"\b(list|show)\s+(all\s+)?memories\b",
        r"\bwhat\s+do\s+you\s+(know|remember)\b",
    ]
]

# Coding / Multi-AI Pipeline
CODING_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(run|execute|test)\s+([a-zA-Z0-9_\-\.]+\.(?:py|ino|sh|bat))\b",
        r"\b(run|execute|test)\s+(the\s+)?(code|script|program)\b",
        r"\b(run|execute|test)\s+(it|this|that)\b",
        r"\b(show|view|read|inspect)\s+(the\s+)?(code|script|workspace|[a-zA-Z0-9_\-\.]+\.(?:py|ino))\b",
        r"\b(coding\s+workspace|code\s+files|my\s+code)\b",
        r"\b(write|create|generate|fix|debug|refactor)\s+([a-zA-Z0-9_\s]+)?(code|script|program|function|class|api|ino|sketch)\b",
        r"\b(python|javascript|typescript|kotlin|java|c\+\+|rust|html|css|sql)\b",
        r"\b(syntax\s+error|bug|exception|stack\s*trace)\b",
        r"\b(git\s+commit|pull\s+request|repository)\b",
    ]
]

# Vision / Camera / Multimodal
VISION_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(look\s+at|what\s+is\s+on)\s+(the\s+screen|this\s+image|this\s+photo)\b",
        r"\b(turn\s+on|open)\s+(the\s+)?(camera|webcam)\b",
        r"\b(read|scan)\s+(this\s+document|the\s+text|qr\s*code)\b",
        r"\bwhat\s+do\s+you\s+see\b",
        r"\bgesture\s+recognition\b",
        r"\b(analyze|describe|inspect)\s+(the\s+|my\s+)?screen\b",
        r"\bwhat('?s|\s+is)\s+(on\s+|visible\s+on\s+)?my\s+screen\b",
        r"\bscreen\s+(analysis|capture|shot)\b",
        r"\bwhat\s+am\s+i\s+(looking\s+at|seeing)\b",
    ]
]


# File Management
FILES_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(find|search\s+for|locate)\s+(the\s+)?(file\b|[\w\-\.]+\.\w+)",
        r"\b(open|show|browse)\s+(the\s+)?(folder|directory|downloads|documents|desktop|pictures)\b",
        r"\b(open|launch|find|show|locate|view|get)\s+(?:the\s+|my\s+)?([\w\-\s]+?\s+)?(file|doc|document|pdf|ppt|pptx|presentation|slides|sheet|excel|csv|image|photo|video|audio)\b",
        r"\b(open|show|reveal)\s+(?:the\s+|my\s+)?([\w\-\.]+\.(?:pdf|docx?|pptx?|xlsx?|txt|csv|py|json|md|png|jpg|mp4|zip))\b",
        r"\bopen\s+(?:the\s+|my\s+)?(?!app\b|camera\b|webcam\b|chrome\b|browser\b|notepad\b|calculator\b|calc\b|spotify\b|discord\b|vs\s*code\b|vscode\b|code\b|visual\s+studio\s+code\b|terminal\b|cmd\b)([\w\-\.\s]+)\b",
        r"\b(delete|move|copy|rename)\s+(the\s+)?file\b",
        r"\blist\s+(the\s+)?files\b",
    ]
]

# Creative / Documents / Presentations
CREATIVE_PATTERNS = [
    re.compile(p, re.IGNORECASE) for p in [
        r"\b(create|make|generate|build)\s+(?:an?\s+)?(presentation|powerpoint|slides|ppt)\b",
        r"\b(create|make|generate|build)\s+(?:an?\s+)?(excel|spreadsheet|sheet|workbook|csv)\b",
        r"\b(draw|generate|create)\s+(?:an?\s+)?(image|picture|graphic|logo|art)\b",
        r"\b(draft|write)\s+(?:an?\s+)?(essay|article|story|poem|email\s+pitch)\b",
    ]
]



# ============================================================
# ENTITY EXTRACTION
# ============================================================

def _extract_parameters(text: str, route: str) -> Dict[str, Any]:
    """Extract actionable payloads for tools."""
    params = {}

    if route == "pc":
        # Extract target app
        app_match = re.search(r"\b(?:open|launch|close|quit)\s+([a-zA-Z0-9\s]+)$", text, re.I)
        if app_match:
            params["target_app"] = app_match.group(1).strip()

    elif route == "web":
        # Extract search query
        query_match = re.search(r"(?:search\s+(?:the\s+web\s+for|online\s+for|for)?|look\s+up)\s+(.+)$", text, re.I)
        if query_match:
            params["search_query"] = query_match.group(1).strip()

    elif route == "memory":
        # Extract memory content
        mem_match = re.search(r"(?:remember\s+(?:that)?|store\s+that)\s+(.+)$", text, re.I)
        if mem_match:
            params["fact_to_store"] = mem_match.group(1).strip()

    return params


# ============================================================
# CORE DETECTION LOGIC
# ============================================================

def analyze_intent(message: str) -> RouteDecision:
    """
    Detailed intent analysis with entity extraction and confidence.
    """
    if not isinstance(message, str) or not message.strip():
        return RouteDecision(
            primary_route="chat",
            all_routes=["chat"],
            is_actionable=False,
            confidence=1.0
        )

    text = message.strip()
    routes: List[str] = []

    # Check for informational questions (e.g. "What is an ESP32 robot?")
    is_informational = any(p.search(text) for p in INFO_OVERRIDE_PATTERNS)

    # 1. Hardware Robot (Requires strong action or explicit command)
    if any(p.search(text) for p in ROBOT_PATTERNS):
        if not is_informational:
            routes.append("robot")

    # 2. System Intelligence (Laptop status, diagnostics, hardware metrics)
    if any(p.search(text) for p in SYSTEM_PATTERNS):
        routes.append("system")

    # 3. PC Automation
    if any(p.search(text) for p in PC_PATTERNS):
        if not is_informational:
            routes.append("pc")

    # 4. Vision / Camera
    if any(p.search(text) for p in VISION_PATTERNS):
        if not is_informational:
            routes.append("vision")

    # 5. File Management
    if any(p.search(text) for p in FILES_PATTERNS):
        if not is_informational:
            routes.append("files")

    # 6. Coding Pipeline
    if any(p.search(text) for p in CODING_PATTERNS):
        routes.append("coding")

    # 7. Creative (PPT/Image/Story)
    if any(p.search(text) for p in CREATIVE_PATTERNS):
        routes.append("creative")

    # 8. Realtime Web / News / Weather
    if any(p.search(text) for p in WEB_PATTERNS):
        routes.append("web")

    # 9. Memory Storage / Recall
    if any(p.search(text) for p in MEMORY_PATTERNS):
        routes.append("memory")

    # Default fallback to Chat
    if not routes:
        routes.append("chat")

    # If explicit search intent is detected without coding actions, prioritize web
    if "web" in routes and re.search(r"\b(search\s+(for|the\s+web|online)|google|look\s+up)\b", text, re.I):
        if not any(k in text.lower() for k in ["run", "execute", "write", "create", "code", "script"]):
            primary = "web"
        else:
            primary = min(routes, key=lambda r: ROUTE_PRIORITY.get(r, 50))
    else:
        primary = min(routes, key=lambda r: ROUTE_PRIORITY.get(r, 50))

    params = _extract_parameters(text, primary)

    return RouteDecision(
        primary_route=primary,
        all_routes=routes,
        is_actionable=primary != "chat",
        confidence=0.95 if primary != "chat" else 0.85,
        parameters=params
    )


# ============================================================
# ROUTE PRIORITY TABLE
# ============================================================

ROUTE_PRIORITY = {
    "robot": 1,
    "system": 2,
    "pc": 3,
    "vision": 4,
    "files": 5,
    "creative": 6,
    "coding": 7,
    "memory": 8,
    "web": 9,
    "chat": 99,
}


# ============================================================
# BACKWARD-COMPATIBLE INTERFACES
# ============================================================

def detect_routes(message: str) -> List[str]:
    """Returns all matched routes for a request."""
    return analyze_intent(message).all_routes


def route_message(message: str) -> str:
    """
    Main interface called by FastAPI main.py.
    Returns the single highest-priority route.
    """
    return analyze_intent(message).primary_route


# ============================================================
# ROUTER INFORMATION
# ============================================================

def router_info() -> dict:
    return {
        "name": "MA Router",
        "version": "2.1.0",
        "type": "intent_compiled_regex",
        "routes": [
            "chat",
            "robot",
            "system",
            "pc",
            "vision",
            "files",
            "coding",
            "creative",
            "web",
            "memory",
        ],
        "multi_route_detection": True,
        "parameter_extraction": True,
    }


# ============================================================
# CLI TESTER
# ============================================================

if __name__ == "__main__":
    test_queries = [
        "What is a robot?",
        "Move robot forward and turn left",
        "Open Chrome",
        "How is the weather today?",
        "Write a Python script to scrape a website",
        "Remember that my dog's name is Milo",
        "Create a presentation about artificial intelligence",
        "Look at this screenshot and tell me what is wrong",
        "Hello MA, how are you?",
    ]

    print(f"{'Query':<55} | {'Route':<10} | {'Parameters'}")
    print("-" * 85)
    for q in test_queries:
        decision = analyze_intent(q)
        print(f"{q:<55} | {decision.primary_route:<10} | {decision.parameters}")