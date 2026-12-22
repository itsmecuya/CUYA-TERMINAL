# NEXT REQUIRED OWNER ACTIONS

Jalankan **satu alur perintah** berikut pada mesin Linux/CI yang memiliki **Docker**, **JDK 21**, **Android SDK `android-36`**, dan **NDK `29.0.14206865`** (tidak mengubah `/app` atau GitHub):

```bash
# 1) Clone pinned repositories (bila belum tersedia)
git clone https://github.com/termux/termux-app.git /tmp/termux-app-upstream
git -C /tmp/termux-app-upstream checkout e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d
git clone https://github.com/termux/termux-packages.git ~/termux-packages
git -C ~/termux-packages checkout 586fee136a51a87e0fdd434924c594848635b35b

# 2) Jalankan seluruh pipeline 11 tahap (build 4 bootstrap -> validasi -> manifest -> libtermux-bootstrap.so -> :app:assembleDebug)
ANDROID_NDK_HOME="$ANDROID_SDK_ROOT/ndk/29.0.14206865" \
  ./scripts/run_cuya_native_pipeline.sh \
  --packages-dir ~/termux-packages \
  --upstream-dir /tmp/termux-app-upstream
```

## Setelah Pipeline Selesai
1. **Audit Debug APK**: Periksa output APK dengan `apkanalyzer` dan `unzip -l` (pastikan `applicationId = com.cuya.terminal`, 3 `.so` di 4 ABI, bootstrap valid, tanpa key release).
2. **Distribusi APT (Terpisah)**: Buat kunci GPG produksi di vault aman, jalankan `scripts/init_custom_apt_repo.sh`, impor `.deb`, validasi lewat `scripts/validate_apt_repo.sh`, lalu unggah ke hosting HTTPS.
3. **Uji Perangkat Fisik**: Jalankan seluruh item pada `ANDROID_DEVICE_TEST_CHECKLIST.md` (Android 10–16, `arm64-v8a`, 16 KB page size, W^X, PTY, `pkg`/`apt`).
