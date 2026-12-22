package com.example.core

/**
 * Strictly separates verification stages so source integration or native compilation
 * is never misrepresented as full APK, runtime, or real-device verification.
 */
enum class ValidationStage(val label: String) {
    SOURCE_INTEGRATION("Source Integration"),
    NATIVE_COMPILATION("Native Compilation (ndk-build)"),
    APK_COMPILATION("APK Compilation"),
    RUNTIME_TEST("Runtime Test (PTY/Shell/Bootstrap)"),
    REAL_DEVICE_TEST("Real-Device Test (W^X/OEM/Battery)")
}

enum class StageStatus {
    PASS,
    PARTIAL,
    BLOCKED,
    NOT_RUN
}

data class StageResult(
    val stage: ValidationStage,
    val status: StageStatus,
    val summary: String
)

data class NativeLibrarySpec(
    val moduleName: String,
    val soname: String,
    val androidMkPath: String,
    val requiresCustomBootstrap: Boolean,
    val expectedJniSymbols: List<String>
)

/**
 * Custom APT repository descriptor enforcing HTTPS, GPG signing, and strict prefix isolation.
 */
data class CustomAptRepoConfig(
    val repositoryUrl: String,
    val distribution: String,
    val component: String,
    val keyringPath: String,
    val gpgKeyFingerprint: String,
    val requireSignedInRelease: Boolean = true,
    val allowInsecureHttp: Boolean = false
) {
    fun validationErrors(prefixSpec: PrefixSpec): List<String> {
        val errors = mutableListOf<String>()
        if (repositoryUrl.isBlank()) {
            errors += "repositoryUrl must not be blank"
        } else {
            if (!repositoryUrl.startsWith("https://")) {
                if (allowInsecureHttp && repositoryUrl.startsWith("http://")) {
                    errors += "Insecure HTTP APT repository is disallowed for CUYA distribution"
                } else {
                    errors += "repositoryUrl must use https:// scheme"
                }
            }
            if (prefixSpec.strategy == PrefixStrategy.CUYA_CUSTOM_PREFIX &&
                repositoryUrl.contains("packages.termux.dev", ignoreCase = true)
            ) {
                errors += "Custom prefix '${prefixSpec.prefixDir}' must NOT point to official packages.termux.dev"
            }
            if (repositoryUrl.contains("<") || repositoryUrl.contains(">")) {
                errors += "repositoryUrl still contains unconfigured placeholder token"
            }
        }
        if (distribution.isBlank()) errors += "distribution must not be blank"
        if (component.isBlank()) errors += "component must not be blank"
        if (!requireSignedInRelease) {
            errors += "Disabling APT InRelease GPG signature verification is forbidden"
        }
        if (gpgKeyFingerprint.length != 40 || !HEX_REGEX.matches(gpgKeyFingerprint)) {
            errors += "gpgKeyFingerprint must be a 40-character uppercase/lowercase hex SHA-1 fingerprint"
        }
        if (!keyringPath.startsWith("${prefixSpec.etcDir}/apt/trusted.gpg.d/")) {
            errors += "keyringPath must reside under '${prefixSpec.etcDir}/apt/trusted.gpg.d/'"
        }
        return errors
    }

    fun isValid(prefixSpec: PrefixSpec): Boolean = validationErrors(prefixSpec).isEmpty()

    fun renderSourcesListLine(): String =
        "deb [signed-by=$keyringPath] $repositoryUrl $distribution $component"

    companion object {
        private val HEX_REGEX = Regex("^[0-9a-fA-F]{40}$")
    }
}

/**
 * Policy checks ensuring official com.termux bootstrap archives are never silently
 * reused for a custom prefix build, and SHA-256 verification cannot be bypassed.
 */
object CustomBootstrapPolicy {
    private val OFFICIAL_TERMUX_SHA256S: Set<String> = (
        BootstrapVerifier.aptAndroid7Specs.map { it.sha256.lowercase() } +
            BootstrapVerifier.aptAndroid5Specs.map { it.sha256.lowercase() }
        ).toSet()

    fun validateArchiveChecksum(
        prefixSpec: PrefixSpec,
        sha256Hex: String,
        symlinksText: String? = null
    ): List<String> {
        val errors = mutableListOf<String>()
        val normalized = sha256Hex.trim().lowercase()
        if (normalized.length != 64 || !normalized.all { it in '0'..'9' || it in 'a'..'f' }) {
            errors += "Invalid SHA-256 checksum format"
            return errors
        }
        if (prefixSpec.strategy == PrefixStrategy.CUYA_CUSTOM_PREFIX) {
            if (normalized in OFFICIAL_TERMUX_SHA256S) {
                errors += "Official com.termux bootstrap checksum rejected for custom prefix '${prefixSpec.prefixDir}'"
            }
            if (symlinksText != null && symlinksText.contains(TermuxContracts.TERMUX_PREFIX_PATH)) {
                errors += "Bootstrap SYMLINKS.txt references incompatible upstream prefix '${TermuxContracts.TERMUX_PREFIX_PATH}'"
            }
        }
        return errors
    }
}

object CuyaForkMigrationContract {
    val REQUIRED_ABIS: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    const val JAVA_NAMESPACE_PRESERVED = "com.termux"

    /**
     * Exact native library inventory verified against pinned upstream commit
     * e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d and compiled via NDK 29.0.14206865.
     */
    val EXPECTED_UPSTREAM_NATIVE_LIBS: List<NativeLibrarySpec> = listOf(
        NativeLibrarySpec(
            moduleName = ":terminal-emulator",
            soname = "libtermux.so",
            androidMkPath = "terminal-emulator/src/main/jni/Android.mk",
            requiresCustomBootstrap = false,
            expectedJniSymbols = listOf(
                "Java_com_termux_terminal_JNI_close",
                "Java_com_termux_terminal_JNI_createSubprocess",
                "Java_com_termux_terminal_JNI_setPtyUTF8Mode",
                "Java_com_termux_terminal_JNI_setPtyWindowSize",
                "Java_com_termux_terminal_JNI_waitFor"
            )
        ),
        NativeLibrarySpec(
            moduleName = ":termux-shared",
            soname = "liblocal-socket.so",
            androidMkPath = "termux-shared/src/main/cpp/Android.mk",
            requiresCustomBootstrap = false,
            expectedJniSymbols = listOf(
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_acceptNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_availableNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_closeSocketNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_createServerSocketNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_getPeerCredNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_readNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_sendNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_setSocketReadTimeoutNative",
                "Java_com_termux_shared_net_socket_local_LocalSocketManager_setSocketSendTimeoutNative"
            )
        ),
        NativeLibrarySpec(
            moduleName = ":app",
            soname = "libtermux-bootstrap.so",
            androidMkPath = "app/src/main/cpp/Android.mk",
            requiresCustomBootstrap = true,
            expectedJniSymbols = listOf(
                "Java_com_termux_app_TermuxInstaller_getZip"
            )
        )
    )

    /**
     * Evaluates whether a fork snapshot can be declared runtime-ready.
     * Compilation alone NEVER qualifies as runtime or real-device readiness.
     */
    fun isFullRuntimeVerified(stages: List<StageResult>): Boolean {
        val byStage = stages.associateBy { it.stage }
        return ValidationStage.entries.all { stage ->
            byStage[stage]?.status == StageStatus.PASS
        }
    }

    /**
     * Honest current status snapshot for Master Prompt 06.
     */
    fun currentStagingStatus(): List<StageResult> = listOf(
        StageResult(
            stage = ValidationStage.SOURCE_INTEGRATION,
            status = StageStatus.PASS,
            summary = "Isolated staging fork prepared from pinned SHA e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d with 16 surgical patches and remote stripped."
        ),
        StageResult(
            stage = ValidationStage.NATIVE_COMPILATION,
            status = StageStatus.PARTIAL,
            summary = "libtermux.so and liblocal-socket.so compiled via NDK 29.0.14206865 across 4 ABIs; libtermux-bootstrap.so skipped awaiting custom bootstrap zips."
        ),
        StageResult(
            stage = ValidationStage.APK_COMPILATION,
            status = StageStatus.BLOCKED,
            summary = "Fork APK compilation blocked on custom com.cuya.terminal bootstrap archives (no fake bootstrap used; no release signing performed)."
        ),
        StageResult(
            stage = ValidationStage.RUNTIME_TEST,
            status = StageStatus.NOT_RUN,
            summary = "PTY allocation, TerminalSession, bootstrap extraction, and pkg/apt runtime tests require built fork APK and emulator/device."
        ),
        StageResult(
            stage = ValidationStage.REAL_DEVICE_TEST,
            status = StageStatus.NOT_RUN,
            summary = "Physical Android 10–16 W^X, Phantom Process Killer, FGS, boot, and OEM battery tests not available in this container."
        )
    )
}
