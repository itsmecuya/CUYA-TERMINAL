# CUSTOM APT VALIDATION REPORT

**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Status Operasi `pkg`/`apt` Nyata**: **NOT_RUN / BLOCKED** (belum ada bootstrap kustom maupun hosting repositori APT HTTPS + GPG)  
**Kebijakan**: Tidak mengarahkan `com.cuya.terminal` ke `packages.termux.dev`, tidak membuat GPG private key produksi palsu, dan tidak melewati verifikasi checksum/signature.

---

## 1. Status Kesiapan Komponen Repositori

| Komponen | Status | Detail |
|---|---|---|
| Struktur repositori & layout `dists/stable/main/binary-<arch>` | **SIAP (Template)** | Didokumentasikan di `CUSTOM_APT_REPOSITORY_PLAN.md` |
| Template `sources.list` (`HTTPS` + `[signed-by=...]`) | **SIAP (Template)** | `staging/apt-repo-template/sources.list.template` |
| Validator keamanan & integritas repo (`scripts/validate_apt_repo.sh`) | **SIAP & TERUJI SYNTAX** | Menolak private key di repo dir, mewajibkan `Release`/`InRelease`/`Release.gpg` PGP clearsigned, mendukung `gpgv`, menolak `packages.termux.dev` / `http://` / `[trusted=yes]` |
| Validator kontrak Kotlin (`CustomAptRepoConfig`) | **PASS (JVM)** | Teruji di `CuyaForkMigrationContractTest` |
| Domain HTTPS & hosting object storage | **BLOCKED (Eksternal)** | Membutuhkan infrastruktur pemilik proyek |
| Pasangan kunci GPG produksi (`cuya-archive-keyring.gpg`) | **BLOCKED (Eksternal)** | Wajib dibuat & disimpan di secret manager CI oleh pemilik proyek |
| Kompilasi paket `.deb` prefix `com.cuya.terminal` | **BLOCKED (CI)** | Membutuhkan CI `termux-packages` dengan `docker` |

---

## 2. Status Pengujian Operasi Package Manager

| Operasi | Status | Catatan |
|---|---|---|
| `pkg --version` | **NOT_RUN** | Menunggu bootstrap kustom di perangkat |
| `apt --version` | **NOT_RUN** | Menunggu bootstrap kustom di perangkat |
| Metadata repositori (`Release`, `InRelease`, `Packages.xz`) | **NOT_RUN** | Menunggu repo dipublikasikan & ditandatangani GPG |
| `apt update` (update index + verifikasi signature GPG) | **NOT_RUN** | Belum ada host HTTPS aktif |
| `pkg install` / `apt install` | **NOT_RUN** | Belum ada paket `.deb` ber-prefix `com.cuya.terminal` |
| `pkg uninstall` / `apt remove` | **NOT_RUN** | Belum ada paket terpasang |
| Executable lookup & runtime env | **NOT_RUN** | Membutuhkan runtime Android nyata |
