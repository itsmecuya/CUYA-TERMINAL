# INTEGRATION_BLOCKERS.md — Blockers, Android SDK & W^X Investigation

## 1. Blocker Teknis Saat Ini
| ID | Blocker | Dampak | Mitigasi / Tindakan |
|---|---|---|---|
| B1 | Upstream `termux/termux-app` belum di-clone ke workspace | Tidak ada `:terminal-emulator`, `:terminal-view`, `:termux-shared`, atau `libtermux.so` | Clone SHA `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` di mesin lokal. |
| B2 | NDK, CMake, dan Clang tidak tersedia di container build | Native C/JNI tidak dapat dikompilasi di workspace ini | Pasang NDK sesuai `gradle.properties` upstream di mesin build lokal. |
| B3 | Tidak ada emulator/ADB maupun perangkat fisik | Instrumentation tests & uji `pkg`/`apt`/reboot belum bisa dijalankan | Jalankan pengujian di perangkat fisik Android 10–15 setelah fork build. |
| B4 | Signing identity & `applicationId` berbeda (`com.aistudio.cuyaterminal.kxmpvz` vs `com.termux`) | Tidak bisa membaca private `/data/data/com.termux/` atau berbagi `sharedUserId` add-on resmi | Gunakan `EXTERNAL_TERMUX_IPC` bila berdampingan, atau samakan `applicationId` + signing key pada fork mandiri (wajib backup dulu). |
| B5 | Android SDK `targetSdk = 37` vs W^X `execve()` | Binary di writable app data dir diblokir pada Android 10+ bila `targetSdk >= 29` | Lihat investigasi W^X di bawah. **Tidak diturunkan otomatis ke 28 di workspace ini.** |

## 2. Investigasi Khusus: Android SDK & SELinux W^X

### A. Confirmed Behavior (Terkonfirmasi dari Android OS & Dokumentasi)
- Workspace saat ini menetapkan `targetSdk = 37` (sesuai standar template modern AI Studio).
- Mulai Android 10 (API 29), kebijakan SELinux **W^X** melarang aplikasi untrusted dengan `targetSdk >= 29` melakukan `execve()` terhadap file di direktori data writable aplikasi (`/data/data/<pkg>/files/...`).
- `SettingsScreen` mendeteksi nilai `targetSdk >= 29` secara otomatis via `TermuxCompatibilityReport.execveTargetSdkWarning`.

### B. Source-Based Findings (Berdasarkan Arsitektur `termux/termux-app`)
- Upstream `termux/termux-app` menargetkan **`targetSdkVersion = 28`** (Android 9 compatibility mode) agar SELinux mengizinkan eksekusi binary/paket dinamis di `$PREFIX/bin` hasil instalasi `pkg`/`apt`.
- Trade-off: `targetSdk = 28` mempertahankan kompatibilitas penuh ekosistem Linux Termux, tetapi **tidak memenuhi persyaratan distribusi Google Play Store modern** (itulah sebabnya build resmi Termux beralih ke F-Droid/GitHub).

### C. Hypotheses (Perlu Diuji Ulang pada Perangkat & Versi Android Baru)
- Perangkat Android terbaru dengan vendor policy ketat atau perangkat masa depan yang menghapus backward-compatibility `targetSdk 28` (atau menolak instalasi APK API rendah di Android 14+ — bypassable via `adb install --bypass-low-target-sdk-block` untuk target < 23/24) dapat memunculkan warning instalasi.
- Pendekatan alternatif (packaging semua executable sebagai read-only `.so` di `nativeLibraryDir`) bertentangan dengan arsitektur dinamis `pkg`/`apt`/`npm`/`pip` yang menulis executable baru di runtime.

### D. Device-Specific Behavior (Wajib Diuji di Real Device)
- **Android 12+ Phantom Process Killer**: membatasi jumlah child process (default ~32); bot/server paralel dapat dibunuh tanpa `adb`/settings adjustment.
- **OEM Task Killers**: Xiaomi HyperOS/MIUI, Samsung OneUI, Oppo ColorOS, dan Vivo FuntouchOS dapat menghentikan Foreground Service saat layar mati bila baterai tidak diatur *Unrestricted*.
- **Status W^X Compatibility**: **BELUM TERVERIFIKASI / BELUM DIPERBAIKI** di build ini. Jangan mengklaim selesai sebelum real-device verification pada fork dengan `targetSdk` yang disepakati.

## 3. Perbandingan Opsi `targetSdk`
| Opsi | Kelebihan | Risiko | Rekomendasi |
|---|---|---|---|
| **Tetap `targetSdk = 37` (workspace ini)** | Memenuhi policy Google Play & AI Studio template. | Tidak bisa `execve()` bootstrap Termux `$PREFIX/bin` langsung. | Hanya untuk UI companion / mode `EXTERNAL_TERMUX_IPC` / `FALLBACK SHELL`. |
| **Gunakan `targetSdk = 28` (seperti upstream Termux)** | Kompatibel penuh `pkg`/`apt`/`npm`/`pip`/Linux CLI dinamis. | Tidak bisa dipublikasikan di Google Play Store; butuh distribusi F-Droid/GitHub/APK langsung. | **Direkomendasikan** pada cabang fork penuh `termux-app` untuk target `NATIVE_TERMUX_FORK`. |
