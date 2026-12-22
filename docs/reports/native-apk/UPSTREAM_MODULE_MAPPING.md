# UPSTREAM_MODULE_MAPPING.md — Architecture & Layer Mapping

## 1. Pemisahan Tiga Runtime Engine (Tegas & Tidak Boleh Dicampur)

| Mode Engine | `isEmbeddedNative` | `isNativeTermux` | `supportsTermuxPackages` | Peran & Batasan |
|---|---|---|---|---|
| `NATIVE_TERMUX_FORK` | `true` | `true` | `true` | **Target produksi utama** di atas fork `termux/termux-app` dengan `TerminalView`, `TerminalSession`, `JNI PTY`, bootstrap, dan `pkg`/`apt`. |
| `EXTERNAL_TERMUX_IPC` | `false` | `false` | `true` | **Opsional** via `com.termux.RUN_COMMAND` + `com.termux.permission.RUN_COMMAND` + `allow-external-apps=true`. **Bukan** embedded native runtime. |
| `ANDROID_POSIX_FALLBACK` | `false` | `false` | `false` | Shell Android `/system/bin/sh` (`ProcessBuilder`). Wajib berlabel **`FALLBACK SHELL • NO PTY`** dan menolak klaim palsu `pkg`/`apt`. |

## 2. Pemetaan File Workspace Ini -> Fork `termux/termux-app`

| File / Paket di Workspace Ini | Modul Tujuan di Fork | Status Saat Integrasi |
|---|---|---|
| `ui/theme/{Color,Type,Theme}.kt`, `res/font/*`, `res/drawable/*` | `:app` (`com.termux.cuya.ui.theme`) | Salin langsung (AMOLED Cyber Minimalism). |
| `ui/components/CuyaComponents.kt` | `:app` (`com.termux.cuya.ui.components`) | Salin langsung. |
| `data/db/*`, `data/prefs/*`, `data/repository/*` | `:app` (`com.termux.cuya.data`) | Salin langsung + tambahkan Room/KSP/DataStore di `:app/build.gradle`. |
| `core/ProjectDetector.kt`, `CommandPresets.kt`, `EnvRedactor.kt`, `FileOperations.kt`, `StorageBoundary.kt`, `ProjectLaunchPipeline.kt` | `:app` (`com.termux.cuya.core`) | Salin langsung; gunakan `TermuxConstants` dari `:termux-shared`. |
| `core/TermuxContracts.kt` | `:app` (`com.termux.cuya.core`) | Ganti string konstan dengan `TermuxConstants`, pertahankan `PendingIpcRegistry` & `RuntimeEngineMode`. |
| `core/TermuxBridge.kt` | `:app` (`com.termux.cuya.core.NativeTermuxBridge`) | Tambahkan implementasi yang mengikat `TermuxService`, `TerminalSession`, dan `ExecutionCommand`. |
| `ui/screens/TerminalScreen.kt` | `:app` (`com.termux.cuya.ui.screens`) | Bungkus `com.termux.view.TerminalView` via `AndroidView` di dalam chrome tab/extra-keys CUYA. |
| `supervisor/ProcessSupervisor.kt` | `:app` (`com.termux.cuya.supervisor`) | Koordinasikan session aktif dengan `TermuxService` & PTY session asli, bukan `ProcessBuilder`. |
| `supervisor/TermuxCommandResultReceiver.kt` | `:app` (`com.termux.cuya.supervisor`) | Pertahankan untuk mode `EXTERNAL_TERMUX_IPC` dengan verifikasi nonce anti-replay. |
