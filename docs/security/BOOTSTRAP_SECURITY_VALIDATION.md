# BOOTSTRAP SECURITY VALIDATION

**Validator**: `scripts/verify_custom_bootstrap.sh`  
**Automated Self-Test Suite**: `scripts/test_bootstrap_validator.sh`  
**Hasil Self-Test Terakhir**: **`10 passed, 0 failed`** (menggunakan fixture sementara `/tmp/cuya-validator-selftest.*` yang otomatis terhapus saat skrip selesai — tidak ada bootstrap palsu yang disimpan).

---

## 1. Aturan Validasi yang Ditegakkan

| Pemeriksaan | Perilaku Validator | Status Uji Otomatis |
|---|---|---|
| Penolakan hash bootstrap resmi `com.termux` (`apt-android-7` & `apt-android-5`) | Gagal keras (`exit 1`) saat prefix kustom | Diimplementasikan |
| `SHA256SUMS` integrity check | Gagal keras (`exit 1`) bila checksum tidak cocok | **PASS** (tampered SHA ditolak) |
| Keberadaan & kebersihan `SYMLINKS.txt` | Menolak file hilang atau memuat `/data/data/com.termux/files/usr` | **PASS** (kontaminasi ditolak) |
| `etc/apt/sources.list` | Wajib `https://` + `signed-by=`; menolak `http://`, `[trusted=yes]`, `packages.termux.dev`, dan placeholder `<...>` | **PASS** (semua pelanggaran ditolak) |
| Metadata `var/lib/dpkg/status` | Wajib ada dan tidak kosong | **PASS** (missing dpkg ditolak) |
| Shebang `bin/` | Menolak shebang `>= 128` byte (`BINPRM_BUF_SIZE`) atau memuat prefix `com.termux` | **PASS** (shebang panjang ditolak) |
| ELF machine, `PT_INTERP`, & `RUNPATH` | Memeriksa arsitektur (`AArch64`/`ARM`/`i386`/`X86-64`), interpreter (`/system/bin/linker64`/`linker`), dan zero leak `com.termux` via `llvm-readelf` | Diimplementasikan (aktif saat ELF ada di bootstrap aktual) |
| Validasi APT Repo (`scripts/validate_apt_repo.sh`) | Menolak private key bocor di folder repo, mewajibkan `Release`/`InRelease`/`Release.gpg` PGP clearsigned, menolak `packages.termux.dev` | **PASS** (3/3 kasus uji) |

---

## 2. Validasi Terhadap Bootstrap Aktual `com.cuya.terminal`

**Status**: **NOT_RUN** — menunggu keempat arsip aktual dihasilkan dari CI Docker `termux-packages`. Tidak ada checksum yang diubah dan tidak ada verifikasi yang dinonaktifkan.
