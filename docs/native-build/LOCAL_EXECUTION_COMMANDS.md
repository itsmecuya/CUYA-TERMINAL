# LOCAL EXECUTION COMMANDS — CUYA TERMINAL MOD

Kumpulan perintah siap jalan untuk pemilik proyek pada mesin Linux / CI yang memiliki **Docker**, **JDK 21**, **Android SDK `android-36`**, dan **NDK `29.0.14206865`**.

---

## 1. Clone `termux-packages` (Pin Revisi Ter-audit)
```bash
git clone https://github.com/termux/termux-packages.git ~/termux-packages
git -C ~/termux-packages checkout 586fee136a51a87e0fdd434924c594848635b35b
```

## 2. Bangun Custom Bootstrap 4 ABI via Docker
```bash
./staging/docker/run-custom-bootstrap.sh ~/termux-packages "aarch64 arm i686 x86_64"
```
> Alternatif CI: salin secara manual `staging/ci/build-custom-bootstrap.yml.template` ke `.github/workflows/build-custom-bootstrap.yml` pada repository fork/CI pribadi Anda.

## 3. Verifikasi Keamanan & Prefix Bootstrap
```bash
ANDROID_NDK_HOME=$ANDROID_SDK_ROOT/ndk/29.0.14206865 \
  ./scripts/verify_custom_bootstrap.sh ~/termux-packages
```

## 4. Inisialisasi & Validasi Repositori APT Kustom (HTTPS + GPG)
```bash
./scripts/init_custom_apt_repo.sh ~/cuya-apt-repo apt.yourdomain.com
# Isi fingerprint GPG nyata di ~/cuya-apt-repo/conf/distributions, lalu:
reprepro -b ~/cuya-apt-repo includedeb stable ~/termux-packages/output/*.deb
CUYA_APT_KEYRING=/path/to/cuya-archive-keyring.gpg \
  ./scripts/validate_apt_repo.sh ~/cuya-apt-repo
```

## 5. Kompilasi Native Libraries (Termasuk `libtermux-bootstrap.so`)
```bash
ANDROID_NDK_HOME=$ANDROID_SDK_ROOT/ndk/29.0.14206865 \
  CUYA_BOOTSTRAP_DIR=~/termux-packages \
  ./scripts/build_staging_native_libs.sh
```

## 6. Kompilasi APK Staging Fork (Debug Internal, Tanpa Release Signing)
```bash
cp ~/termux-packages/bootstrap-{aarch64,arm,i686,x86_64}.zip /tmp/cuya-termux-fork-staging/app/src/main/cpp/
CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1 \
  ANDROID_NDK_HOME=$ANDROID_SDK_ROOT/ndk/29.0.14206865 \
  ./gradlew -p /tmp/cuya-termux-fork-staging :app:assembleDebug
```

## 7. Uji Validator Otomatis & Audit Environment
```bash
./scripts/check_native_env.sh
./scripts/test_bootstrap_validator.sh
```
