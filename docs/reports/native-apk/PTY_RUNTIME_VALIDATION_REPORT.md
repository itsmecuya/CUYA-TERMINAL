# PTY RUNTIME VALIDATION REPORT

**Status Runtime PTY di Android**: **NOT_RUN (Tidak ada emulator/perangkat Android & belum ada bootstrap kustom `com.cuya.terminal`)**  
**Kebijakan**: Tidak menggunakan fallback `/system/bin/sh` untuk menyamarkan kegagalan runtime native Termux, dan tidak mengklaim tes unit JVM sebagai bukti PTY Android bekerja.

---

## 1. Matriks 12 Item Validasi Runtime Native

| # | Skenario | Status | Keterangan Jujur |
|---|---|---|---|
| 1 | Native library loading (`System.loadLibrary`) | **NOT_RUN** | `.so` terkompilasi & teraudit (`llvm-readelf`/`llvm-nm`), namun belum dimuat oleh ART di Android |
| 2 | JNI initialization | **NOT_RUN** | 14 simbol JNI cocok secara statis (`5` + `9`), belum dipanggil runtime |
| 3 | Bootstrap extraction (`TermuxInstaller`) | **BLOCKED** | Menunggu 4 arsip `bootstrap-*.zip` kustom `com.cuya.terminal` |
| 4 | Prefix initialization (`$PREFIX`, `$HOME`) | **BLOCKED** | Menunggu ekstraksi bootstrap kustom |
| 5 | `TerminalSession` creation | **NOT_RUN** | Java class terkompilasi; pembuatan sesi Android nyata belum diuji |
| 6 | PTY allocation (`grantpt`/`unlockpt`/`ptsname_r`) | **NOT_RUN** | Simbol Bionic terverifikasi di `libtermux.so`, namun alokasi `/dev/pts/*` hanya dapat diuji di kernel Android |
| 7 | `TerminalView` initialization | **PASS (Compile Only)** / **NOT_RUN (Android View)** | `:terminal-view:compileDebugJavaWithJavac` lulus; render view Android belum diuji |
| 8 | Shell execution dari `$PREFIX/bin` | **BLOCKED** | Menunggu bootstrap kustom & uji W^X pada perangkat Android 10–16 |
| 9 | Keyboard input (`KeyHandler`) | **PASS (JVM Logic)** / **NOT_RUN (Android IME)** | `KeyHandlerTest` lulus di JVM; soft keyboard & extra keys Android belum diuji |
| 10 | Terminal resize | **PASS (JVM Buffer)** / **NOT_RUN (SIGWINCH/PTY)** | `ResizeTest` lulus di JVM; `setPtyWindowSize` ioctl belum diuji |
| 11 | ANSI rendering (CSI/OSC/DCS/Unicode/WcWidth) | **PASS (JVM Emulator)** / **NOT_RUN (Canvas)** | **147/147** tes JVM `:terminal-emulator` lulus (18 kelas uji) |
| 12 | Process termination (`waitFor`/`close`) | **NOT_RUN** | Membutuhkan PTY & subprocess nyata di Android |

---

## 2. Mengapa Tidak Dijalankan di Container Ini
Container cloud adalah Linux `x86_64` dengan glibc dan tanpa Android Emulator / ADB. Biner `libtermux.so` yang dikompilasi adalah biner **Android Bionic** (`NEEDED: libc.so, libm.so, libdl.so`), sehingga memang tidak boleh disimulasikan memakai glibc host atau `/system/bin/sh`.
