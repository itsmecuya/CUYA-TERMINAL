# CUSTOM BOOTSTRAP BUILD REPORT

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Bootstrap Kustom**: **BELUM DIBANGUN (BLOCKED — Memerlukan Pipeline CI `termux-packages` Lokal/Eksternal)**  
**Kebijakan**: Tidak ada bootstrap palsu. Bootstrap resmi `com.termux` **ditolak secara otomatis** oleh `CustomBootstrapPolicy` dan `scripts/verify_custom_bootstrap.sh` ketika targetnya `com.cuya.terminal`.

---

## 1. Mengapa Bootstrap Resmi Tidak Bisa Dipakai untuk `com.cuya.terminal`

- Arsip resmi `apt-android-7` (`2026.02.12-r1+apt.android-7`) meng-hardcode prefix `/data/data/com.termux/files/usr` pada:
  - ELF `RUNPATH`/`RPATH` & path library dinamis
  - Konfigurasi `apt`, `dpkg`, `pkg`, dan `etc/apt/sources.list` (`packages.termux.dev`)
  - Baris shebang skrip shell/Python/Perl
  - Entri `SYMLINKS.txt` yang diekstrak oleh `TermuxInstaller`
- `app/src/main/cpp/termux-bootstrap-zip.S` menyematkan arsip melalui direktif assembler `.incbin`:
  - `bootstrap-aarch64.zip` (`__aarch64__`)
  - `bootstrap-arm.zip` (`__arm__`)
  - `bootstrap-i686.zip` (`__i686__`)
  - `bootstrap-x86_64.zip` (`__x86_64__`)

---

## 2. Konfigurasi Build `termux-packages` yang Sudah Disiapkan

File konfigurasi persisten tersedia di `staging/apt-repo-template/termux-packages-env.sh`:

```bash
export TERMUX_APP__PACKAGE_NAME="com.cuya.terminal"
export TERMUX__ROOTFS="/data/data/com.cuya.terminal/files"
export TERMUX__PREFIX="/data/data/com.cuya.terminal/files/usr"
export TERMUX__HOME="/data/data/com.cuya.terminal/files/home"
export TERMUX__APPS_DIR="/data/data/com.cuya.terminal/files/apps"
export CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD="1"
```

### Aturan Kritis Saat Rebuild
1. Jalankan di lingkungan Docker/Linux CI milik `termux/termux-packages` (`scripts/build-bootstraps.sh`).
2. **DILARANG** memakai flag `-i` / `-I` pada `./build-package.sh` karena flag tersebut mengunduh biner pre-compiled `/data/data/com.termux/files/usr` dari repo resmi.
3. Panjang prefix `com.cuya.terminal`:
   - `$PREFIX` = `/data/data/com.cuya.terminal/files/usr` (38 karakter)
   - Sample shebang `#!/data/data/com.cuya.terminal/files/usr/bin/env python3` = **56 / 128 byte** (`SAFE`).
4. Buat `SHA256SUMS` untuk keempat arsip dan **jangan** melewati verifikasi checksum.

---

## 3. Verifikasi Otomatis yang Sudah Tersedia

1. **Skrip Shell**: `scripts/verify_custom_bootstrap.sh <bootstrap_dir>`
   - Memastikan keempat arsip `bootstrap-{aarch64,arm,i686,x86_64}.zip` ada.
   - Memeriksa keberadaan `SYMLINKS.txt`.
   - Menolak `SYMLINKS.txt` yang masih memuat `/data/data/com.termux/files/usr`.
   - Menolak `etc/apt/sources.list` yang masih menunjuk ke `packages.termux.dev`.
   - Memvalidasi `sha256sum -c SHA256SUMS`.
2. **Kontrak Kotlin**: `CustomBootstrapPolicy.validateArchiveChecksum()` (unit-tested di `CuyaForkMigrationContractTest.kt`).
   - Menolak SHA-256 resmi `apt-android-7` dan `apt-android-5` saat dipakai untuk `CUYA_CUSTOM_PREFIX`.

---

## 4. Blocker Nyata untuk Penyelesaian Bootstrap

- Container ini tidak menjalankan pipeline build penuh `termux/termux-packages` (kompilasi puluhan paket dasar Linux + Debian tooling untuk 4 ABI memerlukan waktu build lama, Docker image builder khusus, dan kapasitas CI terpisah).
- Sebelum `libtermux-bootstrap.so` dapat dikompilasi di staging fork, pemilik proyek perlu menjalankan `termux-packages/scripts/build-bootstraps.sh` pada CI/mesin lokal dengan variabel di `staging/apt-repo-template/termux-packages-env.sh`, lalu memverifikasinya lewat `scripts/verify_custom_bootstrap.sh`.
