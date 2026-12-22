# STAGING APK BUILD REPORT

**Staging Fork**: `/tmp/cuya-termux-fork-staging` (`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)  
**Workspace Utama (`/app`)**: Tetap utuh (AGP `9.1.1`, Gradle `9.3.1`, Kotlin `2.4.21`, `targetSdk 37`)  
**Status Build Release APK**: **TIDAK DILAKUKAN** (dilarang signing/release pada tahap ini)

---

## 1. Hasil Kompilasi Modul Staging Fork (Nyata)

Dijalankan menggunakan `./gradlew -p /tmp/cuya-termux-fork-staging --no-daemon` dengan `ANDROID_NDK_HOME=/opt/android/sdk/ndk/29.0.14206865` dan `CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1`:

| Task Gradle | Hasil | Catatan |
|---|---|---|
| `:terminal-emulator:testDebugUnitTest` | **BUILD SUCCESSFUL** | **147 tes lulus, 0 gagal** pada **18 kelas uji** upstream (`ControlSequenceIntroducerTest`, `ResizeTest`, `ScreenBufferTest`, `ScrollRegionTest`, `KeyHandlerTest`, `UnicodeInputTest`, `WcWidthTest`, dll.) |
| `:terminal-view:compileDebugJavaWithJavac` | **BUILD SUCCESSFUL** | 3 warning non-fatal (`source/target 8` deprecation pada JDK 21 & API deprecated di `TerminalView.java`) |
| `:termux-shared:compileDebugJavaWithJavac` | **BUILD SUCCESSFUL** | Berhasil dikompilasi dengan seluruh patch `TermuxConstants.java` + `strings.xml` `com.cuya.terminal` |
| `:app:assembleDebug` (APK Staging) | **BLOCKED** | Tidak dijalankan karena `app/src/main/cpp/bootstrap-{aarch64,arm,i686,x86_64}.zip` kustom untuk `com.cuya.terminal` belum tersedia (`termux-bootstrap-zip.S` `.incbin` wajib zip nyata) |

**Ringkasan Eksekusi**: `BUILD SUCCESSFUL in 1m 5s` (`31 actionable tasks: 31 executed`, `STAGING_GRADLE_EXIT=0`).

---

## 2. Audit Kompatibilitas Build

| Komponen | Staging Fork (Upstream) | Workspace `/app` | Status |
|---|---|---|---|
| Gradle | `9.3.1` (dijalankan via wrapper workspace) / `9.2.1` (wrapper upstream) | `9.3.1` | Kompatibel di 3 modul library |
| AGP | `8.13.2` | `9.1.1` | **Tidak di-downgrade** di workspace |
| JDK | OpenJDK `21.0.13.1` LTS | OpenJDK `21.0.13.1` LTS | Warning `source/target 8` obsolete (non-fatal) |
| NDK | `29.0.14206865` | Tidak dipakai langsung | Berfungsi penuh untuk `libtermux.so` & `liblocal-socket.so` |
| `compileSdk` | `36` | `37` | Kedua platform tersedia di `/opt/android/sdk/platforms/` |
| `targetSdk` | `28` | `37` | Wajib `28` untuk native fork APK |
| `namespace` / `applicationId` | `com.termux` / `com.cuya.terminal` | `com.example` / `com.aistudio.cuyaterminal.kxmpvz` | Terpisah bersih & teruji di kompilasi `:termux-shared` |

---

## 3. Catatan Penting Gradle 10 Readiness
Log build staging menampilkan peringatan `Deprecated Gradle features were used in this build, making it incompatible with Gradle 10` (berasal dari DSL Groovy upstream AGP `8.13.2`). Ini tidak menghambat kompilasi saat ini, namun harus diperhatikan saat migrasi ke AGP 9.x nanti.
