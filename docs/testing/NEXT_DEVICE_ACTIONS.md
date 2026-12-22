# NEXT DEVICE ACTIONS — CUYA TERMINAL MOD

**Status Saat Ini**: Source staging fork **PASS**, `libtermux.so` & `liblocal-socket.so` **terkompilasi NDK 29.0.14206865 (16KB aligned)**, **147/147 tes JVM `:terminal-emulator` lulus**, `:terminal-view` & `:termux-shared` **terkompilasi**.  
**Langkah Tersisa di Luar Container**: Bootstrap kustom, hosting APT HTTPS+GPG, kompilasi APK staging fork (`:app:assembleDebug`), dan validasi perangkat fisik.

---

## 1. Langkah Berurutan untuk Pemilik Proyek

1. **Bangun Bootstrap Kustom `com.cuya.terminal` (CI / Mesin Docker Linux)**:
   - Gunakan `staging/ci/build-custom-bootstrap.yml.template` atau jalankan di `termux/termux-packages` dengan `source staging/apt-repo-template/termux-packages-env.sh`.
   - Pilih revisi `termux-packages` / NDK secara sadar (HEAD `586fee13...` memakai `TERMUX_NDK_VERSION_NUM=30`, sedangkan `termux-app` `e61a5bec...` memakai r29 `29.0.14206865`).
   - Pastikan **tidak** memakai flag `-i`/`-I` pada `build-package.sh`.
   - Verifikasi hasilnya dengan: `./scripts/verify_custom_bootstrap.sh <bootstrap_dir>`.

2. **Siapkan Hosting APT HTTPS & Kunci GPG Produksi**:
   - Buat pasangan kunci GPG produksi di luar repository git (simpan private key di CI secret vault).
   - Publikasikan `.deb` hasil build custom prefix menggunakan `reprepro`/`aptly` ke hosting HTTPS (`InRelease`, `Release.gpg`, `Packages.xz`).
   - Ganti `<YOUR_CUYA_APT_HOST>` di `staging/apt-repo-template/sources.list.template` lalu validasi repo lewat `./scripts/validate_apt_repo.sh <apt_repo_dir>`.

3. **Kompilasi `libtermux-bootstrap.so` & APK Staging Fork Debug (Internal Test Only)**:
   - Jalankan `scripts/build_staging_native_libs.sh` dengan `CUYA_BOOTSTRAP_DIR=<bootstrap_dir>`.
   - Jalankan di staging fork:
     ```bash
     CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1 \
       ANDROID_NDK_HOME=/path/to/ndk/29.0.14206865 \
       ./gradlew -p /tmp/cuya-termux-fork-staging :app:assembleDebug
     ```
   - Verifikasi zip alignment & 16KB page-size compatibility APK untuk `arm64-v8a`.
   - Jangan gunakan `testkey_untrusted.jks` untuk rilis publik.

4. **Jalankan Pengujian Perangkat Fisik (Wajib Sebelum Migrasi Penuh UI CUYA)**:
   - Android **10, 12, 13, 14, 15, dan 16** (utamakan `arm64-v8a` & perangkat **16 KB page size**).
   - Cek **side-by-side install** bersama Termux resmi (`com.termux`).
   - Cek **W^X / `execve()`** di `/data/data/com.cuya.terminal/files/usr/bin`.
   - Cek **PTY** (`tty` -> `/dev/pts/*`), `TerminalSession`, `TerminalView`, resize, input keyboard, ANSI colors.
   - Cek **`pkg --version`**, **`apt --version`**, **`apt update`**, **`pkg install`/`remove`** terhadap repo APT HTTPS+GPG kustom.
   - Cek **Phantom Process Killer** (Android 12+), **Foreground Service** & notifikasi Android 13+, dan **OEM battery restrictions** (Xiaomi, Samsung, OPPO, vivo) — tidak ada jaminan proses berjalan tanpa batas.

5. **Migrasi Bertahap UI CUYA ke Fork**:
   - Setelah item 1–4 lulus pada perangkat fisik, mulai porting bertahap dari `/app` ke fork sesuai urutan di `CUYA_UPSTREAM_MIGRATION_REPORT.md` sambil menjaga `TerminalView`/`TerminalSession` upstream tetap utuh.
