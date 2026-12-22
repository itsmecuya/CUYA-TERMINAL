# TARGET SDK & SELINUX W^X DECISION

**Status Workspace Saat Ini**: `targetSdk = 37` di `app/build.gradle.kts` (**tidak diubah** pada Master Prompt 05).  
**Status Upstream Termux (`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)**: `targetSdkVersion=28`, `compileSdkVersion=36`, `minSdkVersion=21`.

---

## 1. Masalah Inti: SELinux W^X pada Android 10+ (API 29+)

Mulai Android 10 (API 29), kebijakan SELinux Android menerapkan **W^X (Write XOR Execute)** pada direktori data aplikasi (`app_data_file`):

- Aplikasi dengan **`targetSdk >= 29`** **dilarang** memanggil `execve()` terhadap berkas biner yang berada di dalam `/data/data/<package>/files/usr/bin/...` (atau direktori writable mana pun di app data).
- Aplikasi dengan **`targetSdk == 28`** (seperti upstream Termux) memperoleh pengecualian kompatibilitas dari SELinux sehingga biner yang diekstrak dari bootstrap atau dipasang via `pkg`/`apt` dapat dieksekusi langsung melalui `execve()`.

> **Implikasi Kritis**: Menetapkan `targetSdk = 37` pada fork Termux native dengan bootstrap & `apt`/`dpkg` standar akan menyebabkan error `EACCES` / *Permission denied* saat menjalankan `bash`, `python`, `node`, `git`, `ssh`, atau biner lain yang berada di `$PREFIX/bin` pada Android 10+.

---

## 2. Perbandingan Teknis: `targetSdk 28` vs `targetSdk 37`

| Aspek | `targetSdk = 28` (Upstream Native Fork) | `targetSdk = 37` (Workspace / Play Companion) |
|---|---|---|
| `execve()` di `$PREFIX/bin` (Android 10–16+) | **Diizinkan** (pengecualian legacy SELinux) | **Diblokir** oleh SELinux W^X (`EACCES`) |
| `pkg`/`apt` install biner baru | **Berfungsi penuh** | **Gagal** dieksekusi dari app data dir |
| `useLegacyPackaging true` (`lib/*.so`) | Kompatibel penuh | Kompatibel hanya untuk `.so` statis dari APK, bukan `apt` |
| **Storage Access** | Dapat mengakses legacy storage (dengan izin) + tetap bisa memakai SAF | **Scoped Storage** ketat; SAF `OpenDocumentTree` wajib untuk akses pohon folder |
| **Foreground Service** | Tidak terikat enforcement FGS type ketat API 34+ | Wajib `foregroundServiceType="specialUse"` + deklarasi properti manifest |
| **Notifikasi Runtime** | Tidak perlu runtime prompt `POST_NOTIFICATIONS` (kecuali API 33+ user toggle) | Wajib runtime request `POST_NOTIFICATIONS` (API 33+) |
| **Boot Receiver** | Pembatasan start background lebih longgar dibanding API 34+ | Terbatas oleh background launch & FGS restrictions Android 12–16 |
| **Google Play Distribution** | **Ditolak** (di bawah target API minimum Play) | **Memenuhi syarat** (sesuai target API terbaru) |
| **F-Droid / GitHub Releases** | **Diterima** (pola yang sama dengan Termux resmi) | Diterima |
| **Peringatan Sistem Install (Android 14+)** | Android 14+ dapat menampilkan peringatan kompatibilitas untuk APK ber-targetSdk rendah; instalasi sideload tetap berjalan untuk API 28 (batas blokir keras adalah `< 23`/`< 24`) | Tidak ada peringatan kompatibilitas |

---

## 3. Catatan Perilaku Perangkat & OEM

Terlepas dari pilihan `targetSdk`, beberapa perilaku OS Android tetap memengaruhi CUYA TERMINAL MOD dan **harus diuji pada perangkat nyata**:
- **Android 12+ Phantom Process Killer**: OS dapat membunuh child process jika melebihi batas (default 32 phantom processes secara sistem). Pengguna dapat menonaktifkannya lewat Developer Options atau `adb` pada perangkat pribadi.
- **OEM Battery Optimization** (MIUI/HyperOS, ColorOS, One UI, FunTouch): dapat menghentikan Foreground Service dan child process saat layar mati. Aplikasi sudah menyediakan panduan mitigasi di layar Settings.
- **Android 15/16 16KB Page Size Alignment**: Saat membangun ulang `.so` native di fork lokal dengan NDK `29.0.14206865`, perlu diverifikasi alignment ELF 16KB untuk kompatibilitas perangkat baru.

---

## 4. Keputusan Akhir & Rekomendasi

| Build | Keputusan `targetSdk` | Alasan |
|---|---|---|
| **Workspace AI Studio (Saat Ini)** | Tetap **`37`** | Menjaga stabilitas kompilasi, Robolectric API 36, FGS `specialUse`, dan kepatuhan Play Policy selama native JNI belum ter-link |
| **CUYA Companion (Google Play)** | **`37`** | Satu-satunya opsi yang lolos kebijakan Play; semua eksekusi paket dialihkan via `EXTERNAL_TERMUX_IPC` |
| **CUYA Native Direct (Fork Lokal)** | **`28`** | Wajib mengikuti upstream Termux (`targetSdkVersion=28`) agar `execve()` pada `$PREFIX/bin` dan `pkg`/`apt` berfungsi di Android 10+ |

### Pengaman Kode yang Sudah Aktif
- `TermuxContracts.UPSTREAM_TARGET_SDK = 28`
- `TermuxCompatibilityReport.execveTargetSdkWarning` otomatis bernilai `true` ketika `appTargetSdk > 28` (sudah ditampilkan di Settings).
- `CuyaPrefixConfig.evaluateReadiness()` memblokir klaim `canClaimEmbeddedNative = true` selama `appTargetSdk > 28`.
