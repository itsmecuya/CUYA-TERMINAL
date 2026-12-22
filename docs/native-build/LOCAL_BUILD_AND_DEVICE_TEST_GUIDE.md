# LOCAL_BUILD_AND_DEVICE_TEST_GUIDE.md — Local Fork Build & Physical Device Test Guide

## 1. Prasyarat Mesin Build Lokal (Linux / macOS)
- JDK 17 (sesuai rekomendasi upstream AGP `8.13.2`).
- Android SDK Platform `android-36` (`compileSdkVersion=36`).
- Android NDK **`29.0.14206865`** (dipin di `gradle.properties` commit `e61a5bec`).
- Koneksi internet untuk mengunduh dependency Maven (`jitpack.io`) dan `bootstrap-*.zip` via task `downloadBootstraps`.

## 2. Langkah Build Fork Upstream Asli
```bash
git clone https://github.com/termux/termux-app.git cuya-termux-fork
cd cuya-termux-fork
git checkout e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d
git rev-parse HEAD   # Harus: e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d

# Pasang SDK 36 & NDK 29.0.14206865 sesuai gradle.properties
sdkmanager "platforms;android-36" "ndk;29.0.14206865"

# Unduh & verifikasi SHA-256 bootstrap + compile native libs (.so) + APK debug
./gradlew :app:downloadBootstraps :app:assembleDebug
```

## 3. Memasang Layer CUYA ke Fork
1. Tambahkan plugin Compose, Kotlin, KSP, dan dependency Room/DataStore/Navigation ke `app/build.gradle` fork (setelah menyelaraskan AGP & Kotlin).
2. Salin paket UI/data/core/supervisor CUYA dari workspace ini (`ui/theme`, `ui/components`, `data/`, `core/`, `supervisor/`).
3. Implementasikan `NativeTermuxBridge` yang mengikat langsung `TermuxService`, `TerminalSession`, `TermuxInstaller`, dan `TerminalView` (dibungkus `AndroidView` di `TerminalScreen`).
4. Pertahankan `applicationId = "com.termux"`, `targetSdkVersion = 28`, dan `jniLibs { useLegacyPackaging true }` untuk kompatibilitas bootstrap resmi.
5. **Backup data Termux lama sebelum memasang fork** (wajib jika mengganti signing key):
   ```sh
   tar -zcf /sdcard/Download/termux-backup-$(date +%Y%m%d).tar.gz -C /data/data/com.termux/files ./home ./usr
   ```

## 4. Checklist Pengujian Wajib pada Perangkat Android Fisik (Android 10–15)
- [ ] Bootstrap ekstraksi pertama selesai tanpa error SELinux/W^X.
- [ ] `TerminalView` membuka PTY asli (`tty` mengembalikan `/dev/pts/N`).
- [ ] `pkg update && pkg upgrade` berhasil nyata.
- [ ] `pkg install nodejs python git ffmpeg openssh tmux` berhasil nyata.
- [ ] Aplikasi TUI interaktif (`htop`, `vim`, `tmux`) merespons keyboard & resize dengan benar.
- [ ] Multi-session Node.js & Python berjalan bersamaan; crash satu session tidak menghentikan yang lain.
- [ ] Auto-recovery backoff & batasan Phantom Process Killer diuji saat layar mati.
- [ ] Reboot perangkat + `Termux:Boot` + pengaturan baterai OEM diuji nyata.
