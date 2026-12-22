# Screenshot Capture Report

**Status:** `BLOCKED`  
**Environment:** Headless Cloud Android Build Container (no Emulator, no ADB, no browser screenshot tool)

## Reason for Blocked Status

This build environment does not expose:

- An Android Emulator or Streaming Emulator frame-capture interface to the agent
- `adb` (Android Debug Bridge) or any attached physical Android device
- A UI automation/screenshot tool capable of rendering live Jetpack Compose screens

To uphold strict factual accuracy, **no synthetic phone frames, generated mockups, or placeholder PNG files** were created as substitute screenshots.

## Screen Capture Checklist (7 Real Screens)

| # | Screen File | Target Asset Path | Status |
| :---: | :--- | :--- | :---: |
| 1 | `app/src/main/java/com/example/ui/screens/DashboardScreen.kt` | `docs/assets/screenshots/01-dashboard.png` | Pending Manual Capture |
| 2 | `app/src/main/java/com/example/ui/screens/TerminalScreen.kt` | `docs/assets/screenshots/02-terminal.png` | Pending Manual Capture |
| 3 | `app/src/main/java/com/example/ui/screens/ProjectsScreen.kt` | `docs/assets/screenshots/03-projects.png` | Pending Manual Capture |
| 4 | `app/src/main/java/com/example/ui/screens/FileExplorerScreen.kt` | `docs/assets/screenshots/04-file-explorer.png` | Pending Manual Capture |
| 5 | `app/src/main/java/com/example/ui/screens/SessionsScreen.kt` | `docs/assets/screenshots/05-sessions.png` | Pending Manual Capture |
| 6 | `app/src/main/java/com/example/ui/screens/RuntimesScreen.kt` | `docs/assets/screenshots/06-runtimes.png` | Pending Manual Capture |
| 7 | `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | `docs/assets/screenshots/07-settings.png` | Pending Manual Capture |

## Branding Assets Provided Instead

The following **non-screenshot** visual assets were placed in `docs/assets/branding/` to give the repository a cohesive AMOLED identity without misrepresenting live UI renders:

- `docs/assets/branding/cuya-hero-banner.jpg` — Abstract AMOLED cyber-grid banner (no fake UI, no embedded text)
- `docs/assets/branding/cuya-logo.jpg` — Copy of the existing launcher foreground artwork (`app/src/main/res/drawable/cuya_launcher_fg_1797895202844.jpg`)

## How to Unblock

Follow the capture guide in [`docs/assets/screenshots/README.md`](../assets/screenshots/README.md) using either the Google AI Studio Streaming Emulator preview or a physical Android device via `adb exec-out screencap -p`. Once captured, embed them in a gallery table inside the root `README.md` Visual Showcase section.
