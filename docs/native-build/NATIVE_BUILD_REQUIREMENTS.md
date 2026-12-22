# NATIVE_BUILD_REQUIREMENTS.md — Native Build & ABI Readiness

## 1. Perbandingan Environment Aktual vs Kebutuhan Fork Penuh
| Komponen | Workspace Container Ini | Kebutuhan Fork `termux/termux-app` | Status |
|---|---|---|---|
| `git` | `/usr/bin/git` tersedia | Diperlukan untuk clone upstream | Ready |
| `ANDROID_SDK_ROOT` | `/opt/android/sdk` | Diperlukan sesuai `compileSdkVersion` upstream | Partial |
| `Android NDK` | **Tidak tersedia** (`ANDROID_NDK_HOME` kosong, tidak ada `/opt/android/sdk/ndk`) | Wajib cocok dengan `ndkVersion` di `gradle.properties` upstream | **BLOCKED** |
| `CMake` / `Clang` | **Tidak tersedia** | Diperlukan oleh toolchain NDK untuk `libtermux.so` | **BLOCKED** |
| `JDK` | Tersedia (Gradle berjalan) | JDK 17/21 sesuai konfigurasi upstream | Ready |
| `Bootstrap zips` | **Tidak tersedia** | Diunduh oleh Gradle task `downloadBootstraps` (arm/aarch64/i686/x86_64) | **BLOCKED** |

## 2. ABI Matrix (Termux Official)
| Android ABI | Termux Bootstrap Arch | Catatan Kompatibilitas |
|---|---|---|
| `arm64-v8a` | `aarch64` | Wajib untuk mayoritas smartphone Android modern. |
| `armeabi-v7a` | `arm` | Perangkat 32-bit / lawas. |
| `x86_64` | `x86_64` | Emulator desktop & Chromebook. |
| `x86` | `i686` | Emulator / perangkat x86 32-bit lawas. |

## 3. Gradle Configuration Review (Workspace Ini)
- `app/build.gradle.kts` saat ini memakai AGP `9.1.1`, Kotlin `2.4.21`, `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`.
- Single-module (`:app`), belum memuat `include(":terminal-emulator", ":terminal-view", ":termux-shared")` karena source modul upstream belum tersedia di workspace.
- Dependency Firebase/Retrofit yang tidak terpakai sudah dikomentari untuk ukuran APK ramping.

## 4. Instruksi Pengambilan Source & Build di Mesin Lokal
```bash
git clone https://github.com/termux/termux-app.git
cd termux-app
git checkout e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d
cat gradle.properties | grep -E "SdkVersion|ndkVersion"
```
Setelah melihat nilai `ndkVersion` dan `compileSdkVersion` aktual dari `gradle.properties`, pasang via Android Studio SDK Manager atau `sdkmanager`, lalu jalankan:
```bash
./gradlew :app:assembleDebug
```
> **Peringatan**: Jangan menjalankan build native atau mengklaim `libtermux.so` terkompilasi di container ini sebelum NDK/CMake/Clang dan source upstream terpasang.

## 5. Checklist Integrasi JNI & Validasi Bootstrap
- [ ] Verifikasi `libtermux.so` terbangun untuk semua ABI target (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`).
- [ ] Verifikasi SHA-256 `bootstrap-*.zip` oleh task `downloadBootstraps`.
- [ ] Pastikan `extractNativeLibs` dan alignment 16 KB page size (Android 15+) diaudit pada perangkat target.
- [ ] Pastikan `TerminalSession` berhasil memanggil `JNI.createSubprocess(...)` tanpa `UnsatisfiedLinkError`.
- [ ] Uji eksekusi `pkg update`, `bash`, `node -v`, `python3 --version` di perangkat fisik.
