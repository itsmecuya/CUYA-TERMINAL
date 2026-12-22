# DEVICE VALIDATION CHECKLIST — CUYA TERMINAL MOD

**Status Pengujian Perangkat Fisik**: **BELUM DIJALANKAN** (container cloud tidak memiliki emulator/ADB maupun perangkat fisik).  
Jangan menandai item sebagai `[x]` sebelum benar-benar diuji pada perangkat Android target.

---

## 1. Instalasi & Isolasi Custom Prefix (`com.cuya.terminal`)
- [ ] Instal APK CUYA Native Direct (`targetSdk 28`, `com.cuya.terminal`) berdampingan dengan Termux resmi (`com.termux`) tanpa konflik package ID / signature.
- [ ] Verifikasi sandbox `/data/data/com.cuya.terminal/files/usr` dan `/data/data/com.cuya.terminal/files/home` dibuat terpisah dari `/data/data/com.termux/`.
- [ ] Verifikasi `echo $PREFIX` menghasilkan `/data/data/com.cuya.terminal/files/usr`.
- [ ] Verifikasi `echo $HOME` menghasilkan `/data/data/com.cuya.terminal/files/home`.

## 2. Native Library Loading & JNI / PTY
- [ ] Verifikasi `System.loadLibrary("termux")` dan `System.loadLibrary("local-socket")` berhasil tanpa `UnsatisfiedLinkError` pada perangkat `arm64-v8a` (dan `armeabi-v7a` / `x86_64` bila tersedia).
- [ ] Verifikasi `libtermux.so` & `liblocal-socket.so` berjalan pada perangkat dengan **16KB memory page size** (Android 15/16).
- [ ] Verifikasi `TerminalSession` mengalokasikan PTY asli (`tty` mengembalikan `/dev/pts/*`, bukan *not a tty*).
- [ ] Verifikasi input keyboard, tombol ekstra (`ESC`, `CTRL`, `ALT`, panah, `TAB`), copy/paste, dan URL click di `TerminalView`.
- [ ] Verifikasi resize terminal (`tput cols` / `tput lines` berubah sesuai rotasi layar & munculnya soft keyboard).
- [ ] Verifikasi ANSI escape sequences & warna (`htop`, `vim`, `nano`, atau script uji ANSI 256-color/truecolor).

## 3. Bootstrap, Executable & Package Manager
- [ ] Verifikasi ekstraksi bootstrap kustom selesai tanpa error dan SHA-256 sesuai manifest build.
- [ ] Verifikasi symlink di `$PREFIX/bin` mengarah ke `/data/data/com.cuya.terminal/files/usr/...` (bukan `com.termux`).
- [ ] Verifikasi `apt update` memverifikasi signature GPG `InRelease` dari repositori APT kustom (tanpa error GPG / tanpa `[trusted=yes]`).
- [ ] Verifikasi `pkg install` memasang paket uji (mis. `curl`, `git`, `python`) ke `$PREFIX` dan binernya dapat dieksekusi (`execve()`) pada Android 10–16.
- [ ] Verifikasi shebang `#!/data/data/com.cuya.terminal/files/usr/bin/env python3` berjalan tanpa error `ENAMETOOLONG` / `ENOENT`.

## 4. Lifecycle Proses, W^X, & Ketahanan Sistem Android
- [ ] Uji eksekusi biner di `$PREFIX/bin` pada **Android 10, 12, 13, 14, 15, dan 16** (validasi pengecualian SELinux W^X pada `targetSdk 28`).
- [ ] Verifikasi perilaku **Android 12+ Phantom Process Killer** saat menjalankan > 32 child process / multi-session project; dokumentasikan panduan penonaktifan di Developer Options.
- [ ] Verifikasi `ForegroundService` (`TermuxService` / `CuyaSupervisorService`) dan notifikasi tetap aktif saat berpindah aplikasi & layar mati (tanpa menjanjikan proses abadi tanpa batas).
- [ ] Verifikasi `BootReceiver` pasca-reboot pada perangkat uji serta kepatuhan izin `POST_NOTIFICATIONS` pada Android 13+.
- [ ] Uji perilaku **OEM battery optimization** (Xiaomi HyperOS/MIUI, Samsung One UI, OPPO ColorOS, vivo FuntouchOS) dan akurasi panduan mitigasi di layar Settings.
- [ ] Verifikasi terminasi bersih proses anak (`SIGINT` / `SIGTERM` / `kill`) dan pemulihan status sesi setelah aplikasi force-stop.

## 5. Regresi Fitur CUYA
- [ ] Dashboard, Project Manager (10-step `ProjectLaunchPipeline`), Visual File Explorer (`StorageBoundary` + SAF), Command Center, Multi-Session Supervisor, Room DB, DataStore, Runtime Detector, dan Redaksi Env/Secret berfungsi penuh tanpa menghapus kemampuan asli Termux.
