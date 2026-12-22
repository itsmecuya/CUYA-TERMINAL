# ORIGINAL_ARCHITECTURE.md — Workspace & Upstream Termux Audit

## 1. Audit Workspace Aktual

Workspace ini saat diaudit **bukan** repositori clone dari `https://github.com/termux/termux-app`, melainkan proyek template Android Jetpack Compose modern (`com.example`) single-module (`:app`).

### Struktur Aktual Workspace
- **Build System**: Android Gradle Plugin `9.1.1`, Kotlin `2.4.21`, Jetpack Compose BOM `2026.06.01`, KSP `2.3.14`, Room `2.7.0`, DataStore Preferences `1.1.7`, Navigation Compose `2.8.9`, Coroutines `1.10.2`, Robolectric `4.16.1`.
- **SDK**: `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`.
- **Entry Point Awal**: `app/src/main/java/com/example/MainActivity.kt` (hanya template `"Hello Android!"`).
- **Tidak Ditemukan di Workspace Ini**:
  - Modul `:terminal-emulator` (`TerminalSession`, `TerminalEmulator`, `JNI` PTY wrapper `libtermux.so`).
  - Modul `:terminal-view` (`TerminalView`, `TerminalRenderer`, gesture/keyboard handler asli Termux).
  - Modul `:termux-shared` (`TermuxConstants`, `TermuxBootstrap`, `ExecutionCommand`, `TermuxShellManager`).
  - Bootstrap archive Linux (`bootstrap-*.zip` dengan `bash`, `apt`, `dpkg`, `coreutils`).
  - Komponen `TermuxActivity`, `TermuxService`, `RunCommandService`, dan `TermuxInstaller`.

## 2. Arsitektur Upstream Resmi (`termux/termux-app`)

Sebagai acuan fork resmi, arsitektur upstream `termux/termux-app` terdiri atas 4 modul utama:

| Modul Upstream | Tanggung Jawab Utama | Catatan Kompatibilitas |
|---|---|---|
| `:terminal-emulator` | PTY management via JNI (`termux.c`), VT100/xterm-256color emulator, scrollback buffer, ANSI escape sequences, `TerminalSession`. | **Jangan diganti.** Harus dipertahankan 100% tanpa modifikasi breaking. |
| `:terminal-view` | Rendering glyph monospace ke Canvas, seleksi teks, copy/paste, pinch zoom font, input method & key event routing. | Tetap menjadi engine terminal utama di layar Terminal. |
| `:termux-shared` | Konstanta path (`/data/data/com.termux/files/home` & `usr`), `ExecutionCommand`, shell environment builder, logger, permission utilities, `Termux:API`/`Termux:Boot` constants. | Titik integrasi utama untuk Project Manager, Command Center, dan Runtime Detector. |
| `:app` | `TermuxActivity`, `TermuxService` (foreground service pengelola session & wake lock), `RunCommandService`, `TermuxInstaller`, `SettingsActivity`, `TermuxFileReceiverActivity`. | Layer UI/UX yang diperkaya oleh CUYA Terminal Mod secara additive. |

## 3. Strategi Arsitektur di Workspace Ini

Karena workspace ini adalah proyek single-module Jetpack Compose tanpa source C/JNI upstream Termux, kami menerapkan pendekatan **Clean Adapter Architecture**:

1. **Zero Simulation Claims**: Aplikasi tidak memalsukan `pkg`/`apt` atau mengaku membawa bootstrap Linux penuh.
2. **Real Android Shell Bridge (`ProcessBuilder` + `TermuxEnvironmentDetector`)**: Eksekutor nyata yang mendeteksi apakah binary Termux (`$PREFIX/bin/bash`, `sh`, `node`, `python3`, `git`, dll.) tersedia, lalu menjalankan command menggunakan shell POSIX asli Android (`/system/bin/sh` atau Termux `bash` jika ada di lingkungan host/fork).
3. **Upstream Adapter Interface (`TermuxBridge`)**: Kontrak Kotlin yang memisahkan UI/Supervisor CUYA dari engine terminal asli Termux (`TermuxService` / `RUN_COMMAND` intent / native `TerminalView`), sehingga UI, Room database, Process Supervisor, File Explorer (SAF), Project Manager, dan Command Center dapat langsung dipasang di atas fork `:app` resmi `termux/termux-app`.
