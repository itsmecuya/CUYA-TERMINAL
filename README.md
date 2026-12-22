<p align="center">
  <img src="docs/assets/branding/cuya-hero-banner.jpg" alt="CUYA Terminal Mod Banner" width="100%" />
</p>

<p align="center">
  <img src="docs/assets/branding/cuya-logo.jpg" alt="CUYA Terminal Mod Logo" width="112" />
</p>

<h1 align="center">CUYA TERMINAL MOD</h1>

<p align="center">
  <strong>AMOLED Cyber Minimalism terminal companion, project manager, multi-session supervisor, and upstream-aligned Termux native fork pipeline for Android.</strong>
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack_Compose-BOM_2026.06.01-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" />
  <img alt="Material 3" src="https://img.shields.io/badge/Material_3-AMOLED-BB86FC?style=flat-square" />
  <img alt="Gradle" src="https://img.shields.io/badge/Gradle-9.3.1-02303A?style=flat-square&logo=gradle&logoColor=white" />
  <img alt="NDK" src="https://img.shields.io/badge/Native_NDK-29.0.14206865-24292E?style=flat-square" />
  <img alt="Upstream Termux" src="https://img.shields.io/badge/Termux_Pin-e61a5bec-000000?style=flat-square" />
  <img alt="Native Fork Status" src="https://img.shields.io/badge/Native_Fork-CI--Ready_%2F_Staging-F59E0B?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/Upstream_License-GPLv3_%2B_Apache_2.0-blue?style=flat-square" />
</p>

<p align="center">
  <a href="#overview">Overview</a> •
  <a href="#feature-status">Feature Status</a> •
  <a href="#architecture">Architecture</a> •
  <a href="#tech-stack">Tech Stack</a> •
  <a href="#build--cicd">Build &amp; CI/CD</a> •
  <a href="#security">Security</a> •
  <a href="docs/README.md">Documentation</a> •
  <a href="#license--attribution">License</a>
</p>

---

## Overview

**CUYA TERMINAL MOD** is an Android developer workspace built around a strict **AMOLED Cyber Minimalism** interface. The repository deliberately separates two tracks so the user interface, persistence layer, and process supervision remain stable while the native Termux fork is brought up through an audited, reproducible pipeline:

1. **Android Companion App (`app/`)** — A working Kotlin & Jetpack Compose application (`com.aistudio.cuyaterminal.kxmpvz`, `minSdk 24`, `targetSdk 37`) featuring 7 screens, Room persistence, DataStore preferences, a foreground multi-session supervisor, safe file boundary enforcement, Termux IPC contracts, bootstrap verification utilities, and local unit/Robolectric test suites.
2. **Native Termux Fork Pipeline (`scripts/`, `staging/`, `.github/workflows/`)** — A pinned, audited staging architecture targeting **`com.cuya.terminal`** with custom prefix **`/data/data/com.cuya.terminal/files/usr`**, `targetSdk 28`, **NDK `29.0.14206865`**, upstream `termux/termux-app` pinned at **`e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`**, and `termux/termux-packages` audited at **`586fee136a51a87e0fdd434924c594848635b35b`**.

> **Status Transparency:** This README reflects verified facts on disk. Pre-built debug APKs and custom 4-ABI `bootstrap-*.zip` archives are **not** bundled or published yet because building custom Debian/Termux bootstraps requires Docker/Podman or a GitHub Actions Linux runner. No live screenshots are fabricated (see [Visual Showcase](#visual-showcase)).

---

## Feature Status

Every status below distinguishes between what is **implemented in `app/`**, what is **verified in staging**, and what is **awaiting CI or real hardware**.

| Component / Capability | Location | Status | Notes |
| :--- | :--- | :--- | :--- |
| AMOLED Cyber Minimalism Theme | `ui/theme/` | Implemented | Bundled `Inter`, `JetBrains Mono`, and `Space Grotesk` `.ttf` fonts |
| Dashboard Screen | `ui/screens/DashboardScreen.kt` | Implemented | Telemetry summary, runtime readiness, and quick actions |
| Command Center (Terminal UI) | `ui/screens/TerminalScreen.kt` | Implemented | Command presets, session switching, and redaction-aware output |
| Project Manager & Launch Pipeline | `ui/screens/ProjectsScreen.kt`, `core/ProjectLaunchPipeline.kt` | Implemented | Project detection (`ProjectDetector`) and structured launch commands |
| Visual File Explorer | `ui/screens/FileExplorerScreen.kt`, `core/StorageBoundary.kt` | Implemented | Path traversal checks and scoped `FileOperations` |
| Multi-Session Supervisor | `ui/screens/SessionsScreen.kt`, `supervisor/` | Implemented | Foreground service (`CuyaSupervisorService`), boot receiver, exponential `BackoffPolicy` |
| Runtime Detector & Contracts | `ui/screens/RuntimesScreen.kt`, `core/TermuxContracts.kt` | Implemented | `TermuxBridge`, `TermuxCommandResultReceiver`, `CuyaPrefixConfig`, `CuyaForkMigrationContract` |
| Settings & Preferences | `ui/screens/SettingsScreen.kt`, `data/prefs/` | Implemented | DataStore Preferences (`1.1.7`) |
| Room Database Layer | `data/db/`, `data/repository/` | Implemented | Room `2.7.0` with KSP (`2.3.14`) |
| Bootstrap Verifier | `core/BootstrapVerifier.kt`, `scripts/verify_custom_bootstrap.sh` | Verified (Self-Tests) | Validator self-test script passes 10/10 checks |
| Env / Secret Redactor | `core/EnvRedactor.kt` | Implemented | Sanitizes sensitive environment variables before display/logging |
| Native `libtermux.so` & `liblocal-socket.so` | Staging (`ndk-build` r29) | Verified in Staging | Compiled 4/4 ABIs with `PT_LOAD 0x4000` (16KB) alignment on 64-bit; not bundled in `app/` |
| Upstream `:terminal-emulator` Unit Tests | Staging Gradle | Verified in Staging | 147/147 passed across 18 test classes against pinned upstream SHA |
| Custom 4-ABI Bootstrap Archives | `staging/docker/`, `.github/workflows/` | CI-Ready (Unbuilt) | `aarch64`, `arm`, `i686`, `x86_64` require Docker/Podman or GitHub Actions execution |
| `libtermux-bootstrap.so` | Native Fork Build | Blocked on Bootstrap | Depends on the 4 custom `bootstrap-*.zip` archives |
| Signed Release APK / GitHub Release | `.github/workflows/cuya-release.yml` | Not Configured | Manual approval-gated placeholder only; no signing keys committed |
| Physical Android 10–16 Device Validation | `docs/testing/` | Pending Hardware | Checklists ready for real device testing after CI APK build |

---

## Visual Showcase

> **Screenshot Capture: BLOCKED**
>
> This project is maintained inside a headless cloud container without an Android Emulator, ADB bridge, or live screen-capture tool. In accordance with strict honesty rules, **no mockups, synthetic phone frames, or placeholder screenshots are included**.

To add real captures once recorded from the Google AI Studio Streaming Emulator or a physical device:

- Target folder: [`docs/assets/screenshots/`](docs/assets/screenshots/README.md)
- Planned captures: `01-dashboard.png`, `02-terminal.png`, `03-projects.png`, `04-file-explorer.png`, `05-sessions.png`, `06-runtimes.png`, `07-settings.png`
- Detailed capture status and instructions: [`docs/reports/SCREENSHOT_CAPTURE_REPORT.md`](docs/reports/SCREENSHOT_CAPTURE_REPORT.md)

---

## Architecture

### System Architecture

```mermaid
flowchart TD
    UI[Jetpack Compose UI - 7 AMOLED Screens] --> VM[MainViewModel and StateFlow]
    VM --> REPO[CuyaRepository]
    REPO --> ROOM[(Room Database 2.7.0)]
    REPO --> DS[(DataStore Preferences 1.1.7)]
    VM --> CORE[Core Layer]
    CORE --> PL[ProjectLaunchPipeline]
    CORE --> SB[StorageBoundary and FileOperations]
    CORE --> TB[TermuxBridge and TermuxContracts]
    CORE --> BV[BootstrapVerifier and EnvRedactor]
    CORE --> CFG[CuyaPrefixConfig and ForkContract]
    VM --> SUP[ProcessSupervisor]
    SUP --> FGS[CuyaSupervisorService]
    SUP --> BOOT[CuyaBootReceiver]
    SUP --> IPC[TermuxCommandResultReceiver]
    TB -. IPC Intent .-> EXT[External Termux or Future Native Fork]
```

### Runtime Execution Modes

CUYA TERMINAL MOD is designed around three distinct runtime contexts:

```mermaid
flowchart LR
    APP[CUYA Terminal Mod UI] --> M1[Mode 1: Companion Fallback]
    APP --> M2[Mode 2: External Termux IPC]
    APP --> M3[Mode 3: Future Native Fork]

    M1 --> S1[Android Sandbox Shell and Telemetry]
    M2 --> S2[RUN_COMMAND Intent Bridge to com.termux]
    M3 --> S3[Embedded TerminalSession and PTY with com.cuya.terminal Prefix]
```

| Mode | Package / Prefix | Current Availability |
| :--- | :--- | :--- |
| **Mode 1 — Companion Fallback** | `com.aistudio.cuyaterminal.kxmpvz` | Active in `app/` |
| **Mode 2 — External Termux IPC** | `com.termux` (`RUN_COMMAND` intents) | Contracts & receiver implemented; requires Termux installed on device |
| **Mode 3 — Native Fork Target** | `com.cuya.terminal` (`/data/data/com.cuya.terminal/files/usr`) | Staging verified (`.so` + unit tests); bootstrap & CI APK pending |

### GitHub Actions Native Build Pipeline

Defined in [`.github/workflows/cuya-native-build.yml`](.github/workflows/cuya-native-build.yml) (build-only, `permissions: contents: read`, no automatic release or signing):

```mermaid
flowchart LR
    PF[preflight: verify pins and environment] --> BB[build-bootstrap: 4-ABI matrix max-parallel 2]
    BB --> VB[validate-bootstrap: prefix and security checks]
    VB --> NB[native-build-and-debug-apk: NDK r29 and staging APK]
    NB --> ART[Upload Debug Artifacts]
```

Release workflow [`.github/workflows/cuya-release.yml`](.github/workflows/cuya-release.yml) is strictly a manual `workflow_dispatch` placeholder behind an approval gate with zero signing secrets or automated publishing.

### Bootstrap Security Validation Flow

Implemented across `scripts/verify_custom_bootstrap.sh`, `scripts/test_bootstrap_validator.sh`, and `core/BootstrapVerifier.kt`:

```mermaid
flowchart TD
    ZIP[bootstrap-arch.zip] --> CHECK1[Verify archive integrity and structure]
    CHECK1 --> CHECK2[Confirm custom prefix /data/data/com.cuya.terminal/files/usr]
    CHECK2 --> CHECK3[Reject forbidden hardcoded /data/data/com.termux refs]
    CHECK3 --> CHECK4[Validate SYMLINKS.txt and ELF/script targets]
    CHECK4 --> CHECK5[Check SHA-256 checksums and manifest]
    CHECK5 --> PASS[Eligible for libtermux-bootstrap.so packaging]
```

---

## Tech Stack

### Companion App (`app/`)

Verified directly from [`gradle/libs.versions.toml`](gradle/libs.versions.toml), [`app/build.gradle.kts`](app/build.gradle.kts), and [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties):

| Layer | Library / Tool | Version |
| :--- | :--- | :--- |
| Build System | Gradle Wrapper / Android Gradle Plugin | `9.3.1` / `9.1.1` |
| Language | Kotlin | `2.4.21` |
| SDK Targets | `minSdk` / `compileSdk` / `targetSdk` | `24` / `37` / `37` |
| UI Framework | Jetpack Compose BOM | `2026.06.01` |
| Navigation | Navigation Compose | `2.8.9` |
| Design System | Material 3 + bundled `.ttf` typography | Inter, JetBrains Mono, Space Grotesk |
| Persistence | Room (`runtime`, `ktx`, `compiler` via KSP) | `2.7.0` (KSP `2.3.14`) |
| Preferences | DataStore Preferences | `1.1.7` |
| Concurrency | Kotlin Coroutines (`core`, `android`, `test`) | `1.10.2` |
| Testing | JUnit / Robolectric | `4.13.2` / `4.16.1` |

### Native Fork Staging Target (Pinned Upstream)

| Component | Version / Pin |
| :--- | :--- |
| Upstream `termux/termux-app` | `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d` (AGP `8.13.2`, Gradle `9.2.1`) |
| Audited `termux/termux-packages` | `586fee136a51a87e0fdd434924c594848635b35b` |
| Native Target App ID | `com.cuya.terminal` |
| Native Target Prefix | `/data/data/com.cuya.terminal/files/usr` |
| Native SDK Targets | `minSdk 21` / `compileSdk 36` / `targetSdk 28` |
| Android NDK | `29.0.14206865` (r29, Clang `21.0.0`) |
| Target ABIs | `aarch64`, `arm`, `i686`, `x86_64` |

---

## Build & CI/CD

### Companion App (Local JVM / Gradle)

```bash
# Compile debug APK of the companion app
./gradlew :app:assembleDebug

# Run local JVM unit tests and Robolectric tests
./gradlew :app:testDebugUnitTest
```

### Native Environment Check & Orchestrator Scripts

| Script | Purpose |
| :--- | :--- |
| `scripts/check_native_env.sh` | Inspects local NDK, SDK, Java, and container tooling |
| `scripts/prepare_staging_fork.sh` | Prepares isolated staging fork from pinned `termux-app` commit |
| `scripts/build_staging_native_libs.sh` | Compiles `libtermux.so` and `liblocal-socket.so` via `ndk-build` |
| `scripts/verify_custom_bootstrap.sh` | Audits bootstrap archives for prefix safety and integrity |
| `scripts/test_bootstrap_validator.sh` | Runs validator self-tests (10/10 passing) |
| `scripts/init_custom_apt_repo.sh` | Initializes a custom APT repository template |
| `scripts/validate_apt_repo.sh` | Validates APT repository metadata and prefix alignment |
| `scripts/build_termux_fork_local.sh` | Helper for local staging fork compilation |
| `scripts/run_cuya_native_pipeline.sh` | 11-step end-to-end orchestrator (`--check-only` supported) |

### Running the Native Build on GitHub Actions

1. Export this project from Google AI Studio and push it manually to your own GitHub repository.
2. Open the **Actions** tab and run **CUYA Native Build (Debug Staging)** (`workflow_dispatch`).
3. Toggle `use_self_hosted` if running the heavy 4-ABI bootstrap step on a self-hosted runner (see [`docs/ci-cd/SELF_HOSTED_RUNNER_FALLBACK.md`](docs/ci-cd/SELF_HOSTED_RUNNER_FALLBACK.md)).
4. Review uploaded bootstrap validation logs and debug staging APK artifacts before attempting any device test (see [`docs/ci-cd/CUYA_GITHUB_ACTIONS_WORKFLOW_GUIDE.md`](docs/ci-cd/CUYA_GITHUB_ACTIONS_WORKFLOW_GUIDE.md)).

> **No Repository URL Hardcoded:** Because the workspace root has no configured Git remote, no fabricated GitHub repository URL or release download link is referenced in this README.

---

## Project Structure

```text
.
├── .github/
│   └── workflows/
│       ├── cuya-native-build.yml       # Build-only 4-ABI native & debug APK workflow
│       └── cuya-release.yml            # Manual approval-gated release placeholder
├── app/
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── CuyaApplication.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── core/               # Bridge, contracts, prefix, redactor, verifier, storage boundary
│       │   │   ├── data/               # Room DB, DataStore prefs, models, repository
│       │   │   ├── supervisor/         # Foreground service, boot receiver, backoff, IPC receiver
│       │   │   └── ui/                 # 7 Compose screens, navigation, ViewModel, AMOLED theme
│       │   └── res/                    # Drawables, bundled fonts, mipmaps, strings, XML
│       └── test/                       # Unit & Robolectric test suites
├── docs/
│   ├── README.md                       # Complete documentation index
│   ├── architecture/                   # Architecture, prefix audit, targetSdk & distribution design
│   ├── native-build/                   # Native build pipeline, matrix, migration & local guides
│   ├── ci-cd/                          # GitHub Actions workflows, artifacts & owner actions
│   ├── security/                       # Bootstrap & CI security audits
│   ├── deployment/                     # Custom APT repository plan & deployment guide
│   ├── testing/                        # Device validation checklists
│   ├── reports/                        # Toolchain, bootstrap, native APK, security & docs reports
│   ├── archive/                        # Historical phase notes, matrices & blocker snapshots
│   └── assets/
│       ├── branding/                   # Hero banner and logo
│       └── screenshots/                # Manual capture slots (capture currently blocked)
├── gradle/                             # Version catalog & Gradle wrapper config
├── scripts/                            # 9 native build, audit, bootstrap & pipeline shell scripts
├── staging/                            # Docker bootstrap runner, APT templates & CI template
├── build.gradle.kts
├── settings.gradle.kts
└── metadata.json
```

---

## Roadmap

- [x] AMOLED Cyber Minimalism Jetpack Compose companion app (7 screens)
- [x] Room persistence, DataStore preferences, and Foreground Process Supervisor
- [x] IPC contracts, `StorageBoundary`, `EnvRedactor`, `BootstrapVerifier`, and `CuyaPrefixConfig`
- [x] Pinned upstream Termux fork staging setup and NDK r29 compilation of `libtermux.so` & `liblocal-socket.so`
- [x] 147/147 passing upstream `:terminal-emulator` unit tests in staging
- [x] GitHub Actions CI/CD workflow definitions (`cuya-native-build.yml`, `cuya-release.yml`)
- [x] Reorganized documentation hub (`docs/`) and branding assets
- [ ] Capture live screenshots of all 7 screens from Streaming Emulator / physical device
- [ ] Execute GitHub Actions workflow to produce real 4-ABI `bootstrap-*.zip` archives
- [ ] Package `libtermux-bootstrap.so` and build first complete `com.cuya.terminal` staging APK
- [ ] Complete physical device validation checklist on Android 10–16 hardware
- [ ] Integrate upstream `TerminalSession` & `TerminalView` into the CUYA UI layer
- [ ] Configure signing strategy & approval-gated release process when owner-approved

---

## Testing & Compatibility

### Automated Tests in `app/src/test/`

- `CuyaCoreUnitTest.kt` — Core utilities and validation logic
- `CuyaIntegrationUnitTest.kt` — Integration contracts and launch pipeline
- `CuyaForkMigrationContractTest.kt` — Fork migration and prefix contract assertions
- `CuyaPrefixAndDistributionTest.kt` — Custom prefix and distribution rules
- `TermuxIntegrationRobolectricTest.kt` — Robolectric Termux IPC & supervisor tests
- `ExampleRobolectricTest.kt` / `ExampleUnitTest.kt` — Baseline sanity tests

### Compatibility Notes

- **Companion app (`app/`)** targets `minSdk 24` through `targetSdk 37` and runs standard Android sandboxed UI, Room, DataStore, and foreground supervision.
- **Native Termux fork target (`com.cuya.terminal`)** deliberately targets `targetSdk 28` to preserve upstream POSIX execution behavior under Android's W^X restrictions (see [`docs/architecture/TARGET_SDK_DECISION.md`](docs/architecture/TARGET_SDK_DECISION.md) and [`docs/reports/toolchain/TARGET_SDK_WX_ANALYSIS.md`](docs/reports/toolchain/TARGET_SDK_WX_ANALYSIS.md)).
- **16KB Page Alignment:** 64-bit staging builds of `libtermux.so` and `liblocal-socket.so` were verified with `PT_LOAD 0x4000` alignment.
- **Physical Device Testing:** Has **not** yet been run inside this cloud container. Use [`docs/testing/ANDROID_DEVICE_TEST_CHECKLIST.md`](docs/testing/ANDROID_DEVICE_TEST_CHECKLIST.md) once the CI debug APK is built.

---

## Security

- **Zero Hardcoded Secrets:** No API keys, signing keystores for release, or GitHub tokens are embedded in source code or workflows.
- **Least-Privilege CI:** `.github/workflows/cuya-native-build.yml` and `.github/workflows/cuya-release.yml` declare `permissions: contents: read` with pinned action SHAs.
- **Storage Isolation:** `StorageBoundary.kt` guards file explorer operations against path traversal outside allowed directories.
- **Secret Redaction:** `EnvRedactor.kt` scrubs sensitive keys/values before surfacing environment output in UI logs.
- **Prefix & Bootstrap Integrity:** `verify_custom_bootstrap.sh` and `BootstrapVerifier.kt` reject mismatched prefixes and unexpected artifacts.
- See [`docs/security/GITHUB_CI_SECURITY_AUDIT.md`](docs/security/GITHUB_CI_SECURITY_AUDIT.md) and [`docs/security/BOOTSTRAP_SECURITY_VALIDATION.md`](docs/security/BOOTSTRAP_SECURITY_VALIDATION.md) for full audits.

---

## Documentation

All detailed architecture specs, native build guides, CI/CD manuals, security audits, and historical reports live inside [`docs/`](docs/README.md).

| Section | Description |
| :--- | :--- |
| [`docs/README.md`](docs/README.md) | Master index of all 58 documentation & report files |
| [`docs/architecture/`](docs/README.md#architecture) | Original architecture, distribution plan, custom prefix audit, `targetSdk` decision |
| [`docs/native-build/`](docs/README.md#native-build) | Build pipeline, matrix, upstream migration, local build commands |
| [`docs/ci-cd/`](docs/README.md#cicd) | GitHub Actions architecture, workflow guide, debug artifacts, self-hosted fallback |
| [`docs/security/`](docs/README.md#security) | Bootstrap validation & GitHub CI security audits |
| [`docs/deployment/`](docs/README.md#deployment) | Custom APT repository plan & deployment guide |
| [`docs/testing/`](docs/README.md#testing) | Physical device validation checklists |
| [`docs/reports/`](docs/README.md#reports) | Toolchain, bootstrap, native APK, security, and Prompt 11 documentation reports |
| [`docs/archive/`](docs/README.md#archive) | Historical feature matrices, modification plans, and blocker snapshots |

---

## License & Attribution

This repository contains no root `LICENSE` file yet. When publishing or redistributing the native fork, please align licensing with upstream Termux requirements:

- **Upstream `termux/termux-app`** (commit `e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d`) is licensed under the **GNU General Public License v3.0 (GPLv3 only)**, with **Apache License 2.0** exceptions for the `terminal-view` and `terminal-emulator` components (derived from jackpal's Android Terminal Emulator) and specific exceptions documented in `termux-shared/LICENSE.md`.
- **No Unverified Claim:** CUYA TERMINAL MOD is an independent fork preparation project and is **not** affiliated with, endorsed by, or officially maintained by the Termux project.

---

## Disclaimer

- The native `com.cuya.terminal` APK and custom 4-ABI bootstrap archives are **not yet built or tested on physical Android hardware**.
- Do not distribute staging/debug builds as production software.
- Always back up important files before running shell commands or experimental runtime builds.

---

## Acknowledgements

- The [Termux](https://github.com/termux/termux-app) maintainers and community for the upstream terminal engine, emulator, and package ecosystem.
- [jackpal/Android-Terminal-Emulator](https://github.com/jackpal/Android-Terminal-Emulator) for the Apache 2.0 terminal emulation foundation used by Termux.
- The Android, Kotlin, Jetpack Compose, Room, DataStore, and Robolectric open-source teams.
