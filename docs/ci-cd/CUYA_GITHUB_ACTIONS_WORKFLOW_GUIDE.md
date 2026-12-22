# CUYA GITHUB ACTIONS WORKFLOW GUIDE

## 1. Dua Workflow Terpisah

| File | Trigger | Tujuan | Izin Token |
|---|---|---|---|
| `.github/workflows/cuya-native-build.yml` | `workflow_dispatch` & push ke `ci/native-build` / `native-build/**` | Build 4 bootstrap kustom, validasi, native build, debug APK, post-build audit, upload artifact | `contents: read` |
| `.github/workflows/cuya-release.yml` | `workflow_dispatch` saja (`confirm_owner_approval` default `false`) | Placeholder approval-gated untuk rilis masa depan (signing belum diaktifkan) | `contents: read` |

---

## 2. Cara Menjalankan Build Manual di GitHub Actions
1. Setelah Anda melakukan push manual ke GitHub, buka tab **Actions** → pilih **CUYA Native Build (Debug Staging)**.
2. Klik **Run workflow**.
3. Pilih opsi:
   - `use_self_hosted`: biarkan `false` untuk GitHub-hosted `ubuntu-24.04` (ubah `true` bila runner self-hosted sudah siap).
   - `run_android_10_bootstrap`: biarkan `false` (default) kecuali Anda secara khusus menguji flag `--android10`.
4. Pantau 4 tahap (`preflight` → `build-bootstrap` 4 ABI → `validate-bootstrap` → `native-build-and-debug-apk`).
5. Unduh artifact **`cuya-staging-debug-apk-and-reports`** setelah seluruh tahap hijau.

---

## 3. Pinned Upstream Sources (Tidak Menggunakan Floating HEAD)
- `termux-app`: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`
- `termux-packages`: `586fee136a51a87e0fdd434924c594848635b35b`
- NDK aplikasi: `29.0.14206865`
- `compileSdk`: `android-36`
- `applicationId`: `com.cuya.terminal`
- Custom prefix: `/data/data/com.cuya.terminal/files/usr`
- Java/JNI namespace yang dipertahankan: `com.termux`
