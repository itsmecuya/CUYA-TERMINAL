# GITHUB CI SECURITY AUDIT

| Kontrol Keamanan | Implementasi | Status |
|---|---|---|
| **Least-Privilege Token** | `permissions: contents: read` di level root pada kedua workflow (`cuya-native-build.yml` & `cuya-release.yml`) | **PASS** |
| **No Auto-Release** | Workflow build tidak memiliki izin `contents: write` atau langkah release; `cuya-release.yml` manual-only & terblokir approval gate | **PASS** |
| **No Production Secrets** | Nol referensi `secrets.*` pada kedua workflow | **PASS** |
| **No Keystore / Private Key in Artifacts** | Post-build APK audit menggagalkan pipeline jika ditemukan `.jks`/`.keystore`/`.p12`/`.pem`/`.key`; APT private key dipisahkan dari CI build | **PASS** |
| **Pinned Upstream Sources** | `termux-app` (`e61a5bec...`) dan `termux-packages` (`586fee13...`) dipin SHA penuh | **PASS** |
| **Supply Chain Minimal** | Hanya memakai action resmi `actions/checkout@v4`, `setup-java@v4`, `upload-artifact@v4`, `download-artifact@v4` + `sdkmanager` bawaan runner (tanpa action pihak ketiga untuk Android SDK) | **PASS** |
| **Concurrency Protection** | `cancel-in-progress: true` untuk build identik; `false` untuk placeholder release | **PASS** |
| **Workflow Validation** | Structural YAML check (tanpa tab, ekspresi `${{ }}` seimbang, izin least-privilege, nol secret) + **`14/14` blok `run:` lolos `bash -n`** | **PASS** *(catatan: `PyYAML`/`actionlint` tidak terpasang di container; disarankan jalankan `actionlint` opsional saat lokal)* |
| **APT Distribution Separation** | Repository APT HTTPS+GPG tidak menghalangi debug APK dan tidak membuat GPG key palsu | **PASS** |

> **Saran Tambahan untuk Pemilik Repo**: Setelah push ke GitHub, aktifkan *branch protection* pada branch utama dan atur *Action SHA pinning* (`uses: actions/checkout@<commit-sha>`) bila organisasi mensyaratkan kebijakan ketat.
