"""
MA Capability Registry
Version: 1.0.0

Central formal registry defining what MA can actually do,
its parameters, and safety constraints.
"""

from dataclasses import dataclass, field
from enum import Enum
from typing import Dict, List, Optional, Any


class SafetyLevel(str, Enum):
    SAFE = "safe"                          # Read-only or standard operations (e.g. read file, weather)
    CONFIRMATION_REQUIRED = "confirm"     # Changes user data or executes code (e.g. overwrite file, delete)
    RESTRICTED = "restricted"              # Requires high privileges (e.g. system shutdown, hardware flash)


@dataclass
class Capability:
    id: str
    category: str
    name: str
    description: str
    safety_level: SafetyLevel
    parameters: List[str] = field(default_factory=list)
    confirmation_prompt: Optional[str] = None
    examples: List[str] = field(default_factory=list)


class CapabilityRegistry:
    """
    Registry of all verified MA capabilities.
    Prevents MA from hallucinating actions it cannot perform,
    and enforces safety checks on high-risk operations.
    """

    def __init__(self):
        self._capabilities: Dict[str, Capability] = {}
        self._register_default_capabilities()

    def register(self, capability: Capability) -> None:
        self._capabilities[capability.id] = capability

    def get(self, capability_id: str) -> Optional[Capability]:
        return self._capabilities.get(capability_id)

    def list_all(self) -> List[Capability]:
        return list(self._capabilities.values())

    def list_by_category(self, category: str) -> List[Capability]:
        cat_lower = category.lower()
        return [c for c in self._capabilities.values() if c.category.lower() == cat_lower]

    def is_safe(self, capability_id: str) -> bool:
        cap = self.get(capability_id)
        if not cap:
            return False
        return cap.safety_level == SafetyLevel.SAFE

    def requires_confirmation(self, capability_id: str) -> bool:
        cap = self.get(capability_id)
        if not cap:
            return True
        return cap.safety_level in (SafetyLevel.CONFIRMATION_REQUIRED, SafetyLevel.RESTRICTED)

    def summary_markdown(self) -> str:
        """Returns clean markdown breakdown of all active capabilities."""
        categories: Dict[str, List[Capability]] = {}
        for c in self._capabilities.values():
            categories.setdefault(c.category.upper(), []).append(c)

        lines = ["# MA Capability Registry\n"]
        for cat, caps in sorted(categories.items()):
            lines.append(f"### {cat}")
            for c in caps:
                safety_tag = "[CONFIRM] " if c.safety_level != SafetyLevel.SAFE else ""
                lines.append(f"- {safety_tag}**{c.name}** (`{c.id}`): {c.description}")
            lines.append("")
        return "\n".join(lines)

    def _register_default_capabilities(self):
        defaults = [
            # --- SYSTEM INTELLIGENCE ---
            Capability(
                id="system.telemetry",
                category="System",
                name="Hardware Telemetry",
                description="Live diagnostics for CPU, GPU (RTX 5070), RAM, storage, battery, and top apps.",
                safety_level=SafetyLevel.SAFE,
                examples=["How is my laptop doing?", "Laptop status", "Check battery and CPU"]
            ),

            # --- PC AUTOMATION ---
            Capability(
                id="pc.launch_app",
                category="PC",
                name="Launch Application",
                description="Opens supported Windows desktop applications (Chrome, VS Code, Notepad, etc.).",
                safety_level=SafetyLevel.SAFE,
                parameters=["app_name"],
                examples=["Open Chrome", "Open VS Code", "Launch Calculator"]
            ),
            Capability(
                id="pc.volume_control",
                category="PC",
                name="Audio Volume Control",
                description="Adjusts Windows master volume (mute, unmute, volume up, volume down).",
                safety_level=SafetyLevel.SAFE,
                parameters=["action"],
                examples=["Mute the volume", "Unmute", "Volume up"]
            ),
            Capability(
                id="pc.lock_screen",
                category="PC",
                name="Lock Workstation",
                description="Instantly locks the Windows user session.",
                safety_level=SafetyLevel.SAFE,
                examples=["Lock the computer", "Lock screen"]
            ),
            Capability(
                id="pc.screenshot",
                category="PC",
                name="Capture Screenshot",
                description="Takes a full desktop screenshot and saves it to Pictures/Screenshots.",
                safety_level=SafetyLevel.SAFE,
                examples=["Take a screenshot"]
            ),

            # --- FILE MANAGEMENT ---
            Capability(
                id="files.search",
                category="Files",
                name="Multi-Drive File Search",
                description="Fast multi-drive file search across Windows user directories and code workspaces.",
                safety_level=SafetyLevel.SAFE,
                parameters=["query"],
                examples=["Find main.py", "Search for report.pdf"]
            ),
            Capability(
                id="files.open_folder",
                category="Files",
                name="Open Directory",
                description="Opens common Windows folders (Downloads, Documents, Desktop) in File Explorer.",
                safety_level=SafetyLevel.SAFE,
                parameters=["folder_name"],
                examples=["Open Downloads", "Open Desktop"]
            ),
            Capability(
                id="files.reveal",
                category="Files",
                name="Reveal in Explorer",
                description="Highlights a specific file in Windows File Explorer.",
                safety_level=SafetyLevel.SAFE,
                parameters=["file_path"],
                examples=["Show main.py in folder"]
            ),

            # --- CODING AGENT ---
            Capability(
                id="coding.inspect_workspace",
                category="Coding",
                name="Inspect Workspace",
                description="Lists active coding projects, recent files, and scripts in C:\\python code.",
                safety_level=SafetyLevel.SAFE,
                examples=["Show coding workspace", "Show my code files"]
            ),
            Capability(
                id="coding.read_file",
                category="Coding",
                name="Read Code File",
                description="Reads the contents and line count of a specific script or file.",
                safety_level=SafetyLevel.SAFE,
                parameters=["filename"],
                examples=["View coding.py", "Show code in script.py"]
            ),
            Capability(
                id="coding.run_script",
                category="Coding",
                name="Execute Python Script",
                description="Executes a Python script in a controlled subprocess and captures stdout/stderr.",
                safety_level=SafetyLevel.CONFIRMATION_REQUIRED,
                parameters=["script_name"],
                confirmation_prompt="Are you sure you want to execute this script?",
                examples=["Run coding.py", "Execute test.py"]
            ),
            Capability(
                id="coding.generate_code",
                category="Coding",
                name="Generate & Save Code",
                description="Generates production code, verifies syntax, and writes it directly to disk.",
                safety_level=SafetyLevel.SAFE,
                parameters=["topic", "filename"],
                examples=["Write a python script for motor speed test and save as motor_test.py"]
            ),

            # --- PERSISTENT MEMORY ---
            Capability(
                id="memory.store",
                category="Memory",
                name="Store Fact",
                description="Stores a permanent fact or user preference in SQLite.",
                safety_level=SafetyLevel.SAFE,
                parameters=["key", "value"],
                examples=["Remember that my robot is MA", "Remember my name is Amith"]
            ),
            Capability(
                id="memory.recall",
                category="Memory",
                name="Recall Fact",
                description="Retrieves a saved fact or preference from SQLite.",
                safety_level=SafetyLevel.SAFE,
                parameters=["key"],
                examples=["What is my name", "What is my robot called"]
            ),
            Capability(
                id="memory.list_all",
                category="Memory",
                name="List All Memories",
                description="Displays all currently stored memories and facts.",
                safety_level=SafetyLevel.SAFE,
                examples=["List all memories", "What do you remember"]
            ),
            Capability(
                id="memory.forget",
                category="Memory",
                name="Delete Memory",
                description="Deletes a specific memory record from SQLite.",
                safety_level=SafetyLevel.CONFIRMATION_REQUIRED,
                parameters=["key"],
                confirmation_prompt="Are you sure you want to permanently delete this memory?",
                examples=["Forget my robot name"]
            ),

            # --- WEB & WEATHER ---
            Capability(
                id="web.weather",
                category="Web",
                name="Live Weather",
                description="Fetches real-time weather conditions, temperature in Celsius, and humidity.",
                safety_level=SafetyLevel.SAFE,
                parameters=["city"],
                examples=["What is the weather in Hyderabad", "Weather in Delhi"]
            ),
            Capability(
                id="web.search",
                category="Web",
                name="Google Web Search",
                description="Opens a browser tab with a targeted search query.",
                safety_level=SafetyLevel.SAFE,
                parameters=["query"],
                examples=["Search online for ESP32 TB6612FNG wiring"]
            ),

            # --- PHYSICAL ROBOT ---
            Capability(
                id="robot.move",
                category="Robot",
                name="Locomotion Command",
                description="Dispatches validated movement commands (forward, backward, left, right, stop) to ESP32.",
                safety_level=SafetyLevel.SAFE,
                parameters=["command"],
                examples=["Move robot forward", "Turn left", "Stop robot"]
            ),
            Capability(
                id="robot.telemetry",
                category="Robot",
                name="Robot Telemetry",
                description="Queries battery and sensor readings from the ESP32 bridge.",
                safety_level=SafetyLevel.SAFE,
                examples=["Robot status", "Robot battery level"]
            ),

            # --- VISION ---
            Capability(
                id="vision.inspect",
                category="Vision",
                name="Camera Frame Inspection",
                description="Receives and processes visual metadata (faces, obstacles) from phone camera.",
                safety_level=SafetyLevel.SAFE,
                examples=["What do you see?", "Look at the screen"]
            ),

            # --- CREATIVE SYNTHESIS ---
            Capability(
                id="creative.presentation",
                category="Creative",
                name="Generate PowerPoint Deck",
                description="Creates multi-slide PowerPoint presentations (.pptx) with structured outlines and styling.",
                safety_level=SafetyLevel.SAFE,
                parameters=["topic"],
                examples=["Create a presentation about AI", "Make a powerpoint on cyber security"]
            ),
            Capability(
                id="creative.spreadsheet",
                category="Creative",
                name="Generate Excel Spreadsheet",
                description="Creates styled Excel workbooks (.xlsx) with formulas, summary totals, and formatting.",
                safety_level=SafetyLevel.SAFE,
                parameters=["topic"],
                examples=["Create a spreadsheet for budget", "Make an excel sheet for sales"]
            ),
        ]

        for cap in defaults:
            self.register(cap)


# Singleton instance
capability_registry = CapabilityRegistry()
