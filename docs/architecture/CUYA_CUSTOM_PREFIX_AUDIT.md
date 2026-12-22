# CUYA CUSTOM PREFIX AUDIT

**Proyek**: CUYA TERMINAL MOD  
**Upstream Reference**: `https://github.com/termux/termux-app.git`  
**Pinned Commit SHA**: `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` (*"Changed: Do not show toast on title change of non-current sessions"*)  
**Tanggal Audit**: Master Prompt 05  
**Status Workspace Saat Ini**: `applicationId = "com.aistudio.cuyaterminal.kxmpvz"` (tidak diubah pada fase ini)

---

## 1. Tujuan & Prinsip Audit

Audit ini mengevaluasi dua strategi `applicationId` dan prefix Linux untuk fork native **CUYA TERMINAL MOD** tanpa melakukan *global find-and-replace* terhadap `/data/data/com.termux` yang dapat merusak biner Termux.

---

## 2. Temuan Source Upstream Terverifikasi

Hasil inspeksi langsung pada clone read-only `/tmp/termux-app-upstream` (detached HEAD `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`):

| Aspek | Temuan Sumber Asli | Lokasi |
|---|---|---|
| Hardcoded `/data/data/com.termux` | **36 kemunculan** total | `termux-shared/src/main/java/com/termux/shared/termux/TermuxConstants.java` (**35**) + `termux-shared/src/main/res/values/strings.xml` (**1**) |
| `manifestPlaceholders.TERMUX_PACKAGE_NAME` | `"com.termux"` | `app/build.gradle:54` |
| `android:sharedUserId` | `"${TERMUX_PACKAGE_NAME}"` | `app/src/main/AndroidManifest.xml:5` |
| XML `<!ENTITY TERMUX_PREFIX_DIR_PATH>` | `"/data/data/com.termux/files/usr"` | `termux-shared/src/main/res/values/strings.xml` |
| `TERMUX_INTERNAL_PRIVATE_APP_DATA_DIR_PATH` | `"/data/data/" + TERMUX_PACKAGE_NAME` | `TermuxConstants.java:581` |
| `TERMUX_FILES_DIR_PATH` | `TERMUX_INTERNAL_PRIVATE_APP_DATA_DIR_PATH + "/files"` | `TermuxConstants.java:588` |
| `TERMUX_PREFIX_DIR_PATH` | `TERMUX_FILES_DIR_PATH + "/usr"` | `TermuxConstants.java:595` |
| `TERMUX_HOME_DIR_PATH` | `TERMUX_FILES_DIR_PATH + "/home"` | `TermuxConstants.java:657` |
| `TERMUX_STAGING_PREFIX_DIR_PATH` | `TERMUX_FILES_DIR_PATH + "/usr-staging"` | `TermuxConstants.java:650` |
| `TERMUX_APPS_DIR_PATH` | `TERMUX_FILES_DIR_PATH + "/apps"` | `TermuxConstants.java:687` |
| `PERMISSION_RUN_COMMAND` | `TERMUX_PACKAGE_NAME + ".permission.RUN_COMMAND"` | `TermuxConstants.java:886` |
| `TERMUX_FILE_SHARE_URI_AUTHORITY` | `TERMUX_PACKAGE_NAME + ".files"` | `TermuxConstants.java:898` |
| JNI bootstrap symbol | `Java_com_termux_app_TermuxInstaller_getZip` | `app/src/main/cpp/termux-bootstrap.c` |
| Bootstrap auto-download hook | `variant.javaCompileProvider.get().dependsOn(downloadBootstraps)` | `app/build.gradle:241` |

### Peringatan Eksplisit Upstream (`TermuxConstants.java:280–310`)
- Semua biner yang dikompilasi untuk Termux memiliki `TERMUX_PREFIX_DIR_PATH` **ter-hardcode saat kompilasi** (ELF `RUNPATH`/`RPATH`, path dynamic linker, konfigurasi `apt`/`dpkg`/`pkg`, skrip shell, shebang, dan symlink).
- `TERMUX_PACKAGE_NAME` **wajib sama** dengan `applicationId` pada `app/build.gradle`.
- Jika `TERMUX_PACKAGE_NAME` diubah, **seluruh biner — terutama arsip bootstrap — wajib dikompilasi ulang** dari `termux-packages`.

### Detail Penting `termux-bootstrap.c`
Simbol JNI `Java_com_termux_app_TermuxInstaller_getZip` terikat pada **nama package kelas Java** (`com.termux.app.TermuxInstaller`), **bukan** `applicationId`. Artinya jika namespace/package kelas Java `com.termux.app` dipertahankan saat mengganti `applicationId`, simbol JNI tersebut tetap valid tanpa perlu mengganti nama simbol C.

### Detail Penting `app/build.gradle:241`
Task `downloadBootstraps` dijalankan otomatis sebelum `compileJava` dan **akan menghapus/mengganti** `bootstrap-*.zip` lokal yang checksum-nya tidak cocok dengan bootstrap upstream `apt-android-7`. Untuk Strategy 2 (custom prefix), hook `dependsOn(downloadBootstraps)` harus dimatikan/diganti agar bootstrap kustom CUYA tidak tertimpa.

---

## 3. Variabel Build `termux-packages` untuk Custom Prefix

Berdasarkan dokumentasi build system `termux/termux-packages` (`scripts/properties.sh`), kompilasi paket dan bootstrap kustom memerlukan penyelarasan variabel berikut:

| Variabel `termux-packages` | Nilai Strategy 1 (`com.termux`) | Nilai Strategy 2 Rekomendasi (`com.cuya.terminal`) |
|---|---|---|
| `TERMUX_APP__PACKAGE_NAME` | `com.termux` | `com.cuya.terminal` |
| `TERMUX__ROOTFS` | `/data/data/com.termux/files` | `/data/data/com.cuya.terminal/files` |
| `TERMUX__PREFIX` | `/data/data/com.termux/files/usr` | `/data/data/com.cuya.terminal/files/usr` |
| `TERMUX__HOME` | `/data/data/com.termux/files/home` | `/data/data/com.cuya.terminal/files/home` |
| `TERMUX__APPS_DIR` | `/data/data/com.termux/files/apps` | `/data/data/com.cuya.terminal/files/apps` |

> **Peringatan Build Paket**: Saat membangun untuk Strategy 2, **dilarang** memakai flag `-i` / `-I` pada `./build-package.sh` yang mengunduh dependensi pre-compiled dari repo resmi Termux, karena biner tersebut mengarah ke `/data/data/com.termux/files/usr`. Seluruh dependensi wajib dibangun dari source agar mewarisi `$TERMUX__PREFIX` kustom.

---

## 4. Perbandingan Mendalam: Strategy 1 vs Strategy 2

| Kriteria | Strategy 1 — Original Termux Prefix (`com.termux`) | Strategy 2 — CUYA Custom Prefix (`com.cuya.terminal`) |
|---|---|---|
| `applicationId` | `com.termux` | `com.cuya.terminal` (rekomendasi) |
| Prefix Path | `/data/data/com.termux/files/usr` | `/data/data/com.cuya.terminal/files/usr` |
| Pasang berdampingan dengan Termux resmi? | **TIDAK** (konflik package ID & signature) | **YA** (sandbox Android terpisah sepenuhnya) |
| Kompatibel bootstrap resmi `apt-android-7`? | **YA** (SHA-256 terverifikasi siap pakai) | **TIDAK** (wajib rebuild via `scripts/build-bootstraps.sh`) |
| Kompatibel `packages.termux.dev` / `pkg install`? | **YA** (langsung) | **TIDAK** (wajib host repositori APT kustom) |
| Kompatibel plugin `Termux:API` / `Termux:Boot`? | **YA** (jika signed dengan key sama, atau via IPC) | **TIDAK** langsung (signature & `sharedUserId` berbeda; harus rebuild plugin atau pakai IPC eksternal) |
| Risiko konflik data pengguna Termux | Tinggi (bisa menimpa / gagal update karena beda signing key) | **Nol** (terisolasi dari instalasi Termux pengguna) |
| Beban pemeliharaan infrastruktur | Rendah | **Tinggi** (CI build `termux-packages` + hosting mirror APT + signing key GPG) |

---

## 5. Kendala Panjang Shebang Linux (`BINPRM_BUF_SIZE = 128` Byte)

Kernel Linux membatasi baris interpreter shebang (`#!...`) pada `BINPRM_BUF_SIZE = 128` byte (maksimal 127 karakter efektif sebelum byte NUL). Package ID yang terlalu panjang mempersempit ruang argumen interpreter (`#!/data/data/<pkg>/files/usr/bin/env -S ...` atau path Python/Perl panjang):

| Kandidat `applicationId` | Panjang ID | Prefix Path (`$PREFIX`) | Panjang `#!/$PREFIX/bin/env python3` | Sisa Margin (< 128) | Status Risiko |
|---|---:|---|---:|---:|---|
| `com.termux` | 10 | `/data/data/com.termux/files/usr` (31) | **49 byte** | 79 byte | `SAFE` |
| `com.cuya.terminal` *(rekomendasi)* | 17 | `/data/data/com.cuya.terminal/files/usr` (38) | **56 byte** | 72 byte | `SAFE` |
| `com.aistudio.cuyaterminal.kxmpvz` *(workspace saat ini)* | 32 | `/data/data/com.aistudio.cuyaterminal.kxmpvz/files/usr` (53) | **71 byte** | 57 byte | `CAUTION` |

> **Catatan**: `com.aistudio.cuyaterminal.kxmpvz` tetap dipertahankan pada workspace AI Studio saat ini sesuai aturan stabilitas proyek, namun **tidak disarankan** sebagai `applicationId` final fork native karena menambah +22 byte pada setiap baris shebang dibanding `com.termux`.

---

## 6. Rekomendasi Teknis

1. **Prioritas Strategi**: Gunakan **Strategy 2 — CUYA Custom Prefix** dengan `applicationId` pendek **`com.cuya.terminal`** untuk rilis fork native independen jangka panjang, **karena**:
   - Pengguna dapat memasang CUYA TERMINAL MOD berdampingan dengan Termux resmi tanpa konflik package ID/signature.
   - Tidak merusak data Termux milik pengguna yang sudah ada.
   - Panjang shebang hanya **56 byte** (`SAFE`, selisih +7 byte dari upstream).
2. **Syarat / Blocker Nyata Strategy 2 (Jujur & Tidak Disembunyikan)**:
   - Diperlukan pipeline CI eksternal untuk membangun ulang `termux-packages` + bootstrap kustom (`scripts/build-bootstraps.sh`) pada 4 ABI.
   - Diperlukan hosting repositori APT kustom (mis. HTTPS + signing GPG) untuk `pkg`/`apt` berjalan penuh.
   - Perubahan pada `app/build.gradle` (`dependsOn(downloadBootstraps)`) wajib diterapkan di fork lokal agar bootstrap kustom tidak tertimpa.
3. **Jalur Validasi Awal (Dev Bring-up)**:
   - Selama infrastruktur repositori APT kustom belum siap, tim build lokal dapat melakukan bring-up & uji regresi native memakai **Strategy 1 (`com.termux`)** pada perangkat uji khusus (tanpa Termux resmi terpasang), lalu beralih ke Strategy 2 (`com.cuya.terminal`) setelah pipeline `termux-packages` siap.
4. **Implementasi Kontrak di Workspace**:
   - Kontrak tervalidasi telah ditambahkan pada `app/src/main/java/com/example/core/CuyaPrefixConfig.kt` (`PrefixStrategy`, `PrefixSpec`, `consistencyErrors()`, `termuxPackagesBuildVars()`, `shebangRisk()`) beserta unit test `app/src/test/java/com/example/CuyaPrefixAndDistributionTest.kt`.
   - Tidak ada perubahan global terhadap `/data/data/com.termux` dan tidak ada modifikasi `applicationId` di `app/build.gradle.kts`.
