# UPSTREAM_SOURCE_MANIFEST.md — Official Termux Source Audit

## 1. Upstream Repository (Verified Read-Only)
- **URL**: `https://github.com/termux/termux-app`
- **Audited HEAD SHA**: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` (diperiksa read-only via `git ls-remote`).
- **Status di Workspace Ini**: **BELUM DI-CLONE** (tidak dilakukan clone/commit/push tanpa persetujuan eksplisit pengguna).

## 2. Modul Wajib Upstream
| Modul | Isi Inti | Fungsi Kritis |
|---|---|---|
| `:terminal-emulator` | `TerminalSession`, `TerminalEmulator`, `JNI` PTY wrapper (`termux.c` -> `libtermux.so`) | Spawn PTY nyata, ANSI/VT100, scrollback buffer, resize, signal handling. |
| `:terminal-view` | `TerminalView`, `TerminalRenderer`, key/gesture handlers | Rendering glyph monospace berkinerja tinggi, seleksi teks, copy/paste, pinch zoom. |
| `:termux-shared` | `TermuxConstants`, `ExecutionCommand`, `TermuxShellManager`, `TermuxBootstrap`, permission/file utils | Kontrak path, shell environment, logger, `RUN_COMMAND` IPC constants. |
| `:app` | `TermuxActivity`, `TermuxService`, `RunCommandService`, `TermuxInstaller`, `SettingsActivity` | Service foreground, session registry asli, installer bootstrap, plugin entry points. |

## 3. Native Source & Bootstrap Assets
- **JNI C Source**: berada di modul `:terminal-emulator` (`src/main/jni/termux.c` dan build script NDK).
- **Bootstrap Archives**: diunduh saat build oleh Gradle task `downloadBootstraps` di `app/build.gradle` dari release `termux/termux-packages` dengan verifikasi SHA-256.
- **Catatan Kejujuran**: Workspace ini **tidak mengandung** satu pun file `.c`, `.so`, atau `bootstrap-*.zip` upstream. Tidak ada binary palsu atau placeholder bootstrap yang ditambahkan.

## 4. Versi Dependency Upstream
Upstream `termux/termux-app` mengelola `minSdkVersion`, `compileSdkVersion`, `targetSdkVersion`, dan `ndkVersion` secara dinamis di root `gradle.properties` (dibaca oleh setiap modul via `project.properties.<key>`).
- **Sumber Terkonfirmasi (bukan tebakan)**:
  - `minSdkVersion` upstream: dikonfigurasi di `gradle.properties` (secara historis `21`; paket modern membutuhkan Android >= 7).
  - `compileSdkVersion`: dikonfigurasi di `gradle.properties` (bervariasi mengikuti commit; wajib baca langsung dari `gradle.properties` setelah clone).
  - `ndkVersion`: di-pin secara eksplisit di `gradle.properties` pada commit upstream yang dipilih.
- **Aturan**: Jangan menebak atau meng-hardcode versi dependency upstream di luar `gradle.properties` aktual hasil clone SHA `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`.
