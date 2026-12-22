# NATIVE ELF COMPATIBILITY REPORT

**Toolchain Audit**: `llvm-readelf` & `llvm-nm` dari **Android NDK `29.0.14206865`** (r29, Clang `21.0.0`)  
**Sumber Library**: `/tmp/cuya-native-build-out/` (hasil kompilasi nyata dari staging fork commit `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)

---

## 1. Pemisahan Status

- **Berhasil dikompilasi**: `libtermux.so` (4 ABI) dan `liblocal-socket.so` (4 ABI) — **8/8 file `.so`**.
- **Berhasil diperiksa (`llvm-readelf` + `llvm-nm`)**: Seluruh **8/8 file `.so`** lulus inspeksi header ELF, `NEEDED`, `SONAME`, `PT_LOAD`, `GNU_RELRO`, `GNU_STACK`, `BIND_NOW`, dan simbol JNI.
- **Belum dikompilasi**: `libtermux-bootstrap.so` (membutuhkan arsip bootstrap kustom `com.cuya.terminal`).
- **Belum diuji pada Android**: Runtime `System.loadLibrary()`, alokasi PTY nyata, IPC local socket, dan perilaku SELinux pada perangkat fisik.

> **Peringatan Jujur**: Hasil `llvm-nm` dan `llvm-readelf` membuktikan validitas struktur biner & export simbol statis — **bukan** bukti bahwa runtime JNI/PTY sudah berjalan di Android.

---

## 2. Matriks Lengkap ELF Audit (8 Biner Nyata)

| Library | ABI | Ukuran | Class / Machine | `NEEDED` | `PT_LOAD` Align | 16KB Page Ready? | Security Flags | JNI Exports |
|---|---|---:|---|---|---|---|---|---|
| `libtermux.so` | `arm64-v8a` | `9,632 B` | `ELF64` / `AArch64` | `libc`, `libm`, `libdl` | **`0x4000`** | **YA (16 KB)** | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **5/5** |
| `libtermux.so` | `x86_64` | `9,456 B` | `ELF64` / `X86-64` | `libc`, `libm`, `libdl` | **`0x4000`** | **YA (16 KB)** | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **5/5** |
| `libtermux.so` | `armeabi-v7a` | `6,916 B` | `ELF32` / `ARM` | `libc`, `libm`, `libdl` | `0x1000` | N/A (32-bit) | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **5/5** |
| `libtermux.so` | `x86` | `7,760 B` | `ELF32` / `i386` | `libc`, `libm`, `libdl` | `0x1000` | N/A (32-bit) | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **5/5** |
| `liblocal-socket.so` | `arm64-v8a` | `935,528 B` | `ELF64` / `AArch64` | `liblog`, `libc`, `libm`, `libdl` | **`0x4000`** | **YA (16 KB)** | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **9/9** |
| `liblocal-socket.so` | `x86_64` | `917,128 B` | `ELF64` / `X86-64` | `liblog`, `libc`, `libm`, `libdl` | **`0x4000`** | **YA (16 KB)** | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **9/9** |
| `liblocal-socket.so` | `armeabi-v7a` | `592,680 B` | `ELF32` / `ARM` | `liblog`, `libc`, `libm`, `libdl` | `0x1000` | N/A (32-bit) | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **9/9** |
| `liblocal-socket.so` | `x86` | `835,704 B` | `ELF32` / `i386` | `liblog`, `libc`, `libm`, `libdl` | `0x1000` | N/A (32-bit) | `BIND_NOW`, `NOW`, `GNU_RELRO`, `GNU_STACK RW` | **9/9** |

---

## 3. Verifikasi `RPATH`/`RUNPATH` & Simbol Impor Bionic

- **Zero `RPATH` / `RUNPATH`**: Tidak ada satu pun dari 8 biner yang membocorkan path host atau `/data/data/com.termux`.
- **`SONAME` Cocok**: `[libtermux.so]` dan `[liblocal-socket.so]`.
- **Impor PTY/Socket Bionic (`llvm-nm -D --undefined-only`)**:
  - `libtermux.so`: `execvp@LIBC`, `grantpt@LIBC`, `ptsname_r@LIBC`, `unlockpt@LIBC`.
  - `liblocal-socket.so`: `__android_log_write`, `socket@LIBC`.
- **Hardening**: Seluruh biner memiliki `GNU_STACK RW` (non-executable stack), `GNU_RELRO`, dan `BIND_NOW`/`DF_1_NOW` (Full RELRO).
- **Packaging APK Upstream**: `packagingOptions { jniLibs { useLegacyPackaging true } }` (`app/build.gradle:125–128`) wajib dipertahankan pada APK staging fork; untuk perangkat 16 KB page size Android 15/16 pastikan zip alignment APK juga diverifikasi saat APK staging selesai dibangun.
