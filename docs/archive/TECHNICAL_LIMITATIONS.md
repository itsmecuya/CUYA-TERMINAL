# TECHNICAL_LIMITATIONS.md — Batasan Lingkungan & Android OS

## 1. Batasan Workspace Build Saat Ini
1. **Tidak Ada Clone `termux/termux-app` & Bootstrap Linux**:
   - Workspace ini adalah template Android Kotlin/Jetpack Compose (`:app`).
   - Binary `bootstrap-*.zip` (`bash`, `apt`, `dpkg`, `coreutils`, `node`, `python`) dan native JNI PTY (`libtermux.so`) tidak tersedia di template ini.
   - Container build tidak memiliki Android NDK (`ANDROID_NDK_HOME` kosong), `cmake`, maupun `clang`.
   - `targetSdk = 37` memicu pembatasan SELinux **W^X** Android 10+ yang memblokir `execve()` pada binary di app data dir (upstream `termux-app` menargetkan API 28).
   - Oleh karena itu, build ini berjalan eksplisit dalam mode **`FALLBACK SHELL`** (`/system/bin/sh`) atau **`TERMUX IPC`** (`com.termux.RUN_COMMAND` bila Termux resmi terpasang dan izin diberikan), **bukan** emulator VT100/PTY penuh.
2. **Tidak Ada Android Emulator / ADB di Lingkungan Agent**:
   - Pengujian yang dapat dijalankan secara otomatis oleh agent terbatas pada **kompilasi Gradle** dan **JVM/Robolectric unit tests** (`@Config(sdk = [36])`).
   - Pengujian end-to-end seperti `pkg install`, `Termux:API`, `Termux:Boot`, reboot fisik, dan Doze Mode jangka panjang **belum dapat diklaim lulus** sampai diuji pada perangkat Android nyata.
3. **Akses Web Preview**:
   - Browser preview/streaming emulator hanya memperlihatkan tampilan dan interaksi pada build app ini. Tidak membuktikan kompatibilitas binary Termux asli atau bypass SELinux.

## 2. Batasan Nyata Sistem Operasi Android (Tidak Bisa Dijamin 100%)

Penting membedakan 7 skenario penghentian proses di Android:

| Skenario | Perilaku Android | Kemampuan Recovery CUYA |
|---|---|---|
| **1. Dashboard / UI ditutup** | Activity dihentikan, Foreground Service tetap hidup. | **Tinggi** — Proses tetap berjalan di `CuyaSupervisorService`. |
| **2. Activity dihancurkan (rotasi/memory)** | Hanya UI layer di-recreate. | **Tinggi** — Supervisor & session di-rebind otomatis dari Room + Service state. |
| **3. Process aplikasi dihentikan OS (LMK)** | OS membunuh seluruh proses; service dapat dijadwalkan `START_STICKY`. | **Sedang** — `START_STICKY` menghidupkan ulang service & menandai/merestart session sesuai kebijakan (jika tidak di-kill OEM secara agresif). |
| **4. Force Stop oleh pengguna** | Android menandai package `stopped=true`; semua BroadcastReceiver & Service diblokir total sampai pengguna membuka app kembali. | **Tidak Bisa Otomatis** — Batasan keamanan OS Android. Saat app dibuka kembali, pengguna ditawarkan tombol pemulihan session. |
| **5. Device Reboot** | OS mengirim `ACTION_BOOT_COMPLETED`. Android 12–15+ memperketat peluncuran Foreground Service dari background (`ForegroundServiceStartNotAllowedException`). | **Terbatas / OEM-dependent** — `CuyaBootReceiver` menjadwalkan recovery aman sesuai aturan OS dan menyertakan panduan integrasi `Termux:Boot`. |
| **6. Battery Restriction / Doze Mode** | CPU throttling, network deferral, dan Phantom Process Killer (Android 12+, default limit 32 child processes). | **Perlu Konfigurasi Pengguna** — Nonaktifkan optimasi baterai & ikuti panduan OEM/Phantom Process Killer di layar Settings. |
| **7. Android Background Execution Limits** | Foreground service memerlukan notifikasi persisten & `foregroundServiceType` yang valid (`specialUse` / `dataSync`). | **Patuh Policy** — Menggunakan notifikasi persisten yang transparan dan izin `POST_NOTIFICATIONS` (Android 13+). |

## 3. Batasan Akses Storage & SELinux
- Pada Android 11+ (Scoped Storage), aplikasi tidak boleh mengakses sembarang path di `/storage/emulated/0/` secara langsung via `java.io.File`.
- CUYA File Explorer menggunakan **Storage Access Framework (`Intent.ACTION_OPEN_DOCUMENT_TREE`)** untuk folder eksternal seperti `Download/` atau `Documents/`, serta akses langsung yang sah ke direktori internal aplikasi (`filesDir/home`) dan path Termux apabila berada pada UID yang sama.
- Pembacaan `/proc/stat` atau `/proc/<pid>/stat` untuk penggunaan CPU dapat ditolak oleh kebijakan SELinux pada Android 8+; dashboard secara jujur menampilkan `"Restricted by OS"` atau fallback metadata CPU cores ketika kernel memblokir akses tersebut.

## 4. Kebutuhan Build Environment untuk Fork Penuh `termux/termux-app`
Untuk mengompilasi fork penuh dengan PTY & `pkg`/`apt` asli:
- Linux/macOS host dengan Android Studio terbaru, Android NDK (sesuai versi `termux-app`), JDK 17/21, dan akses repositori `https://github.com/termux/termux-app`.
- Signing key konsisten untuk seluruh add-on (`Termux:API`, `Termux:Boot`, `Termux:Widget`).
- Pengujian wajib dilakukan di perangkat fisik Android 10–15 termasuk perangkat dengan aggressive OEM killer (Xiaomi/MIUI/HyperOS, Samsung OneUI, Oppo ColorOS, Vivo FuntouchOS).
