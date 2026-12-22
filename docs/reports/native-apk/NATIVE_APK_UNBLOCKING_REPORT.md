# NATIVE APK UNBLOCKING REPORT

**Staging Fork**: `/tmp/cuya-termux-fork-staging` (SHA `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`)  
**Workspace Utama (`/app`)**: **Tidak diubah** (tetap utuh & sehat)  
**Status `:app:assembleDebug` Staging Fork**: **BLOCKED pada 4 arsip `bootstrap-*.zip` kustom**

---

## 1. Audit Kebutuhan `libtermux-bootstrap.so` (Sumber Upstream)

Hasil inspeksi langsung pada staging fork:
- `app/src/main/java/com/termux/app/TermuxInstaller.java:381–384`:
  ```java
  public static byte[] loadZipBytes() {
      System.loadLibrary("termux-bootstrap");
      return getZip();
  }
  public static native byte[] getZip();
  ```
- `app/src/main/cpp/Android.mk`: membangun **`libtermux-bootstrap.so`** dari `termux-bootstrap-zip.S` dan `termux-bootstrap.c`.
- `app/src/main/cpp/termux-bootstrap-zip.S`: menyematkan secara statis lewat `.incbin`:
  - `bootstrap-i686.zip`
  - `bootstrap-x86_64.zip`
  - `bootstrap-aarch64.zip`
  - `bootstrap-arm.zip`

**Kesimpulan**: Upstream **wajib** memiliki keempat arsip `bootstrap-*.zip` nyata untuk mengompilasi `libtermux-bootstrap.so` dan menyelesaikan `:app:assembleDebug`. **Tidak boleh** membuat stub atau arsip palsu.

---

## 2. Daftar Komponen yang Sudah Ter-unblock vs Masih Terblokir

| Komponen | Status | Bukti |
|---|---|---|
| NDK `29.0.14206865` | **PASS** | Terpasang & terverifikasi (`scripts/check_native_env.sh` 0 fail) |
| `libtermux.so` (4 ABI) | **PASS** | Dikompilasi nyata, 5/5 JNI, 16 KB aligned (64-bit) |
| `liblocal-socket.so` (4 ABI) | **PASS** | Dikompilasi nyata, 9/9 JNI, 16 KB aligned (64-bit) |
| `:terminal-emulator:testDebugUnitTest` | **PASS** | **147/147 tes lulus** (18 kelas uji upstream) |
| `:terminal-view:compileDebugJavaWithJavac` | **PASS** | Terkompilasi bersih (3 warning non-fatal) |
| `:termux-shared:compileDebugJavaWithJavac` | **PASS** | Terkompilasi bersih dengan patch `com.cuya.terminal` |
| Bootstrap kustom `com.cuya.terminal` (4 ABI) | **BLOCKED** | Menunggu build CI Docker `termux-packages` |
| `libtermux-bootstrap.so` | **BLOCKED** | Bergantung pada 4 arsip bootstrap kustom |
| `:app:assembleDebug` (internal test, no release signing) | **BLOCKED** | Bergantung pada `libtermux-bootstrap.so` |
| Runtime PTY / Shell / `pkg`/`apt` / Device Test | **NOT_RUN** | Bergantung pada APK staging & perangkat fisik Android 10–16 |

---

## 3. Jalur Unblock Eksak Setelah Bootstrap Tersedia
1. Verifikasi 4 arsip melalui `./scripts/verify_custom_bootstrap.sh <bootstrap_dir>`.
2. Jalankan `CUYA_BOOTSTRAP_DIR=<bootstrap_dir> ./scripts/build_staging_native_libs.sh` untuk mengompilasi & memverifikasi `libtermux-bootstrap.so`.
3. Jalankan `CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1 ./gradlew -p /tmp/cuya-termux-fork-staging :app:assembleDebug` (hanya debug internal, tanpa release signing).
4. Periksa isi APK (`unzip -l`) untuk memastikan `lib/{arm64-v8a,armeabi-v7a,x86_64,x86}/{libtermux.so,liblocal-socket.so,libtermux-bootstrap.so}` dan alignment 16 KB.
