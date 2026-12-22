# CUSTOM APT REPOSITORY PLAN

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Hosting**: **BELUM DI-HOST (BLOCKED — Memerlukan Domain HTTPS, Storage, & Signing Key GPG Eksternal)**  
**Template Tersedia**: `staging/apt-repo-template/sources.list.template`

---

## 1. Mengapa Repositori APT Kustom Wajib untuk Strategy 2

Paket `.deb` resmi dari `packages.termux.dev` seluruhnya mengemas file di bawah `/data/data/com.termux/files/usr` dan dikompilasi dengan `RUNPATH` ke lokasi tersebut. Memasang paket resmi ke `/data/data/com.cuya.terminal/files/usr` akan gagal dijalankan atau merusak dependensi.

---

## 2. Arsitektur Repositori & Tata Letak Metadata

```text
https://<YOUR_CUYA_APT_HOST>/termux-main/
├── dists/
│   └── stable/
│       ├── InRelease               # Cleartext GPG-signed metadata (WAJIB)
│       ├── Release
│       ├── Release.gpg             # Detached GPG signature (WAJIB)
│       └── main/
│           ├── binary-aarch64/Packages(.xz)
│           ├── binary-arm/Packages(.xz)
│           ├── binary-i686/Packages(.xz)
│           └── binary-x86_64/Packages(.xz)
└── pool/
    └── main/                       # File .deb yang dibangun khusus prefix com.cuya.terminal
```

### Template `etc/apt/sources.list`
```text
deb [signed-by=/data/data/com.cuya.terminal/files/usr/etc/apt/trusted.gpg.d/cuya-archive-keyring.gpg] https://<YOUR_CUYA_APT_HOST>/termux-main stable main
```

---

## 3. Strategi Keamanan & GPG Signing (Zero Bypass)

- **HTTPS Wajib**: Tidak mengizinkan `http://` cleartext.
- **GPG Keyring Terisolasi**: Keyring diletakkan di `/data/data/com.cuya.terminal/files/usr/etc/apt/trusted.gpg.d/cuya-archive-keyring.gpg` dan direferensikan via `[signed-by=...]`.
- **DILARANG** memakai `[trusted=yes]`, `Acquire::AllowInsecureRepositories`, atau mematikan verifikasi checksum SHA-256/`InRelease`.
- **Pengelolaan Private Key**: Private key GPG disimpan **hanya** di secret manager CI eksternal (tidak pernah dimasukkan ke repository git atau APK).
- **Rotasi Kunci**: Siapkan dua keyring (aktif + transisi) sebelum masa berlaku kunci berakhir, rilis paket `cuya-keyring` terlebih dahulu, lalu cabut kunci lama.

---

## 4. Validasi Terprogram

`CustomAptRepoConfig` pada `app/src/main/java/com/example/core/CuyaForkMigrationContract.kt` secara otomatis menolak:
- URL non-HTTPS atau masih memuat placeholder `<...>`
- URL yang menunjuk ke `packages.termux.dev` saat `strategy == CUYA_CUSTOM_PREFIX`
- `requireSignedInRelease == false`
- Fingerprint GPG bukan hex 40 karakter
- `keyringPath` di luar `${prefixSpec.etcDir}/apt/trusted.gpg.d/`

---

## 5. Persyaratan Hosting (Aksi Pemilik Proyek)

1. Domain dengan TLS/HTTPS (mis. Cloudflare R2 / S3 + CDN / GitHub Pages terbatas untuk repo kecil / VPS object storage).
2. Tooling publikasi repo (`reprepro` atau `aptly`) di runner CI.
3. Pasangan kunci GPG produksi (ED25519 atau RSA-4096) disimpan di CI secret vault.
4. Publikasi bertahap paket prioritas terlebih dahulu: `apt`, `dpkg`, `bash`, `coreutils`, `openssl`, `curl`, `git`, `openssh`, `python`, `nodejs`.
