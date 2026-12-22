# CUSTOM BOOTSTRAP FINAL BUILD REPORT

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Target Arsitektur**: `aarch64`, `arm`, `i686`, `x86_64`  
**Upstream `termux-packages` Pin**: `586fee136a51a87e0fdd434924c594848635b35b`  
**Status Build Aktual**: **BLOCKED di Container (tidak ada `docker` / `podman` / host autotools)**

---

## 1. Status Lingkungan & Audit Pipeline

| Item | Status | Fakta Terverifikasi |
|---|---|---|
| Container engine (`docker` / `podman`) | **TIDAK ADA** | Diperlukan `scripts/run-docker.sh` (`ghcr.io/termux/package-builder`) |
| `TERMUX__ROOTFS_DIR___MAX_LEN` | **86 byte** (`properties.sh:804`) | `com.cuya.terminal` rootfs = **34 byte** (`PASS`) |
| `TERMUX__PREFIX_DIR___MAX_LEN` | **90 byte** (`properties.sh:1004`) | `com.cuya.terminal` prefix = **38 byte** (`PASS`) |
| Batas shebang Linux (`BINPRM_BUF_SIZE`) | **128 byte** | `#!/data/data/com.cuya.terminal/files/usr/bin/env python3` = **56 byte** (`SAFE`) |
| Output path `build-bootstraps.sh` | **`$TERMUX_PACKAGES_DIRECTORY/bootstrap-<arch>.zip`** (`line 249`) | **Bug diperbaiki** pada template CI (sebelumnya tertulis `bootstrap-out/`) |
| Format `SYMLINKS.txt` | **`<target>←<link>`** (`line 242`) | Diverifikasi otomatis oleh `scripts/verify_custom_bootstrap.sh` |
| Arsip bootstrap `com.cuya.terminal` aktual | **BELUM ADA** | Tidak ada bootstrap palsu yang dibuat |

---

## 2. Aset Build Reproducible yang Sudah Diperbaiki & Siap Pakai

1. **Template GitHub Actions CI**: `staging/ci/build-custom-bootstrap.yml.template`
   - Dipin ke commit `586fee136a51a87e0fdd434924c594848635b35b`.
   - Matrix 4 ABI terpisah (`aarch64`, `arm`, `i686`, `x86_64`) dengan artifact per-ABI.
   - Menggunakan output path resmi `termux-packages/bootstrap-${{ matrix.arch }}.zip`.
   - Menjalankan validasi SHA-256 + penolakan prefix `com.termux` + penolakan `packages.termux.dev`.
   - *Belum diaktifkan / belum di-commit ke GitHub.*
2. **Skrip Docker Lokal**: `staging/docker/run-custom-bootstrap.sh`
   - Menjalankan `./scripts/run-docker.sh env ... ./scripts/build-bootstraps.sh --architectures <arch>` untuk keempat ABI, menghasilkan `SHA256SUMS`, dan memverifikasinya.
3. **Environment Override**: `staging/apt-repo-template/termux-packages-env.sh`

---

## 3. Catatan Penting Kejujuran
Validasi sintaks template CI dan skrip Docker **bukan** bukti bahwa build CI atau bootstrap sudah berhasil. Bootstrap dinyatakan **selesai** hanya setelah keempat arsip `.zip` aktual dihasilkan di mesin Docker Linux/CI dan lulus `scripts/verify_custom_bootstrap.sh`.
