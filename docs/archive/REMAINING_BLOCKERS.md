# REMAINING_BLOCKERS.md — Exact Remaining Blockers

| ID | Blocker | Penyebab Terkonfirmasi | Siapa yang Dapat Menyelesaikan |
|---|---|---|---|
| **B1** | `libtermux.so`, `liblocal-socket.so`, & `libtermux-bootstrap.so` belum dikompilasi | Container ini **tidak memiliki Android NDK `29.0.14206865`, `ndk-build`, maupun `clang`** | Mesin build lokal dengan NDK `29.0.14206865` |
| **B2** | Bootstrap `apt-android-7` belum dibundel/diekstrak | Memerlukan task Gradle `downloadBootstraps` + `ndkBuild` (`libtermux-bootstrap.so`) | Mesin build lokal |
| **B3** | `applicationId` mismatch (`com.aistudio.cuyaterminal.kxmpvz` vs `com.termux`) | Bootstrap resmi meng-hardcode `/data/data/com.termux/files/usr` (`TermuxConstants.java:294-300`) | Keputusan cabang fork (`applicationId = "com.termux"`) |
| **B4** | `targetSdk = 37` vs SELinux W^X (`targetSdk = 28` upstream) | Google Play mewajibkan API tinggi, sedangkan Android 10+ memblokir `execve()` di app data dir untuk API >= 29 | Keputusan distribusi (F-Droid/GitHub/APK langsung vs Google Play) |
| **B5** | AGP `9.1.1` (workspace) vs AGP `8.13.2` (upstream) | Perbedaan major build system, Java 11 vs Java 8 + desugaring | Penyelarasan Gradle di cabang fork lokal |
| **B6** | Tidak ada emulator/ADB maupun perangkat fisik | Pengujian `TerminalView`, PTY `/dev/pts/N`, `pkg`/`apt`, `Termux:API`, `Termux:Boot`, dan reboot tidak dapat dijalankan di container | Pengujian perangkat Android fisik |
