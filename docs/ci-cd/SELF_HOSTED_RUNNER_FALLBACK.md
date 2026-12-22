# SELF-HOSTED RUNNER FALLBACK

Gunakan opsi ini jika build `termux-packages` pada GitHub-hosted `ubuntu-24.04` terkena batas **disk space**, **RAM**, atau **timeout 180 menit**.

## 1. Spesifikasi Minimum Self-Hosted Runner
- OS: Ubuntu 22.04 / 24.04 LTS (`x86_64`)
- CPU / RAM: ≥ 4 core, ≥ 16 GB RAM
- Disk kosong: ≥ 80 GB (untuk Docker image `ghcr.io/termux/package-builder`, cache source, & 4 ABI)
- Tooling terpasang: `docker` (daemon berjalan & user runner berada di grup `docker`), `git`, `bash`, `unzip`, `zip`, `sha256sum`
- *Catatan Keamanan*: Jangan gunakan self-hosted runner pada repository publik agar fork PR tidak dapat mengeksekusi kode di mesin pribadi Anda.

## 2. Cara Mengaktifkan
1. Daftarkan runner Linux pribadi di GitHub (`Settings → Actions → Runners → New self-hosted runner`) secara manual.
2. Pada tab **Actions → CUYA Native Build (Debug Staging) → Run workflow**, centang **`use_self_hosted = true`**.
3. Workflow otomatis melewati langkah penghapusan toolchain `sudo rm -rf` (aman bagi mesin pribadi Anda) dan hanya menjalankan `build-bootstrap` di runner `self-hosted`.

> **Catatan**: Belum diuji pada runner self-hosted aktual (`NOT EXECUTED`).
