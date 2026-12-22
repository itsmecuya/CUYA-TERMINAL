# CUSTOM BOOTSTRAP EXECUTION REPORT

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Eksekusi Build Bootstrap**: **BLOCKED di Container (Toolchain `termux-packages` tidak lengkap)**  
**Upstream `termux-packages` HEAD Diaudit**: `586fee136a51a87e0fdd434924c594848635b35b` (sparse read-only audit di `/tmp/termux-packages-audit`)  
**Kebijakan**: Tidak ada bootstrap palsu. Bootstrap resmi `com.termux` **tidak** dipakai untuk `com.cuya.terminal`.

---

## 1. Audit Kelayakan Toolchain Build di Container

| Tool / Komponen | Status | Keterangan |
|---|---|---|
| `docker` / `podman` | **TIDAK ADA** | Diperlukan `scripts/run-docker.sh` (`ghcr.io/termux/package-builder`) |
| `make`, `gcc`, `g++`, `clang` (host) | **TIDAK ADA** | Diperlukan kompilasi paket Linux/host-tools dari source |
| `autoconf`, `automake`, `libtool`, `pkg-config` | **TIDAK ADA** | Diperlukan autotools paket coreutils/apt/bash/dll |
| `xz`, `bzip2`, `zstd`, `jq`, `patchelf` | **TIDAK ADA** | Diperlukan kompresi/metadata/inspection paket `.deb` |
| `reprepro` / `aptly` | **TIDAK ADA** | Diperlukan publikasi indeks repositori APT |
| `python3`, `unzip`, `zip`, `tar`, `dpkg`, `dpkg-deb`, `gpg`, `curl`, `sha256sum` | Tersedia | Cukup untuk verifikasi arsip & skrip audit |
| Android NDK `29.0.14206865` | Tersedia | Terpasang di `/opt/android/sdk/ndk/29.0.14206865` |

---

## 2. Temuan Kritis Audit `termux-packages` (`scripts/properties.sh` & `scripts/build-bootstraps.sh`)

| Temuan | Lokasi | Dampak untuk `com.cuya.terminal` |
|---|---|---|
| `TERMUX_APP__PACKAGE_NAME="com.termux"` | `properties.sh:467` | Wajib dioverride menjadi `"com.cuya.terminal"` |
| `TERMUX_APP__DATA_DIR="/data/data/$TERMUX_APP__PACKAGE_NAME"` | `properties.sh:488` | Menjadi `/data/data/com.cuya.terminal` |
| `TERMUX__ROOTFS="$TERMUX_APP__DATA_DIR/$TERMUX__ROOTFS_SUBDIR"` | `properties.sh:786` | Menjadi `/data/data/com.cuya.terminal/files` (34 karakter) |
| **`TERMUX__ROOTFS_DIR___MAX_LEN=86`** | `properties.sh:804` | **Aman**: 34 byte << 86 byte |
| `TERMUX__PREFIX="$termux__prefix"` | `properties.sh:1076` | Menjadi `/data/data/com.cuya.terminal/files/usr` (shebang `56/128` byte `SAFE`) |
| **`TERMUX_NDK_VERSION_NUM="30"`** | `properties.sh:308` | **Catatan Penting**: HEAD `termux-packages` sudah menargetkan NDK r30 (lebih baru dari `termux-app` r29 `29.0.14206865`). CI wajib memilih revisi/NDK secara sadar |
| `TERMUX_REPO__PREFIX="/data/data/com.termux/files/usr"` | `properties.sh:2189` | Menunjukkan repo upstream mengasumsikan `com.termux`; build custom **tidak** boleh memakai `-i`/`-I` prebuilt pull |
| Format `SYMLINKS.txt` (`target←link`) | `build-bootstraps.sh:242` | Wajib diverifikasi bebas dari `/data/data/com.termux/files/usr` |
| Flag CLI resmi `build-bootstraps.sh` | `build-bootstraps.sh:296–368` | `--architectures <arch>`, `--add <pkg>`, `--android10` |

---

## 3. Aset Pipeline yang Sudah Disiapkan (Siap Pakai di CI / Lokal)

- Environment variable template: `staging/apt-repo-template/termux-packages-env.sh`
- Template workflow GitHub Actions (belum di-commit): `staging/ci/build-custom-bootstrap.yml.template`
- Verifikator arsip bootstrap: `scripts/verify_custom_bootstrap.sh` (menolak `SYMLINKS.txt` ber-prefix `com.termux`, menolak `sources.list` ke `packages.termux.dev`, memvalidasi `SHA256SUMS`)
- Validator kontrak Kotlin: `CustomBootstrapPolicy` (`app/src/main/java/com/example/core/CuyaForkMigrationContract.kt`)

---

## 4. Verifikasi Arsip, Symlink, Interpreter & Dynamic Linker

**Status**: **NOT_RUN** — karena belum ada file `bootstrap-{aarch64,arm,i686,x86_64}.zip` aktual untuk `com.cuya.terminal` yang dihasilkan. Verifikasi `SYMLINKS.txt`, `etc/apt/sources.list`, ELF `INTERP`/`RUNPATH`, dan `SHA256SUMS` dijalankan segera setelah CI lokal/eksternal menghasilkan keempat arsip.
