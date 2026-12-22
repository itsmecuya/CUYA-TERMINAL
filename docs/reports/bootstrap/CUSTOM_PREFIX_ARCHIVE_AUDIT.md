# CUSTOM PREFIX ARCHIVE AUDIT

**Target Rootfs**: `/data/data/com.cuya.terminal/files` (34 byte / batas `86` byte)  
**Target Prefix**: `/data/data/com.cuya.terminal/files/usr` (38 byte / batas `90` byte)  
**Status Audit Arsip Aktual**: **NOT_RUN** (keempat arsip `bootstrap-*.zip` kustom belum tersedia karena Docker/Podman tidak terpasang di container).

---

## Pemeriksaan yang Sudah Siap Dijalankan Otomatis (`scripts/verify_custom_bootstrap.sh`)
- `SYMLINKS.txt` wajib ada dan bebas `/data/data/com.termux/files/usr`.
- `etc/apt/sources.list` wajib `https://` + `signed-by=`, menolak `http://`, `[trusted=yes]`, `packages.termux.dev`, dan placeholder `<...>`.
- `var/lib/dpkg/status` wajib ada dan tidak kosong.
- Shebang `bin/` wajib `< 128` byte dan bebas prefix lama.
- ELF machine (`AArch64`, `ARM`, `Intel 80386`, `Advanced Micro Devices X86-64`), `PT_INTERP` (`/system/bin/linker64` / `/system/bin/linker`), dan `RUNPATH`/`RPATH` bebas `/data/data/com.termux/files/usr` maupun `/home/builder`.
- `SHA256SUMS` wajib lulus verifikasi dan mencantumkan setiap ABI target.

**Status Java/JNI Namespace**: `namespace "com.termux"` dan 7 konstanta kelas Java tetap dipertahankan di staging fork (`TERMUX_JAVA_NAMESPACE`), tanpa *global replacement*.
