# ANDROID DEVICE TEST CHECKLIST (ANDROID 10–16)

**Status Pengujian Perangkat Fisik**: **`NOT RUN`** (tidak ada emulator/ADB/perangkat fisik di container).

- [ ] **Instalasi APK**: Install debug staging `com.cuya.terminal` berdampingan dengan Termux resmi (`com.termux`) tanpa konflik.
- [ ] **First Launch & Bootstrap Extraction**: Ekstraksi bootstrap kustom selesai tanpa error, checksum cocok.
- [ ] **Prefix Initialization**: `echo $PREFIX` → `/data/data/com.cuya.terminal/files/usr`, `echo $HOME` → `/data/data/com.cuya.terminal/files/home`.
- [ ] **Shell Execution & PTY Creation**: `tty` mengembalikan `/dev/pts/*` (bukan fallback `/system/bin/sh`).
- [ ] **TerminalSession & TerminalView Rendering**: ANSI 256-color/truecolor, Unicode/emoji, cursor, scroll, dan resize (`tput cols`/`lines`).
- [ ] **Keyboard & IME**: Input soft keyboard, hardware keyboard, dan extra keys (`ESC`, `CTRL`, `ALT`, `TAB`, panah).
- [ ] **`pkg update` & Instalasi Paket**: Uji terhadap repositori APT HTTPS+GPG kustom (tanpa `[trusted=yes]`).
- [ ] **Ekosistem Runtime**: `node`/`npm`, `python`/`pip`, `git`, `ssh`, `ffmpeg`, `tmux`.
- [ ] **Multi-Session & Background Service**: Jalankan beberapa sesi paralel, pindah aplikasi, layar mati.
- [ ] **W^X & 16 KB Page-Size Compatibility**: Eksekusi biner di `$PREFIX/bin` pada Android 10–16 (`targetSdk 28`) & perangkat 16 KB page size (`arm64-v8a`).
- [ ] **Process Restrictions & OEM Battery Optimization**: Dokumentasikan perilaku Phantom Process Killer (Android 12+) dan pembatasan OEM (Xiaomi, Samsung, OPPO, vivo) tanpa klaim proses berjalan tanpa batas.
