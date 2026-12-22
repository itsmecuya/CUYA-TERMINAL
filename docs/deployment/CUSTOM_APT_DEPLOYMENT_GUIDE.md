# CUSTOM APT DEPLOYMENT GUIDE

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Hosting**: **BELUM AKTIF (Memerlukan Domain HTTPS, Storage, & Kunci GPG Produksi Pemilik Proyek)**

---

## 1. Skrip yang Sudah Siap Digunakan

| Skrip / Template | Fungsi |
|---|---|
| `scripts/init_custom_apt_repo.sh` | Membuat kerangka `dists/stable/main/binary-{aarch64,arm,i686,x86_64}`, `pool/main`, `conf/distributions` (`reprepro`), dan `sources.list` aman (menolak `http://`, `packages.termux.dev`, dan placeholder). **Tidak** membuat private key palsu. |
| `scripts/validate_apt_repo.sh` | Memvalidasi direktori repo sebelum upload (memeriksa tidak ada private key, keberadaan `Release`/`InRelease`/`Release.gpg` PGP clearsigned, opsional verifikasi `gpgv`, indeks `Packages`, dan bebas kontaminasi `com.termux`). |
| `staging/apt-repo-template/sources.list.template` | Template `sources.list` HTTPS + `[signed-by=...]`. |

---

## 2. Langkah Deployment oleh Pemilik Proyek (Mesin / CI Aman)

1. **Buat kunci GPG produksi (di luar repository git)**:
   ```bash
   gpg --quick-generate-key "CUYA Terminal Mod Archive <release@yourdomain.com>" ed25519 sign 2y
   gpg --export <FINGERPRINT> > cuya-archive-keyring.gpg
   ```
   Simpan private key **hanya** di secret manager CI (GitHub Actions Secret / Vault). Jangan pernah memasukkannya ke git, repo APT, atau APK.

2. **Inisialisasi struktur repo**:
   ```bash
   ./scripts/init_custom_apt_repo.sh /path/to/cuya-apt-repo apt.yourdomain.com
   ```
   Ganti `<SET_REAL_GPG_KEY_FINGERPRINT_IN_CI>` di `conf/distributions` dengan fingerprint 40-hex nyata.

3. **Impor paket `.deb` khusus prefix `com.cuya.terminal`** (dibangun dari `termux-packages` dengan `termux-packages-env.sh`, tanpa `-i`/`-I`):
   ```bash
   reprepro -b /path/to/cuya-apt-repo includedeb stable /path/to/output/*.deb
   ```

4. **Validasi kriptografi & keamanan sebelum publikasi**:
   ```bash
   CUYA_APT_KEYRING=/path/to/cuya-archive-keyring.gpg \
     ./scripts/validate_apt_repo.sh /path/to/cuya-apt-repo
   ```

5. **Unggah ke hosting HTTPS** (Cloudflare R2 / S3+CDN / VPS TLS) dan pastikan `sources.list` pada bootstrap kustom mengarah ke `https://apt.yourdomain.com/termux-main`.

> **Larangan Keras**: Jangan memakai `packages.termux.dev`, `http://`, atau `[trusted=yes]` untuk prefix `com.cuya.terminal`.
