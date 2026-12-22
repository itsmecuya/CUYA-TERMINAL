# CUYA NATIVE FORK STATUS

**Produk**: CUYA TERMINAL MOD  
**Fase**: Master Prompt 06 — Native Fork Bring-Up & Upstream Migration  
**Target `applicationId`**: `com.cuya.terminal`  
**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Upstream Pinned SHA**: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**NDK Terpasang & Terverifikasi**: **`29.0.14206865`** (r29, Clang `21.0.0`, `/opt/android/sdk/ndk/29.0.14206865`)

---

## 1. Pemisahan Ketat Status Validasi

| Tahap | Status | Detail Faktual |
|---|---|---|
| **1. Source Integration** | **PASS** | Staging fork terisolasi disiapkan di `/tmp/cuya-termux-fork-staging` via `scripts/prepare_staging_fork.sh` (16 patch bedah, remote git dihapus, workspace `/app` tidak diubah). |
| **2. Native Compilation (`ndk-build`)** | **PARTIAL** | **`libtermux.so`** dan **`liblocal-socket.so`** berhasil dikompilasi nyata across **4 ABI** (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) memakai NDK `29.0.14206865`. **`libtermux-bootstrap.so`** dilewati secara jujur karena bootstrap kustom `com.cuya.terminal` belum tersedia. |
| **3. APK Compilation (Staging Fork)** | **BLOCKED** | Terblokir pada ketiadaan arsip bootstrap kustom `bootstrap-{aarch64,arm,i686,x86_64}.zip` untuk prefix `com.cuya.terminal` (tanpa bootstrap palsu & tanpa release signing). |
| **4. Runtime Test (PTY / Shell / Bootstrap)** | **NOT_RUN** | Pengujian `loadLibrary`, `createSubprocess`, `TerminalSession`, `TerminalView`, dan `pkg`/`apt` belum dapat dijalankan tanpa fork APK utuh dan emulator/device. |
| **5. Real-Device Test (Android 10–16)** | **NOT_RUN** | Pengujian W^X, SELinux, Phantom Process Killer, FGS, boot, dan OEM battery killer membutuhkan perangkat fisik. |

---

## 2. Perubahan Environment yang Tercatat

- **Instalasi NDK**: `ndk;29.0.14206865` dipasang melalui `/opt/android/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=/opt/android/sdk "ndk;29.0.14206865"` (log: `/tmp/ndk_install.log`, exit code `0`).
- **Hasil `scripts/check_native_env.sh`**: **0 failure(s), 1 warning(s)** (`cmake` opsional tidak terpasang; upstream memakai `ndk-build`).
- **Workspace Utama (`/app`)**: Tetap utuh di `applicationId = "com.aistudio.cuyaterminal.kxmpvz"`, `targetSdk = 37`, tanpa `productFlavors`, tanpa fake `.so`, dan tanpa git commit/push.

---

## 3. Ringkasan 16 Patch Bedah pada Staging Fork

Seluruh perubahan diterapkan melalui `scripts/prepare_staging_fork.sh` (tanpa *global find-and-replace*):
- `app/build.gradle` (4 patch): set `applicationId "com.cuya.terminal"` (tetap mempertahankan `namespace "com.termux"`), update `manifestPlaceholders.TERMUX_PACKAGE_NAME`, update `manifestPlaceholders.TERMUX_APP_NAME`, dan guard `downloadBootstraps` memakai `CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD`.
- `TermuxConstants.java` (9 patch): update `TERMUX_APP_NAME`, tambah `TERMUX_JAVA_NAMESPACE = "com.termux"`, set `TERMUX_PACKAGE_NAME = "com.cuya.terminal"`, serta **rebind 7 konstanta nama kelas Java** (`BUILD_CONFIG_CLASS_NAME`, `FILE_SHARE_RECEIVER_ACTIVITY_CLASS_NAME`, `FILE_VIEW_RECEIVER_ACTIVITY_CLASS_NAME`, `TERMUX_ACTIVITY_NAME`, `TERMUX_SETTINGS_ACTIVITY_NAME`, `TERMUX_SERVICE_NAME`, `RUN_COMMAND_SERVICE_NAME`) kembali ke `TERMUX_JAVA_NAMESPACE` agar resolusi kelas tetap benar!
- `termux-shared/src/main/res/values/strings.xml` (3 patch): update entity `TERMUX_PACKAGE_NAME`, `TERMUX_APP_NAME`, dan `TERMUX_PREFIX_DIR_PATH`.
- Sisa 35 kemunculan literal `/data/data/com.termux` di staging berada di komentar Javadoc contoh (ditandai untuk review akhir sebelum rilis).

---

## 4. Keterbatasan Saat Ini

- Tidak ada simulasi PTY, tidak ada `.so` palsu, tidak ada bootstrap palsu, tidak ada klaim `pkg`/`apt` berfungsi.
- Tidak ada commit, push, PR, branch, atau release GitHub.
- Tidak ada signing atau release APK final.
