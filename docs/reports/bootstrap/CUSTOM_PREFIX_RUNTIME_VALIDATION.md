# CUSTOM PREFIX RUNTIME VALIDATION

**Target `applicationId`**: `com.cuya.terminal`  
**Target Prefix**: `/data/data/com.cuya.terminal/files/usr`  
**Staging Fork**: `/tmp/cuya-termux-fork-staging` (dari pinned SHA `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)

---

## 1. Status Validasi Prefix Per Lapisan

| Lapisan | Status | Bukti Nyata |
|---|---|---|
| **Konstanta Kotlin (`CuyaPrefixConfig`)** | **PASS (JVM)** | Tervalidasi via `CuyaPrefixAndDistributionTest` (`com.cuya.terminal`, `56/128` byte shebang, deteksi mismatch/trailing slash/SAF URI) |
| **Kebijakan Bootstrap (`CustomBootstrapPolicy`)** | **PASS (JVM)** | Menolak SHA-256 resmi `com.termux` dan `SYMLINKS.txt` ber-prefix lama |
| **Konstanta Java Staging (`TermuxConstants.java`)** | **PASS (Compile)** | `:termux-shared:compileDebugJavaWithJavac` **berhasil** dengan 9 patch bedah + `TERMUX_JAVA_NAMESPACE = "com.termux"` |
| **XML Resource Entities (`strings.xml`)** | **PASS (Compile)** | `TERMUX_PACKAGE_NAME`, `TERMUX_APP_NAME`, `TERMUX_PREFIX_DIR_PATH` diarahkan ke `com.cuya.terminal` |
| **Batas `TERMUX__ROOTFS_DIR___MAX_LEN`** | **PASS (Audit)** | `/data/data/com.cuya.terminal/files` = 34 byte (jauh di bawah batas `termux-packages` 86 byte) |
| **Batas Shebang Linux (`BINPRM_BUF_SIZE`)** | **PASS (Audit)** | `#!/data/data/com.cuya.terminal/files/usr/bin/env python3` = 56 byte (`SAFE`, margin 72 byte dari 128) |
| **Ekstraksi Bootstrap di Android** | **NOT_RUN** | Menunggu bootstrap kustom & APK staging fork |
| **Runtime `$PREFIX` / `$HOME` / `PATH`** | **NOT_RUN** | Menunggu pengujian pada emulator/perangkat fisik |
| **Executable Lookup & `execve()` W^X** | **NOT_RUN** | Menunggu pengujian pada perangkat Android 10–16 dengan `targetSdk 28` |

---

## 2. Catatan Penting Isolasi Namespace vs `applicationId`

Staging fork mempertahankan `namespace "com.termux"` dan me-rebind 7 konstanta nama kelas (`BUILD_CONFIG_CLASS_NAME`, `TERMUX_ACTIVITY_NAME`, `TERMUX_SERVICE_NAME`, `RUN_COMMAND_SERVICE_NAME`, dll.) ke `TERMUX_JAVA_NAMESPACE = "com.termux"`. Hal ini memastikan:
- Sandbox Android dan `$PREFIX` memakai `com.cuya.terminal`.
- Simbol JNI (`Java_com_termux_*`) dan `FindClass("com/termux/shared/jni/models/JniResult")` tetap 100% cocok tanpa merusak kelas Java upstream.

---

## 3. Catatan Sisa Referensi Literal

35 kemunculan literal `/data/data/com.termux` yang tersisa di staging fork (`TermuxConstants.java`) adalah komentar Javadoc contoh; wajib ditinjau ulang sebelum rilis produksi agar tidak membingungkan developer lain.
