# CUSTOM BOOTSTRAP ARTIFACT MANIFEST

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Artefak**: **BELUM ADA (BLOCKED — tidak ada Docker/Podman di container; tidak ada placeholder/fake ZIP)**  
**Output Manifest Otomatis**: Akan ditulis otomatis oleh `scripts/run_cuya_native_pipeline.sh` ke `<log-dir>/artifact-manifest-<timestamp>.txt` setelah 4 arsip aktual berhasil dibangun.

| Arsitektur | Nama File Wajib | Status | Ukuran | SHA-256 |
|---|---|---|---:|---|
| `aarch64` (`arm64-v8a`) | `bootstrap-aarch64.zip` | `NOT_BUILT` | — | — |
| `arm` (`armeabi-v7a`) | `bootstrap-arm.zip` | `NOT_BUILT` | — | — |
| `i686` (`x86`) | `bootstrap-i686.zip` | `NOT_BUILT` | — | — |
| `x86_64` (`x86_64`) | `bootstrap-x86_64.zip` | `NOT_BUILT` | — | — |

**Aturan**: Jika satu ABI gagal dibangun atau gagal validasi, keseluruhan bootstrap dinyatakan **FAIL/BLOCKED**. Checksum resmi `com.termux` (`apt-android-7`/`5`) ditolak otomatis oleh `scripts/verify_custom_bootstrap.sh`.
