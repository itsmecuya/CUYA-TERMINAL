# NATIVE APK BUILD VALIDATION

**Staging Fork**: `/tmp/cuya-termux-fork-staging` (`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`, `applicationId = "com.cuya.terminal"`)  
**Status `:app:assembleDebug` Staging**: **BLOCKED** (menunggu 4 arsip `bootstrap-{aarch64,arm,i686,x86_64}.zip` kustom untuk `libtermux-bootstrap.so` / `.incbin`)  
**Status Signing Release**: **NOT STARTED** (hanya fokus debug staging internal)

| Komponen | Status | Detail Terverifikasi |
|---|---|---|
| `libtermux.so` (4 ABI) | **PASS (Compile + ELF)** | NDK `29.0.14206865`, 5/5 JNI, `PT_LOAD 0x4000` (64-bit) |
| `liblocal-socket.so` (4 ABI) | **PASS (Compile + ELF)** | NDK `29.0.14206865`, 9/9 JNI, `PT_LOAD 0x4000` (64-bit) |
| `libtermux-bootstrap.so` | **BLOCKED** | Wajib 4 `bootstrap-*.zip` nyata (`TermuxInstaller.java:381–384` + `termux-bootstrap-zip.S`) |
| `:terminal-emulator:testDebugUnitTest` | **PASS** | `147/147` tes lulus (18 kelas uji) |
| `:terminal-view:compileDebugJavaWithJavac` | **PASS** | Terkompilasi bersih |
| `:termux-shared:compileDebugJavaWithJavac` | **PASS** | Terkompilasi bersih dengan patch `com.cuya.terminal` |
| `:app:assembleDebug` (staging) | **BLOCKED** | Menunggu `libtermux-bootstrap.so` |
| Audit APK (`apkanalyzer` / `unzip`) | **NOT_RUN** | `apkanalyzer` tersedia di `/opt/android/sdk/cmdline-tools/latest/bin/apkanalyzer` untuk audit segera setelah APK terbentuk |
