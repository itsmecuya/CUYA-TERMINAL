# CUYA TERMINAL MOD — Documentation Index

Welcome to the organized documentation hub for **CUYA TERMINAL MOD**. All 54 prior root Markdown documents have been grouped into structured folders without deleting or altering their historical content, alongside the 4 Prompt 11 documentation audit reports.

Return to the main overview: [`../README.md`](../README.md)

---

## Architecture

System design, distribution planning, custom prefix audit, and `targetSdk` trade-offs.

| Document | Summary |
| :--- | :--- |
| [`architecture/ORIGINAL_ARCHITECTURE.md`](architecture/ORIGINAL_ARCHITECTURE.md) | Baseline architecture of the companion app prior to native staging |
| [`architecture/DISTRIBUTION_ARCHITECTURE.md`](architecture/DISTRIBUTION_ARCHITECTURE.md) | Custom package distribution strategy and fork identity boundaries |
| [`architecture/CUYA_CUSTOM_PREFIX_AUDIT.md`](architecture/CUYA_CUSTOM_PREFIX_AUDIT.md) | Audit of hardcoded prefix paths migrating to `/data/data/com.cuya.terminal/files/usr` |
| [`architecture/TARGET_SDK_DECISION.md`](architecture/TARGET_SDK_DECISION.md) | Rationale for keeping the native fork on `targetSdk 28` vs companion `targetSdk 37` |

## Native Build

Upstream acquisition, native build pipeline, ABI matrices, migration strategy, and local command guides.

| Document | Summary |
| :--- | :--- |
| [`native-build/NATIVE_BUILD_PIPELINE.md`](native-build/NATIVE_BUILD_PIPELINE.md) | End-to-end native compilation and packaging pipeline overview |
| [`native-build/NATIVE_BUILD_REQUIREMENTS.md`](native-build/NATIVE_BUILD_REQUIREMENTS.md) | Host SDK, NDK, Java, and container tooling prerequisites |
| [`native-build/NATIVE_BUILD_MATRIX.md`](native-build/NATIVE_BUILD_MATRIX.md) | Multi-ABI matrix (`aarch64`, `arm`, `i686`, `x86_64`) build targets |
| [`native-build/NATIVE_RUNTIME_INTEGRATION.md`](native-build/NATIVE_RUNTIME_INTEGRATION.md) | Native library and PTY integration design with the Compose UI |
| [`native-build/LOCAL_BUILD_AND_DEVICE_TEST_GUIDE.md`](native-build/LOCAL_BUILD_AND_DEVICE_TEST_GUIDE.md) | Guide for compiling locally and installing on physical hardware |
| [`native-build/LOCAL_EXECUTION_COMMANDS.md`](native-build/LOCAL_EXECUTION_COMMANDS.md) | Copy-ready command reference for staging scripts |
| [`native-build/CUYA_UPSTREAM_MIGRATION_REPORT.md`](native-build/CUYA_UPSTREAM_MIGRATION_REPORT.md) | Migration roadmap from companion app toward native Termux fork |
| [`native-build/UPSTREAM_INTEGRATION_PLAN.md`](native-build/UPSTREAM_INTEGRATION_PLAN.md) | Phased integration plan for pinned upstream `termux-app` modules |

## CI/CD

GitHub Actions workflows, artifact management, self-hosted runner fallback, and owner next steps.

| Document | Summary |
| :--- | :--- |
| [`ci-cd/GITHUB_ACTIONS_NATIVE_BUILD_ARCHITECTURE.md`](ci-cd/GITHUB_ACTIONS_NATIVE_BUILD_ARCHITECTURE.md) | Architecture of the automated GitHub Actions native build pipeline |
| [`ci-cd/CUYA_GITHUB_ACTIONS_WORKFLOW_GUIDE.md`](ci-cd/CUYA_GITHUB_ACTIONS_WORKFLOW_GUIDE.md) | How to run, monitor, and inspect `cuya-native-build.yml` and `cuya-release.yml` |
| [`ci-cd/DEBUG_APK_ARTIFACT_GUIDE.md`](ci-cd/DEBUG_APK_ARTIFACT_GUIDE.md) | Downloading, auditing, and installing debug staging APK artifacts |
| [`ci-cd/SELF_HOSTED_RUNNER_FALLBACK.md`](ci-cd/SELF_HOSTED_RUNNER_FALLBACK.md) | Running heavy 4-ABI bootstrap builds via self-hosted Linux runners |
| [`ci-cd/NEXT_OWNER_ACTIONS.md`](ci-cd/NEXT_OWNER_ACTIONS.md) | Manual owner checklist for exporting and triggering CI builds |

## Security

Bootstrap verification rules and CI/CD security posture reviews.

| Document | Summary |
| :--- | :--- |
| [`security/BOOTSTRAP_SECURITY_VALIDATION.md`](security/BOOTSTRAP_SECURITY_VALIDATION.md) | Prefix safety, symlink validation, and archive integrity rules |
| [`security/BOOTSTRAP_CI_VALIDATION.md`](security/BOOTSTRAP_CI_VALIDATION.md) | Automated CI checks applied to generated bootstrap archives |
| [`security/GITHUB_CI_SECURITY_AUDIT.md`](security/GITHUB_CI_SECURITY_AUDIT.md) | Review of workflow permissions, pinned SHAs, and secret isolation |

## Deployment

Custom APT repository design and deployment instructions for custom prefix packages.

| Document | Summary |
| :--- | :--- |
| [`deployment/CUSTOM_APT_DEPLOYMENT_GUIDE.md`](deployment/CUSTOM_APT_DEPLOYMENT_GUIDE.md) | Step-by-step hosting and signing guide for custom APT repos |
| [`deployment/CUSTOM_APT_REPOSITORY_PLAN.md`](deployment/CUSTOM_APT_REPOSITORY_PLAN.md) | Architectural plan for serving `com.cuya.terminal` packages |

## Testing

Physical Android device checklists and post-build validation instructions.

| Document | Summary |
| :--- | :--- |
| [`testing/ANDROID_DEVICE_TEST_CHECKLIST.md`](testing/ANDROID_DEVICE_TEST_CHECKLIST.md) | Full Android 10–16 hardware validation checklist (referenced by pipeline script) |
| [`testing/DEVICE_VALIDATION_CHECKLIST.md`](testing/DEVICE_VALIDATION_CHECKLIST.md) | Functional checklist covering terminal, PTY, files, and sessions |
| [`testing/NEXT_DEVICE_ACTIONS.md`](testing/NEXT_DEVICE_ACTIONS.md) | Ordered device bring-up actions once a staging APK is built |

## Reports

### Documentation & Visual Showcase Reports (Prompt 11)

| Document | Summary |
| :--- | :--- |
| [`reports/DOCUMENTATION_REORGANIZATION_REPORT.md`](reports/DOCUMENTATION_REORGANIZATION_REPORT.md) | Complete old-to-new mapping for all 54 reorganized Markdown files |
| [`reports/README_CONTENT_AUDIT.md`](reports/README_CONTENT_AUDIT.md) | Honesty, badge, version, and structure audit of the new root `README.md` |
| [`reports/SCREENSHOT_CAPTURE_REPORT.md`](reports/SCREENSHOT_CAPTURE_REPORT.md) | Status report explaining why screenshot capture is blocked + manual guide |
| [`reports/DOCUMENTATION_LINK_VALIDATION.md`](reports/DOCUMENTATION_LINK_VALIDATION.md) | Automated validation of Markdown links, images, Mermaid blocks, and scripts |

### Toolchain Reports (`reports/toolchain/`)

| Document | Summary |
| :--- | :--- |
| [`reports/toolchain/CUYA_TOOLCHAIN_COMPATIBILITY.md`](reports/toolchain/CUYA_TOOLCHAIN_COMPATIBILITY.md) | Compatibility matrix across JDK, Gradle, AGP, and NDK r29 |
| [`reports/toolchain/GRADLE_COMPATIBILITY_REPORT.md`](reports/toolchain/GRADLE_COMPATIBILITY_REPORT.md) | Workspace Gradle 9.3.1 vs upstream Gradle 9.2.1 comparison |
| [`reports/toolchain/TARGET_SDK_WX_ANALYSIS.md`](reports/toolchain/TARGET_SDK_WX_ANALYSIS.md) | Android W^X execution restriction analysis for native binaries |
| [`reports/toolchain/UPSTREAM_COMPATIBILITY.md`](reports/toolchain/UPSTREAM_COMPATIBILITY.md) | Compatibility report against pinned `termux/termux-app` |

### Bootstrap Reports (`reports/bootstrap/`)

| Document | Summary |
| :--- | :--- |
| [`reports/bootstrap/CUSTOM_BOOTSTRAP_BUILD_REPORT.md`](reports/bootstrap/CUSTOM_BOOTSTRAP_BUILD_REPORT.md) | Bootstrap build configuration and container requirements report |
| [`reports/bootstrap/CUSTOM_BOOTSTRAP_EXECUTION_REPORT.md`](reports/bootstrap/CUSTOM_BOOTSTRAP_EXECUTION_REPORT.md) | Execution attempt log noting Docker/Podman absence in cloud sandbox |
| [`reports/bootstrap/CUSTOM_BOOTSTRAP_FINAL_BUILD_REPORT.md`](reports/bootstrap/CUSTOM_BOOTSTRAP_FINAL_BUILD_REPORT.md) | Consolidated status of 4-ABI bootstrap readiness |
| [`reports/bootstrap/CUSTOM_BOOTSTRAP_ARTIFACT_MANIFEST.md`](reports/bootstrap/CUSTOM_BOOTSTRAP_ARTIFACT_MANIFEST.md) | Expected checksum and file manifest for custom bootstrap archives |
| [`reports/bootstrap/CUSTOM_PREFIX_ARCHIVE_AUDIT.md`](reports/bootstrap/CUSTOM_PREFIX_ARCHIVE_AUDIT.md) | Archive-level audit rules for custom prefix correctness |
| [`reports/bootstrap/CUSTOM_PREFIX_RUNTIME_VALIDATION.md`](reports/bootstrap/CUSTOM_PREFIX_RUNTIME_VALIDATION.md) | Runtime validation plan for `/data/data/com.cuya.terminal/files/usr` |
| [`reports/bootstrap/CUSTOM_APT_VALIDATION_REPORT.md`](reports/bootstrap/CUSTOM_APT_VALIDATION_REPORT.md) | Validation findings for custom APT repository templates |

### Native APK & Upstream Integration Reports (`reports/native-apk/`)

| Document | Summary |
| :--- | :--- |
| [`reports/native-apk/CUYA_NATIVE_FORK_STATUS.md`](reports/native-apk/CUYA_NATIVE_FORK_STATUS.md) | Status snapshot of isolated staging fork bring-up |
| [`reports/native-apk/CUYA_NATIVE_PIPELINE_EXECUTION_REPORT.md`](reports/native-apk/CUYA_NATIVE_PIPELINE_EXECUTION_REPORT.md) | Results from `run_cuya_native_pipeline.sh --check-only` |
| [`reports/native-apk/NATIVE_APK_BUILD_VALIDATION.md`](reports/native-apk/NATIVE_APK_BUILD_VALIDATION.md) | Validation criteria for staging debug APK outputs |
| [`reports/native-apk/NATIVE_APK_UNBLOCKING_REPORT.md`](reports/native-apk/NATIVE_APK_UNBLOCKING_REPORT.md) | Summary of prerequisites needed to unblock final APK assembly |
| [`reports/native-apk/NATIVE_ELF_COMPATIBILITY_REPORT.md`](reports/native-apk/NATIVE_ELF_COMPATIBILITY_REPORT.md) | ELF, JNI symbol, and 16KB `PT_LOAD 0x4000` alignment verification |
| [`reports/native-apk/NATIVE_LIBRARY_INTEGRATION_REPORT.md`](reports/native-apk/NATIVE_LIBRARY_INTEGRATION_REPORT.md) | Integration report for `libtermux.so`, `liblocal-socket.so`, and `libtermux-bootstrap.so` |
| [`reports/native-apk/PTY_RUNTIME_VALIDATION_REPORT.md`](reports/native-apk/PTY_RUNTIME_VALIDATION_REPORT.md) | PTY validation scope and device-side test expectations |
| [`reports/native-apk/STAGING_APK_BUILD_REPORT.md`](reports/native-apk/STAGING_APK_BUILD_REPORT.md) | Staging fork Gradle compilation and unit test results |
| [`reports/native-apk/UPSTREAM_INTEGRATION_STATUS.md`](reports/native-apk/UPSTREAM_INTEGRATION_STATUS.md) | Upstream integration readiness status |
| [`reports/native-apk/UPSTREAM_MODULE_MAPPING.md`](reports/native-apk/UPSTREAM_MODULE_MAPPING.md) | Mapping between upstream Termux modules and CUYA packages |
| [`reports/native-apk/UPSTREAM_SOURCE_MANIFEST.md`](reports/native-apk/UPSTREAM_SOURCE_MANIFEST.md) | Manifest of pinned upstream source SHA and surgical patches |

### Security Reports (`reports/security/`)

| Document | Summary |
| :--- | :--- |
| [`reports/security/APT_REPOSITORY_READINESS_REPORT.md`](reports/security/APT_REPOSITORY_READINESS_REPORT.md) | Readiness and security checklist for custom APT hosting |

## Archive

Historical planning snapshots, feature matrices, and blocker trackers from earlier phases (retained intact for audit traceability).

| Document | Summary |
| :--- | :--- |
| [`archive/FEATURE_MATRIX.md`](archive/FEATURE_MATRIX.md) | Historical feature comparison matrix |
| [`archive/MODIFICATION_PLAN.md`](archive/MODIFICATION_PLAN.md) | Earlier phase modification plan |
| [`archive/TECHNICAL_LIMITATIONS.md`](archive/TECHNICAL_LIMITATIONS.md) | Documented technical constraints |
| [`archive/INTEGRATION_BLOCKERS.md`](archive/INTEGRATION_BLOCKERS.md) | Historical integration blocker log |
| [`archive/REMAINING_BLOCKERS.md`](archive/REMAINING_BLOCKERS.md) | Remaining blockers snapshot prior to CI migration |
| [`archive/NEXT_REQUIRED_OWNER_ACTIONS.md`](archive/NEXT_REQUIRED_OWNER_ACTIONS.md) | Prior owner action list superseded by [`ci-cd/NEXT_OWNER_ACTIONS.md`](ci-cd/NEXT_OWNER_ACTIONS.md) |

## Assets

| Path | Description |
| :--- | :--- |
| [`assets/branding/cuya-hero-banner.jpg`](assets/branding/cuya-hero-banner.jpg) | AMOLED cyber grid banner used in root `README.md` |
| [`assets/branding/cuya-logo.jpg`](assets/branding/cuya-logo.jpg) | Copy of the app's launcher artwork used for documentation branding |
| [`assets/screenshots/README.md`](assets/screenshots/README.md) | Screenshot slot index and manual capture guide (capture currently blocked) |
