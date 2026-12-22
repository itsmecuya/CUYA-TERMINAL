# CUYA UPSTREAM MIGRATION REPORT

**Workspace Utama (`/app`)**: Dipertahankan penuh tanpa perubahan destruktif.  
**Staging Fork (`/tmp/cuya-termux-fork-staging`)**: Terisolasi, dibuat ulang secara deterministik melalui `scripts/prepare_staging_fork.sh`.

---

## 1. Strategi Pemisahan Namespace vs `applicationId`

Temuan kunci dari audit langsung `TermuxConstants.java` dan `local-socket.cpp`:
- Upstream `termux-app` mengaitkan banyak simbol JNI (`Java_com_termux_*`), `FindClass("com/termux/shared/jni/models/JniResult")`, dan konstanta nama kelas Java (`BUILD_CONFIG_CLASS_NAME`, `TERMUX_ACTIVITY_NAME`, dll.) ke package Java `com.termux`.
- Jika `TERMUX_PACKAGE_NAME` diubah menjadi `com.cuya.terminal` tanpa memisahkan konstanta namespace Java, **`BUILD_CONFIG_CLASS_NAME` dan nama Activity/Service akan salah menunjuk ke `com.cuya.terminal.*`** dan crash saat runtime.
- **Solusi yang sudah diterapkan di staging fork**:
  - `applicationId = "com.cuya.terminal"` (sandbox & data dir `/data/data/com.cuya.terminal/...`)
  - `namespace "com.termux"` tetap dipertahankan
  - Tambah `TERMUX_JAVA_NAMESPACE = "com.termux"` dan rebind 7 konstanta kelas Java ke konstanta tersebut.

---

## 2. Urutan Migrasi Modul UI & Data CUYA ke Fork Lokal

Migrasi kode UI/data CUYA ke staging fork dilakukan **setelah** APK staging fork dengan bootstrap kustom lulus build & uji PTY dasar:

| Tahap | Komponen CUYA | Titik Integrasi di Fork Termux | Risiko Konflik |
|---|---|---|---|
| 1 | `ui/theme/` (AMOLED Cyber Minimalism, font lokal) | Modul baru `:cuya-ui` atau package `com.example.ui.theme` | Rendah |
| 2 | `data/` (Room `cuya_terminal.db`, DataStore) | Dependency Room/KSP/DataStore di modul fork (hindari bentrok versi Kotlin/AGP 8.13.2 vs 9.1.1) | Sedang |
| 3 | `core/` (`EnvRedactor`, `ProjectDetector`, `StorageBoundary`, `ProjectLaunchPipeline`, `CuyaPrefixConfig`, `CuyaForkMigrationContract`) | Adapter langsung ke `TermuxConstants` & `TermuxShellEnvironment` upstream | Rendah |
| 4 | `supervisor/` (`ProcessSupervisor`, `CuyaSupervisorService`, `CuyaBootReceiver`) | Selaraskan notifikasi/FGS dengan `TermuxService` agar tidak ada dua Foreground Service saling bersaing | **Sedang–Tinggi** |
| 5 | `ui/screens/` (Dashboard, Projects, File Explorer, Command Center, Sessions, Runtimes, Settings) | Tambah sebagai lapisan manajemen di atas `TermuxActivity`, bukan menggantikan `TerminalView` | Sedang |
| 6 | Layar Terminal | Bungkus **`com.termux.view.TerminalView`** asli via Compose `AndroidView` yang terhubung ke **`com.termux.terminal.TerminalSession`** & `TermuxService` | **Tinggi (wajib uji device)** |

---

## 3. Daftar Potensi Konflik yang Harus Diperiksa Saat Porting

- **Manifest Merger**: `<service>` foreground service (`TermuxService` vs `CuyaSupervisorService`), `<receiver>` boot, `android:sharedUserId="${TERMUX_PACKAGE_NAME}"`, dan `<queries>`.
- **Resource Names**: Hindari tabrakan `app_name`, `colors.xml`, `themes.xml`, dan `strings.xml` (gunakan prefix `cuya_` pada migrasi ke modul fork).
- **Gradle / AGP**: Fork upstream saat ini memakai Gradle `9.2.1` + AGP `8.13.2` + Java 8 + desugaring; workspace memakai Gradle `9.3.1` + AGP `9.1.1` + Kotlin `2.4.21` + Compose BOM `2026.06.01`. Porting bertahap harus menyesuaikan versi AGP/Kotlin secara terukur (lihat `GRADLE_COMPATIBILITY_REPORT.md`).
- **Bootstrap Overwrite**: Pastikan env `CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1` aktif saat build custom prefix.

---

## 4. Batasan yang Harus Selalu Dijujuri

- `TermuxActivity`, `TerminalView`, dan `TerminalSession` upstream **tetap utuh** dan menjadi terminal utama di fork.
- Dashboard CUYA adalah lapisan manajemen tambahan (proyek, file explorer, supervisor, command center), bukan pengganti engine Termux.
- Saat ini migrasi UI ke staging fork **belum** dieksekusi karena APK compilation staging fork masih menunggu bootstrap kustom `com.cuya.terminal`.
