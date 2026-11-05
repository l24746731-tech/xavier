"""
MA Tool Executor
Version 3.2

Production-grade execution layer for MA routes on Windows:
- Fully non-blocking (asyncio.to_thread wrappers for disk/network/subprocess I/O)
- Native Windows volume, media, screenshot, and URI-based app launcher
- File engine with stem-matching (finds 'report.pdf' when searching 'report')
- "Show in Folder" explorer selection support
- Persistent SQLite memory engine (facts, recall, list, forget)
- Resilient wttr.in weather with live Google search
- ESP32 HTTP robot bridge with safety timeouts
"""

import os
import re
import json
import sqlite3
import asyncio
import datetime
import subprocess
import webbrowser
import ctypes
import shutil
from pathlib import Path
from typing import Any, Dict, List, Optional
import time
import urllib.request
import urllib.parse
import urllib.error

from core.verifier import verifier, APP_PROCESS_MAP

try:
    from tools.creative_engine import creative_engine
except ImportError:
    try:
        from creative_engine import creative_engine
    except ImportError:
        creative_engine = None


# ============================================================
# CONFIGURATION
# ============================================================

ROBOT_IP = os.getenv("ROBOT_IP", "10.88.20.150")

MEMORY_DB = Path(
    os.getenv(
        "MA_MEMORY_DB",
        str(Path(__file__).resolve().parent.parent / "ma_memory.db")
    )
)

IGNORED_SYSTEM_DIRS = {
    "$recycle.bin", "system volume information", "windows", "program files",
    "program files (x86)", "programdata", "appdata", ".git", "node_modules",
    "venv", ".venv", "__pycache__", "recovery", "msocache", "$windows.~bt"
}

# Opening these through Windows file associations can execute code or follow an
# untrusted shortcut. Files are searchable, but MA never launches them via the
# document-opening route.
UNSAFE_FILE_LAUNCH_EXTENSIONS = {
    ".bat", ".cmd", ".com", ".exe", ".jar", ".js", ".lnk", ".msi",
    ".ps1", ".reg", ".scr", ".url", ".vbs",
}


# ============================================================
# EXECUTOR CLASS
# ============================================================

class ToolExecutor:
    """Central non-blocking dispatcher and execution engine for MA tools."""

    def __init__(self):
        self.available_tools = {
            "robot": self.execute_robot,
            "system": self.execute_system,
            "pc": self.execute_pc,
            "web": self.execute_web,
            "files": self.execute_files,
            "memory": self.execute_memory,
            "coding": self.execute_coding,
            "vision": self.execute_vision,
            "creative": self.execute_creative,
        }
        self._init_memory_db()

    def _init_memory_db(self):
        """Initializes the persistent memory SQLite database schema."""
        try:
            MEMORY_DB.parent.mkdir(parents=True, exist_ok=True)
            with sqlite3.connect(MEMORY_DB) as conn:
                conn.execute("""
                    CREATE TABLE IF NOT EXISTS memories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        key TEXT UNIQUE NOT NULL,
                        value TEXT NOT NULL,
                        category TEXT DEFAULT 'general',
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                """)
                conn.commit()
        except Exception:
            pass

    @staticmethod
    def _is_safe_file_to_open(target_path: Path) -> tuple[bool, Optional[str]]:
        """Allow document launches while preventing association-based code execution."""
        if target_path.is_dir():
            return True, None
        extension = target_path.suffix.lower()
        if extension in UNSAFE_FILE_LAUNCH_EXTENSIONS:
            return False, (
                f"'{target_path.name}' is a potentially executable or shortcut file "
                f"({extension}) and cannot be launched through MA's file tool."
            )
        return True, None

    async def execute(
        self,
        route: str,
        message: str,
        parameters: Optional[Dict[str, Any]] = None,
    ) -> Dict[str, Any]:
        """Execute a routed MA task without blocking the FastAPI event loop."""
        parameters = parameters or {}
        handler = self.available_tools.get(route)

        if not handler:
            return {
                "route": route,
                "status": "error",
                "message": f"No execution handler registered for route '{route}'.",
                "data": {},
            }

        try:
            return await handler(message=message, parameters=parameters)
        except Exception as e:
            return {
                "route": route,
                "status": "error",
                "message": f"Execution failed in {route} tool: {str(e)}",
                "data": {"exception": type(e).__name__},
            }

    # ========================================================
    # 1. ROBOT TOOL (ESP32 HTTP Bridge)
    # ========================================================

    async def execute_robot(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """Dispatches verified locomotion commands to the ESP32 bridge (non-blocking)."""
        command = parameters.get("command")

        if not command:
            text = message.lower()
            if any(k in text for k in ["forward", "front", "ahead"]):
                command = "forward"
            elif any(k in text for k in ["back", "reverse"]):
                command = "backward"
            elif "left" in text:
                command = "left"
            elif "right" in text:
                command = "right"
            elif any(k in text for k in ["stop", "halt", "wait"]):
                command = "stop"
            elif "dance" in text:
                command = "dance"
            elif any(k in text for k in ["status", "battery"]):
                command = "status"

        allowed_commands = {
            "forward", "backward", "left", "right", "stop",
            "head_up", "head_down", "dance", "status"
        }

        if command not in allowed_commands:
            return {
                "route": "robot",
                "status": "invalid_command",
                "message": f"Command '{command}' is not in the allowed robot instruction set.",
                "data": {"allowed": sorted(list(allowed_commands))},
            }

        # Use a proper query encoder even though commands are allow-listed.
        # It keeps the bridge request construction safe if the protocol grows.
        url = f"http://{ROBOT_IP}/control?{urllib.parse.urlencode({'cmd': command})}"

        def _send_request():
            req = urllib.request.Request(url, method="GET")
            with urllib.request.urlopen(req, timeout=2.0) as resp:
                return resp.read().decode("utf-8")

        try:
            resp_data = await asyncio.to_thread(_send_request)
            acknowledged, device_status = self._robot_response_acknowledged(resp_data)
            if not acknowledged:
                return {
                    "route": "robot",
                    "status": "failed",
                    "message": f"Robot bridge rejected '{command}'; MA did not treat the command as completed.",
                    "data": {
                        "command": command,
                        "device_response": resp_data,
                        "device_status": device_status,
                    },
                }
            return {
                "route": "robot",
                "status": "success",
                "message": f"Robot bridge acknowledged '{command}'.",
                "data": {
                    "command": command,
                    "device_response": resp_data,
                    "device_status": device_status,
                },
            }
        except urllib.error.URLError as e:
            return {
                "route": "robot",
                "status": "unreachable",
                "message": f"Robot bridge at {ROBOT_IP} is unreachable. Check power and Wi-Fi.",
                "data": {"command": command, "error": str(e.reason)},
            }
        except Exception as e:
            return {
                "route": "robot",
                "status": "failed",
                "message": f"Error dispatching to robot: {str(e)}",
                "data": {"command": command},
            }

    @staticmethod
    def _robot_response_acknowledged(response: str) -> tuple[bool, Optional[str]]:
        """Interpret common ESP32 bridge acknowledgements without guessing motion success."""
        text = (response or "").strip()
        if not text:
            return False, "empty_response"

        try:
            payload = json.loads(text)
        except json.JSONDecodeError:
            normalized = text.lower()
            if normalized in {"ok", "success", "accepted", "ack"}:
                return True, normalized
            if any(word in normalized for word in ("error", "fail", "reject", "invalid")):
                return False, normalized
            # Older ESP32 firmware may return a human-readable acknowledgement.
            return True, "legacy_text_response"

        if not isinstance(payload, dict):
            return False, "invalid_json_response"

        status = str(payload.get("status", "")).lower()
        if payload.get("success") is False or status in {"error", "failed", "failure", "rejected", "invalid"}:
            return False, status or "rejected"
        if payload.get("success") is True or status in {"ok", "success", "accepted", "acknowledged"}:
            return True, status or "success"
        # A structured response with no explicit acknowledgement is ambiguous.
        return False, status or "missing_acknowledgement"

    # ========================================================
    # 2. PC TOOL (Windows Automation & Native Controls)
    # ========================================================

    def _find_installed_vscode(self) -> Optional[Path]:
        """
        Locates the installed VS Code executable (Code.exe).
        Explicitly rejects any installer executables (e.g. VSCodeUserSetup*.exe).
        Searches:
        - %LOCALAPPDATA%\\Programs\\Microsoft VS Code\\Code.exe
        - %ProgramFiles%\\Microsoft VS Code\\Code.exe
        - %ProgramFiles(x86)%\\Microsoft VS Code\\Code.exe
        - %USERPROFILE%\\AppData\\Local\\Programs\\Microsoft VS Code\\Code.exe
        - PATH via shutil.which('code.cmd') or shutil.which('Code.exe')
        """
        candidates: List[Path] = []

        local_app = os.environ.get("LOCALAPPDATA", "")
        if local_app:
            candidates.append(Path(local_app) / "Programs" / "Microsoft VS Code" / "Code.exe")

        prog_files = os.environ.get("ProgramFiles", "")
        if prog_files:
            candidates.append(Path(prog_files) / "Microsoft VS Code" / "Code.exe")

        prog_files_x86 = os.environ.get("ProgramFiles(x86)", "")
        if prog_files_x86:
            candidates.append(Path(prog_files_x86) / "Microsoft VS Code" / "Code.exe")

        user_prof = os.environ.get("USERPROFILE", "")
        if user_prof:
            candidates.append(Path(user_prof) / "AppData" / "Local" / "Programs" / "Microsoft VS Code" / "Code.exe")

        cmd_path = shutil.which("code.cmd") or shutil.which("code") or shutil.which("Code.exe")
        if cmd_path:
            p = Path(cmd_path).resolve()
            if p.name.lower() == "code.exe":
                candidates.append(p)
            elif p.parent.name.lower() == "bin":
                candidates.append(p.parent.parent / "Code.exe")

        for cand in candidates:
            try:
                if cand.exists() and cand.is_file():
                    cand_name = cand.name.lower()
                    # Explicit installer rejection
                    if any(k in cand_name for k in ["setup", "install", "installer", "patch"]):
                        continue
                    if cand_name == "code.exe":
                        return cand.resolve()
            except Exception:
                continue

        return None

    async def execute_pc(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """Controls Windows actions: volume, screen lock, screenshots, and apps."""
        action = parameters.get("action")
        target = parameters.get("target_app") or parameters.get("target") or parameters.get("app", "")
        text = message.lower()

        # Volume Controls (SendKeys)
        if "mute" in text:
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject WScript.Shell).SendKeys([char]173)"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "message": "Toggled volume mute.",
                "data": {"action": "volume_mute"},
            }

        if any(k in text for k in ["volume up", "louder", "increase volume"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "1..5 | ForEach-Object { (New-Object -ComObject WScript.Shell).SendKeys([char]175) }"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "message": "Increased volume.",
                "data": {"action": "volume_up"},
            }

        if any(k in text for k in ["volume down", "quieter", "decrease volume"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "1..5 | ForEach-Object { (New-Object -ComObject WScript.Shell).SendKeys([char]174) }"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "message": "Decreased volume.",
                "data": {"action": "volume_down"},
            }

        # Media Controls (Play/Pause, Next, Previous)
        if any(k in text for k in ["play music", "pause music", "pause audio", "resume music", "play track", "pause track"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject WScript.Shell).SendKeys([char]179)"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "action": "media_play_pause",
                "message": "Toggled media play/pause.",
                "data": {"action": "media_play_pause"},
            }

        if any(k in text for k in ["next song", "next track"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject WScript.Shell).SendKeys([char]176)"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "action": "media_next",
                "message": "Skipped to next track.",
                "data": {"action": "media_next"},
            }

        if any(k in text for k in ["previous song", "previous track"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject WScript.Shell).SendKeys([char]177)"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "action": "media_prev",
                "message": "Returned to previous track.",
                "data": {"action": "media_prev"},
            }

        # Show Desktop / Minimize All Windows
        if any(k in text for k in ["show desktop", "minimize all", "minimize windows"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject Shell.Application).MinimizeAll()"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "action": "minimize_all",
                "message": "Minimized all windows to show desktop.",
                "data": {"action": "minimize_all"},
            }

        if any(k in text for k in ["restore windows", "unminimize"]):
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command",
                 "(New-Object -ComObject Shell.Application).UndoMinimizeALL()"],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "action": "undo_minimize",
                "message": "Restored minimized windows.",
                "data": {"action": "undo_minimize"},
            }

        # Screen Lock
        if action == "lock" or "lock pc" in text or "lock screen" in text:
            await asyncio.to_thread(
                subprocess.run,
                ["rundll32.exe", "user32.dll,LockWorkStation"],
                check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "message": "Windows workstation has been locked.",
                "data": {"action": "lock"},
            }

        # Screenshot (Native .NET Graphics)
        if action == "screenshot" or "screenshot" in text:
            screenshots_dir = Path.home() / "Pictures" / "Screenshots"
            screenshots_dir.mkdir(parents=True, exist_ok=True)
            timestamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
            file_path = screenshots_dir / f"screenshot_{timestamp}.png"

            ps_script = f"""
            Add-Type -AssemblyName System.Windows.Forms,System.Drawing
            $bounds = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
            $bmp = New-Object System.Drawing.Bitmap $bounds.Width, $bounds.Height
            $g = [System.Drawing.Graphics]::FromImage($bmp)
            $g.CopyFromScreen($bounds.Location, [System.Drawing.Point]::Empty, $bounds.Size)
            $bmp.Save('{str(file_path)}', [System.Drawing.Imaging.ImageFormat]::Png)
            $g.Dispose()
            $bmp.Dispose()
            """
            await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command", ps_script],
                capture_output=True, text=True, check=False
            )
            return {
                "route": "pc",
                "status": "success",
                "message": f"Captured screenshot to {file_path.name}",
                "data": {"path": str(file_path), "file_name": file_path.name},
            }

        # Application definitions & path mappings
        app_map = {
            "notepad": "notepad.exe",
            "calc": "calc.exe",
            "calculator": "calc.exe",
            "vscode": "code",
            "code": "code",
            "chrome": "chrome.exe",
            "edge": "msedge.exe",
            "msedge": "msedge.exe",
            "explorer": "explorer.exe",
            "file explorer": "explorer.exe",
            "powerpoint": r"C:\Program Files\Microsoft Office\root\Office16\POWERPNT.EXE",
            "excel": r"C:\Program Files\Microsoft Office\root\Office16\EXCEL.EXE",
            "word": r"C:\Program Files\Microsoft Office\root\Office16\WINWORD.EXE",
            "terminal": "wt.exe",
            "cmd": "cmd.exe",
        }
        uri_protocols = {
            "settings": "ms-settings:",
            "store": "ms-windows-store:",
        }

        # Application Close / Kill
        is_close_request = action in ["close_app", "close", "kill", "terminate"] or any(
            k in text for k in ["close app", "close ", "kill ", "terminate ", "quit "]
        )
        if is_close_request:
            target_close = target or parameters.get("target_app") or parameters.get("app") or parameters.get("name")
            if not target_close:
                for a_key in app_map.keys():
                    if a_key in text:
                        target_close = a_key
                        break
            if not target_close:
                m_close = re.search(r"(?:close|kill|terminate|quit)\s+([a-zA-Z0-9_\-]+)", text)
                if m_close:
                    target_close = m_close.group(1).lower()

            if target_close:
                target_clean = str(target_close).strip().lower()
                exe_list = APP_PROCESS_MAP.get(target_clean, [app_map.get(target_clean, f"{target_clean}.exe")])
                if isinstance(exe_list, str):
                    exe_list = [exe_list]

                for exe_item in exe_list:
                    exe_file = Path(exe_item).name
                    try:
                        subprocess.run(["taskkill", "/F", "/IM", exe_file], capture_output=True, text=True, check=False)
                    except Exception:
                        pass

                await asyncio.sleep(0.5)
                v_res = verifier.verify_app_stopped(target_clean) if hasattr(verifier, "verify_app_stopped") else verifier.verify_app_running(target_clean)
                is_closed = v_res.verified if hasattr(verifier, "verify_app_stopped") else not v_res.verified
                return {
                    "route": "pc",
                    "status": "success" if is_closed else "partial",
                    "action": "close_app",
                    "message": f"Closed application '{target_clean}'.",
                    "data": {"app": target_clean, "closed": is_closed, "verification": v_res.to_dict()},
                }

        # Application Launch
        is_open_request = (
            action in ["open_app", "launch_app", "open", "launch", "start"]
            or any(k in text for k in ["open ", "launch ", "start "])
            or bool(target)
        )
        if is_open_request or any(k in text for k in app_map.keys()):
            app_to_open = target
            if not app_to_open:
                for app_key in sorted(app_map.keys(), key=len, reverse=True):
                    if app_key in text:
                        app_to_open = app_key
                        break
            if not app_to_open:
                m_open = re.search(r"(?:open|launch|start)\s+([a-zA-Z0-9_\-]+)", text)
                if m_open:
                    app_to_open = m_open.group(1).lower()

            if app_to_open:
                app_to_open = str(app_to_open).strip().lower()

                # 1. Special Handling: VS Code
                if app_to_open in ["vscode", "code", "vs code", "visual studio code"]:
                    folder_arg = parameters.get("path") or parameters.get("folder") or parameters.get("project_path")
                    if not folder_arg:
                        m_path = re.search(r"(?:in|at|folder|path)\s+([a-zA-Z]:\\[^\s]+)", text)
                        if m_path:
                            folder_arg = m_path.group(1)

                    code_path = Path(os.environ.get("LOCALAPPDATA", "")) / "Programs" / "Microsoft VS Code" / "Code.exe"
                    cmd = [str(code_path) if code_path.exists() else "code"]
                    if folder_arg:
                        p_obj = Path(folder_arg).resolve()
                        p_obj.mkdir(parents=True, exist_ok=True)
                        cmd.append(str(p_obj))

                    subprocess.Popen(cmd, shell=False)

                    v_res = None
                    for _ in range(10):
                        v_res = verifier.verify_app_running("vscode")
                        if v_res.verified:
                            break
                        await asyncio.sleep(0.3)

                    if v_res and v_res.verified:
                        return {
                            "route": "pc",
                            "status": "success",
                            "action": "launch_app",
                            "message": f"Launched and verified VS Code (Code.exe running). {v_res.message}",
                            "data": {"app": "vscode", "executable": str(code_path), "verification": v_res.to_dict()},
                        }
                    else:
                        return {
                            "route": "pc",
                            "status": "failed",
                            "action": "launch_app",
                            "message": f"Launched Code.exe, but Code.exe was not detected in Windows tasklist within 3 seconds: {v_res.message if v_res else ''}",
                            "data": {"app": "vscode", "executable": str(code_path), "verification": v_res.to_dict() if v_res else {}},
                        }

                # 2. General Applications: Launch & Process Verification
                launch_err = None
                if app_to_open in uri_protocols:
                    try:
                        os.startfile(uri_protocols[app_to_open])
                    except Exception as e:
                        launch_err = str(e)
                else:
                    exe_target = app_map.get(app_to_open, f"{app_to_open}.exe")
                    try:
                        subprocess.Popen([exe_target], shell=False)
                    except Exception as e:
                        launch_err = str(e)

                v_res = None
                for _ in range(10):
                    v_res = verifier.verify_app_running(app_to_open)
                    if v_res.verified:
                        break
                    await asyncio.sleep(0.3)

                if v_res and v_res.verified:
                    return {
                        "route": "pc",
                        "status": "success",
                        "action": "launch_app",
                        "message": f"Launched and verified '{app_to_open}' ({v_res.message}).",
                        "data": {"app": app_to_open, "verification": v_res.to_dict()},
                    }
                else:
                    err_detail = f" (Spawn error: {launch_err})" if launch_err else ""
                    return {
                        "route": "pc",
                        "status": "failed",
                        "action": "launch_app",
                        "message": f"Failed to verify application process for '{app_to_open}': {v_res.message if v_res else 'Process not found'}{err_detail}",
                        "data": {"app": app_to_open, "verification": v_res.to_dict() if v_res else {}},
                    }

        # Battery Status
        if "battery" in text or "power" in text:
            ps_battery = "Get-CimInstance Win32_Battery | Select-Object EstimatedChargeRemaining, BatteryStatus | ConvertTo-Json"
            proc = await asyncio.to_thread(
                subprocess.run,
                ["powershell", "-NoProfile", "-Command", ps_battery],
                capture_output=True, text=True, check=False
            )
            if proc.returncode == 0 and proc.stdout.strip():
                try:
                    b_data = json.loads(proc.stdout)
                    pct = b_data.get("EstimatedChargeRemaining", "Unknown")
                    return {
                        "route": "pc",
                        "status": "success",
                        "message": f"Current battery level is {pct}%.",
                        "data": b_data,
                    }
                except json.JSONDecodeError:
                    pass

        return {
            "route": "pc",
            "status": "unhandled",
            "message": "Recognized PC route, but could not determine action (volume, lock, screenshot, apps).",
            "data": {"raw_message": message},
        }

    # ========================================================
    # 2b. SYSTEM TOOL (Hardware Telemetry & Laptop Intelligence)
    # ========================================================

    async def execute_system(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """Collects real-time hardware telemetry: CPU, GPU, RAM, Disk, Battery, and Top Processes."""

        def _get_telemetry():
            telemetry = {}

            # 1. RAM via ctypes GlobalMemoryStatusEx (ultra-fast, ~0.1ms)
            class MEMORYSTATUSEX(ctypes.Structure):
                _fields_ = [
                    ("dwLength", ctypes.c_ulong),
                    ("dwMemoryLoad", ctypes.c_ulong),
                    ("ullTotalPhys", ctypes.c_ulonglong),
                    ("ullAvailPhys", ctypes.c_ulonglong),
                    ("ullTotalPageFile", ctypes.c_ulonglong),
                    ("ullAvailPageFile", ctypes.c_ulonglong),
                    ("ullTotalVirtual", ctypes.c_ulonglong),
                    ("ullAvailVirtual", ctypes.c_ulonglong),
                    ("sullAvailExtendedVirtual", ctypes.c_ulonglong),
                ]

            try:
                stat = MEMORYSTATUSEX()
                stat.dwLength = ctypes.sizeof(MEMORYSTATUSEX)
                ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(stat))
                total_ram_gb = round(stat.ullTotalPhys / (1024**3), 2)
                avail_ram_gb = round(stat.ullAvailPhys / (1024**3), 2)
                used_ram_gb = round(total_ram_gb - avail_ram_gb, 2)
                ram_percent = stat.dwMemoryLoad
                telemetry["ram"] = {
                    "total_gb": total_ram_gb,
                    "used_gb": used_ram_gb,
                    "free_gb": avail_ram_gb,
                    "percent": ram_percent,
                }
            except Exception as e:
                telemetry["ram"] = {"error": str(e)}

            # 2. Disk Storage (C: Drive) via shutil
            try:
                total, used, free = shutil.disk_usage("C:\\")
                telemetry["storage"] = {
                    "total_gb": round(total / (1024**3), 1),
                    "used_gb": round(used / (1024**3), 1),
                    "free_gb": round(free / (1024**3), 1),
                    "percent": round((used / total) * 100, 1),
                }
            except Exception as e:
                telemetry["storage"] = {"error": str(e)}

            # 3. Battery via SYSTEM_POWER_STATUS
            class SYSTEM_POWER_STATUS(ctypes.Structure):
                _fields_ = [
                    ("ACLineStatus", ctypes.c_byte),
                    ("BatteryFlag", ctypes.c_byte),
                    ("BatteryLifePercent", ctypes.c_byte),
                    ("SystemStatusFlag", ctypes.c_byte),
                    ("BatteryLifeTime", ctypes.c_ulong),
                    ("BatteryFullLifeTime", ctypes.c_ulong),
                ]

            try:
                sps = SYSTEM_POWER_STATUS()
                ctypes.windll.kernel32.GetSystemPowerStatus(ctypes.byref(sps))
                ac_status = "Plugged In" if sps.ACLineStatus == 1 else "On Battery"
                battery_pct = sps.BatteryLifePercent if sps.BatteryLifePercent <= 100 else None
                telemetry["battery"] = {
                    "percent": battery_pct,
                    "ac_status": ac_status,
                }
            except Exception as e:
                telemetry["battery"] = {"error": str(e)}

            # 4. GPU via nvidia-smi
            try:
                res = subprocess.run(
                    [
                        "nvidia-smi",
                        "--query-gpu=name,utilization.gpu,temperature.gpu,memory.used,memory.total",
                        "--format=csv,noheader,nounits",
                    ],
                    capture_output=True,
                    text=True,
                    timeout=2.0,
                    check=False,
                )
                if res.returncode == 0 and res.stdout.strip():
                    parts = [p.strip() for p in res.stdout.strip().split(",")]
                    telemetry["gpu"] = {
                        "name": parts[0],
                        "load_percent": int(parts[1]),
                        "temp_c": int(parts[2]),
                        "mem_used_mb": int(parts[3]),
                        "mem_total_mb": int(parts[4]),
                    }
            except Exception:
                telemetry["gpu"] = None

            # 5. CPU & Top Processes via PowerShell
            try:
                ps_cmd = (
                    "$cpu = (Get-CimInstance Win32_Processor).LoadPercentage; "
                    "$top = Get-Process | Sort-Object WorkingSet64 -Descending | Select-Object -First 3 | "
                    "ForEach-Object { [PSCustomObject]@{name=$_.Name; ram_mb=[math]::Round($_.WorkingSet64/1MB, 1)} }; "
                    "[PSCustomObject]@{cpu=$cpu; top_processes=$top} | ConvertTo-Json"
                )
                proc = subprocess.run(
                    ["powershell", "-NoProfile", "-Command", ps_cmd],
                    capture_output=True,
                    text=True,
                    timeout=3.0,
                    check=False,
                )
                if proc.returncode == 0 and proc.stdout.strip():
                    ps_data = json.loads(proc.stdout)
                    telemetry["cpu_percent"] = ps_data.get("cpu", 0)
                    telemetry["top_processes"] = ps_data.get("top_processes", [])
            except Exception:
                telemetry["cpu_percent"] = "N/A"
                telemetry["top_processes"] = []

            return telemetry

        data = await asyncio.to_thread(_get_telemetry)

        # Build clean natural summary message for phone display
        lines = ["💻 **OMEN Laptop Diagnostics:**"]
        if "cpu_percent" in data and data["cpu_percent"] != "N/A":
            lines.append(f"- **CPU Load:** {data['cpu_percent']}%")

        ram = data.get("ram", {})
        if "used_gb" in ram and "total_gb" in ram:
            lines.append(
                f"- **RAM:** {ram['used_gb']} GB / {ram['total_gb']} GB used ({ram.get('percent', 0)}%)"
            )

        gpu = data.get("gpu")
        if gpu:
            lines.append(
                f"- **GPU:** {gpu['name']} ({gpu['temp_c']}°C, {gpu['load_percent']}% load)"
            )

        storage = data.get("storage", {})
        if "used_gb" in storage and "free_gb" in storage:
            lines.append(
                f"- **Storage (C:):** {storage['used_gb']} GB used, {storage['free_gb']} GB free ({storage.get('percent', 0)}%)"
            )

        battery = data.get("battery", {})
        if battery.get("percent") is not None:
            lines.append(
                f"- **Battery:** {battery['percent']}% ({battery.get('ac_status', 'Unknown')})"
            )

        top = data.get("top_processes", [])
        if top:
            proc_strs = [f"{p['name']} ({p['ram_mb']} MB)" for p in top]
            lines.append(f"- **Top Apps:** {', '.join(proc_strs)}")

        summary_msg = "\n".join(lines)

        return {
            "route": "system",
            "status": "success",
            "message": summary_msg,
            "data": data,
        }

    # ========================================================
    # 3. MEMORY TOOL (Persistent SQLite Engine)
    # ========================================================

    async def execute_memory(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """Stores, recalls, forgets, or lists persistent memories (non-blocking)."""
        text = message.strip()
        now_str = datetime.datetime.now().isoformat()

        def _db_ops():
            # List All Memories
            if re.search(r"\b(list|show|all memories|what do you know)\b", text, re.I):
                with sqlite3.connect(MEMORY_DB) as conn:
                    cursor = conn.cursor()
                    cursor.execute("SELECT key, value, category FROM memories ORDER BY id DESC LIMIT 20")
                    rows = cursor.fetchall()
                return ("list", rows)

            # Forget Memory
            forget_match = re.search(r"(?:forget|delete memory for|remove)\s+(.+)", text, re.I)
            if forget_match:
                key_to_forget = forget_match.group(1).strip().strip(".?")
                if not parameters.get("confirmed", False):
                    return ("confirmation_required", key_to_forget)
                with sqlite3.connect(MEMORY_DB) as conn:
                    cursor = conn.cursor()
                    cursor.execute("DELETE FROM memories WHERE key LIKE ?", (f"%{key_to_forget}%",))
                    deleted = cursor.rowcount
                    conn.commit()
                return ("forget", (key_to_forget, deleted))

            # Store Memory
            remember_match = re.search(
                r"(?:remember that|remember|save|note that)\s+([a-zA-Z0-9_\s]+?)\s+(?:is|are|has|=)\s+(.+)",
                text, re.I
            )
            if remember_match:
                key = remember_match.group(1).strip()
                val = remember_match.group(2).strip().strip(".")
                with sqlite3.connect(MEMORY_DB) as conn:
                    cursor = conn.cursor()
                    cursor.execute("""
                        INSERT INTO memories (key, value, category, created_at, updated_at)
                        VALUES (?, ?, 'facts', ?, ?)
                        ON CONFLICT(key) DO UPDATE SET
                            value = excluded.value,
                            updated_at = excluded.updated_at
                    """, (key, val, now_str, now_str))
                    conn.commit()
                return ("remember", (key, val))

            # Direct Fact Store fallback (e.g. "remember that test passed")
            direct_store = re.search(r"(?:remember that|remember|save|note that)\s+(.+)", text, re.I)
            if direct_store and not re.search(r"\b(?:what|where|who|list|recall|do you)\b", text, re.I):
                fact = direct_store.group(1).strip().strip(".")
                words = fact.split()
                key = words[0] if len(words) > 1 else fact
                val = " ".join(words[1:]) if len(words) > 1 else "noted"
                with sqlite3.connect(MEMORY_DB) as conn:
                    cursor = conn.cursor()
                    cursor.execute("""
                        INSERT INTO memories (key, value, category, created_at, updated_at)
                        VALUES (?, ?, 'facts', ?, ?)
                        ON CONFLICT(key) DO UPDATE SET
                            value = excluded.value,
                            updated_at = excluded.updated_at
                    """, (key, val, now_str, now_str))
                    conn.commit()
                return ("remember", (key, val))

            # Recall Specific Memory
            recall_match = re.search(
                r"(?:what is|what's|where is|recall|tell me about)\s+(?:my\s+)?([a-zA-Z0-9_\s]+)",
                text, re.I
            )
            q_key = recall_match.group(1).strip().strip("?.") if recall_match else text.strip().strip("?.")
            with sqlite3.connect(MEMORY_DB) as conn:
                cursor = conn.cursor()
                cursor.execute("SELECT key, value FROM memories WHERE key = ? COLLATE NOCASE", (q_key,))
                row = cursor.fetchone()
                if not row:
                    cursor.execute("SELECT key, value FROM memories WHERE key LIKE ? LIMIT 1", (f"%{q_key}%",))
                    row = cursor.fetchone()
            return ("recall", (q_key, row))

        op, res = await asyncio.to_thread(_db_ops)

        if op == "confirmation_required":
            return {
                "route": "memory",
                "status": "confirmation_required",
                "action": "memory.forget",
                "message": (
                    f"Deleting memories matching '{res}' is permanent. "
                    "Repeat the request with confirmed=true to continue."
                ),
                "data": {"key": res},
            }

        if op == "list":
            if not res:
                return {
                    "route": "memory",
                    "status": "success",
                    "message": "Your persistent memory database is currently empty.",
                    "data": {"memories": []},
                }
            items = [{"key": r[0], "value": r[1], "category": r[2]} for r in res]
            summary = "\n".join([f"- **{i['key']}**: {i['value']}" for i in items])
            return {
                "route": "memory",
                "status": "success",
                "message": f"Here is what I remember:\n{summary}",
                "data": {"memories": items},
            }

        elif op == "forget":
            key_f, count = res
            if count > 0:
                return {
                    "route": "memory",
                    "status": "success",
                    "message": f"Forgot memory matching '{key_f}'.",
                    "data": {"deleted_count": count},
                }
            return {
                "route": "memory",
                "status": "not_found",
                "message": f"No memory record found for '{key_f}'.",
                "data": {},
            }

        elif op == "remember":
            k, v = res
            return {
                "route": "memory",
                "status": "success",
                "message": f"I've remembered: **{k}** is {v}.",
                "data": {"key": k, "value": v},
            }

        elif op == "recall":
            q_key, row = res
            if row:
                return {
                    "route": "memory",
                    "status": "success",
                    "message": f"Your {row[0]} is: {row[1]}",
                    "data": {"key": row[0], "value": row[1]},
                }
            return {
                "route": "memory",
                "status": "not_found",
                "message": f"I don't have any record of '{q_key}' in memory.",
                "data": {"query": q_key},
            }

    # ========================================================
    # 4. WEB TOOL (Live Weather, Real Search Results, News)
    # ========================================================

    async def execute_web(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """
        Live web capabilities:
        - Weather: wttr.in JSON API with structured data
        - Real Search: DuckDuckGo Instant Answer API returns actual text results
        - News: DuckDuckGo topic search with related results
        - Stock/Crypto: DuckDuckGo instant answer for price queries
        Falls back to opening browser only if API returns no content.
        """
        text = message.strip()
        text_lower = text.lower()

        # ------------------------------------------------
        # 1. Weather Check (wttr.in JSON API)
        # ------------------------------------------------
        if any(w in text_lower for w in ["weather", "forecast", "temperature"]):
            city_match = re.search(r"\b(?:in|at|for)\s+([a-zA-Z\s]+)", text, re.I)
            city = city_match.group(1).strip().strip("?") if city_match else ""
            encoded_city = urllib.parse.quote(city) if city else ""
            url = f"https://wttr.in/{encoded_city}?format=j1"

            def _fetch_weather():
                req = urllib.request.Request(url, headers={"User-Agent": "curl/7.68.0"})
                with urllib.request.urlopen(req, timeout=5.0) as resp:
                    return json.loads(resp.read().decode("utf-8"))

            try:
                weather_json = await asyncio.to_thread(_fetch_weather)
                curr = weather_json["current_condition"][0]
                temp_c = curr.get("temp_C")
                feels = curr.get("FeelsLikeC")
                desc = curr.get("weatherDesc", [{}])[0].get("value", "")
                humidity = curr.get("humidity")
                wind_kmph = curr.get("windspeedKmph")
                loc = city.title() if city else "your current location"

                msg = (
                    f"🌤 **Weather in {loc}:**\n"
                    f"- Condition: {desc}\n"
                    f"- Temperature: {temp_c}°C (feels like {feels}°C)\n"
                    f"- Humidity: {humidity}%\n"
                    f"- Wind: {wind_kmph} km/h"
                )
                return {
                    "route": "web",
                    "status": "success",
                    "message": msg,
                    "data": {
                        "location": loc,
                        "temperature_c": temp_c,
                        "feels_like_c": feels,
                        "condition": desc,
                        "humidity": humidity,
                        "wind_kmph": wind_kmph,
                    },
                }
            except Exception:
                # Text fallback
                try:
                    def _fetch_text():
                        fb_url = f"https://wttr.in/{encoded_city}?format=%C+%t+%h+humidity"
                        req = urllib.request.Request(fb_url, headers={"User-Agent": "curl/7.68.0"})
                        with urllib.request.urlopen(req, timeout=4.0) as resp:
                            return resp.read().decode("utf-8").strip()

                    clean_text = await asyncio.to_thread(_fetch_text)
                    return {
                        "route": "web",
                        "status": "success",
                        "message": f"🌤 Current weather: {clean_text}",
                        "data": {"raw": clean_text},
                    }
                except Exception as ex:
                    return {
                        "route": "web",
                        "status": "failed",
                        "message": f"Could not retrieve weather data ({str(ex)}).",
                        "data": {},
                    }

        # ------------------------------------------------
        # 2. Real Search via DuckDuckGo Instant Answer API
        # ------------------------------------------------
        clean_query = re.sub(
            r"^(search\s+(the\s+web\s+for|online\s+for|for|google\s+for)?|google|look\s+up(\s+online)?)\s+",
            "", text, flags=re.I
        ).strip()

        def _ddg_instant_answer(query: str) -> dict:
            """Query DuckDuckGo Instant Answer API for real results."""
            ddg_url = f"https://api.duckduckgo.com/?q={urllib.parse.quote(query)}&format=json&no_html=1&skip_disambig=1"
            req = urllib.request.Request(
                ddg_url,
                headers={"User-Agent": "MA-Assistant/0.4.0"}
            )
            with urllib.request.urlopen(req, timeout=5.0) as resp:
                return json.loads(resp.read().decode("utf-8"))

        try:
            ddg_data = await asyncio.to_thread(_ddg_instant_answer, clean_query)

            abstract = ddg_data.get("AbstractText", "").strip()
            abstract_source = ddg_data.get("AbstractSource", "")
            answer = ddg_data.get("Answer", "").strip()
            definition = ddg_data.get("Definition", "").strip()
            answer_type = ddg_data.get("AnswerType", "")
            related_topics = ddg_data.get("RelatedTopics", [])[:4]

            result_parts = []

            if answer:
                result_parts.append(f"**Answer:** {answer}")
            elif abstract:
                result_parts.append(f"**{abstract_source}:** {abstract}")
            elif definition:
                result_parts.append(f"**Definition:** {definition}")

            if related_topics:
                related_lines = []
                for t in related_topics:
                    if isinstance(t, dict) and t.get("Text"):
                        related_lines.append(f"• {t['Text'][:120]}")
                if related_lines:
                    result_parts.append("**Related:**\n" + "\n".join(related_lines))

            if result_parts:
                reply_msg = f"🔍 **Search: '{clean_query}'**\n\n" + "\n\n".join(result_parts)
                return {
                    "route": "web",
                    "status": "success",
                    "message": reply_msg,
                    "data": {
                        "query": clean_query,
                        "source": abstract_source,
                        "answer": answer or abstract or definition,
                        "answer_type": answer_type,
                        "related_count": len(related_lines) if related_topics else 0,
                    },
                }
        except Exception:
            pass

        # Fallback: open browser
        search_url = f"https://www.google.com/search?q={urllib.parse.quote(clean_query)}"
        webbrowser.open(search_url)

        return {
            "route": "web",
            "status": "success",
            "message": f"🔍 Opened web search for: **'{clean_query}'**\n(No instant answer available — browser opened with Google results.)",
            "data": {"query": clean_query, "url": search_url, "browser_opened": True},
        }


    def _launch_and_verify_file(self, target_path: Path) -> Dict[str, Any]:
        """
        Launches a file using reliable Windows mechanisms, waits briefly, and verifies
        that the target application process (e.g. POWERPNT.EXE for ppt/pptx) actually
        started in the Windows tasklist before returning SUCCESS.
        If launch fails or process does not start, returns FAILED with the error diagnostic.
        Do not report 'opened' merely because the file was found or Start-Process was called.
        """
        if not target_path.exists():
            return {
                "route": "files",
                "status": "failed",
                "action": "open_file",
                "message": f"Cannot open: file '{target_path.name}' does not exist on disk.",
                "data": {"path": str(target_path)},
            }

        resolved = target_path.resolve()
        is_dir = resolved.is_dir()
        ext = resolved.suffix.lower()
        item_type = "folder" if is_dir else "file"

        safe_to_open, safety_message = self._is_safe_file_to_open(resolved)
        if not safe_to_open:
            return {
                "route": "files",
                "status": "blocked",
                "action": "open_file",
                "message": safety_message,
                "data": {"path": str(resolved), "extension": ext},
            }

        launch_error = None
        # 1. Launch via reliable Windows mechanism
        try:
            os.startfile(str(resolved))
        except Exception as exc:
            launch_error = str(exc)

        # 2. Specialized direct invocation fallback for PowerPoint
        if ext in [".ppt", ".pptx"]:
            time.sleep(0.4)
            quick_check = verifier.verify_file_launch(resolved, timeout_seconds=0.8)
            if not quick_check.verified:
                known_ppt_exes = [
                    r"C:\Program Files\Microsoft Office\Root\Office16\POWERPNT.EXE",
                    r"C:\Program Files (x86)\Microsoft Office\Root\Office16\POWERPNT.EXE",
                    r"C:\Program Files\Microsoft Office\Office16\POWERPNT.EXE",
                ]
                for p_exe in known_ppt_exes:
                    if os.path.exists(p_exe):
                        try:
                            subprocess.Popen([p_exe, str(resolved)])
                            break
                        except Exception as e:
                            launch_error = str(e)

        # 3. Wait briefly and strictly verify process is running in Windows tasklist
        v_res = verifier.verify_file_launch(resolved, timeout_seconds=3.0)

        if not v_res.verified:
            err_detail = f" (Launch error: {launch_error})" if launch_error else ""
            return {
                "route": "files",
                "status": "failed",
                "action": f"open_{item_type}",
                "message": f"Failed to verify {item_type} process started for '{resolved.name}': {v_res.message}{err_detail}",
                "data": {"path": str(resolved), "verification": v_res.to_dict()},
            }

        return {
            "route": "files",
            "status": "success",
            "action": f"open_{item_type}",
            "message": f"Found and verified opened {item_type}: {resolved.name} ({v_res.message})",
            "data": {
                "opened": {
                    "name": resolved.name,
                    "path": str(resolved),
                    "is_dir": is_dir,
                    "size_bytes": resolved.stat().st_size if not is_dir else None,
                },
                "verification": v_res.to_dict(),
            },
        }

    # ========================================================
    # 5. FILES TOOL (High-Speed Search with Stem Matching)
    # ========================================================

    async def execute_files(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """
        High-speed Windows file/folder search and open engine.
        Features:
        - Instant shortcut folders (Downloads, Documents, Desktop, etc.)
        - Direct path resolution (O(1))
        - Stem matching (searching 'budget' matches 'budget.xlsx')
        - 'Show in folder' (explorer.exe /select,"path")
        - Threaded to prevent blocking FastAPI
        """
        text = message.strip()
        text_lower = text.lower()
        user_home = Path.home()

        # 1. Folder Shortcuts
        folder_shortcuts = {
            "downloads": user_home / "Downloads",
            "documents": user_home / "Documents",
            "desktop": user_home / "Desktop",
            "pictures": user_home / "Pictures",
            "videos": user_home / "Videos",
            "music": user_home / "Music",
            "onedrive documents": user_home / "OneDrive" / "Documents",
        }

        for name, pth in folder_shortcuts.items():
            if (
                pth.exists()
                and re.search(
                    rf"\b(?:open|show|browse)\s+(?:the\s+)?{re.escape(name)}\b",
                    text_lower,
                )
            ):
                try:
                    os.startfile(str(pth))
                    return {
                        "route": "files",
                        "status": "success",
                        "action": "open_folder",
                        "message": f"Opened {name.title()} in File Explorer.",
                        "data": {"path": str(pth), "type": "folder"},
                    }
                except Exception as exc:
                    return {
                        "route": "files",
                        "status": "error",
                        "action": "open_folder",
                        "message": f"Found {pth}, but could not open it: {exc}",
                        "data": {"path": str(pth)},
                    }

        # 2. Extract Target Query
        target = str(parameters.get("target", "") or "").strip()
        if not target:
            cleaned = re.sub(
                r"^(?:find|search|where\s+is|locate|open|look\s+for|show\s+me|show|reveal)"
                r"\s+(?:(?:the|my)\s+)?(?:file|folder|directory)?\s*",
                "",
                text,
                flags=re.I,
            ).strip().strip("\"'")

            cleaned = re.sub(
                r"\s+(?:file|folder|directory)\s*$",
                "",
                cleaned,
                flags=re.I,
            ).strip()
            target = cleaned

        if not target:
            return {
                "route": "files",
                "status": "error",
                "action": "find_file",
                "message": "Please specify a file or folder name to search for.",
                "data": {},
            }

        target_lower = target.lower().strip()

        # Guard: If user query targets an application rather than a document/file, delegate to execute_pc
        known_apps = [
            "visual studio code", "vs code", "vscode", "code",
            "chrome", "google chrome", "browser",
            "notepad", "calculator", "calc",
            "spotify", "discord",
            "terminal", "windows terminal", "powershell", "cmd"
        ]
        if target_lower in known_apps or any(re.search(rf"\b{re.escape(app)}\b", target_lower) for app in known_apps):
            return await self.execute_pc(message, parameters={"target_app": target})

        # 3. Direct / Absolute Path Check (Instant)
        direct_target = Path(target)
        if (
            re.match(r"^[A-Za-z]:[\\/]", target)
            or target.startswith("\\\\")
            or direct_target.exists()
        ):
            try:
                resolved = direct_target.resolve()
                if resolved.exists():
                    if text_lower.startswith("open") or " open " in f" {text_lower} ":
                        return self._launch_and_verify_file(resolved)

                    item_type = "folder" if resolved.is_dir() else "file"
                    return {
                        "route": "files",
                        "status": "success",
                        "action": "find_file",
                        "message": f"Found {item_type}: {resolved}",
                        "data": {
                            "matches": [{
                                "name": resolved.name,
                                "path": str(resolved),
                                "is_dir": resolved.is_dir(),
                                "size_bytes": resolved.stat().st_size if resolved.is_file() else None,
                            }]
                        },
                    }
            except (OSError, PermissionError):
                pass

        target_lower = target.lower()

        # Extension alias mapping for natural language file queries (e.g. 'sih ppt', 'budget excel')
        ext_aliases = {
            "ppt": [".pptx", ".ppt"],
            "pptx": [".pptx", ".ppt"],
            "powerpoint": [".pptx", ".ppt"],
            "presentation": [".pptx", ".ppt"],
            "slides": [".pptx", ".ppt"],
            "pdf": [".pdf"],
            "doc": [".docx", ".doc"],
            "docx": [".docx", ".doc"],
            "word": [".docx", ".doc"],
            "excel": [".xlsx", ".xls", ".csv"],
            "sheet": [".xlsx", ".xls", ".csv"],
            "sheets": [".xlsx", ".xls", ".csv"],
            "spreadsheet": [".xlsx", ".xls", ".csv"],
            "xlsx": [".xlsx", ".xls"],
            "csv": [".csv"],
            "image": [".png", ".jpg", ".jpeg"],
            "photo": [".png", ".jpg", ".jpeg"],
            "video": [".mp4", ".mkv", ".avi"],
            "audio": [".mp3", ".wav"],
            "python": [".py"],
            "script": [".py", ".bat", ".sh", ".ps1"],
            "text": [".txt", ".md"],
        }

        raw_words = target.split()
        target_exts: List[str] = []
        target_keywords: List[str] = []
        for w in raw_words:
            wl = w.lower().strip()
            if wl in ext_aliases:
                target_exts.extend(ext_aliases[wl])
            else:
                target_keywords.append(wl)

        if not target_keywords and target_exts:
            target_keywords = [w.lower().strip() for w in raw_words]

        # 4. Search Workspaces & Drives (Threaded)
        def _sync_find_files():
            known_locations = [
                user_home / "Desktop",
                user_home / "Downloads",
                user_home / "Documents",
                user_home / "Pictures",
                user_home / "Videos",
                user_home / "OneDrive",
                Path(r"C:\python code"),
                Path(r"C:\IIT GUWAHATI 1"),
                Path(__file__).resolve().parent.parent,
            ]

            roots: List[Path] = []
            seen_roots = set()

            for loc in known_locations:
                try:
                    if not loc.exists():
                        continue
                    key = str(loc.resolve()).lower()
                    if key not in seen_roots:
                        roots.append(loc)
                        seen_roots.add(key)
                except (OSError, PermissionError):
                    continue

            exact_matches: List[Dict[str, Any]] = []
            partial_matches: List[Dict[str, Any]] = []
            seen_match_paths = set()
            MAX_RESULTS = 10
            MAX_EXACT = 10
            MAX_DEPTH_PRIORITY = 3
            MAX_DEPTH_DRIVE = 4

            def inspect_entry(entry_path: Path) -> None:
                try:
                    resolved = entry_path.resolve()
                    key = str(resolved).lower()
                    if key in seen_match_paths:
                        return

                    name = entry_path.name
                    name_lower = name.lower()
                    stem_lower = entry_path.stem.lower()
                    ext_lower = entry_path.suffix.lower()

                    # Explicit installer rejection: Ignore setup / installer executables when searching user files
                    if ext_lower == ".exe":
                        is_installer = bool(re.search(r"(?:setup|installer|install|patch)", name_lower))
                        if is_installer and not any(k in target_lower for k in ["setup", "installer", "install"]):
                            return

                    mtime = 0.0
                    try:
                        mtime = entry_path.stat().st_mtime
                    except Exception:
                        pass

                    item_info = {
                        "name": name,
                        "path": str(resolved),
                        "is_dir": entry_path.is_dir(),
                        "size_bytes": entry_path.stat().st_size if entry_path.is_file() else None,
                        "mtime": mtime,
                    }

                    # Matches exact name or exact stem (e.g. searching 'report' matches 'report.docx')
                    is_exact = (name_lower == target_lower or stem_lower == target_lower)
                    has_all_keywords = bool(target_keywords and all(k in stem_lower for k in target_keywords))
                    ext_match = (ext_lower in target_exts) if target_exts else True

                    if is_exact:
                        exact_matches.append(item_info)
                        seen_match_paths.add(key)
                    elif has_all_keywords and ext_match:
                        exact_matches.append(item_info)
                        seen_match_paths.add(key)
                    elif has_all_keywords or target_lower in name_lower or (target_keywords and any(k in stem_lower for k in target_keywords)):
                        partial_matches.append(item_info)
                        seen_match_paths.add(key)
                except (OSError, PermissionError):
                    return

            def scan_root(root: Path, max_depth: int) -> None:
                try:
                    for current_root, dirs, files in os.walk(str(root), topdown=True):
                        current = Path(current_root)

                        try:
                            depth = len(current.relative_to(root).parts)
                        except ValueError:
                            depth = max_depth + 1

                        if depth >= max_depth:
                            dirs[:] = []

                        # Prune system & junk directories
                        dirs[:] = [
                            d for d in dirs
                            if d.lower() not in IGNORED_SYSTEM_DIRS
                            and not d.startswith(".")
                        ]

                        for d in dirs:
                            inspect_entry(current / d)
                            if len(exact_matches) >= MAX_EXACT:
                                return

                        for f in files:
                            inspect_entry(current / f)
                            if len(exact_matches) >= MAX_EXACT:
                                return
                except (PermissionError, OSError):
                    return

            # Priority Scan
            for root in roots:
                scan_root(root, MAX_DEPTH_PRIORITY)
                if exact_matches:
                    break

            # Fallback All-Drive Scan
            if not exact_matches:
                available_drives = [
                    Path(f"{letter}:\\")
                    for letter in "CDEFGHIJKLMNOPQRSTUVWXYZ"
                    if os.path.exists(f"{letter}:\\")
                ]

                known_root_keys = {str(p.resolve()).lower() for p in roots if p.exists()}

                for drive in available_drives:
                    drive_key = str(drive.resolve()).lower()
                    # Skip drive if it is literally identical to an already scanned root
                    if drive_key in known_root_keys:
                        continue

                    scan_root(drive, MAX_DEPTH_DRIVE)
                    if exact_matches:
                        break

            # Sort matches so newest files are prioritized
            exact_matches.sort(key=lambda x: x.get("mtime", 0.0), reverse=True)
            partial_matches.sort(key=lambda x: x.get("mtime", 0.0), reverse=True)
            return (exact_matches + partial_matches)[:MAX_RESULTS]

        all_matches = await asyncio.to_thread(_sync_find_files)

        # 5. Not Found
        if not all_matches:
            return {
                "route": "files",
                "status": "not_found",
                "action": "find_file",
                "message": (
                    f"No file or folder matching '{target}' was found "
                    "in your workspaces or searched drive locations."
                ),
                "data": {"query": target},
            }

        best_match = all_matches[0]

        # 6. "Show in Folder" / Reveal Action
        if any(w in text_lower for w in ["show in folder", "reveal in explorer", "locate in folder"]):
            await asyncio.to_thread(
                subprocess.run,
                ["explorer.exe", f"/select,{best_match['path']}"],
                check=False
            )
            return {
                "route": "files",
                "status": "success",
                "action": "reveal_file",
                "message": f"Selected and highlighted {best_match['name']} in File Explorer.",
                "data": {"path": best_match["path"]},
            }

        # 7. Auto-open if "open" requested
        if text_lower.startswith("open") or re.search(r"\bopen\b", text_lower):
            res = self._launch_and_verify_file(Path(best_match["path"]))
            res.setdefault("data", {})
            res["data"]["total_matches"] = len(all_matches)
            res["data"]["matches"] = all_matches
            return res

        # 8. List Formatted Results
        summary = "\n".join([
            f"- {'📁' if m['is_dir'] else '📄'} **{m['name']}** (`{m['path']}`)"
            for m in all_matches
        ])

        return {
            "route": "files",
            "status": "success",
            "action": "find_file",
            "message": f"Found {len(all_matches)} match(es) for '{target}':\n{summary}",
            "data": {"matches": all_matches},
        }

    # ========================================================
    # 6. CODING, VISION & CREATIVE SUBSYSTEM HOOKS
    # ========================================================

    async def execute_coding(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """
        MA Coding Agent.
        Supports:
        - Running scripts ('run coding.py', 'test script.py')
        - Viewing code ('view coding.py', 'show code in coding.py')
        - Generating & saving code ('write a python script for...', 'create code for...')
        - Listing workspace files ('show coding workspace', 'list code files')
        """
        text = message.strip()
        text_lower = text.lower()
        code_dir = Path(r"C:\python code")
        code_dir.mkdir(parents=True, exist_ok=True)

        def _sync_coding():
            # 1. Run / Execute Script
            run_match = re.search(r"\b(?:run|execute|test)\s+([a-zA-Z0-9_\-\.]+\.(?:py|ino|sh|bat))\b", text, re.I)
            run_it_match = re.search(r"\b(?:run|execute|test)\s+(?:it|this|that|the\s+code|the\s+script)\b", text, re.I)
            if (run_match or run_it_match) and not any(k in text_lower for k in ["create", "write", "generate", "build", "make"]):
                if not parameters.get("confirmed", False):
                    return {
                        "status": "confirmation_required",
                        "action": "coding.run",
                        "message": "Script execution can run arbitrary code. Repeat the request with confirmed=true to execute it.",
                        "data": {},
                    }
                if run_match:
                    script_name = run_match.group(1).strip()
                    target_path = code_dir / script_name
                    if not target_path.exists():
                        target_path = Path(__file__).resolve().parent.parent / script_name
                else:
                    py_files = sorted(code_dir.glob("*.py"), key=lambda f: f.stat().st_mtime, reverse=True)
                    if not py_files:
                        return {
                            "status": "not_found",
                            "message": f"No Python scripts found in {code_dir} to execute.",
                            "data": {"searched_dir": str(code_dir)},
                        }
                    target_path = py_files[0]
                    script_name = target_path.name

                if not target_path.exists():
                    return {
                        "status": "not_found",
                        "message": f"Script '{script_name}' was not found in {code_dir}.",
                        "data": {"searched_dir": str(code_dir)},
                    }

                try:
                    res = subprocess.run(
                        ["py", "-3.12", str(target_path)],
                        capture_output=True,
                        text=True,
                        timeout=15.0,
                        check=False,
                    )
                    out = res.stdout.strip()
                    err = res.stderr.strip()
                    v_res = verifier.verify_script_result(res.returncode, out, err)
                    status_str = "Passed" if v_res.verified else "Failed"
                    msg = f"Executed {script_name} ({status_str} - exit code {res.returncode}):\n"
                    if out:
                        msg += f"Output:\n```\n{out[:600]}\n```"
                    if err:
                        msg += f"\nErrors:\n```\n{err[:600]}\n```"
                    return {
                        "status": "success" if v_res.verified else "failed",
                        "message": msg,
                        "data": {
                            "stdout": out,
                            "stderr": err,
                            "returncode": res.returncode,
                            "verification": v_res.to_dict(),
                        },
                    }
                except subprocess.TimeoutExpired:
                    return {
                        "status": "timeout",
                        "message": f"Execution of {script_name} timed out after 15 seconds.",
                        "data": {},
                    }
                except Exception as e:
                    return {
                        "status": "failed",
                        "message": f"Failed to execute {script_name}: {str(e)}",
                        "data": {},
                    }

            # 2. View / Read Script
            read_match = re.search(
                r"\b(?:view|read|show|open|cat|inspect)\s+(?:the\s+code\s+(?:in|of)\s+)?([a-zA-Z0-9_\-\.]+\.(?:py|ino|json|txt|md))\b",
                text,
                re.I,
            )
            if read_match:
                file_name = read_match.group(1).strip()
                target_path = code_dir / file_name
                if target_path.exists():
                    content = target_path.read_text(encoding="utf-8", errors="replace")
                    return {
                        "status": "success",
                        "message": f"📄 **{file_name}** ({len(content.splitlines())} lines):\n```python\n{content[:800]}\n```",
                        "data": {"path": str(target_path), "content": content},
                    }

            # 3. Create / Write / Generate Code (with mandatory execution if requested)
            gen_match = re.search(
                r"\b(?:write|create|generate|make|build|save)\s+(?:a\s+)?(?:code|script|program|function|class|python\s+file|file)?\s*(?:for|to|that)?\s*(.+)",
                text,
                re.I,
            )
            if gen_match and not any(k in text_lower for k in ["list", "status", "workspace", "what do you have"]):
                raw_topic = gen_match.group(1).strip()
                wants_run = bool(
                    re.search(r"\b(?:and|then)\s+(?:run|execute|test)\s+(?:it|the\s+code|the\s+script)?\b", text, re.I)
                    or re.search(r"\b(?:run|execute|test)\s+(?:it|this|that|the\s+code|the\s+script)\b", text, re.I)
                    or parameters.get("run", False)
                )

                prompt_topic = re.sub(
                    r"\b(?:and|then)\s+(?:run|execute|test)\s+(?:it|the\s+code|the\s+script)?\b.*$",
                    "",
                    raw_topic,
                    flags=re.I
                ).strip()
                if not prompt_topic:
                    prompt_topic = raw_topic

                # Extract target filename if specified
                name_match = re.search(
                    r"(?:save\s+(?:it\s+)?as|named|called|file)\s+([a-zA-Z0-9_\-\.]+\.(?:py|ino|cpp|h))",
                    text,
                    re.I,
                )
                if name_match:
                    filename = name_match.group(1).strip()
                elif "esp32" in prompt_topic.lower() or "arduino" in prompt_topic.lower():
                    filename = "esp32_control.ino"
                elif "hello" in prompt_topic.lower() and "ma" in prompt_topic.lower():
                    filename = "hello_ma.py"
                else:
                    first_word = prompt_topic.split()[0].lower() if prompt_topic.split() else "robot"
                    clean_name = re.sub(r"[^a-zA-Z0-9_]+", "_", first_word)
                    filename = f"{clean_name[:15]}_script.py"

                save_path = code_dir / filename
                if save_path.exists() and not parameters.get("confirmed", False):
                    return {
                        "status": "confirmation_required",
                        "action": "coding.write",
                        "message": f"'{filename}' already exists and would be overwritten. Repeat the request with confirmed=true to replace it.",
                        "data": {"file": filename, "path": str(save_path)},
                    }
                if wants_run and not parameters.get("confirmed", False):
                    return {
                        "status": "confirmation_required",
                        "action": "coding.run",
                        "message": "Generating and executing code can run arbitrary code. Repeat the request with confirmed=true to continue.",
                        "data": {"file": filename, "path": str(save_path)},
                    }

                # Check if this is robot / firmware code
                is_robot_request = any(w in prompt_topic.lower() for w in [
                    "robot", "esp32", "motor", "sensor", "line follower", "arduino", "tb6612", "tb6612fng", "pwm", "mecanum"
                ])

                try:
                    from robot.profile import get_active_profile
                    active_profile = get_active_profile()
                    hw_constraint = "\n" + active_profile.to_system_prompt_constraint() if is_robot_request else ""
                except Exception:
                    hw_constraint = ""

                # Ask Ollama for code
                ollama_url = "http://127.0.0.1:11434/api/chat"
                system_instruction = (
                    "You are MA's Coding Agent. Write concise, clean, production-ready, well-commented code. "
                    "Output the complete code inside a standard code block (```python or ```cpp) followed by a 1-sentence summary. "
                    "Do not waste tokens on lengthy disclaimers."
                    f"{hw_constraint}"
                )

                payload = {
                    "model": "qwen3:8b",
                    "stream": False,
                    "options": {
                        "num_predict": 2048,
                        "temperature": 0.2,
                    },
                    "messages": [
                        {
                            "role": "system",
                            "content": system_instruction,
                        },
                        {
                            "role": "user",
                            "content": f"Write code for: {prompt_topic}. Target filename: {filename}",
                        },
                        {
                            "role": "assistant",
                            "content": "<think>\nReady to generate code.\n</think>\n",
                        },
                    ],
                }
                try:
                    req = urllib.request.Request(
                        ollama_url,
                        data=json.dumps(payload).encode("utf-8"),
                        headers={"Content-Type": "application/json"},
                    )
                    with urllib.request.urlopen(req, timeout=120.0) as resp:
                        resp_json = json.loads(resp.read().decode("utf-8"))
                        msg_obj = resp_json.get("message", {})
                        generated_reply = msg_obj.get("content", "").strip()
                        if not generated_reply and msg_obj.get("thinking"):
                            generated_reply = msg_obj.get("thinking", "")

                    code_block_match = re.search(r"```(?:[a-zA-Z0-9_\+\-]+)?\n(.*?)```", generated_reply, re.DOTALL)
                    code_to_save = code_block_match.group(1).strip() if code_block_match else generated_reply

                    # Fallback for simple hello ma if model output is empty
                    if not code_to_save and "hello" in prompt_topic.lower() and "ma" in prompt_topic.lower():
                        code_to_save = 'print("hello ma")'

                    save_path.write_text(code_to_save, encoding="utf-8")

                    # Verify file saved
                    v_save = verifier.verify_file_saved(save_path, min_bytes=5)
                    if not v_save.verified:
                        return {
                            "status": "failed",
                            "message": f"Failed to verify file saved: {v_save.message}",
                            "data": {"file": filename, "path": str(save_path), "verification": v_save.to_dict()},
                        }

                    # MANDATORY EXECUTION IF REQUESTED
                    if wants_run:
                        exec_res = subprocess.run(
                            ["py", "-3.12", str(save_path)],
                            capture_output=True,
                            text=True,
                            timeout=15.0,
                            check=False,
                        )
                        out = exec_res.stdout.strip()
                        err = exec_res.stderr.strip()
                        ret_code = exec_res.returncode
                        v_exec = verifier.verify_script_result(ret_code, out, err)

                        if not v_exec.verified or ret_code != 0:
                            return {
                                "status": "failed",
                                "message": (
                                    f"❌ **Generated `{filename}` but Execution Failed (Exit code {ret_code}):**\n"
                                    f"```\n{err if err else out}\n```"
                                ),
                                "data": {
                                    "file": filename,
                                    "path": str(save_path),
                                    "stdout": out,
                                    "stderr": err,
                                    "returncode": ret_code,
                                    "verification": v_exec.to_dict(),
                                },
                            }

                        return {
                            "status": "success",
                            "message": (
                                f"✅ **Generated & Executed:** `{filename}` in `C:\\python code` (Exit code: 0)\n\n"
                                f"**Execution Output:**\n```\n{out}\n```"
                            ),
                            "data": {
                                "file": filename,
                                "path": str(save_path),
                                "stdout": out,
                                "stderr": err,
                                "returncode": ret_code,
                                "verification": v_exec.to_dict(),
                            },
                        }

                    lines_count = len(code_to_save.splitlines())
                    return {
                        "status": "success",
                        "message": (
                            f"✅ **Generated & Saved Code:** `{filename}` in `C:\\python code` ({lines_count} lines) (Verified: {v_save.details.get('size_bytes', 0)} bytes)\n\n"
                            f"Preview:\n```python\n{code_to_save[:400]}\n...\n```"
                        ),
                        "data": {"file": filename, "path": str(save_path), "lines": lines_count, "code": code_to_save},
                    }
                except Exception as e:
                    return {
                        "status": "failed",
                        "message": f"Failed in coding pipeline: {str(e)}",
                        "data": {},
                    }

            # 4. Default: Inspect Workspace
            files = sorted([f.name for f in code_dir.glob("*") if f.is_file()])
            files_str = "\n".join([f"- 📄 {f}" for f in files[:8]]) if files else "No files yet."
            return {
                "status": "success",
                "message": f"💻 **Coding Workspace:** `C:\\python code`\n**Recent Files:**\n{files_str}",
                "data": {"workspace": str(code_dir), "files": files},
            }

        return await asyncio.to_thread(_sync_coding)

    async def execute_vision(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """
        MA Vision Pipeline.
        Captures the OMEN screen (screenshot), then sends it to a
        multimodal Ollama model for analysis and returns the visual
        understanding as a text response.

        Supported queries:
        - "what do you see" / "look at the screen"
        - "what is on the screen"
        - "read the text on screen"
        - "what app is open"
        - "describe what's on screen"
        """
        text = message.strip()
        text_lower = text.lower()

        def _sync_vision():
            # 1. Take screenshot using Windows API (mss / ctypes / PIL fallback)
            screenshot_path = None
            try:
                import ctypes
                import tempfile
                # Try using Windows screenshot via PowerShell (reliable on Windows 11)
                tmp_dir = Path(tempfile.gettempdir())
                screenshot_path = tmp_dir / "ma_vision_capture.png"

                result = subprocess.run(
                    [
                        "powershell", "-NoProfile", "-Command",
                        (
                            "Add-Type -AssemblyName System.Windows.Forms; "
                            "$screen = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; "
                            "$bmp = New-Object System.Drawing.Bitmap $screen.Width, $screen.Height; "
                            "$g = [System.Drawing.Graphics]::FromImage($bmp); "
                            "$g.CopyFromScreen($screen.Location, [System.Drawing.Point]::Empty, $screen.Size); "
                            f"$bmp.Save('{str(screenshot_path)}'); "
                            "$g.Dispose(); $bmp.Dispose()"
                        )
                    ],
                    capture_output=True,
                    text=True,
                    timeout=10.0,
                )

                if not screenshot_path.exists() or screenshot_path.stat().st_size < 1000:
                    raise RuntimeError("Screenshot file missing or empty")

            except Exception as e:
                return {
                    "status": "failed",
                    "message": f"Could not capture screenshot: {str(e)}",
                    "data": {},
                }

            # 2. Load screenshot as base64 for Ollama multimodal
            try:
                import base64
                img_bytes = screenshot_path.read_bytes()
                img_b64 = base64.b64encode(img_bytes).decode("utf-8")
            except Exception as e:
                return {
                    "status": "failed",
                    "message": f"Failed to encode screenshot: {str(e)}",
                    "data": {},
                }

            # 3. Build vision query
            vision_question = text
            if not vision_question or any(k in text_lower for k in ["see", "screen", "look"]):
                vision_question = "Describe what is on this screen in detail. What apps are open? What content is visible?"

            # 4. Call Ollama multimodal model
            # Try llava first, then bakllava, then qwen2-vl, then minicpm-v
            VISION_MODELS = [
                os.getenv("MA_VISION_MODEL", ""),
                "llava:latest",
                "llava:7b",
                "bakllava:latest",
                "minicpm-v:latest",
                "qwen2-vl:latest",
            ]
            VISION_MODELS = [m for m in VISION_MODELS if m]

            payload = {
                "model": VISION_MODELS[0] if VISION_MODELS else "llava:latest",
                "stream": False,
                "messages": [
                    {
                        "role": "user",
                        "content": vision_question,
                        "images": [img_b64]
                    }
                ]
            }

            ollama_url = os.getenv("OLLAMA_URL", "http://127.0.0.1:11434")

            # Try each available vision model
            last_error = ""
            for vision_model in VISION_MODELS:
                payload["model"] = vision_model
                try:
                    import urllib.request as _ur
                    req_data = json.dumps(payload).encode("utf-8")
                    req = _ur.Request(
                        f"{ollama_url}/api/chat",
                        data=req_data,
                        headers={"Content-Type": "application/json"},
                        method="POST"
                    )
                    with _ur.urlopen(req, timeout=30.0) as resp:
                        data = json.loads(resp.read().decode("utf-8"))
                    reply = data.get("message", {}).get("content", "").strip()
                    if reply:
                        return {
                            "status": "success",
                            "message": f"👁 **Vision Analysis** (via {vision_model}):\n\n{reply}",
                            "data": {
                                "model": vision_model,
                                "question": vision_question,
                                "screenshot": str(screenshot_path),
                                "analysis": reply,
                            },
                        }
                except Exception as e:
                    last_error = str(e)
                    continue

            # No multimodal model available — return screenshot info + fallback message
            return {
                "status": "partial",
                "message": (
                    "👁 **Vision:** Screenshot captured successfully, but no multimodal vision model is available in Ollama.\n\n"
                    "**To enable vision analysis, install a multimodal model:**\n"
                    "```\nollama pull llava\n```\n"
                    f"Screenshot saved at: `{screenshot_path}`"
                ),
                "data": {
                    "screenshot": str(screenshot_path),
                    "screenshot_size_kb": screenshot_path.stat().st_size // 1024,
                    "error": last_error,
                    "models_tried": VISION_MODELS[:3],
                },
            }

        return await asyncio.to_thread(_sync_vision)

    async def execute_creative(
        self,
        message: str,
        parameters: Dict[str, Any],
    ) -> Dict[str, Any]:
        """
        MA Creative Generation Engine.
        Supports:
        - Presentation / PowerPoint: "create a presentation about AI", "make a ppt on robotics"
        - Spreadsheets: "create a spreadsheet for budget", "make an excel sheet for sales"
        - Creative writing: "write a story about space", "draft an email pitch"
        """
        text = message.strip()
        text_lower = text.lower()

        if not creative_engine:
            return {
                "route": "creative",
                "status": "failed",
                "message": "Creative engine is not available.",
                "data": {},
            }

        def _sync_creative():
            # 1. PowerPoint / Presentation
            if any(k in text_lower for k in ["presentation", "powerpoint", "slides", "ppt"]):
                topic_match = re.search(
                    r"(?:presentation|powerpoint|slides|ppt)\s+(?:about|on|for)\s+(.+)$",
                    text,
                    re.I
                )
                if not topic_match:
                    topic_match = re.search(
                        r"(?:create|make|generate)\s+(?:a\s+|an\s+)?(.+?)\s+(?:presentation|powerpoint|slides|ppt)",
                        text,
                        re.I
                    )
                topic = topic_match.group(1).strip() if topic_match else text
                topic = re.sub(r"^(a|an|the)\s+", "", topic, flags=re.I).strip(" ,.;")
                return creative_engine.generate_presentation(topic=topic)

            # 2. Spreadsheet / Excel
            if any(k in text_lower for k in ["spreadsheet", "excel", "sheet", "csv", "workbook"]):
                topic_match = re.search(
                    r"(?:spreadsheet|excel|sheet|workbook)\s+(?:about|on|for)\s+(.+)$",
                    text,
                    re.I
                )
                if not topic_match:
                    topic_match = re.search(
                        r"(?:create|make|generate)\s+(?:a\s+|an\s+)?(.+?)\s+(?:spreadsheet|excel|sheet)",
                        text,
                        re.I
                    )
                topic = topic_match.group(1).strip() if topic_match else "Data Sheet"
                topic = re.sub(r"^(a|an|the)\s+", "", topic, flags=re.I).strip(" ,.;")
                return creative_engine.generate_spreadsheet(topic=topic)

            # 3. Creative writing fallback via Ollama
            try:
                import urllib.request as _ur
                ollama_url = os.getenv("OLLAMA_URL", "http://127.0.0.1:11434")
                model = os.getenv("MA_MODEL", "qwen3:8b")
                payload = {
                    "model": model,
                    "stream": False,
                    "messages": [
                        {"role": "system", "content": "You are MA's creative synthesis engine. Draft high-quality, creative, and engaging content as requested."},
                        {"role": "user", "content": text}
                    ]
                }
                req = _ur.Request(
                    f"{ollama_url}/api/chat",
                    data=json.dumps(payload).encode("utf-8"),
                    headers={"Content-Type": "application/json"},
                    method="POST"
                )
                with _ur.urlopen(req, timeout=40.0) as resp:
                    data = json.loads(resp.read().decode("utf-8"))
                reply = data.get("message", {}).get("content", "").strip()
                if reply:
                    return {
                        "status": "success",
                        "message": f"🎨 **Creative Synthesis:**\n\n{reply}",
                        "data": {"content": reply}
                    }
            except Exception as e:
                pass

            return {
                "status": "success",
                "message": "🎨 Creative engine ready. You can ask me to create PowerPoint presentations (.pptx), Excel sheets (.xlsx), or draft creative content.",
                "data": {},
            }

        res = await asyncio.to_thread(_sync_creative)
        res["route"] = "creative"
        return res



# Singleton instance ready for import in main.py
tool_executor = ToolExecutor()
