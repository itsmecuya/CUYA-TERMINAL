# DEBUG APK ARTIFACT GUIDE

## 1. Daftar Artifact yang Dihasilkan Workflow

| Nama Artifact | Retention | Isi |
|---|---|---|
| `cuya-bootstrap-<arch>` (4 artifact) | `7 hari` | `bootstrap-<arch>.zip`, `SHA256SUMS-<arch>`, `bootstrap-build-<arch>.log` |
| `cuya-validated-bootstraps` | `7 hari` | Keempat ZIP tervalidasi, `SHA256SUMS`, `bootstrap-manifest.txt`, `bootstrap-validation-report.txt` |
| `cuya-staging-debug-apk-and-reports` | `14 hari` | Debug APK staging (`*.apk`), `bootstrap-manifest.txt`, `SHA256SUMS`, `bootstrap-validation-report.txt`, `native-elf-audit.log`, `gradle-debug-build.log`, `apk-audit-report.txt` |

## 2. Status Saat Ini
Seluruh artifact di atas **belum dihasilkan** karena workflow belum pernah dijalankan di GitHub Actions.

## 3. Audit Otomatis Debug APK
Setiap APK debug yang dihasilkan diperiksa otomatis oleh workflow sebelum diunggah:
- `applicationId` harus persis `com.cuya.terminal` (`apkanalyzer manifest application-id`).
- Tidak ada file `.jks`, `.keystore`, `.p12`, `.pem`, atau `.key` terbungkus di dalam APK.
- Ketiga library native wajib tersedia (`libtermux.so`, `liblocal-socket.so`, `libtermux-bootstrap.so`).
- SHA-256 dan ukuran APK dicatat di `apk-audit-report.txt`.

> **Peringatan**: Debug APK hanya untuk **pengujian internal** di perangkat pribadi menggunakan `ANDROID_DEVICE_TEST_CHECKLIST.md`. Keberhasilan build APK **bukan** bukti runtime PTY atau `pkg`/`apt` telah terverifikasi.
