# NATIVE LIBRARY INTEGRATION REPORT

**Toolchain Terverifikasi**: Android NDK **`29.0.14206865`** (r29, Clang `21.0.0`, `APP_PLATFORM=android-21`)  
**Sumber**: Staging fork `/tmp/cuya-termux-fork-staging` dari commit pinned `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**Skrip Build**: `scripts/build_staging_native_libs.sh`  
**Output Artefak Staging**: `/tmp/cuya-native-build-out/` (terpisah dari `/app`, tidak ada `.so` palsu di workspace)

---

## 1. Hasil Kompilasi Nyata (`ndk-build`)

| Modul | Library | Status Kompilasi | Catatan |
|---|---|---|---|
| `:terminal-emulator` | **`libtermux.so`** | **BERHASIL (4/4 ABI)** | `-std=c11 -Wall -Wextra -Werror -Os -fno-stack-protector -Wl,--gc-sections` |
| `:termux-shared` | **`liblocal-socket.so`** | **BERHASIL (4/4 ABI)** | `APP_STL := c++_static`, `LOCAL_LDLIBS := -llog` |
| `:app` | **`libtermux-bootstrap.so`** | **DILEWATI (BLOCKED)** | Menunggu 4 arsip `bootstrap-*.zip` kustom `com.cuya.terminal` (tidak memakai bootstrap palsu) |

> **Peringatan Non-Fatal NDK**: `APP_PLATFORM android-21 is higher than android:minSdkVersion 1` muncul karena `AndroidManifest.xml` modul library upstream tidak mencantumkan `<uses-sdk>`. Tidak memengaruhi biner hasil kompilasi karena `app` memakai `minSdk >= 21`.

---

## 2. Verifikasi ELF & Alignment Page Size 16KB (`llvm-readelf`)

| Library | ABI | Ukuran (byte) | Format ELF | Mesin | LOAD Alignment |
|---|---|---:|---|---|---|
| `libtermux.so` | `arm64-v8a` | `9,632` | `ELF64` | `AArch64` | **`0x4000` (16KB aligned)** |
| `libtermux.so` | `x86_64` | `9,456` | `ELF64` | `X86-64` | **`0x4000` (16KB aligned)** |
| `libtermux.so` | `armeabi-v7a` | `6,916` | `ELF32` | `ARM` | `0x1000` (4KB) |
| `libtermux.so` | `x86` | `7,760` | `ELF32` | `Intel 80386` | `0x1000` (4KB) |
| `liblocal-socket.so` | `arm64-v8a` | `935,528` | `ELF64` | `AArch64` | **`0x4000` (16KB aligned)** |
| `liblocal-socket.so` | `x86_64` | `917,128` | `ELF64` | `X86-64` | **`0x4000` (16KB aligned)** |
| `liblocal-socket.so` | `armeabi-v7a` | `592,680` | `ELF32` | `ARM` | `0x1000` (4KB) |
| `liblocal-socket.so` | `x86` | `835,704` | `ELF32` | `Intel 80386` | `0x1000` (4KB) |

> **Temuan Positif Android 15/16**: Karena dikompilasi dengan **NDK `29.0.14206865`**, seluruh biner 64-bit (`arm64-v8a` dan `x86_64`) otomatis memenuhi **16KB page-size alignment (`0x4000`)**.

---

## 3. Verifikasi Simbol JNI Ter-export (`llvm-nm -D --defined-only`)

### `libtermux.so` (5/5 simbol cocok — 4 ABI)
- `Java_com_termux_terminal_JNI_createSubprocess`
- `Java_com_termux_terminal_JNI_setPtyWindowSize`
- `Java_com_termux_terminal_JNI_setPtyUTF8Mode`
- `Java_com_termux_terminal_JNI_waitFor`
- `Java_com_termux_terminal_JNI_close`

### `liblocal-socket.so` (9/9 simbol cocok — 4 ABI)
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_createServerSocketNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_closeSocketNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_acceptNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_readNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_sendNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_availableNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_setSocketReadTimeoutNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_setSocketSendTimeoutNative`
- `Java_com_termux_shared_net_socket_local_LocalSocketManager_getPeerCredNative`

> **Catatan `FindClass` di `local-socket.cpp`**: Sumber C++ memanggil `env->FindClass("com/termux/shared/jni/models/JniResult")`. Karena `namespace` Java `com.termux` dipertahankan pada staging fork, referensi kelas JNI tetap 100% cocok meski `applicationId` berubah menjadi `com.cuya.terminal`.

### `libtermux-bootstrap.so` (Belum dikompilasi)
- Simbol yang diharapkan: `Java_com_termux_app_TermuxInstaller_getZip`
- Menunggu arsip bootstrap kustom `com.cuya.terminal`.

---

## 4. Apa yang Belum Teruji (Harus Jujur)
Keberhasilan kompilasi `.so` dan verifikasi simbol ELF **belum** membuktikan runtime PTY bekerja. Pengujian `System.loadLibrary`, alokasi PTY `createSubprocess`, `TerminalSession`, `TerminalView`, input keyboard, resize, ANSI escape sequences, dan siklus proses wajib dijalankan pada APK fork di emulator/perangkat fisik (lihat `DEVICE_VALIDATION_CHECKLIST.md`).
