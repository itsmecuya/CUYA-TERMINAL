# Application Screenshots

> **Status: Capture Blocked in Automated Cloud Container**

No Android emulator, ADB connection, or live screen-capture tool is available inside this cloud build environment. Rather than fabricating mockups or placeholder images, this folder intentionally contains **no screenshots** until real captures are recorded from the running app.

## Planned Screenshot Slots

When capturing screenshots from the Google AI Studio Streaming Emulator or a real Android device, save them with the filenames below and update the Visual Showcase section in [`README.md`](../../../README.md):

| Filename | Screen Source | Description |
| :--- | :--- | :--- |
| `01-dashboard.png` | `DashboardScreen.kt` | AMOLED home overview with runtime status, quick actions, and active project metrics |
| `02-terminal.png` | `TerminalScreen.kt` | Command Center showing execution output, session switcher, and quick commands |
| `03-projects.png` | `ProjectsScreen.kt` | Project Manager list, status badges, and launch pipeline controls |
| `04-file-explorer.png` | `FileExplorerScreen.kt` | Visual File Explorer with `StorageBoundary` path indicator and file actions |
| `05-sessions.png` | `SessionsScreen.kt` | Multi-Session Supervisor showing monitored processes, logs, and recovery controls |
| `06-runtimes.png` | `RuntimesScreen.kt` | Runtime Detector and Termux compatibility diagnostics |
| `07-settings.png` | `SettingsScreen.kt` | App preferences, DataStore settings, and theme/runtime configuration |

## Manual Capture Instructions

1. **Google AI Studio Streaming Emulator**: Launch each of the 7 screens above in the preview pane and capture PNG screenshots at native phone aspect ratio (e.g., `1080×2400`).
2. **Physical Device via ADB** (local workstation):
   ```bash
   adb exec-out screencap -p > docs/assets/screenshots/01-dashboard.png
   ```
3. **Requirements**:
   - Use real app renders only — no fabricated UI overlays or edited metrics.
   - Redact any private hostnames, personal paths, or tokens visible in terminal output.
   - Keep images optimized (PNG or WebP, reasonably compressed) and verify relative links inside `README.md`.

See [`docs/reports/SCREENSHOT_CAPTURE_REPORT.md`](../../reports/SCREENSHOT_CAPTURE_REPORT.md) for the full capture status report.
