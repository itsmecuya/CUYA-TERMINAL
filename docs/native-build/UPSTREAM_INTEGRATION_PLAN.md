# UPSTREAM_INTEGRATION_PLAN.md — Official `termux/termux-app` Integration Plan

## 1. Audit Ketersediaan Upstream di Workspace Saat Ini

Hasil pemeriksaan langsung pada workspace ini:
- **Upstream `termux/termux-app` source**: **TIDAK TERSEDIA** (tidak ada `:terminal-emulator`, `:terminal-view`, `:termux-shared`, `libtermux.so`, `termux.c`, maupun `bootstrap-*.zip`).
- **Native toolchain di container**:
  - `git`: tersedia (`/usr/bin/git`).
  - `Android NDK`: **TIDAK TERPASANG** (`ANDROID_NDK_HOME` kosong, tidak ada folder `/opt/android/sdk/ndk`).
  - `cmake` / `clang`: **TIDAK TERPASANG**.
- **Target SDK template**: `targetSdk = 37` (Google Play / AI Studio default).
  - **BLOKIR TEKNIS PENTING**: Android 10+ (API 29+) memberlakukan pembatasan SELinux **W^X** yang memblokir `execve()` pada binary di `/data/data/<pkg>/files/usr/bin` untuk aplikasi dengan `targetSdk >= 29`. Fork resmi `termux/termux-app` menargetkan **`targetSdk = 28`** (atau memerlukan distribusi/desain native `.so` khusus).

## 2. Yang Sudah Diimplementasikan Secara Nyata (Additive & Non-Mock)

Tanpa mengarang source C/JNI atau memalsukan bootstrap Termux:
1. **`TermuxContracts.kt`**: konstanta resmi `com.termux.RUN_COMMAND`, `com.termux.permission.RUN_COMMAND`, `EXTRA_COMMAND_PATH`, `EXTRA_ARGUMENTS`, `EXTRA_WORKDIR`, `EXTRA_BACKGROUND`, `EXTRA_SESSION_ACTION`, `EXTRA_PENDING_INTENT`, dan parser `Bundle` hasil (`Termux >= 0.109`).
2. **`RuntimeEngineMode`**: klasifikasi jujur (`NATIVE_TERMUX_FORK`, `EXTERNAL_TERMUX_IPC`, `ANDROID_POSIX_FALLBACK`) yang ditampilkan langsung di layar Terminal dan Settings.
3. **`TermuxCommandResultReceiver.kt`**: `BroadcastReceiver` (`exported="false"`) untuk menerima callback `PendingIntent` asli dari `com.termux.app.RunCommandService`.
4. **`StorageBoundary.kt`**: memisahkan secara tegas `TERMUX_PRIVATE_HOME`, `APP_PRIVATE_HOME`, `SHARED_STORAGE`, dan `SAF_CONTENT_URI` agar `content://` URI tidak pernah diperlakukan sebagai POSIX path.
5. **`ProjectLaunchPipeline.kt`**: validasi preflight 10 langkah sebelum `ProcessSupervisor` menjalankan session, termasuk deteksi command `pkg`/`apt`/`apt-get`/`dpkg` agar tidak mengklaim sukses di fallback `/system/bin/sh`.
6. **Manifest**: mendeklarasikan `<uses-permission android:name="com.termux.permission.RUN_COMMAND" />` dan `<queries>` untuk `com.termux`, `com.termux.api`, dan `com.termux.boot`.

## 3. Cara Memperoleh Source Upstream Resmi (Di Mesin Build Lokal)

Jalankan di mesin Linux/macOS dengan Android Studio + NDK + JDK 17:

```bash
git clone https://github.com/termux/termux-app.git cuya-termux-fork
cd cuya-termux-fork
git checkout -b cuya-terminal-mod
```

Pastikan toolchain lengkap:
- JDK 17 (disarankan oleh `termux-app` upstream)
- Android SDK sesuai `compileSdkVersion` di `build.gradle` upstream
- Android NDK yang ditentukan di `terminal-emulator/build.gradle`
- Bootstrap archive resmi (arm64-v8a, armeabi-v7a, x86, x86_64) yang diunduh oleh Gradle task `downloadBootstraps` upstream

## 4. Pemetaan Integrasi Kode CUYA ke Fork Resmi

| Layer CUYA (Workspace Ini) | Lokasi Tujuan di `termux-app` | Strategi Penggabungan |
|---|---|---|
| `ui/theme/*`, `res/font/*`, `res/drawable/*` | `:app/src/main/java/com/termux/cuya/ui/theme/` | Salin utuh; pertahankan AMOLED Cyber Minimalism. |
| `data/db/*`, `data/prefs/*`, `data/repository/*` | `:app/src/main/java/com/termux/cuya/data/` | Tambahkan dependency Room + KSP + DataStore ke `:app/build.gradle`. |
| `core/ProjectDetector.kt`, `CommandPresets.kt`, `EnvRedactor.kt`, `StorageBoundary.kt`, `ProjectLaunchPipeline.kt` | `:app/src/main/java/com/termux/cuya/core/` | Pertahankan utuh; ganti string konstan dengan `TermuxConstants`. |
| `core/TermuxBridge.kt` | `:app/src/main/java/com/termux/cuya/core/NativeTermuxBridge.kt` | **Implementasi baru** yang mengikat langsung ke `TermuxService`, `TerminalSession`, `TermuxShellManager`, dan `ExecutionCommand`. |
| `ui/screens/TerminalScreen.kt` | Bungkus `com.termux.view.TerminalView` menggunakan `AndroidView` | **Ganti** output `LazyColumn` dengan `TerminalView` asli di dalam chrome tab/extra-keys CUYA. |
| `supervisor/ProcessSupervisor.kt` | Koordinasikan dengan `TermuxService` | Gunakan PTY session asli `TermuxService.createTermuxSession(...)` atau `createTermuxTask(...)`, jangan menggantinya dengan `ProcessBuilder`. |
| `AndroidManifest.xml` | Merge ke `:app/src/main/AndroidManifest.xml` | Pertahankan `TermuxActivity`, `TermuxService`, `RunCommandService`, `TermuxFileReceiverActivity`, `TermuxBoot`. |

## 5. Checklist Migrasi & Kompatibilitas Identitas

1. **Application ID & SharedUserId**:
   - Untuk memakai data Termux resmi langsung dan kompatibel penuh dengan add-on (`Termux:API`, `Termux:Boot`, `Termux:Styling`), **semua paket** harus memiliki `applicationId` dan **signing certificate** yang sama.
   - Jika tidak mengganti Termux resmi (berjalan berdampingan), gunakan `EXTERNAL_TERMUX_IPC` (`com.termux.permission.RUN_COMMAND` + `allow-external-apps=true` di `~/.termux/termux.properties`).
2. **Backup Sebelum Migrasi**:
   ```sh
   termux-setup-storage
   tar -zcf /sdcard/Download/termux-backup-$(date +%Y%m%d).tar.gz -C /data/data/com.termux/files ./home ./usr
   tar -tzf /sdcard/Download/termux-backup-YYYYMMDD.tar.gz | head -n 30
   ```
3. **Verifikasi Wajib pada Perangkat Android Fisik**:
   - `pkg update && pkg upgrade`
   - `pkg install nodejs python git ffmpeg openssh tmux`
   - Interactive TUI (`htop`, `vim`, `tmux`) di `TerminalView` asli
   - Concurrent Node.js & Python background sessions + recovery
   - Reboot test dengan `Termux:Boot` dan konfigurasi baterai OEM
