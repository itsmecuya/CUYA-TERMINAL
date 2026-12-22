# CUYA TOOLCHAIN COMPATIBILITY — NDK 29 vs NDK 30

**Tanggal Audit**: Master Prompt 08  
**Keputusan**: **Tidak mengubah `ndkVersion` pada `termux-app` staging fork (`29.0.14206865`)**, karena pemisahan NDK antara aplikasi native dan bootstrap `termux-packages` kompatibel secara arsitektur dan tidak perlu disamakan secara paksa.

---

## 1. Perbandingan Dua Toolchain Terverifikasi

| Komponen | `termux-app` Staging Fork (`e61a5bec...`) | `termux-packages` HEAD (`586fee13...`) |
|---|---|---|
| **NDK Version** | **`29.0.14206865`** (terpasang di `/opt/android/sdk/ndk/29.0.14206865`) | **`TERMUX_NDK_VERSION_NUM="30"`** (`properties.sh:308`; r30 stabil `30.0.16248370` tersedia di `sdkmanager`) |
| **Clang** | Clang **`21.0.0`** (r563880c) | LLVM/Clang bawaan NDK r30 (`ghcr.io/termux/package-builder`) |
| **Target API Level** | `APP_PLATFORM=android-21` (`minSdk 21`, `targetSdk 28`, `compileSdk 36`) | Umumnya `api-24` (`apt-android-7` / Android 7.0+) — *wajib diselaraskan dengan `minSdk` APK CUYA (rekomendasi `minSdk 24`)* |
| **ABI Matrix** | `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86` | `aarch64`, `arm`, `i686`, `x86_64` |
| **ELF Interpreter** | Shared library (`ET_DYN`, tanpa `PT_INTERP`) | `/system/bin/linker64` (64-bit) / `/system/bin/linker` (32-bit) |
| **Shared Library Dependencies** | `libtermux.so`: `libc`, `libm`, `libdl`; `liblocal-socket.so`: `liblog`, `libc`, `libm`, `libdl` (dengan `c++_static`) | Hanya Bionic sistem + library internal di `$PREFIX/lib` |
| **16 KB Page-Size (`PT_LOAD`)** | Terverifikasi **`0x4000` (16 KB)** pada `arm64-v8a` & `x86_64` | Wajib diverifikasi pada `.so`/biner hasil build bootstrap dengan `llvm-readelf` |

---

## 2. Apakah NDK 29 dan NDK 30 Boleh Berbeda?

**YA — aman secara teknis** karena:
1. **`libtermux.so` & `liblocal-socket.so`** dimuat ke dalam proses ART aplikasi melalui `System.loadLibrary()`, dan hanya bergantung pada ABI stabil Bionic NDK (`libc.so`, `libm.so`, `libdl.so`, `liblog.so`) dengan `APP_STL := c++_static`.
2. **Biner dalam bootstrap** (`bash`, `apt`, `dpkg`, `python`, `node`, dll.) adalah **executable mandiri** yang dijalankan dalam proses anak melalui `execve()` setelah `fork()`. Mereka **tidak** melakukan linking dinamis terhadap `libtermux.so` atau `liblocal-socket.so` dan tidak berbagi struct C++ STL antar-proses.
3. **Satu-satunya kontrak runtime yang mengikat keduanya** adalah:
   - `minSdk` APK ≥ API level minimum bootstrap (aman jika memakai `minSdk 24` pada CUYA).
   - ABI arsitektur cocok (`arm64-v8a` ↔ `aarch64`, `armeabi-v7a` ↔ `arm`, `x86_64` ↔ `x86_64`, `x86` ↔ `i686`).
   - 16 KB page-size alignment (`0x4000`) pada seluruh ELF 64-bit jika menargetkan perangkat Android 15/16 16 KB page size.

---

## 3. Rekomendasi

- **Pertahankan** `ndkVersion = 29.0.14206865` untuk `termux-app` staging fork (sudah teruji mengompilasi 8/8 `.so` dengan 16 KB alignment & zero error).
- **Gunakan image resmi `ghcr.io/termux/package-builder`** dengan commit `termux-packages` dipin (`586fee136a51a87e0fdd434924c594848635b35b`) untuk build bootstrap kustom, lalu audit `PT_INTERP`, `RUNPATH`, `NEEDED`, dan `PT_LOAD` alignment hasilnya lewat `scripts/verify_custom_bootstrap.sh`.
- Jangan menaikkan `termux-app` ke NDK r30 tanpa uji ulang kompilasi `termux.c` (`-Werror`), `local-socket.cpp`, dan `termux-bootstrap-zip.S`.
