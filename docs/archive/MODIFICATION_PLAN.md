# MODIFICATION_PLAN.md — CUYA TERMINAL MOD Roadmap

## Prinsip Utama
Semua modifikasi bersifat **additive** dan **backward-compatible** terhadap ekosistem `termux/termux-app`. Tidak ada fitur upstream Termux yang dihapus atau digantikan dengan WebView/emulator simulasi.

## Tahap Implementasi

### Fase 1 — Audit & Fondasi Arsitektur (Selesai)
- Audit workspace aktual dan dokumentasi arsitektur upstream (`ORIGINAL_ARCHITECTURE.md`, `UPSTREAM_COMPATIBILITY.md`, `FEATURE_MATRIX.md`, `TECHNICAL_LIMITATIONS.md`).
- Penetapan package ID unik (`com.aistudio.cuyaterminal.kxmpvz`) dengan menjaga `namespace = "com.example"`.
- Pembuatan adaptive launcher icon & instalasi tipografi lokal (`Space Grotesk`, `Inter`, `JetBrains Mono`).

### Fase 2 — Design System AMOLED Cyber Minimalism (Selesai)
- Token warna ketat: `#030303`, `#050505`, `#0B0B0E`, `#101014`, `#211B29`, `#9333EA`, `#A855F7`, `#C084FC`.
- Tema gelap AMOLED default tanpa dominasi ungu berlebih dan tanpa gradient berlebihan.
- Komponen modular reusable (`CuyaSurfaceCard`, `StatusPill`, `MetricRing`, `QuickKeyBar`, `EmptyStatePanel`).
- Navigasi mobile-first satu tangan (`NavigationBar` pada `Compact`, `NavigationRail` pada `Medium`/`Expanded`).

### Fase 3 — Data Layer, Persistence & Core Engines (Selesai)
- **Room Database (`CuyaDatabase`)**:
  - `projects` — registrasi proyek, runtime, startup command, working directory, env vars, restart policy, port, favorite.
  - `managed_sessions` — konfigurasi & state multi-session, PID, status (`STOPPED`, `STARTING`, `RUNNING`, `STOPPING`, `RESTARTING`, `CRASHED`, `ERROR`), restart count, exit code, log path.
  - `custom_commands` — tombol perintah kustom buatan pengguna untuk One-Click Command Center.
  - `activity_events` — audit log command, aktivitas proyek, event proses, dan recovery event.
  - `folder_bookmarks` — lokasi favorit dan recent directories untuk Visual File Explorer.
- **DataStore (`CuyaPreferences`)**: tema, ukuran font terminal, konfigurasi keyboard ekstra, auto-recovery, limit restart, preferensi notifikasi, dan mode split/layout.
- **ProjectDetector**: deteksi otomatis `package.json`, `requirements.txt`, `pyproject.toml`, `composer.json`, `Gemfile`, shell scripts (`.sh`), dan fallback konfigurasi manual.
- **ProcessSupervisor & Backoff Policy**: state machine transisi proses yang aman, pencegahan eksekusi duplikat (atomic session lock), exponential backoff, restart limit, graceful shutdown (`SIGTERM` -> `SIGKILL` fallback), dan persistence konfigurasi.
- **ForegroundService (`CuyaSupervisorService`) & `CuyaBootReceiver`**: supervisi background terpisah dari lifecycle Activity, notifikasi status proses (tanpa membocorkan secret/env), dan pemulihan saat boot perangkat (dengan catatan batasan Android modern).
- **TermuxBridge / ShellExecutor**: integrasi deteksi binary runtime nyata (`bash`, `zsh`, `sh`, `node`, `npm`, `python3`, `pip`, `git`, `ffmpeg`, `php`, `ruby`, `java`, `perl`, `tmux`, `ssh`, `pkg`, `apt`) dan eksekusi command menggunakan shell POSIX asli.

### Fase 4 — Fitur UI/UX Lengkap (Selesai)
1. **Main Dashboard**: System telemetry nyata (`ActivityManager`, `StatFs`, `Runtime`, `Build`, `/proc/stat` jika diizinkan SELinux), Session Overview, Quick Actions, Project Overview, Recent Activity.
2. **Terminal Console**: Multi-tab session switcher, custom extra-keys toolbar (`ESC`, `CTRL`, `ALT`, `TAB`, `UP`, `DOWN`, `LEFT`, `RIGHT`, `|`, `/`, `~`), quick command shortcuts, search output, font scaling, copy/paste, serta panel status integrasi `TerminalView` upstream + mode Split Pane (tablet/landscape).
3. **Visual File Explorer**: Browse real app sandbox / Termux home / accessible shared directories + **Android Storage Access Framework (`OpenDocumentTree`)**, grid/list layout, breadcrumb navigation, multi-select, create folder, rename, copy, move, delete (dengan konfirmasi), file preview, text editor ringan, favorites/recents, "Open in Terminal", dan "Register as Project".
4. **Project Manager & One-Click Command Center**: Tambah/import/buat proyek, auto-detection manifest, konfigurasi manual (entry point, cwd, env vars, runtime, restart policy), preset actions satu ketukan, dan Custom Command Builder dengan konfirmasi untuk operasi destruktif.
5. **Multi-Session Manager**: Kontrol Start/Stop/Restart per-session dan Start All/Stop All/Restart All, status real-time, PID, port, crash counter, backoff countdown, dan live log viewer.
6. **Runtime & Package Manager**: Deteksi runtime terinstall nyata di PATH/PREFIX, versi, health check, panduan `pkg`/`apt` (tanpa mengganti package manager asli).
7. **Settings & Recovery Guide**: Appearance, font size, extra keys, session/recovery limits, notification toggles, battery optimization guidance per OEM, storage permission status (SAF), security notes, upstream compatibility info, dan About.

### Fase 5 — Verifikasi Otomatis & Integrasi Fork Upstream Penuh (Berikutnya)
- Jalankan unit test & Robolectric test lokal (`./gradlew :app:testDebugUnitTest`).
- Ketika clone penuh `termux/termux-app` tersedia di mesin build Linux/Android Studio lokal:
  1. Impor modul UI/data CUYA sebagai overlay di atas `:app` upstream Termux.
  2. Hubungkan `TermuxEngineAdapter` langsung ke `TermuxService`, `TerminalView`, dan `TerminalSession`.
  3. Verifikasi bootstrap Linux (`pkg install nodejs python git tmux`), Termux:API, dan long-running daemon di perangkat fisik Android.
