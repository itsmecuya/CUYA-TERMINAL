# DISTRIBUTION ARCHITECTURE — CUYA TERMINAL MOD

**Status**: Arsitektur terdokumentasi & kontrak Kotlin siap (`DistributionProfile`, `DistributionReadiness`).  
**Catatan Kepatuhan Workspace**: Sesuai batas konfigurasi proyek saat ini, **`productFlavors` TIDAK ditambahkan ke `app/build.gradle.kts`** pada workspace AI Studio. Konfigurasi flavor di bawah ini adalah blueprint untuk repository fork lokal.

---

## 1. Dua Profil Distribusi

| Aspek | Profil A — `native` (Native Direct) | Profil B — `companion` (Play-Compatible) |
|---|---|---|
| **Tujuan** | Fork Termux penuh dengan embedded PTY, `libtermux.so`, bootstrap & paket | Antarmuka manajemen CUYA yang aman kebijakan Google Play |
| **Kanal Distribusi** | GitHub Releases, F-Droid, Direct Sideload | Google Play Store, Direct Sideload |
| **`targetSdk` Rekomendasi** | **`28`** (Android 9.0) | **`37`** (atau batas terbaru Play) |
| **SELinux W^X `execve()`** | **Diizinkan** dari `app_data_file` pada Android 10+ | **Diblokir** oleh OS untuk biner di app data dir |
| **Engine Runtime** | `NATIVE_TERMUX_FORK` (setelah `.so` ter-link) | `EXTERNAL_TERMUX_IPC` (`RUN_COMMAND`) + fallback shell terbatas |
| **`applicationId` Rekomendasi** | `com.cuya.terminal` *(Strategy 2)* atau `com.termux` *(bring-up)* | `com.cuya.companion` (atau `com.aistudio.cuyaterminal.kxmpvz` saat dev) |
| **Kebergantungan Termux Eksternal** | Tidak perlu (mandiri) | Wajib terpasang untuk `pkg`/`apt` & runtime Linux penuh |
| **Boleh Mengklaim Embedded Native PTY?** | **Hanya** jika `libtermux.so`, `liblocal-socket.so`, dan `libtermux-bootstrap.so` sudah ter-link dan `targetSdk <= 28` | **Tidak pernah** (`canClaimEmbeddedNative = false`) |

---

## 2. Alasan Pemisahan Distribusi (Kepatuhan Google Play)

Google Play menerapkan dua aturan yang berbenturan langsung dengan fork Termux native:
1. **Target API Level Minimum**: Google Play mewajibkan aplikasi baru/update menargetkan API level modern (jauh di atas API 28), sehingga SELinux `app_data_file` memblokir `execve()` biner yang diunduh/diekstrak di `$PREFIX`.
2. **Kebijakan Dynamic Code Loading (DCL)**: Mengunduh dan mengeksekusi biner native/kode eksekusi baru di luar APK (seperti mekanisme `apt`/`pkg install`) bertentangan dengan kebijakan sistem integritas Google Play.

Karena itu, **satu APK tunggal tidak dapat sekaligus**:
- lulus distribusi Google Play, **dan**
- menjalankan `pkg`/`apt` penuh dengan embedded Termux bootstrap tanpa batas W^X.

Pemisahan menjadi profil **`native`** dan **`companion`** menjaga transparansi penuh kepada pengguna tanpa fitur palsu.

---

## 3. Evaluasi Product Flavors (Blueprint Fork Lokal)

Pada repository fork lokal (di luar batas template AI Studio yang melarang perubahan `productFlavors` di `app/build.gradle.kts`), arsitektur flavor berikut direkomendasikan:

```kotlin
// CONTOH BLUEPRINT UNTUK REPOSITORY FORK LOKAL (BUKAN untuk workspace template ini)
flavorDimensions += "distribution"
productFlavors {
    create("native") {
        dimension = "distribution"
        applicationId = "com.cuya.terminal"
        targetSdk = 28
        buildConfigField("String", "CUYA_DISTRIBUTION_PROFILE", "\"native\"")
        buildConfigField("boolean", "CUYA_CLAIMS_EMBEDDED_NATIVE", "true")
    }
    create("companion") {
        dimension = "distribution"
        applicationId = "com.cuya.companion"
        targetSdk = 37
        buildConfigField("String", "CUYA_DISTRIBUTION_PROFILE", "\"companion\"")
        buildConfigField("boolean", "CUYA_CLAIMS_EMBEDDED_NATIVE", "false")
    }
}
```

### Status di Workspace Saat Ini
- `app/build.gradle.kts` **tidak** dimodifikasi dengan `productFlavors`.
- Perilaku profil distribusi direpresentasikan melalui kontrak pure-Kotlin:
  - `DistributionProfile.NATIVE_DIRECT`
  - `DistributionProfile.COMPANION_PLAY`
  - `CuyaPrefixConfig.evaluateReadiness(profile, prefixSpec, appTargetSdk, embeddedNativeLinked)`
- Evaluasi jujur: selama `embeddedNativeLinked == false`, bahkan `NATIVE_DIRECT` pun mengembalikan **`canClaimEmbeddedNative = false`** beserta daftar alasan teknisnya.

---

## 4. Pemisahan Tanggung Jawab Arsitektur

| Lapisan | Digunakan di `native` | Digunakan di `companion` |
|---|---|---|
| AMOLED Cyber Minimalism UI (7 layar) | Ya | Ya |
| Room DB, DataStore, EnvRedactor | Ya | Ya |
| Project Manager & 10-step `ProjectLaunchPipeline` | Ya | Ya |
| Visual File Explorer + `StorageBoundary` + SAF | Ya | Ya |
| `ProcessSupervisor`, Foreground Service, Boot Receiver | Ya | Ya |
| `PendingIpcRegistry` + `TermuxCommandResultReceiver` | Opsional (untuk integrasi eksternal) | **Utama** (`RUN_COMMAND` IPC) |
| `:terminal-emulator` (`libtermux.so`), `:terminal-view` | **Ya** | Tidak (tanpa JNI Termux palsu) |
| `:termux-shared` (`liblocal-socket.so`) & `libtermux-bootstrap.so` | **Ya** | Tidak |
| `pkg`/`apt` via bootstrap lokal | **Ya** (custom APT repo untuk Strategy 2) | Tidak (didelegasikan ke Termux eksternal) |

---

## 5. Rekomendasi Strategi Distribusi

- **Jangka Pendek (Saat Ini)**: Pertahankan build workspace pada mode jujur (companion/fallback shell + IPC hardening), tanpa mengklaim embedded native PTY.
- **Jangka Menengah (Fork Lokal)**:
  1. Rilis **`CUYA Native Direct`** (`targetSdk 28`, `com.cuya.terminal`) via **GitHub Releases** dan siapkan metadata reproducible build untuk **F-Droid**.
  2. Opsional rilis **`CUYA Companion`** (`targetSdk 37`) di **Google Play** bagi pengguna yang sudah memakai Termux resmi dan ingin dashboard/Project Manager modern tanpa melanggar kebijakan Play.
