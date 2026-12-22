# TARGET_SDK_WX_ANALYSIS.md — Concrete Investigation of `targetSdk` & SELinux W^X

## 1. Nilai Aktual yang Diverifikasi
- **Upstream `termux/termux-app` (`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)**:
  - `minSdkVersion=21`
  - `targetSdkVersion=28`
  - `compileSdkVersion=36`
  - `ndkVersion=29.0.14206865`
- **Workspace CUYA saat ini**:
  - `minSdk = 24`
  - `targetSdk = 37`
  - `compileSdk = 37`
- **Keputusan Tahap Ini**: `targetSdk` pada workspace ini **TIDAK diturunkan secara otomatis** ke 28.

## 2. Analisis Mekanisme Eksekusi Binary & SELinux W^X
- **Confirmed Behavior (Android OS)**:
  - Mulai Android 10 (API 29), SELinux memblokir syscall `execve()` pada file yang berada di direktori data writable aplikasi (`/data/data/<pkg>/files/...`) untuk aplikasi untrusted dengan `targetSdk >= 29` (*Write XOR Execute*).
  - Aplikasi dengan `targetSdk = 28` berjalan dalam *backward-compatibility mode* yang masih mengizinkan `execve()` pada `$PREFIX/bin` di app data dir pada Android 10–15.
- **Dampak pada Termux**:
  - Seluruh arsitektur dinamis Termux (`pkg`, `apt`, `dpkg`, `npm install`, `pip install`, compiler `clang`/`gcc`, script executable di `$HOME`) **menulis binary baru ke `$PREFIX`/`$HOME` lalu mengeksekusinya via `execve()`**.
  - Oleh sebab itu, build `targetSdk = 37` **tidak bisa** menjalankan bootstrap dinamis Termux secara native.

## 3. Dampak Perubahan `targetSdk` terhadap Fitur Android
| Aspek | Jika `targetSdk = 28` (Fork Termux) | Jika `targetSdk = 37` (Workspace Saat Ini) |
|---|---|---|
| Eksekusi `$PREFIX/bin` via `execve()` | **Bekerja** (mode kompatibilitas Android 9) | **Diblokir SELinux W^X** (Android 10+) |
| Akses Filesystem / Scoped Storage | Legacy external storage lebih longgar | Wajib SAF / MediaStore / scoped access |
| Foreground Service Types | Tidak memaksa `foregroundServiceType` di OS lawas | Wajib `foregroundServiceType="specialUse"` (Android 14+) |
| Runtime `POST_NOTIFICATIONS` | Auto-grant / dialog OS berbeda | Wajib request runtime (Android 13+) |
| `BootReceiver` FGS launch | Tetap tunduk pada batasan OS & OEM baru | Dibatasi ketat (`ForegroundServiceStartNotAllowedException`) |
| **Distribusi Google Play Store** | **Ditolak** (tidak memenuhi kebijakan API terbaru) | **Memenuhi syarat API** |
| **Distribusi F-Droid / GitHub / APK** | **Didukung** (jalur resmi Termux saat ini) | Didukung |

## 4. Rekomendasi Teknis Terukur
- **Cabang Companion / Play-Compatible (workspace ini)**: Pertahankan `targetSdk = 37`, gunakan mode `EXTERNAL_TERMUX_IPC` (dengan Termux resmi terpasang) dan `ANDROID_POSIX_FALLBACK` (berlabel jujur `NO PTY`).
- **Cabang Fork Native Penuh (`NATIVE_TERMUX_FORK`)**: Gunakan **`targetSdkVersion = 28`** (persis seperti upstream `e61a5bec`) dan **`applicationId = "com.termux"`** agar seluruh `pkg`/`apt`/`npm`/`pip`/binary dinamis bekerja, dengan distribusi melalui **APK langsung / GitHub Releases / F-Droid**, bukan Google Play.
- **Status Verifikasi W^X**: **BELUM TERVERIFIKASI** pada perangkat fisik. Wajib diuji di perangkat Android 10–15 nyata setelah kompilasi fork selesai.
