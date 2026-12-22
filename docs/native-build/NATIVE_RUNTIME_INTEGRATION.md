# NATIVE_RUNTIME_INTEGRATION.md — Upstream Runtime Audit & Binding Plan

## 1. Temuan Aktual dari Source Upstream (`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)

### Modul & Kelas Kunci
1. **`:terminal-emulator`** (`namespace "com.termux.emulator"`):
   - 19 file Java utama termasuk `JNI.java`, `TerminalSession.java`, `TerminalEmulator.java`, `TerminalBuffer.java`, `TerminalRow.java`, `TerminalColors.java`, `KeyHandler.java`, `WcWidth.java`, `ByteQueue.java`.
   - Native library: `src/main/jni/Android.mk` -> **`libtermux.so`** dari `termux.c` (membuka `/dev/ptmx`, `createSubprocess`, `setPtyWindowSize`, `waitFor`, `close`).
2. **`:terminal-view`** (`namespace "com.termux.view"`):
   - 8 file Java utama termasuk `TerminalView.java`, `TerminalRenderer.java`, `TerminalViewClient.java`, `GestureAndScaleRecognizer.java`, dan text selection controllers.
   - `api project(":terminal-emulator")`.
3. **`:termux-shared`** (`namespace = "com.termux.shared"`):
   - Dependency: `appcompat:1.6.1`, `annotation:1.9.0`, `core:1.13.1`, `material:1.12.0`, `guava:24.1-jre`, `markwon:4.6.2`, `hiddenapibypass:6.1`, `window:1.1.0`, `commons-io:2.5` (dikunci — jangan dinaikkan di atas 2.5 karena Android < 8), `termux-am-library:v2.0.0`, dan `project(":terminal-view")`.
   - Native library: `src/main/cpp/Android.mk` -> **`liblocal-socket.so`** dari `local-socket.cpp` (`LOCAL_LDLIBS := -llog`).
4. **`:app`** (`manifestPlaceholders.TERMUX_PACKAGE_NAME = "com.termux"`):
   - Native library: `src/main/cpp/Android.mk` -> **`libtermux-bootstrap.so`** dari `termux-bootstrap-zip.S` + `termux-bootstrap.c`.
   - Bootstrap extraction: `TermuxInstaller.java` mengekstrak `libtermux-bootstrap.so` ke `/data/data/com.termux/files/usr`.
   - Service & session: `TermuxService.java`, `TermuxActivity.java`, `RunCommandService.java`, `TermuxDocumentsProvider.java`.

## 2. Konflik Kritis yang Teridentifikasi
1. **`applicationId` & Hardcoded `$PREFIX`**:
   - Workspace ini: `com.aistudio.cuyaterminal.kxmpvz`.
   - Upstream: `com.termux` (dinyatakan di `TermuxConstants.java:294-300` bahwa bootstrap binary memiliki `/data/data/com.termux/files/usr` hardcoded).
   - **Solusi**: Cabang fork `NATIVE_TERMUX_FORK` wajib memakai `applicationId = "com.termux"` (atau mengompilasi ulang seluruh `termux-packages`).
2. **Manifest & `sharedUserId`**:
   - Upstream memakai `android:sharedUserId="${TERMUX_PACKAGE_NAME}"`, `android:allowBackup="false"`, `android:supportsRtl="false"`, dan izin berbahaya/khusus (`MANAGE_EXTERNAL_STORAGE`, `READ_LOGS`, `DUMP`, `WRITE_SECURE_SETTINGS`, `REQUEST_INSTALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`).
   - Workspace ini sengaja menjaga izin minimal dan kompatibilitas Google Play/SAF.
3. **AGP, Java, & Desugaring**:
   - Upstream: AGP `8.13.2`, Java 8, `coreLibraryDesugaringEnabled true` (`desugar_jdk_libs:1.1.5`), `useLegacyPackaging true` untuk `jniLibs`.
   - Workspace ini: AGP `9.1.1`, Kotlin `2.4.21`, Java 11.
4. **Resource & Theme**:
   - Upstream memakai `Theme.TermuxApp.DayNight.DarkActionBar` / `Theme.TermuxActivity.DayNight.NoActionBar`; CUYA memakai AMOLED Compose `CuyaTerminalTheme` (`#030303`/`#050505`).

## 3. Kontrak 3 Mode Engine Tetap Terpisah
- **`NATIVE_TERMUX_FORK`** (`isEmbeddedNative=true, isNativeTermux=true, supportsTermuxPackages=true`)
- **`EXTERNAL_TERMUX_IPC`** (`isEmbeddedNative=false, isNativeTermux=false, supportsTermuxPackages=true`)
- **`ANDROID_POSIX_FALLBACK`** (`isEmbeddedNative=false, isNativeTermux=false, supportsTermuxPackages=false`)

## 4. Kemampuan Aktual Workspace Ini
- **PTY upstream aktif?** **TIDAK** (`libtermux.so` belum dikompilasi).
- **Bootstrap terpasang?** **TIDAK** (hanya verifier SHA-256 `BootstrapVerifier` yang siap pakai).
- **`pkg` / `apt` berjalan?** **TIDAK** (diblokir jujur di mode `FALLBACK SHELL`).
