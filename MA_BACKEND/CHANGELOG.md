# Changelog

## 2026-09-12

- Restricted client-provided chat history to `user` and `assistant` roles; MA's system prompt is now server-controlled.
- Changed planner exception handling so a failed workflow is reported as failed rather than falling through to a possible second action execution.
- Made ESP32 robot commands require an explicit bridge acknowledgement before MA reports success.
- Added regression coverage for these request and robot safety boundaries.
- Added a dependency manifest so the broken virtual environment can be rebuilt reproducibly.
- Closed the confirmed unauthenticated remote-control exposure: protected endpoints now permit unauthenticated access only from loopback unless `MA_ALLOW_UNAUTHENTICATED_REMOTE=true` is explicitly set.
- Replaced wildcard credentialed CORS with explicit `MA_CORS_ORIGINS` allow-list configuration.
- Blocked association-based launch of executable, script, installer, and shortcut files from the file tool; file search remains available.
- Removed `shell=True` from application launching and disabled query-string API keys by default. Query keys now require explicit `MA_ALLOW_QUERY_API_KEY=true` compatibility opt-in.
- Enforced the existing confirmation policy across API requests, planned workflows, code execution, generated-file overwrite, and memory deletion using `confirmed: true`.

## Verification note

The repository's `.venv` currently points to a missing Python installation. Repair or recreate it with the project's dependencies before running:

```powershell
.\<your-python> -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

For LAN or Tailscale use, set `MA_API_KEY` on OMEN and configure ZENO to send it in the `X-MA-Key` header. If you use a browser dashboard, set its exact HTTPS origin(s) in `MA_CORS_ORIGINS`.
