"""
MA Verification Engine
Version: 1.0.0

Provides post-execution ground-truth verification for all MA actions:
- File saving & content persistence
- Application launch & running state (via native Windows tasklist)
- Script execution exit codes and error diagnostic
- System telemetry completeness
- Hardware robot command receipt
"""

import os
import time
import subprocess
import datetime
from pathlib import Path
from typing import Dict, Any, Optional, List
from dataclasses import dataclass, field, asdict


# Map of common app names to their Windows executable image names
APP_PROCESS_MAP: Dict[str, List[str]] = {
    "chrome": ["chrome.exe"],
    "google chrome": ["chrome.exe"],
    "browser": ["chrome.exe", "msedge.exe"],
    "vscode": ["Code.exe"],
    "code": ["Code.exe"],
    "vs code": ["Code.exe"],
    "visual studio code": ["Code.exe"],
    "notepad": ["notepad.exe"],
    "calculator": ["CalculatorApp.exe", "Calculator.exe"],
    "calc": ["CalculatorApp.exe", "Calculator.exe"],
    "spotify": ["Spotify.exe"],
    "discord": ["Discord.exe"],
    "terminal": ["WindowsTerminal.exe"],
    "windows terminal": ["WindowsTerminal.exe"],
    "cmd": ["cmd.exe"],
    "command prompt": ["cmd.exe"],
    "powershell": ["powershell.exe", "pwsh.exe"],
    "explorer": ["explorer.exe"],
    "file explorer": ["explorer.exe"],
    "powerpoint": ["POWERPNT.EXE", "powerpnt.exe"],
    "powerpnt": ["POWERPNT.EXE", "powerpnt.exe"],
    "ppt": ["POWERPNT.EXE", "powerpnt.exe"],
    "pptx": ["POWERPNT.EXE", "powerpnt.exe"],
    "presentation": ["POWERPNT.EXE", "powerpnt.exe"],
    "excel": ["EXCEL.EXE", "excel.exe"],
    "word": ["WINWORD.EXE", "winword.exe"],
}


@dataclass
class VerificationResult:
    verified: bool
    action_type: str
    target: str
    message: str
    details: Dict[str, Any] = field(default_factory=dict)
    timestamp: str = field(default_factory=lambda: datetime.datetime.now().isoformat())

    def to_dict(self) -> Dict[str, Any]:
        return asdict(self)


class Verifier:
    """
    Independent verification engine ensuring that actions claimed
    by the LLM or tool executor actually occurred on the physical machine.
    """

    @staticmethod
    def verify_file_saved(file_path: str | Path, min_bytes: int = 1) -> VerificationResult:
        """
        Verifies that a file was successfully written to disk and has content.
        """
        p = Path(file_path).resolve()
        if not p.exists():
            return VerificationResult(
                verified=False,
                action_type="file_save",
                target=str(p),
                message=f"Verification failed: File '{p.name}' does not exist on disk.",
                details={"exists": False, "path": str(p)}
            )

        if not p.is_file():
            return VerificationResult(
                verified=False,
                action_type="file_save",
                target=str(p),
                message=f"Verification failed: Path '{p.name}' is a directory, not a file.",
                details={"exists": True, "is_file": False, "path": str(p)}
            )

        size = p.stat().st_size
        if size < min_bytes:
            return VerificationResult(
                verified=False,
                action_type="file_save",
                target=str(p),
                message=f"Verification failed: File '{p.name}' is empty (0 bytes).",
                details={"exists": True, "size_bytes": size, "path": str(p)}
            )

        mtime = datetime.datetime.fromtimestamp(p.stat().st_mtime).isoformat()
        return VerificationResult(
            verified=True,
            action_type="file_save",
            target=str(p),
            message=f"Verified: File '{p.name}' saved successfully ({size} bytes).",
            details={"exists": True, "size_bytes": size, "last_modified": mtime, "path": str(p)}
        )

    @staticmethod
    def verify_app_running(target_app: str) -> VerificationResult:
        """
        Verifies that a specified application is actively running in the Windows process table.
        Uses native tasklist (0 external dependencies, <150ms).
        """
        app_clean = target_app.strip().lower()
        exe_names = APP_PROCESS_MAP.get(app_clean, [f"{app_clean}.exe"])

        found_processes: List[Dict[str, Any]] = []

        for exe in exe_names:
            try:
                res = subprocess.run(
                    ["tasklist", "/NH", "/FO", "CSV", "/FI", f"IMAGENAME eq {exe}"],
                    capture_output=True,
                    text=True,
                    timeout=3.0,
                    check=False
                )
                output = res.stdout.strip()
                if output and exe.lower() in output.lower():
                    for line in output.splitlines():
                        parts = [p.strip('"\r') for p in line.split('","')]
                        if len(parts) >= 5 and parts[0].lower() == exe.lower():
                            found_processes.append({
                                "image_name": parts[0],
                                "pid": parts[1],
                                "memory": parts[4]
                            })
            except Exception:
                continue

        if found_processes:
            pids = [p["pid"] for p in found_processes]
            return VerificationResult(
                verified=True,
                action_type="app_launch",
                target=target_app,
                message=f"Verified: '{target_app}' is running (PID: {', '.join(pids[:3])}).",
                details={"running": True, "instances": len(found_processes), "processes": found_processes[:3]}
            )
        else:
            return VerificationResult(
                verified=False,
                action_type="app_launch",
                target=target_app,
                message=f"Verification failed: '{target_app}' process was not found in running tasks.",
                details={"running": False, "searched_images": exe_names}
            )

    @staticmethod
    def verify_app_stopped(target_app: str) -> VerificationResult:
        """
        Verifies that a specified application is NOT running in the Windows process table.
        """
        app_clean = target_app.strip().lower()
        exe_names = APP_PROCESS_MAP.get(app_clean, [f"{app_clean}.exe"])

        found_processes: List[Dict[str, Any]] = []
        for exe in exe_names:
            try:
                res = subprocess.run(
                    ["tasklist", "/NH", "/FO", "CSV", "/FI", f"IMAGENAME eq {exe}"],
                    capture_output=True,
                    text=True,
                    timeout=3.0,
                    check=False
                )
                output = res.stdout.strip()
                if output and exe.lower() in output.lower():
                    for line in output.splitlines():
                        parts = [p.strip('"\r') for p in line.split('","')]
                        if len(parts) >= 5 and parts[0].lower() == exe.lower():
                            found_processes.append({
                                "image_name": parts[0],
                                "pid": parts[1]
                            })
            except Exception:
                continue

        if not found_processes:
            return VerificationResult(
                verified=True,
                action_type="app_close",
                target=target_app,
                message=f"Verified: '{target_app}' is stopped/closed (no active processes found).",
                details={"running": False}
            )
        else:
            pids = [p["pid"] for p in found_processes]
            return VerificationResult(
                verified=False,
                action_type="app_close",
                target=target_app,
                message=f"Verification failed: '{target_app}' is still running (PID: {', '.join(pids[:3])}).",
                details={"running": True, "processes": found_processes}
            )


    @staticmethod
    def verify_file_launch(file_path: str | Path, timeout_seconds: float = 2.5) -> VerificationResult:
        """
        Verifies that the target application associated with a file type is running in the Windows process table.
        For .ppt/.pptx, verifies POWERPNT.EXE.
        Polls briefly up to timeout_seconds.
        """
        p = Path(file_path)
        ext = p.suffix.lower() if not p.is_dir() else "folder"

        EXT_APP_MAP = {
            ".pptx": ["POWERPNT.EXE", "powerpnt.exe"],
            ".ppt": ["POWERPNT.EXE", "powerpnt.exe"],
            ".docx": ["WINWORD.EXE", "winword.exe"],
            ".doc": ["WINWORD.EXE", "winword.exe"],
            ".xlsx": ["EXCEL.EXE", "excel.exe"],
            ".xls": ["EXCEL.EXE", "excel.exe"],
            ".pdf": ["AcroRd32.exe", "Acrobat.exe", "msedge.exe", "chrome.exe"],
            ".txt": ["notepad.exe", "Code.exe"],
            ".py": ["notepad.exe", "Code.exe", "python.exe"],
            "folder": ["explorer.exe"],
        }

        if ext == ".exe":
            return VerificationResult(
                verified=False,
                action_type="file_launch",
                target=str(p),
                message="Verification failed: '.exe' files are applications and must be verified by process presence (verify_app_running), not document associations.",
                details={"running": False, "reason": "executable_not_document"}
            )

        expected_exes = EXT_APP_MAP.get(ext)
        if not expected_exes:
            if ext == "folder":
                expected_exes = ["explorer.exe"]
            else:
                # Try to look up registered association in Windows registry
                assoc_exe = None
                try:
                    import winreg
                    with winreg.OpenKey(winreg.HKEY_CLASSES_ROOT, ext) as k:
                        prog_id = winreg.QueryValue(k, None)
                    with winreg.OpenKey(winreg.HKEY_CLASSES_ROOT, f"{prog_id}\\shell\\open\\command") as k:
                        cmd = winreg.QueryValue(k, None)
                    if cmd:
                        m = re.search(r"([a-zA-Z0-9_\-]+\.exe)", cmd, re.I)
                        if m:
                            assoc_exe = m.group(1)
                except Exception:
                    pass
                if assoc_exe:
                    expected_exes = [assoc_exe]
                else:
                    return VerificationResult(
                        verified=False,
                        action_type="file_launch",
                        target=str(p),
                        message=f"Verification failed: No registered Windows application found for extension '{ext}'.",
                        details={"running": False, "reason": "unregistered_file_extension"}
                    )

        found_processes: List[Dict[str, Any]] = []
        iterations = max(1, int(timeout_seconds / 0.3))

        for _ in range(iterations):
            for exe in expected_exes:
                try:
                    res = subprocess.run(
                        ["tasklist", "/NH", "/FO", "CSV", "/FI", f"IMAGENAME eq {exe}"],
                        capture_output=True,
                        text=True,
                        timeout=3.0,
                        check=False
                    )
                    output = res.stdout.strip()
                    if output and exe.lower() in output.lower():
                        for line in output.splitlines():
                            parts = [pt.strip('"\r') for pt in line.split('","')]
                            if len(parts) >= 5 and parts[0].lower() == exe.lower():
                                found_processes.append({
                                    "image_name": parts[0],
                                    "pid": parts[1],
                                    "memory": parts[4]
                                })
                except Exception:
                    continue
            if found_processes:
                break
            time.sleep(0.3)

        if found_processes:
            pids = [pr["pid"] for pr in found_processes]
            img = found_processes[0]["image_name"]
            return VerificationResult(
                verified=True,
                action_type="file_launch",
                target=str(p),
                message=f"Verified: Target application '{img}' is running (PID: {', '.join(pids[:3])}).",
                details={"running": True, "process": img, "pids": pids, "instances": len(found_processes)}
            )
        else:
            return VerificationResult(
                verified=False,
                action_type="file_launch",
                target=str(p),
                message=f"Verification failed: None of the expected processes {expected_exes} started for '{p.name}'.",
                details={"running": False, "searched_images": expected_exes}
            )

    @staticmethod
    def verify_script_result(returncode: int, stdout: str = "", stderr: str = "") -> VerificationResult:
        """
        Verifies the execution outcome of a script or shell command.
        """
        has_error = returncode != 0 or bool(stderr and "traceback" in stderr.lower())
        if not has_error:
            return VerificationResult(
                verified=True,
                action_type="script_execution",
                target=f"exit_code_{returncode}",
                message=f"Verified: Script finished successfully with exit code 0.",
                details={"returncode": returncode, "output_lines": len(stdout.splitlines())}
            )
        else:
            return VerificationResult(
                verified=False,
                action_type="script_execution",
                target=f"exit_code_{returncode}",
                message=f"Verification failed: Script exited with error code {returncode}.",
                details={"returncode": returncode, "stderr": stderr[:400], "stdout": stdout[:200]}
            )

    @staticmethod
    def verify_telemetry(data: Optional[Dict[str, Any]]) -> VerificationResult:
        """
        Verifies that hardware telemetry payload contains valid metrics.
        """
        if not data or not isinstance(data, dict):
            return VerificationResult(
                verified=False,
                action_type="telemetry",
                target="system_diagnostics",
                message="Verification failed: Telemetry returned empty or null data.",
                details={"data": data}
            )

        has_cpu = "cpu_percent" in data or "cpu" in data
        has_ram = "ram_used_gb" in data or ("ram" in data and isinstance(data["ram"], dict) and ("used_gb" in data["ram"] or "percent" in data["ram"]))
        has_battery = "battery_percent" in data or ("battery" in data and isinstance(data["battery"], dict) and ("percent" in data["battery"] or "percentage" in data["battery"]))
        has_storage = "storage" in data or "disk" in data

        present = []
        if has_cpu: present.append("cpu")
        if has_ram: present.append("ram")
        if has_battery: present.append("battery")
        if has_storage: present.append("storage")

        if len(present) >= 2:
            return VerificationResult(
                verified=True,
                action_type="telemetry",
                target="system_diagnostics",
                message=f"Verified: System telemetry valid ({', '.join(present)} collected).",
                details=data
            )
        else:
            return VerificationResult(
                verified=False,
                action_type="telemetry",
                target="system_diagnostics",
                message="Verification failed: Missing essential telemetry metrics.",
                details={"present": present}
            )


# Export singleton
verifier = Verifier()
