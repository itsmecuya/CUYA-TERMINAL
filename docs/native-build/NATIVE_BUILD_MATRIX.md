# NATIVE_BUILD_MATRIX.md — Verified Native Build & ABI Matrix

Data diambil langsung dari `/tmp/termux-app-upstream` commit `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`.

## 1. Versi Konfigurasi Build Upstream vs Workspace
| Properti | Upstream (`gradle.properties` / `build.gradle`) | Workspace Ini | Status |
|---|---|---|---|
| **AGP** | `8.13.2` | `9.1.1` | Perbedaan major (perlu uji migrasi) |
| **`ndkVersion`** | `29.0.14206865` | *Tidak terpasang* | **BLOCKED** |
| **Native Build System** | **`ndkBuild` (`Android.mk`)** | *Tidak dikonfigurasi* | **BLOCKED** |
| **`compileSdkVersion`** | `36` | `37` | Perlu penyelarasan |
| **`minSdkVersion`** | `21` | `24` | Kompatibel (workspace lebih ketat) |
| **`targetSdkVersion`** | `28` | `37` | Lihat `TARGET_SDK_WX_ANALYSIS.md` |
| **C Flags** | `-std=c11 -Wall -Wextra -Werror -Os -fno-stack-protector -Wl,--gc-sections` | — | Diambil dari `terminal-emulator/build.gradle` & `app/build.gradle` |
| **Java / Desugaring** | Java 8 + `desugar_jdk_libs:1.1.5` | Java 11 | Perlu penyelarasan saat merge |
| **JNI Packaging** | `useLegacyPackaging true` | default | Wajib di fork untuk `libtermux-bootstrap.so` |
| **Extra Maven Repo** | `https://jitpack.io` | tidak ada | Diperlukan untuk `termux-am-library:v2.0.0` |

## 2. Target Native Library Upstream (Semua via `ndkBuild`)
| Library | Module & Makefile | Source Files | Status Kompilasi di Container |
|---|---|---|---|
| `libtermux.so` | `:terminal-emulator/src/main/jni/Android.mk` | `termux.c` | **Belum dicoba (NDK absent)** |
| `liblocal-socket.so` | `:termux-shared/src/main/cpp/Android.mk` | `local-socket.cpp` (`-llog`) | **Belum dicoba (NDK absent)** |
| `libtermux-bootstrap.so` | `:app/src/main/cpp/Android.mk` | `termux-bootstrap-zip.S`, `termux-bootstrap.c` | **Belum dicoba (NDK & bootstrap zip absent)** |

## 3. Matriks ABI & Verified Bootstrap Checksums (`apt-android-7`)
Release tag: `bootstrap-2026.02.12-r1%2Bapt.android-7`

| Android ABI | Termux Arch | Didukung Upstream | SHA-256 Terverifikasi (`app/build.gradle`) | Status Build Lokal |
|---|---|---|---|---|
| `arm64-v8a` | `aarch64` | Ya | `ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3` | **Belum dicoba** |
| `armeabi-v7a` | `arm` | Ya | `a38f4d3b2f735f83be2bf54eff463e86dc32a3e2f9f861c1557c4378d249c018` | **Belum dicoba** |
| `x86_64` | `x86_64` | Ya | `b7fd0f2e3a4de534be3144f9f91acc768630fc463eaf134ab2e64c545e834f7a` | **Belum dicoba** |
| `x86` | `i686` | Ya | `f5bc0b025b9f3b420b5fcaeefc064f888f5f22a0d6fd7090f4aac0c33eb3555b` | **Belum dicoba** |

## 4. ABI yang Tidak Didukung
- `armeabi`, `mips`, `mips64`: tidak tercantum di `abiFilters` upstream `e61a5bec`.
