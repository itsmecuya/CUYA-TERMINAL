package com.example.core

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class BootstrapSpec(
    val variant: String,
    val version: String,
    val abi: String,
    val termuxArch: String,
    val sha256: String,
    val downloadUrl: String
)

data class BootstrapVerificationResult(
    val arch: String,
    val expectedSha256: String,
    val actualSha256: String,
    val valid: Boolean,
    val detail: String
)

/**
 * Cryptographic SHA-256 verifier for official Termux bootstrap archives.
 * Checksums extracted directly from upstream termux/termux-app commit
 * e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d (app/build.gradle).
 *
 * NOTE: Does NOT bundle fake or placeholder bootstrap archives.
 */
object BootstrapVerifier {

    const val VARIANT_APT_ANDROID_7 = "apt-android-7"
    const val VERSION_APT_ANDROID_7 = "2026.02.12-r1+apt.android-7"

    const val VARIANT_APT_ANDROID_5 = "apt-android-5"
    const val VERSION_APT_ANDROID_5 = "2022.04.28-r6+apt-android-5"

    private const val RELEASE_BASE = "https://github.com/termux/termux-packages/releases/download"

    val aptAndroid7Specs: List<BootstrapSpec> = listOf(
        spec(VARIANT_APT_ANDROID_7, VERSION_APT_ANDROID_7, "arm64-v8a", "aarch64", "ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3"),
        spec(VARIANT_APT_ANDROID_7, VERSION_APT_ANDROID_7, "armeabi-v7a", "arm", "a38f4d3b2f735f83be2bf54eff463e86dc32a3e2f9f861c1557c4378d249c018"),
        spec(VARIANT_APT_ANDROID_7, VERSION_APT_ANDROID_7, "x86", "i686", "f5bc0b025b9f3b420b5fcaeefc064f888f5f22a0d6fd7090f4aac0c33eb3555b"),
        spec(VARIANT_APT_ANDROID_7, VERSION_APT_ANDROID_7, "x86_64", "x86_64", "b7fd0f2e3a4de534be3144f9f91acc768630fc463eaf134ab2e64c545e834f7a")
    )

    val aptAndroid5Specs: List<BootstrapSpec> = listOf(
        spec(VARIANT_APT_ANDROID_5, VERSION_APT_ANDROID_5, "arm64-v8a", "aarch64", "913609d439415c828c5640be1b0561467e539cb1c7080662decaaca2fb4820e7"),
        spec(VARIANT_APT_ANDROID_5, VERSION_APT_ANDROID_5, "armeabi-v7a", "arm", "26bfb45304c946170db69108e5eb6e3641aad751406ce106c80df80cad2eccf8"),
        spec(VARIANT_APT_ANDROID_5, VERSION_APT_ANDROID_5, "x86", "i686", "46dcfeb5eef67ba765498db9fe4c50dc4690805139aa0dd141a9d8ee0693cd27"),
        spec(VARIANT_APT_ANDROID_5, VERSION_APT_ANDROID_5, "x86_64", "x86_64", "615b590679ee6cd885b7fd2ff9473c845e920f9b422f790bb158c63fe42b8481")
    )

    fun mapAbiToTermuxArch(abi: String): String? = when (abi.trim().lowercase()) {
        "arm64-v8a" -> "aarch64"
        "armeabi-v7a" -> "arm"
        "x86_64" -> "x86_64"
        "x86" -> "i686"
        else -> null
    }

    fun specForAbi(abi: String, variant: String = VARIANT_APT_ANDROID_7): BootstrapSpec? {
        val list = if (variant == VARIANT_APT_ANDROID_5) aptAndroid5Specs else aptAndroid7Specs
        return list.firstOrNull { it.abi.equals(abi.trim(), ignoreCase = true) }
    }

    fun computeSha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyFile(file: File, abi: String, variant: String = VARIANT_APT_ANDROID_7): BootstrapVerificationResult {
        val expected = specForAbi(abi, variant)
            ?: return BootstrapVerificationResult(
                arch = abi,
                expectedSha256 = "",
                actualSha256 = "",
                valid = false,
                detail = "Unsupported ABI: $abi"
            )
        if (!file.exists() || !file.isFile) {
            return BootstrapVerificationResult(
                arch = expected.termuxArch,
                expectedSha256 = expected.sha256,
                actualSha256 = "",
                valid = false,
                detail = "Bootstrap file missing: ${file.name}"
            )
        }
        val actual = file.inputStream().use { computeSha256(it) }
        val matches = actual.equals(expected.sha256, ignoreCase = true)
        return BootstrapVerificationResult(
            arch = expected.termuxArch,
            expectedSha256 = expected.sha256,
            actualSha256 = actual,
            valid = matches,
            detail = if (matches) "SHA-256 verified (${expected.variant})" else "SHA-256 mismatch"
        )
    }

    private fun spec(
        variant: String,
        version: String,
        abi: String,
        arch: String,
        sha256: String
    ): BootstrapSpec {
        val encodedVersion = version.replace("+", "%2B")
        return BootstrapSpec(
            variant = variant,
            version = version,
            abi = abi,
            termuxArch = arch,
            sha256 = sha256,
            downloadUrl = "$RELEASE_BASE/bootstrap-$encodedVersion/bootstrap-$arch.zip"
        )
    }
}
