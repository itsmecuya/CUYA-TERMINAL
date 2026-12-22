# NATIVE BUILD PIPELINE — CUYA TERMINAL MOD

**Upstream Reference**: `https://github.com/termux/termux-app.git`  
**Pinned Commit SHA**: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`  
**Build System Native Upstream**: **`ndk-build` (`Android.mk`)** — bukan CMake  
**NDK Versi Upstream**: **`29.0.14206865`** (`gradle.properties`)

---

## 1. Status Lingkungan Build Container Saat Ini (Audit Nyata)

Hasil verifikasi langsung di container ini (juga dapat dijalankan ulang via `scripts/check_native_env.sh`):

| Komponen | Status | Detail Aktual |
|---|---|---|
| `git` | PASS | `git version 2.39.5` |
| `java` | PASS | OpenJDK Temurin `21.0.13.1` LTS |
| `ANDROID_SDK_ROOT` | PASS | `/opt/android/sdk` |
| SDK Platforms | PASS | `android-36`, `android-36.1`, `android-37.0` |
| **Android NDK `29.0.14206865`** | **FAIL (Tidak Ada)** | `ANDROID_NDK_HOME` kosong; `/opt/android/sdk/ndk` tidak ada |
| **`ndk-build` & NDK `clang`** | **FAIL (Tidak Ada)** | Tidak tersedia di container |
| `cmake` | WARN (Tidak Ada) | Tidak ada (opsional — upstream memakai `ndk-build`) |
| Upstream clone `/tmp/termux-app-upstream` | PASS | Detached HEAD `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` |

> **Kebijakan Tanpa Simulasi**: Tidak ada file `.so` palsu, stub JNI dummy, atau arsip bootstrap fiktif yang dibuat di workspace ini.

---

## 2. Target Native Library Upstream (3 Modul)

Semua target memakai `ndkBuild` dari `Android.mk`:

| Modul Gradle | File `Android.mk` | Nama Library | Source Utama | Flag / Link |
|---|---|---|---|---|
| `:terminal-emulator` | `terminal-emulator/src/main/jni/Android.mk` | `libtermux.so` | `termux.c` | `-std=c11 -Wall -Wextra -Werror -Os -fno-stack-protector -Wl,--gc-sections` (di `app/build.gradle`) |
| `:termux-shared` | `termux-shared/src/main/cpp/Android.mk` | `liblocal-socket.so` (`LOCAL_MODULE := local-socket`) | `local-socket.cpp` | `LOCAL_LDLIBS := -llog` |
| `:app` | `app/src/main/cpp/Android.mk` | `libtermux-bootstrap.so` | `termux-bootstrap-zip.S`, `termux-bootstrap.c` | `.incbin "bootstrap-<arch>.zip"`; JNI `Java_com_termux_app_TermuxInstaller_getZip` |

### Konfigurasi Packaging Penting (`app/build.gradle:125–128`)
```groovy
packagingOptions {
    jniLibs {
        useLegacyPackaging true
    }
}
```
Wajib dipertahankan agar `.so` diekstrak ke filesystem native lib dir (penting untuk eksekusi/bootstrap Termux dan kompatibilitas lama).

---

## 3. Matriks ABI & Bootstrap `apt-android-7`

Sumber resmi dari `app/build.gradle` (commit `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`), varian default `TERMUX_PACKAGE_VARIANT="apt-android-7"`, versi **`2026.02.12-r1+apt.android-7`**:

| Android ABI | Nama Arsip Bootstrap | SHA-256 Terverifikasi (`app/build.gradle`) |
|---|---|---|
| `arm64-v8a` | `bootstrap-aarch64.zip` | `ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3` |
| `armeabi-v7a` | `bootstrap-arm.zip` | `a38f4d3b2f735f83be2bf54eff463e86dc32a3e2f9f861c1557c4378d249c018` |
| `x86` | `bootstrap-i686.zip` | `f5bc0b025b9f3b420b5fcaeefc064f888f5f22a0d6fd7090f4aac0c33eb3555b` |
| `x86_64` | `bootstrap-x86_64.zip` | `b7fd0f2e3a4de534be3144f9f91acc768630fc463eaf134ab2e64c545e834f7a` |

> **Peringatan Custom Prefix (Strategy 2)**: SHA-256 di atas **hanya** berlaku untuk Strategy 1 (`com.termux`). Untuk Strategy 2 (`com.cuya.terminal`), arsip `bootstrap-*.zip` **wajib** dibangun ulang dari `termux-packages`, lalu `variant.javaCompileProvider.get().dependsOn(downloadBootstraps)` pada `app/build.gradle:241` harus dimatikan/diganti agar Gradle tidak menimpa bootstrap kustom.

---

## 4. Urutan Build Lokal (Mesin Developer / CI dengan NDK)

1. **Prasyarat Lokal**:
   - JDK 17 atau 21
   - Android SDK Platform `android-36`
   - Android NDK **`29.0.14206865`** (pasang via `sdkmanager "ndk;29.0.14206865" "platforms;android-36"`)
   - Clone `https://github.com/termux/termux-app.git` dan checkout tepat `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`
2. **Audit Lingkungan**:
   ```bash
   TERMUX_UPSTREAM_DIR=/path/to/termux-app ./scripts/check_native_env.sh
   ```
3. **Verifikasi Build Strategy 1 (Bring-up `com.termux`, Dry-Run & Compile)**:
   ```bash
   TERMUX_UPSTREAM_DIR=/path/to/termux-app \
     ./scripts/build_termux_fork_local.sh --prefix-mode original
   # Tambahkan --execute untuk menjalankan compileDebugJavaWithJavac (tanpa release signing)
   ```
4. **Verifikasi Build Strategy 2 (Custom Prefix `com.cuya.terminal`)**:
   - Bangun bootstrap kustom di `termux-packages` dengan:
     - `TERMUX_APP__PACKAGE_NAME=com.cuya.terminal`
     - `TERMUX__ROOTFS=/data/data/com.cuya.terminal/files`
     - `TERMUX__PREFIX=/data/data/com.cuya.terminal/files/usr`
   - Jalankan wrapper:
     ```bash
     TERMUX_UPSTREAM_DIR=/path/to/termux-app \
       ./scripts/build_termux_fork_local.sh \
       --prefix-mode custom \
       --app-id com.cuya.terminal \
       --bootstrap-dir /path/to/custom-bootstraps
     ```
   - Sebelum menjalankan `--execute` di Strategy 2, pastikan task `downloadBootstraps` di fork `app/build.gradle:241` sudah diguard agar tidak menimpa zip kustom.

---

## 5. Skrip Executable di Workspace

| Skrip | Fungsi | Catatan Keamanan |
|---|---|---|
| `scripts/check_native_env.sh` | Pemeriksaan read-only `git`, `java`, SDK, `android-36`, NDK `29.0.14206865`, `ndk-build`, `clang`, `cmake`, dan SHA upstream | Tidak mengunduh atau memalsukan hasil; keluar dengan kode non-zero jika ada `[FAIL]` |
| `scripts/build_termux_fork_local.sh` | Orkestrator dry-run/compile lokal dengan verifikasi SHA, batas shebang 128 byte, dan pengecekan `bootstrap-*.zip` | Default **dry-run**; tidak melakukan git commit/push, signing release, atau publikasi |

---

## 6. Catatan Signing & Reproducible Build Upstream
Upstream `app/build.gradle` menyertakan `testkey_untrusted.jks` khusus debug. **Jangan pernah** memakai kunci tersebut untuk rilis CUYA. Untuk distribusi produksi, gunakan keystore pribadi di luar repository git.
