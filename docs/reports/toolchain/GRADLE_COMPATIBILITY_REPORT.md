# GRADLE & AGP COMPATIBILITY REPORT

**Status Workspace**: `build.gradle.kts` / `gradle/libs.versions.toml` **tidak di-downgrade** dan tidak diubah pada fase ini.

---

## 1. Perbandingan Konfigurasi Upstream vs Workspace

| Komponen | Upstream `termux/termux-app` (`e61a5bec...`) | Workspace `CUYA TERMINAL MOD` | Delta & Risiko |
|---|---|---|---|
| **Gradle Wrapper** | **`9.2.1`** (`gradle-9.2.1-bin.zip`) | **`9.3.1`** (`gradle-9.3.1-bin.zip`) | Minor bump — kompatibel tinggi |
| **AGP** | **`8.13.2`** (`com.android.tools.build:gradle:8.13.2`) | **`9.1.1`** (`agp = "9.1.1"`) | **Major bump (8 → 9)** — risiko tinggi pada DSL Groovy lama & `applicationVariants` |
| **DSL Gradle** | Groovy (`build.gradle`) | Kotlin DSL (`build.gradle.kts`) + Version Catalog (`libs.versions.toml`) | Perbedaan sintaks saat menyatukan modul |
| **Kotlin** | Tidak dipakai di root (`Java` murni) | **`2.4.21`** + Compose Plugin | Membutuhkan built-in Kotlin AGP 9 atau migrasi hati-hati |
| **KSP / Room** | Tidak dipakai | KSP + Room **`2.7.0`** | Sangat sensitif terhadap downgrade AGP/Kotlin |
| **Compose BOM** | Tidak dipakai (XML View) | **`2026.06.01`** | Modern Jetpack Compose UI |
| **`compileSdk`** | **`36`** | **`37`** (`release(37)`) | Workspace lebih baru (memerlukan Robolectric `@Config(sdk = [36])`) |
| **`minSdk`** | **`21`** | **`24`** | API 24+ mengeliminasi kebutuhan sebagian desugaring lama, namun tetap periksa API `termux-shared` |
| **`targetSdk`** | **`28`** | **`37`** | **Blocker W^X** untuk fork native (lihat `TARGET_SDK_DECISION.md`) |
| **Java Compatibility** | Java **`1.8`** + `coreLibraryDesugaring` (`desugar_jdk_libs:1.1.5`) | Java **`11`** | Perlu evaluasi desugaring & kompatibilitas API |
| **`ndkVersion`** | **`29.0.14206865`** (env `JITPACK_NDK_VERSION` override) | Belum dikonfigurasi (tidak ada NDK di container) | Wajib ditambahkan di fork lokal |
| **Repository Ekstra** | `https://jitpack.io` (`build.gradle:15`) | Tidak ada (default `google()` / `mavenCentral()`) | Wajib ditambahkan jika mengimpor dependensi Termux tertentu |
| **Dependensi UI Upstream** | `io.noties.markwon:*:4.6.2` | Material 3 Compose | Hanya dibutuhkan bila mempertahankan layar laporan/help Markdown upstream |

---

## 2. Titik Ketidakcocokan Spesifik (AGP 8.13.2 → AGP 9.1.1)

1. **`applicationVariants.all` (`app/build.gradle:130+`)**: API variant lama pada Groovy Gradle sudah deprecated dan berpotensi gagal di AGP 9.x (harus dimigrasikan ke Android Components Variant API `androidComponents.onVariants`).
2. **`packagingOptions { jniLibs { useLegacyPackaging true } }`**: Blok `packagingOptions` pada AGP 9 diganti oleh `packaging { jniLibs { useLegacyPackaging = true } }`.
3. **Properti `minSdkVersion`/`targetSdkVersion`/`compileSdkVersion` di `gradle.properties`**: Di AGP 9 + Kotlin DSL sebaiknya ditulis eksplisit di DSL modul atau Version Catalog.
4. **Built-in Kotlin AGP 9**: Plugin `org.jetbrains.kotlin.android` terpisah bentrok dengan AGP 9 built-in Kotlin; di sisi lain downgrading AGP workspace ke `8.13.2` berisiko merusak Compose BOM `2026.06.01`, Kotlin `2.4.21`, dan KSP/Room `2.7.0`.
5. **Test Runner (Robolectric)**: Robolectric `4.16.1` saat ini tidak mendukung SDK 37 secara native sehingga seluruh Robolectric test memakai `@Config(sdk = [36])`.

---

## 3. Opsi Migrasi / Integrasi (Tanpa Downgrade Buta)

| Opsi | Deskripsi | Kelebihan | Risiko / Biaya | Rekomendasi |
|---|---|---|---|---|
| **Opsi A — Multi-Module pada Fork Termux (`AGP 8.13.2` / `9.x`)** | Menjadikan `termux-app` sebagai repo utama dan memporting modul UI/data CUYA (`ui/`, `data/`, `core/`, `supervisor/`) ke sana secara bertahap | Mempertahankan 100% stabilitas native `termux-app`, `downloadBootstraps`, dan `Android.mk` | Perlu penyesuaian versi Compose/Room agar cocok dengan toolchain fork | **Terbaik untuk stabilitas jangka pendek** |
| **Opsi B — Upgrade Modul Upstream ke AGP 9.1.1** | Memigrasikan `:terminal-emulator`, `:terminal-view`, `:termux-shared` ke AGP 9.1.1 & Kotlin DSL di repo fork terpisah | Toolchain modern tunggal (Kotlin 2.4.21, Compose 2026.06.01, Gradle 9.3.1) | Usaha migrasi lebih besar (`applicationVariants`, `packaging`, `desugar_jdk_libs`) | **Target jangka menengah yang bersih** |
| **Opsi C — Downgrade Workspace AI Studio ke AGP 8.13.2** | Memaksa workspace ini turun dari AGP 9.1.1 ke 8.13.2 | Menyamai upstream secara instan | **Berisiko tinggi** merusak template AGP 9 + built-in Kotlin + Compose BOM 2026.06.01 | **DITOLAK** (dilarang downgrade buta) |

---

## 4. Penilaian Risiko Per Modul

| Modul | Ketergantungan Native | Risiko Porting ke AGP 9.1.1 | Catatan Teknis |
|---|---|---|---|
| `:terminal-emulator` | `libtermux.so` (`Android.mk`) | Rendah–Sedang | Hanya `termux.c` + Java murni; mudah disesuaikan `namespace` & `packaging` |
| `:terminal-view` | Tidak ada (hanya dependensi `:terminal-emulator`) | Rendah | AndroidX view standar; mudah dibungkus `AndroidView` di Compose |
| `:termux-shared` | `liblocal-socket.so` (`Android.mk`) | Sedang | Banyak referensi `TermuxConstants` (35 kemunculan `/data/data/com.termux`), `markwon`, & desugaring |
| `:app` (upstream) | `libtermux-bootstrap.so` (`Android.mk`) | **Tinggi** | Berisi `downloadBootstraps`, `applicationVariants`, `sharedUserId`, `manifestPlaceholders`, dan `testkey_untrusted.jks` |
| Workspace CUYA (`:app`) | Belum ter-link | Rendah (stabil) | Tetap utuh di AGP `9.1.1` / Gradle `9.3.1` tanpa gangguan |

---

## 5. Kesimpulan

- **Tidak ada downgrade** pada workspace saat ini.
- Integrasi native dilakukan di **repository fork lokal** dengan **Opsi A** (bring-up cepat di toolchain upstream) atau **Opsi B** (migrasi terukur ke AGP 9.1.1 setelah NDK `29.0.14206865` dan CI bootstrap custom tersedia).
