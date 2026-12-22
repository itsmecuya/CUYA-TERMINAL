# BOOTSTRAP CI VALIDATION

Tahap `validate-bootstrap` pada `.github/workflows/cuya-native-build.yml` bertindak sebagai **gerbang wajib** sebelum native build dan perakitan APK:

1. **Kelengkapan 4 ABI**: Memastikan `bootstrap-{aarch64,arm,i686,x86_64}.zip` dan `SHA256SUMS-*` tersedia; bila satu ABI saja gagal di matrix `build-bootstrap`, job `validate-bootstrap` otomatis tidak dijalankan.
2. **Integritas SHA-256**: Menggabungkan seluruh checksum ke `SHA256SUMS` dan menjalankan `sha256sum -c SHA256SUMS`.
3. **Validator Keamanan (`scripts/verify_custom_bootstrap.sh`)**:
   - Menolak hash resmi `com.termux` (`apt-android-7`/`5`).
   - Memvalidasi `SYMLINKS.txt` bebas `/data/data/com.termux/files/usr`.
   - Memvalidasi `etc/apt/sources.list` (wajib `https://` + `signed-by=`, menolak `http://`, `[trusted=yes]`, `packages.termux.dev`, placeholder `<...>`).
   - Memvalidasi `var/lib/dpkg/status` tidak kosong.
   - Memvalidasi shebang `bin/` `< 128` byte dan bebas prefix lama.
   - Memvalidasi ELF machine, `PT_INTERP` (`/system/bin/linker64` / `/system/bin/linker`), dan `RUNPATH`/`RPATH` bebas `/data/data/com.termux` maupun `/home/builder` via `llvm-readelf`.
4. **Manifest & Laporan**: Menghasilkan `bootstrap-manifest.txt` dan `bootstrap-validation-report.txt` lalu mengunggahnya bersama keempat arsip sebagai artifact **`cuya-validated-bootstraps`** (`retention-days: 7`).
