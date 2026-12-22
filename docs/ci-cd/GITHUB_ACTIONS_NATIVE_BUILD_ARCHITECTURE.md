# GITHUB ACTIONS NATIVE BUILD ARCHITECTURE

**Status**: `WORKFLOW IMPLEMENTED` & `STRUCTURAL/BASH VALIDATED` (`NOT YET EXECUTED` pada GitHub Actions)  
**Workflow Build**: `.github/workflows/cuya-native-build.yml`  
**Workflow Release (Placeholder Terpisah)**: `.github/workflows/cuya-release.yml`

---

## 1. Pemetaan Migrasi (Lokal → GitHub Actions)

| Komponen Sebelumnya (Prompt 08–09) | Status di GitHub Actions | Keterangan |
|---|---|---|
| `scripts/test_bootstrap_validator.sh` | **Langsung dipakai** (`preflight`) | Gate cepat 10/10 self-test |
| `staging/apt-repo-template/termux-packages-env.sh` | **Langsung dipakai** (`build-bootstrap`) | `TERMUX_APPS_DIR` sudah selaras dengan `properties.sh:793` |
| `scripts/verify_custom_bootstrap.sh` | **Langsung dipakai** (`validate-bootstrap`) | Memerlukan NDK `29.0.14206865` untuk `llvm-readelf` |
| `scripts/prepare_staging_fork.sh` | **Langsung dipakai** (`native-build-and-debug-apk`) | Menggunakan pinned `termux-app` SHA |
| `scripts/build_staging_native_libs.sh` | **Langsung dipakai** (`native-build-and-debug-apk`) | Membangun 3 `.so` termasuk `libtermux-bootstrap.so` |
| Docker (`ghcr.io/termux/package-builder`) | **Tersedia di `ubuntu-24.04`** | Tidak lagi terblokir seperti container AI Studio |
| Android SDK `android-36` & NDK `29.0.14206865` | **Dipasang via `sdkmanager` bawaan runner** | Tanpa action pihak ketiga tambahan |
| `scripts/init_custom_apt_repo.sh` & `validate_apt_repo.sh` | **Terpisah** (tidak memblokir debug APK) | Memerlukan domain HTTPS & GPG produksi eksternal |
| Signing produksi & GitHub Release | **Terpisah & nonaktif** (`cuya-release.yml`) | Tidak dijalankan otomatis |
| Pengujian Android 10–16 | **Tetap membutuhkan perangkat fisik** | Tidak bisa digantikan oleh unit test JVM |

---

## 2. Job Dependency Graph

```text
preflight (ubuntu-24.04, 15m)
   │  └─ bash -n, validator self-tests 10/10, Docker & disk check
   ▼
build-bootstrap [aarch64, arm, i686, x86_64] (max-parallel: 2, fail-fast: false, 180m)
   │  └─ pinned termux-packages (586fee13...) + Docker + SHA256SUMS + logs
   ▼
validate-bootstrap (ubuntu-24.04, 30m)  [gagal total bila 1 ABI saja gagal]
   │  └─ verify_custom_bootstrap.sh + llvm-readelf + bootstrap-manifest.txt
   ▼
native-build-and-debug-apk (ubuntu-24.04, 60m)
      └─ pinned termux-app (e61a5bec...) + prepare_staging_fork.sh
      └─ build_staging_native_libs.sh (libtermux, liblocal-socket, libtermux-bootstrap)
      └─ :terminal-emulator:testDebugUnitTest, :terminal-view, :termux-shared, :app:assembleDebug
      └─ post-build APK audit (apkanalyzer + unzip) -> upload artifact (14 hari)
```

---

## 3. Pertimbangan Stabilitas Runner
- **`max-parallel: 2`**: Menghindari saturasi kuota concurrency/disk/image pull bersamaan sambil tetap menjaga isolasi RAM/disk 1 ABI per runner VM.
- **Disk cleanup aman**: Hanya menghapus toolchain pra-install tidak terpakai (`/usr/share/dotnet`, NDK 25/26, `ghc`, `boost`) pada **GitHub-hosted runner** (`if: !inputs.use_self_hosted`).
- **Concurrency group**: `cuya-native-build-${{ github.ref }}` (`cancel-in-progress: true`) mencegah run duplikat menghabiskan menit CI.
- **Retention wajar**: Bootstrap antara & log **7 hari**; debug APK + laporan audit **14 hari**.
- **Opsi Fallback**: Toggle input `use_self_hosted: true` mengalihkan job berat `build-bootstrap` ke self-hosted runner Linux ber-Docker.
