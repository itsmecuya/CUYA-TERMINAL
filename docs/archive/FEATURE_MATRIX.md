# FEATURE_MATRIX.md — Status Implementasi & Kesiapan Native

Keterangan status:
- **Implemented (Real Android)** — Berjalan nyata di aplikasi Android ini menggunakan API Android & Room.
- **Bridge Ready** — Arsitektur & kontrak integrasi sudah siap; membutuhkan modul JNI/PTY penuh dari fork `termux/termux-app` untuk kemampuan penuh Termux upstream.
- **Upstream Pending** — Membutuhkan kompilasi repositori `termux/termux-app` beserta bootstrap binary Linux (`bootstrap-*.zip`).

| Area Fitur | Komponen | Status | Catatan Jujur |
|---|---|---|---|
| **UI/UX Design** | AMOLED Cyber Minimalism (`#030303`..`#C084FC`) | Implemented | Font lokal `Space Grotesk`, `Inter`, `JetBrains Mono`, adaptive layout (`Compact` / `Medium` / `Expanded`). |
| **Main Dashboard** | RAM, Storage, CPU/Cores, Device Info, Session Stats | Implemented | Menggunakan `ActivityManager`, `StatFs`, `Build`, `Runtime`, dan pembacaan `/proc/stat` jika diizinkan OS. |
| **Main Dashboard** | Quick Actions, Recent Activity, Favorites | Implemented | Terhubung langsung ke Room DB & ProcessSupervisor. |
| **Terminal Engine** | Multi-tab Shell Console + Extra Keys + Search | Implemented (POSIX Shell) | Menjalankan shell command nyata via `ProcessBuilder` (`bash`/`sh` lokal). |
| **Terminal Engine** | Original `TerminalView` PTY / VT100 / TUI (`htop`, `vim`, `tmux`) | Upstream Pending | Membutuhkan modul `:terminal-emulator` & `:terminal-view` dari `termux/termux-app`. |
| **File Explorer** | Browse internal/home, Grid/List, Breadcrumbs, Multi-select | Implemented | Bekerja pada filesystem nyata di `filesDir` / Termux home yang dapat diakses. |
| **File Explorer** | Rename, Copy, Move, Delete, Mkdir, Preview, Text Editor | Implemented | Operasi file nyata dengan konfirmasi destruktif & error handling. |
| **File Explorer** | External Storage via SAF (`OpenDocumentTree`) | Implemented | Menggunakan zero-permission Storage Access Framework sesuai kebijakan Google Play. |
| **File Explorer** | Favorites & Recent Directories + Register as Project | Implemented | Tersimpan permanen di Room DB. |
| **Project Manager** | Auto-detect (`package.json`, `requirements.txt`, `pyproject.toml`, `composer.json`, `Gemfile`, `.sh`) | Implemented | Termasuk konfigurasi manual ketika deteksi otomatis tidak menemukan entry point. |
| **Project Manager** | Add/Import/Create/Edit/Remove Project, Env Vars, Restart Policy | Implemented | Persistensi penuh di Room DB; env vars disensor pada notifikasi & log ringkasan. |
| **Command Center** | Preset Actions (Start/Stop/Restart/Install/Update/Check/Cache/Backup/Logs) | Implemented | Menggunakan shell runner nyata + konfirmasi operasi destruktif. |
| **Command Center** | Custom Command Builder | Implemented | Pengguna dapat membuat, menguji, mengedit, dan menghapus tombol perintah kustom. |
| **Multi-Session** | Independent Sessions, Duplicate Prevention, Status Lifecycle | Implemented | Mendukung `STOPPED`, `STARTING`, `RUNNING`, `STOPPING`, `RESTARTING`, `CRASHED`, `ERROR`. |
| **Multi-Session** | Start All / Stop All / Restart All, Logs Viewer | Implemented | Terisolasi per-session agar crash satu proses tidak menjatuhkan lainnya. |
| **Process Supervisor** | Exponential Backoff, Max Restart Limit, Graceful Stop | Implemented | Terpisah dari lifecycle Activity via `CuyaSupervisorService` (Foreground Service). |
| **Boot Recovery** | `CuyaBootReceiver` (`ACTION_BOOT_COMPLETED`) | Implemented + Batasan OS | Android 12–15 membatasi auto-start FGS di background; menyediakan panduan baterai & integrasi `Termux:Boot`. |
| **Runtime Manager** | Deteksi Node, npm, Python, pip, Git, FFmpeg, PHP, Ruby, Java, Perl, tmux, SSH | Implemented | Memeriksa binary nyata di `$PATH` / prefix & mengambil versi bila terinstall; menyertakan panduan `pkg`/`apt`. |
| **Notifications** | Channel terpisah + preferensi per event | Implemented | Tanpa membocorkan nilai secret/credential env vars. |
| **Settings** | Theme accent, font size, keyboard keys, recovery policy, OEM battery guide | Implemented | Disimpan menggunakan Jetpack DataStore Preferences. |
| **Automated Tests** | Unit & Robolectric JVM Tests | Implemented | Menguji detector, supervisor, state machine, backoff, file ops, dan Room persistence. |
| **Native Termux Tests** | `pkg`, `apt`, Node/Python bot 24h, device reboot | Upstream Pending | Membutuhkan perangkat Android fisik/emulator + fork penuh `termux/termux-app`. |
