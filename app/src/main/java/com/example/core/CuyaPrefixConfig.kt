package com.example.core

/**
 * Strategy for the Android applicationId and embedded Linux prefix layout.
 *
 * Strategy 1 (ORIGINAL_TERMUX_PREFIX) preserves full binary compatibility with upstream
 * Termux bootstraps and packages.termux.dev APT repositories, but cannot be installed
 * side-by-side with official com.termux on the same Android device.
 *
 * Strategy 2 (CUYA_CUSTOM_PREFIX) allows side-by-side installation with official Termux,
 * but requires rebuilding the entire termux-packages bootstrap and hosting a custom APT
 * repository because Termux binaries hardcode TERMUX__PREFIX at compile time.
 */
enum class PrefixStrategy(
    val displayName: String,
    val usesUpstreamPrefix: Boolean,
    val compatibleWithOfficialAptRepo: Boolean,
    val allowsSideBySideWithOfficialTermux: Boolean
) {
    ORIGINAL_TERMUX_PREFIX(
        displayName = "Strategy 1 — Original Termux Prefix (com.termux)",
        usesUpstreamPrefix = true,
        compatibleWithOfficialAptRepo = true,
        allowsSideBySideWithOfficialTermux = false
    ),
    CUYA_CUSTOM_PREFIX(
        displayName = "Strategy 2 — CUYA Custom Prefix",
        usesUpstreamPrefix = false,
        compatibleWithOfficialAptRepo = false,
        allowsSideBySideWithOfficialTermux = true
    )
}

/**
 * Target distribution profile deciding targetSdk, Play policy compliance,
 * and honest runtime capability expectations.
 */
enum class DistributionProfile(
    val profileId: String,
    val displayName: String,
    val recommendedTargetSdk: Int,
    val supportsGooglePlay: Boolean,
    val allowsAppDataExecve: Boolean,
    val requiresExternalTermuxForPackages: Boolean,
    val targetEngineMode: RuntimeEngineMode,
    val allowedChannels: List<String>
) {
    NATIVE_DIRECT(
        profileId = "native",
        displayName = "CUYA Native Direct (Termux Fork)",
        recommendedTargetSdk = TermuxContracts.UPSTREAM_TARGET_SDK,
        supportsGooglePlay = false,
        allowsAppDataExecve = true,
        requiresExternalTermuxForPackages = false,
        targetEngineMode = RuntimeEngineMode.NATIVE_TERMUX_FORK,
        allowedChannels = listOf("GitHub Releases", "F-Droid", "Direct Sideload")
    ),
    COMPANION_PLAY(
        profileId = "companion",
        displayName = "CUYA Companion (Play-Compatible)",
        recommendedTargetSdk = 37,
        supportsGooglePlay = true,
        allowsAppDataExecve = false,
        requiresExternalTermuxForPackages = true,
        targetEngineMode = RuntimeEngineMode.EXTERNAL_TERMUX_IPC,
        allowedChannels = listOf("Google Play", "Direct Sideload")
    )
}

enum class ShebangRiskLevel {
    SAFE,
    CAUTION,
    HIGH_RISK
}

/**
 * Complete, validated filesystem and build-variable specification derived from an
 * Android applicationId. Never performs global string replacement on upstream binaries;
 * reflects the exact contracts required by termux-app and termux-packages.
 */
data class PrefixSpec(
    val strategy: PrefixStrategy,
    val applicationId: String,
    val termuxSharedUserId: String,
    val dataDir: String,
    val filesDir: String,
    val prefixDir: String,
    val stagingPrefixDir: String,
    val homeDir: String,
    val binDir: String,
    val etcDir: String,
    val libDir: String,
    val tmpDir: String,
    val varDir: String,
    val appsDir: String,
    val requiresCustomBootstrapRebuild: Boolean,
    val requiresCustomAptRepository: Boolean,
    val canInstallSideBySideWithOfficialTermux: Boolean,
    val jniBootstrapSymbol: String = CuyaPrefixConfig.UPSTREAM_BOOTSTRAP_JNI_SYMBOL
) {
    /**
     * Exact environment variables consumed by termux/termux-packages (scripts/properties.sh)
     * when rebuilding bootstrap archives and .deb packages for a given applicationId.
     */
    fun termuxPackagesBuildVars(): Map<String, String> = linkedMapOf(
        "TERMUX_APP__PACKAGE_NAME" to applicationId,
        "TERMUX__ROOTFS" to filesDir,
        "TERMUX__PREFIX" to prefixDir,
        "TERMUX__HOME" to homeDir,
        "TERMUX__APPS_DIR" to appsDir
    )

    /**
     * Computes byte length of a typical shebang line referencing this prefix.
     * Linux kernel BINPRM_BUF_SIZE is 128 bytes (max 127 usable chars before NUL).
     */
    fun shebangLengthFor(executableSuffix: String = "/bin/env python3"): Int {
        val normalizedSuffix = if (executableSuffix.startsWith("/")) {
            executableSuffix
        } else {
            "/$executableSuffix"
        }
        return "#!$prefixDir$normalizedSuffix".toByteArray(Charsets.UTF_8).size
    }

    fun shebangRisk(executableSuffix: String = "/bin/env python3"): ShebangRiskLevel {
        val length = shebangLengthFor(executableSuffix)
        return when {
            length >= CuyaPrefixConfig.LINUX_BINPRM_BUF_SIZE - 16 -> ShebangRiskLevel.HIGH_RISK
            length >= 68 -> ShebangRiskLevel.CAUTION
            else -> ShebangRiskLevel.SAFE
        }
    }

    /**
     * Validates internal consistency across applicationId, sandbox paths, strategy flags,
     * and Linux shebang safety constraints.
     */
    fun consistencyErrors(): List<String> {
        val errors = mutableListOf<String>()

        if (!PACKAGE_ID_REGEX.matches(applicationId)) {
            errors += "Invalid Android applicationId: '$applicationId'"
        }

        val allPaths = mapOf(
            "dataDir" to dataDir,
            "filesDir" to filesDir,
            "prefixDir" to prefixDir,
            "stagingPrefixDir" to stagingPrefixDir,
            "homeDir" to homeDir,
            "binDir" to binDir,
            "etcDir" to etcDir,
            "libDir" to libDir,
            "tmpDir" to tmpDir,
            "varDir" to varDir,
            "appsDir" to appsDir
        )
        allPaths.forEach { (name, path) ->
            when {
                path.isBlank() -> errors += "$name must not be blank"
                path.contains('\u0000') || path.contains('\n') || path.contains('\r') ->
                    errors += "$name contains illegal control character"
                path.startsWith("content://") -> errors += "$name must be a POSIX path, not a SAF content URI"
                path.endsWith("/") -> errors += "$name must not end with trailing slash: '$path'"
                path.split('/').any { it == ".." || it == "." } ->
                    errors += "$name must be normalized without '.' or '..': '$path'"
                !path.startsWith("/data/data/") ->
                    errors += "$name must live under /data/data/<applicationId>: '$path'"
            }
        }

        val expectedDataDir = "/data/data/$applicationId"
        val expectedFilesDir = "$expectedDataDir/files"
        val expectedPrefixDir = "$expectedFilesDir/usr"

        if (termuxSharedUserId != applicationId) {
            errors += "termuxSharedUserId ('$termuxSharedUserId') must match applicationId ('$applicationId')"
        }
        if (dataDir != expectedDataDir) errors += "dataDir mismatch: expected '$expectedDataDir', got '$dataDir'"
        if (filesDir != expectedFilesDir) errors += "filesDir mismatch: expected '$expectedFilesDir', got '$filesDir'"
        if (prefixDir != expectedPrefixDir) errors += "prefixDir mismatch: expected '$expectedPrefixDir', got '$prefixDir'"
        if (stagingPrefixDir != "$expectedFilesDir/usr-staging") {
            errors += "stagingPrefixDir mismatch: expected '$expectedFilesDir/usr-staging', got '$stagingPrefixDir'"
        }
        if (homeDir != "$expectedFilesDir/home") {
            errors += "homeDir mismatch: expected '$expectedFilesDir/home', got '$homeDir'"
        }
        if (binDir != "$expectedPrefixDir/bin") errors += "binDir mismatch: expected '$expectedPrefixDir/bin', got '$binDir'"
        if (etcDir != "$expectedPrefixDir/etc") errors += "etcDir mismatch: expected '$expectedPrefixDir/etc', got '$etcDir'"
        if (libDir != "$expectedPrefixDir/lib") errors += "libDir mismatch: expected '$expectedPrefixDir/lib', got '$libDir'"
        if (tmpDir != "$expectedPrefixDir/tmp") errors += "tmpDir mismatch: expected '$expectedPrefixDir/tmp', got '$tmpDir'"
        if (varDir != "$expectedPrefixDir/var") errors += "varDir mismatch: expected '$expectedPrefixDir/var', got '$varDir'"
        if (appsDir != "$expectedFilesDir/apps") errors += "appsDir mismatch: expected '$expectedFilesDir/apps', got '$appsDir'"

        val isUpstreamId = applicationId == TermuxContracts.TERMUX_PACKAGE_NAME
        if (strategy == PrefixStrategy.ORIGINAL_TERMUX_PREFIX && !isUpstreamId) {
            errors += "ORIGINAL_TERMUX_PREFIX requires applicationId '${TermuxContracts.TERMUX_PACKAGE_NAME}'"
        }
        if (strategy == PrefixStrategy.CUYA_CUSTOM_PREFIX && isUpstreamId) {
            errors += "CUYA_CUSTOM_PREFIX must not reuse '${TermuxContracts.TERMUX_PACKAGE_NAME}'"
        }

        val expectCustomInfra = strategy == PrefixStrategy.CUYA_CUSTOM_PREFIX
        if (requiresCustomBootstrapRebuild != expectCustomInfra) {
            errors += "requiresCustomBootstrapRebuild must be $expectCustomInfra for $strategy"
        }
        if (requiresCustomAptRepository != expectCustomInfra) {
            errors += "requiresCustomAptRepository must be $expectCustomInfra for $strategy"
        }
        if (canInstallSideBySideWithOfficialTermux != expectCustomInfra) {
            errors += "canInstallSideBySideWithOfficialTermux must be $expectCustomInfra for $strategy"
        }

        if (shebangLengthFor("/bin/env python3") >= CuyaPrefixConfig.LINUX_BINPRM_BUF_SIZE) {
            errors += "Prefix '$prefixDir' exceeds Linux BINPRM_BUF_SIZE (${CuyaPrefixConfig.LINUX_BINPRM_BUF_SIZE}) for typical shebang"
        }

        return errors
    }

    fun isValid(): Boolean = consistencyErrors().isEmpty()

    companion object {
        private val PACKAGE_ID_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
    }
}

data class DistributionReadiness(
    val profile: DistributionProfile,
    val prefixSpec: PrefixSpec,
    val embeddedNativeLinked: Boolean,
    val canClaimEmbeddedNative: Boolean,
    val notes: List<String>
)

object CuyaPrefixConfig {
    /** Current AI Studio workspace applicationId (kept unchanged until local fork build). */
    const val WORKSPACE_APPLICATION_ID = "com.aistudio.cuyaterminal.kxmpvz"

    /**
     * Recommended shorter custom applicationId for the local native CUYA fork.
     * Keeping it short preserves headroom under Linux's 128-byte BINPRM_BUF_SIZE shebang limit.
     */
    const val RECOMMENDED_CUSTOM_APPLICATION_ID = "com.cuya.terminal"

    /** Standard Linux kernel limit for `#!` interpreter lines (127 chars + NUL). */
    const val LINUX_BINPRM_BUF_SIZE = 128

    /**
     * Hardcoded JNI symbol in upstream app/src/main/cpp/termux-bootstrap.c.
     * Tied to Java class name com.termux.app.TermuxInstaller (NOT applicationId).
     */
    const val UPSTREAM_BOOTSTRAP_JNI_SYMBOL = "Java_com_termux_app_TermuxInstaller_getZip"

    fun fromApplicationId(applicationId: String): PrefixSpec {
        val strategy = if (applicationId == TermuxContracts.TERMUX_PACKAGE_NAME) {
            PrefixStrategy.ORIGINAL_TERMUX_PREFIX
        } else {
            PrefixStrategy.CUYA_CUSTOM_PREFIX
        }
        val dataDir = "/data/data/$applicationId"
        val filesDir = "$dataDir/files"
        val prefixDir = "$filesDir/usr"
        val isCustom = strategy == PrefixStrategy.CUYA_CUSTOM_PREFIX

        return PrefixSpec(
            strategy = strategy,
            applicationId = applicationId,
            termuxSharedUserId = applicationId,
            dataDir = dataDir,
            filesDir = filesDir,
            prefixDir = prefixDir,
            stagingPrefixDir = "$filesDir/usr-staging",
            homeDir = "$filesDir/home",
            binDir = "$prefixDir/bin",
            etcDir = "$prefixDir/etc",
            libDir = "$prefixDir/lib",
            tmpDir = "$prefixDir/tmp",
            varDir = "$prefixDir/var",
            appsDir = "$filesDir/apps",
            requiresCustomBootstrapRebuild = isCustom,
            requiresCustomAptRepository = isCustom,
            canInstallSideBySideWithOfficialTermux = isCustom
        )
    }

    fun originalTermuxSpec(): PrefixSpec = fromApplicationId(TermuxContracts.TERMUX_PACKAGE_NAME)

    fun recommendedCustomSpec(): PrefixSpec = fromApplicationId(RECOMMENDED_CUSTOM_APPLICATION_ID)

    fun workspaceCandidateSpec(): PrefixSpec = fromApplicationId(WORKSPACE_APPLICATION_ID)

    /**
     * Evaluates honest distribution readiness without ever falsely claiming embedded native
     * runtime capabilities when the native JNI modules are not linked.
     */
    fun evaluateReadiness(
        profile: DistributionProfile,
        prefixSpec: PrefixSpec,
        appTargetSdk: Int,
        embeddedNativeLinked: Boolean
    ): DistributionReadiness {
        val notes = mutableListOf<String>()
        val canClaimNative = profile == DistributionProfile.NATIVE_DIRECT &&
            embeddedNativeLinked &&
            appTargetSdk <= TermuxContracts.UPSTREAM_TARGET_SDK &&
            prefixSpec.isValid()

        if (profile == DistributionProfile.NATIVE_DIRECT && !embeddedNativeLinked) {
            notes += "Native JNI libraries (libtermux.so, liblocal-socket.so, libtermux-bootstrap.so) are not yet linked in this build."
        }
        if (profile == DistributionProfile.NATIVE_DIRECT && appTargetSdk > TermuxContracts.UPSTREAM_TARGET_SDK) {
            notes += "targetSdk $appTargetSdk exceeds upstream ${TermuxContracts.UPSTREAM_TARGET_SDK}; SELinux W^X blocks execve() from app_data_file on Android 10+."
        }
        if (profile == DistributionProfile.COMPANION_PLAY) {
            notes += "Companion profile delegates package commands to official Termux via RUN_COMMAND IPC; never claims embedded native PTY."
        }
        if (prefixSpec.requiresCustomBootstrapRebuild) {
            notes += "Custom prefix '${prefixSpec.prefixDir}' requires custom termux-packages bootstrap & APT repo; official packages.termux.dev .deb files will not work."
        }
        if (prefixSpec.shebangRisk() != ShebangRiskLevel.SAFE) {
            notes += "Prefix '${prefixSpec.prefixDir}' has ${prefixSpec.shebangRisk()} shebang length (${prefixSpec.shebangLengthFor()} bytes for '/bin/env python3')."
        }
        val errors = prefixSpec.consistencyErrors()
        if (errors.isNotEmpty()) {
            notes += "PrefixSpec validation failed: ${errors.joinToString("; ")}"
        }

        return DistributionReadiness(
            profile = profile,
            prefixSpec = prefixSpec,
            embeddedNativeLinked = embeddedNativeLinked,
            canClaimEmbeddedNative = canClaimNative,
            notes = notes
        )
    }
}
