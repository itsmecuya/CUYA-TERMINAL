# NEXT OWNER ACTIONS — MANUAL EXPORT & GITHUB PUSH

Semua file workflow dan skrip telah siap di workspace Google AI Studio. **Agent tidak menjalankan perintah GitHub apa pun.**

## 1. Ekspor & Push Manual ke GitHub (PowerShell — Jalankan Sendiri)
Setelah mengunduh/mengekstrak ZIP proyek dari Google AI Studio ke folder lokal (mis. `C:\dev\cuya-terminal-mod`):

```powershell
# 1) Masuk ke folder proyek
cd C:\dev\cuya-terminal-mod

# 2) Pastikan status git aman & tidak ada file rahasia / keystore produksi ikut ter-stage
git status
# Bila belum init:
# git init
# git remote add origin https://github.com/<USERNAME>/<REPO>.git

# 3) Buat branch pengembangan khusus CI (bukan langsung ke release/main jika Anda ingin uji aman)
git checkout -b ci/native-build

# 4) Stage file proyek (pastikan .github/workflows/ ikut terbawa)
git add .github/workflows/cuya-native-build.yml .github/workflows/cuya-release.yml scripts/ staging/ *.md
git add -A

# 5) Review daftar file sebelum commit (pastikan TIDAK ada *.jks, *.key, *.priv, atau .env rahasia)
git diff --cached --name-only

# 6) Commit & push manual ke branch ci/native-build (otomatis memicu workflow build-only, TANPA release)
git commit -m "ci: add CUYA GitHub Actions native bootstrap and debug APK pipeline"
git push -u origin ci/native-build
```

> **Opsional (Sebelum Push)**: Bila Anda ingin lint YAML penuh di lokal, jalankan `actionlint` terhadap `.github/workflows/cuya-native-build.yml` dan `.github/workflows/cuya-release.yml`.

## 2. Setelah Workflow Selesai di GitHub Actions
1. Periksa status keempat tahap (`preflight` → `build-bootstrap` 4 ABI → `validate-bootstrap` → `native-build-and-debug-apk`).
2. Jika runner GitHub-hosted kehabisan disk/waktu pada `build-bootstrap`, jalankan ulang workflow via **Run workflow** dengan `use_self_hosted = true` (lihat `SELF_HOSTED_RUNNER_FALLBACK.md`).
3. Unduh artifact **`cuya-staging-debug-apk-and-reports`**.
4. Uji debug APK di perangkat fisik Android 10–16 menggunakan `ANDROID_DEVICE_TEST_CHECKLIST.md`.
5. Siapkan domain HTTPS + kunci GPG produksi secara terpisah bila siap mengaktifkan repositori APT (`CUSTOM_APT_DEPLOYMENT_GUIDE.md`).
