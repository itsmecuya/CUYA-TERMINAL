# README Content Audit

**Target File:** `README.md`  
**Audit Date:** Master Prompt 11  
**Language:** English  
**Overall Result:** PASS — Accurate, Honest, Source-Verified

## Checklist Verification

| Audit Criterion | Status | Evidence |
| :--- | :---: | :--- |
| No fabricated GitHub repository URLs | PASS | Root has no configured git remote; zero fake owner/repo links used |
| No fabricated `build passing` / release / download badges | PASS | Only honest static metadata badges (Platform, Kotlin, Compose, M3, Gradle, NDK, Termux SHA, Staging Status, Upstream License) |
| No fake APK download links | PASS | Explicitly states pre-built APKs and 4-ABI bootstraps are not published yet |
| No fake screenshots or synthetic UI mockups | PASS | Visual Showcase honestly reports `Screenshot Capture: BLOCKED` |
| Distinguishes companion `app/` vs target native fork | PASS | Dual-track table clearly separates `com.aistudio.cuyaterminal.kxmpvz` (`targetSdk 37`) from target `com.cuya.terminal` (`targetSdk 28`) |
| Exact dependency versions verified from disk | PASS | Checked against `gradle/libs.versions.toml`, `app/build.gradle.kts`, and `gradle/wrapper/gradle-wrapper.properties` |
| Exact screen list verified from disk | PASS | Matches all 7 files in `app/src/main/java/com/example/ui/screens/` |
| Exact script & workflow names verified | PASS | Matches 9 scripts in `scripts/` and 2 workflows in `.github/workflows/` |
| Mermaid diagrams included and valid | PASS | 4 diagrams: System Architecture, Runtime Execution Modes, GitHub Actions Pipeline, Bootstrap Security Validation |
| Accurate upstream Termux licensing & attribution | PASS | Documents GPLv3 only for `termux-app` plus Apache 2.0 exceptions (`terminal-view`, `terminal-emulator`) and notes absence of root `LICENSE` file |
| Clear disclaimer & acknowledgements | PASS | Present at end of `README.md` |
| Complete navigation to `docs/` | PASS | Direct section links to `docs/README.md` and every category |

## Verified Technical Facts Cross-Check

| Fact in `README.md` | Source File Checked |
| :--- | :--- |
| Gradle Wrapper `9.3.1` | `gradle/wrapper/gradle-wrapper.properties` |
| AGP `9.1.1`, Kotlin `2.4.21`, Compose BOM `2026.06.01` | `gradle/libs.versions.toml` |
| Room `2.7.0`, KSP `2.3.14`, DataStore `1.1.7`, Coroutines `1.10.2` | `gradle/libs.versions.toml` |
| Navigation Compose `2.8.9`, JUnit `4.13.2`, Robolectric `4.16.1` | `gradle/libs.versions.toml` |
| Companion `applicationId = "com.aistudio.cuyaterminal.kxmpvz"`, `minSdk = 24`, `targetSdk = 37` | `app/build.gradle.kts` |
| Workflows `cuya-native-build.yml` & `cuya-release.yml` (`permissions: contents: read`) | `.github/workflows/*.yml` |
| Branding assets (`cuya-hero-banner.jpg`, `cuya-logo.jpg`) | `docs/assets/branding/` |
| No stray generated assets left in `app/` | `app/src/main/res/drawable/` (original 3 files only) |

## Remaining Owner Follow-Ups

- Add a root `LICENSE` file aligned with GPLv3 (and Apache 2.0 notices for applicable Termux modules) before publishing publicly.
- Replace the blocked screenshot section once real captures are recorded from the Streaming Emulator or physical device.
- Update repository-specific badges (e.g., live GitHub Actions workflow badge) only after pushing to a GitHub repository.
