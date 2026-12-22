# UPSTREAM_INTEGRATION_STATUS.md — Official Termux Acquisition & Integration Status

## 1. Status Akuisisi Upstream
- **Repository**: `https://github.com/termux/termux-app.git`
- **Pinned Commit**: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` (*"Changed: Do not show toast on title change of non-current sessions"*)
- **Status Akuisisi**: **SOURCE ACQUIRED (staging read-only di `/tmp/termux-app-upstream`)** — HEAD SHA terverifikasi persis `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`.
- **Alasan Tidak Disalin Langsung ke `:app` Workspace Ini**:
  1. Container build **tidak memiliki Android NDK (`29.0.14206865`), `ndk-build`, maupun `clang`**, sehingga `libtermux.so`, `liblocal-socket.so`, dan `libtermux-bootstrap.so` **tidak dapat dikompilasi**.
  2. Menyalin `:terminal-emulator` tanpa `libtermux.so` terkompilasi akan memicu `UnsatisfiedLinkError` pada `JNI.java` (`System.loadLibrary("termux")`).
  3. **Prefix Hardcoded**: `TermuxConstants.java` (baris 294–300) menegaskan bahwa semua binary dalam bootstrap Termux di-hardcode ke `/data/data/com.termux/files/usr`. `applicationId` workspace ini (`com.aistudio.cuyaterminal.kxmpvz`) berbeda dari `com.termux`.
  4. **AGP & SDK Delta**: Upstream memakai AGP `8.13.2`, `targetSdkVersion = 28`, `compileSdkVersion = 36`, `minSdkVersion = 21`, Java 8 + desugaring; workspace ini memakai AGP `9.1.1`, Kotlin `2.4.21`, `targetSdk = 37`, `compileSdk = 37`, `minSdk = 24`.

## 2. Status Integrasi per Komponen
| Komponen | Status | Keterangan Aktual |
|---|---|---|
| Upstream Source Audit | **DONE** | Seluruh `gradle.properties`, `build.gradle`, `Android.mk`, `termux.c`, `JNI.java`, `TermuxConstants.java`, `TermuxBootstrap.java`, dan `AndroidManifest.xml` sudah diaudit langsung. |
| `BootstrapVerifier` (SHA-256) | **IMPLEMENTED** | Checksum `apt-android-7` (`2026.02.12-r1+apt.android-7`) & `apt-android-5` (`2022.04.28-r6+apt-android-5`) diekstrak persis dari `app/build.gradle`. |
| `TermuxContracts` + `PendingIpcRegistry` | **IMPLEMENTED** | Versi/SDK/NDK/AGP terpin, nonce anti-replay 128-bit single-use, redaksi kredensial. |
| `TerminalView` & `TerminalSession` | **BLOCKED (B1/B2)** | Menunggu NDK `29.0.14206865` & penggabungan ke proyek multi-module `termux-app`. |
| `libtermux.so`, `liblocal-socket.so`, `libtermux-bootstrap.so` | **BLOCKED (B2)** | Tidak ada NDK/`ndk-build` di container. Tidak dibuat binary palsu. |
| `pkg` / `apt` Bootstrap | **BLOCKED (B2/B3/B4)** | Tidak dibundel atau disimulasikan; ditolak jujur di `FALLBACK SHELL`. |

## 3. File yang Dibuat / Diubah pada Tahap Ini
- **Baru**: `app/src/main/java/com/example/core/BootstrapVerifier.kt`, `UPSTREAM_INTEGRATION_STATUS.md`, `NATIVE_RUNTIME_INTEGRATION.md`, `NATIVE_BUILD_MATRIX.md`, `TARGET_SDK_WX_ANALYSIS.md`, `LOCAL_BUILD_AND_DEVICE_TEST_GUIDE.md`, `REMAINING_BLOCKERS.md`.
- **Diubah**: `app/src/main/java/com/example/core/TermuxContracts.kt`, `app/src/main/java/com/example/core/TermuxBridge.kt`, `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`, `app/src/test/java/com/example/TermuxIntegrationRobolectricTest.kt`.
- **Dipertahankan Utuh**: Seluruh UI AMOLED Cyber Minimalism, Dashboard, Room, DataStore, Project Manager, File Explorer, Command Center, Multi-Session Supervisor, Foreground Service, Boot Receiver, Runtime Detector, `ProjectLaunchPipeline`, `StorageBoundary`, dan seluruh test sebelumnya.
