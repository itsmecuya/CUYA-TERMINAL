# UPSTREAM_COMPATIBILITY.md — Termux Ecosystem & Data Migration

## 1. Status Kompatibilitas Identitas Aplikasi

| Aspek | Termux Resmi (`com.termux`) | CUYA Terminal Mod (Workspace Ini) | Dampak & Mitigasi |
|---|---|---|---|
| **Application ID** | `com.termux` | `com.aistudio.cuyaterminal.kxmpvz` | Android mengisolasi UID dan `/data/data/<pkg>/` berdasarkan `applicationId`. Fork ini **tidak bisa** langsung membaca private storage Termux asli tanpa migrasi atau `RUN_COMMAND` intent. |
| **Signing Certificate** | F-Droid / Termux release key | Debug keystore AI Studio | Add-on resmi (`Termux:API`, `Termux:Boot`, `Termux:Styling`) memverifikasi **sharedUserId / signature**. Untuk kompatibilitas penuh, seluruh suite harus di-sign dengan key yang sama. |
| **Bootstrap Prefix** | `/data/data/com.termux/files/usr` | Deteksi dinamis: `TERMUX_PREFIX` -> `filesDir/usr` -> `/system/bin` | Tidak mengasumsikan `/data/data/com.termux` selalu writable. |
| **Home Directory** | `/data/data/com.termux/files/home` | Deteksi dinamis: `TERMUX_HOME` -> `filesDir/home` | Semua direktori dibuat aman di app-private storage bila berjalan standalone. |
| **Package Manager** | `pkg` / `apt` / `dpkg` | Tidak diganti; diekspos melalui panduan & command runner | Tetap mempertahankan kompatibilitas penuh saat dijalankan di dalam fork Termux. |

## 2. Rencana Integrasi `termux/termux-app` (Full Fork)

Saat menggabungkan kode ini ke repositori `termux/termux-app`:
1. Pertahankan `applicationId = "com.termux"` **hanya** jika Anda merilis build mandiri yang ditandatangani key Anda sendiri dan memahami pengguna tidak dapat menimpanya langsung di atas instalasi F-Droid (harus backup/restore).
2. Jika ingin tetap berdampingan dengan Termux resmi di satu perangkat, pertahankan `applicationId` terpisah dan gunakan intent resmi `com.termux.RUN_COMMAND` dengan izin `com.termux.permission.RUN_COMMAND`.
3. Hubungkan `TermuxEngineAdapter` ke:
   - `com.termux.app.TermuxService` (pengelola session & wake lock asli)
   - `com.termux.view.TerminalView` (emulator tampilan ANSI/VT100 asli)
   - `com.termux.terminal.TerminalSession` (PTY bridge asli)
   - `com.termux.app.api.TermuxAPI` / plugin intents (tetap utuh tanpa modifikasi)

## 3. Strategi Migrasi Data Aman

> **ATURAN WAJIB**: Jangan pernah menghapus instalasi Termux lama sebelum backup terverifikasi!

1. **Backup** (dari Termux lama):
   ```sh
   termux-setup-storage
   tar -zcf /sdcard/Download/termux-backup-$(date +%Y%m%d).tar.gz -C /data/data/com.termux/files ./home ./usr
   ```
2. **Validasi Backup**:
   ```sh
   tar -tzf /sdcard/Download/termux-backup-YYYYMMDD.tar.gz | head -n 40
   sha256sum /sdcard/Download/termux-backup-YYYYMMDD.tar.gz
   ```
3. **Restore** (di fork dengan `applicationId` & prefix sesuai):
   Ekstrak ke `$HOME` dan `$PREFIX` dengan preservasi symlink dan executable bits (`tar -zxf ... --recursive-unlink --preserve-permissions`).
4. **Data Internal CUYA**:
   Daftar proyek, session config, custom commands, bookmark, dan log disimpan di database Room terpisah (`cuya_terminal.db`) sehingga tidak mengganggu struktur dotfiles (`.bashrc`, `.zshrc`, `.ssh`, `.config`) milik pengguna Termux.

## 4. Keamanan & Privasi Kredensial
- Environment variables rahasia (token bot, API key) **tidak boleh** ditampilkan di teks notifikasi Android, ringkasan log crash, atau activity feed.
- Eksekusi operasi destruktif (hapus file/folder, hapus proyek, force stop all, clear cache) selalu menampilkan dialog konfirmasi eksplisit.
- Akses penyimpanan eksternal menggunakan **Android Storage Access Framework (`OpenDocumentTree`)** tanpa meminta `MANAGE_EXTERNAL_STORAGE` atau broad media permissions.
