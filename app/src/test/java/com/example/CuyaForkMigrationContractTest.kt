package com.example

import com.example.core.BootstrapVerifier
import com.example.core.CustomAptRepoConfig
import com.example.core.CustomBootstrapPolicy
import com.example.core.CuyaForkMigrationContract
import com.example.core.CuyaPrefixConfig
import com.example.core.StageStatus
import com.example.core.ValidationStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CuyaForkMigrationContractTest {

    @Test
    fun expectedNativeLibsMatchAuditedUpstreamJniSymbols() {
        val libs = CuyaForkMigrationContract.EXPECTED_UPSTREAM_NATIVE_LIBS
        assertEquals(3, libs.size)

        val libTermux = libs.first { it.soname == "libtermux.so" }
        assertEquals(5, libTermux.expectedJniSymbols.size)
        assertFalse(libTermux.requiresCustomBootstrap)

        val libLocalSocket = libs.first { it.soname == "liblocal-socket.so" }
        assertEquals(9, libLocalSocket.expectedJniSymbols.size)
        assertFalse(libLocalSocket.requiresCustomBootstrap)

        val libBootstrap = libs.first { it.soname == "libtermux-bootstrap.so" }
        assertEquals(listOf("Java_com_termux_app_TermuxInstaller_getZip"), libBootstrap.expectedJniSymbols)
        assertTrue(libBootstrap.requiresCustomBootstrap)
    }

    @Test
    fun customAptRepoRejectsTermuxOfficialHostHttpUnsignedAndPlaceholder() {
        val customSpec = CuyaPrefixConfig.recommendedCustomSpec()
        val validFingerprint = "0123456789abcdef0123456789abcdef01234567"
        val validKeyring = "${customSpec.etcDir}/apt/trusted.gpg.d/cuya-archive-keyring.gpg"

        val validConfig = CustomAptRepoConfig(
            repositoryUrl = "https://apt.example.com/termux-main",
            distribution = "stable",
            component = "main",
            keyringPath = validKeyring,
            gpgKeyFingerprint = validFingerprint
        )
        assertTrue(validConfig.isValid(customSpec))
        assertTrue(validConfig.renderSourcesListLine().startsWith("deb [signed-by=$validKeyring] https://"))

        val officialHost = validConfig.copy(repositoryUrl = "https://packages.termux.dev/apt/termux-main")
        assertFalse(officialHost.isValid(customSpec))
        assertTrue(officialHost.validationErrors(customSpec).any { it.contains("packages.termux.dev") })

        val insecureHttp = validConfig.copy(repositoryUrl = "http://apt.example.com/termux-main", allowInsecureHttp = true)
        assertFalse(insecureHttp.isValid(customSpec))

        val unsigned = validConfig.copy(requireSignedInRelease = false)
        assertFalse(unsigned.isValid(customSpec))
        assertTrue(unsigned.validationErrors(customSpec).any { it.contains("InRelease") })

        val placeholder = validConfig.copy(repositoryUrl = "https://<YOUR_CUYA_APT_HOST>/termux-main")
        assertFalse(placeholder.isValid(customSpec))

        val wrongKeyring = validConfig.copy(keyringPath = "/data/data/com.termux/files/usr/etc/apt/trusted.gpg.d/key.gpg")
        assertFalse(wrongKeyring.isValid(customSpec))
    }

    @Test
    fun customBootstrapPolicyRejectsOfficialTermuxChecksumsAndUpstreamSymlinks() {
        val customSpec = CuyaPrefixConfig.recommendedCustomSpec()
        val officialSha = BootstrapVerifier.aptAndroid7Specs.first().sha256

        val rejectedOfficial = CustomBootstrapPolicy.validateArchiveChecksum(customSpec, officialSha)
        assertTrue(rejectedOfficial.any { it.contains("Official com.termux bootstrap checksum rejected") })

        val customSha = "a".repeat(64)
        val rejectedSymlinks = CustomBootstrapPolicy.validateArchiveChecksum(
            prefixSpec = customSpec,
            sha256Hex = customSha,
            symlinksText = "/data/data/com.termux/files/usr/bin/bash←sh"
        )
        assertTrue(rejectedSymlinks.any { it.contains("incompatible upstream prefix") })

        val acceptedCustom = CustomBootstrapPolicy.validateArchiveChecksum(
            prefixSpec = customSpec,
            sha256Hex = customSha,
            symlinksText = "/data/data/com.cuya.terminal/files/usr/bin/bash←sh"
        )
        assertTrue(acceptedCustom.isEmpty())

        val badSha = CustomBootstrapPolicy.validateArchiveChecksum(customSpec, "not-a-sha256")
        assertTrue(badSha.any { it.contains("Invalid SHA-256") })
    }

    @Test
    fun compilationAloneNeverMarksFullRuntimeVerified() {
        val stagingSnapshot = CuyaForkMigrationContract.currentStagingStatus()
        assertFalse(CuyaForkMigrationContract.isFullRuntimeVerified(stagingSnapshot))
        assertEquals(StageStatus.PASS, stagingSnapshot.first { it.stage == ValidationStage.SOURCE_INTEGRATION }.status)
        assertEquals(StageStatus.PARTIAL, stagingSnapshot.first { it.stage == ValidationStage.NATIVE_COMPILATION }.status)
        assertEquals(StageStatus.BLOCKED, stagingSnapshot.first { it.stage == ValidationStage.APK_COMPILATION }.status)
        assertEquals(StageStatus.NOT_RUN, stagingSnapshot.first { it.stage == ValidationStage.RUNTIME_TEST }.status)
        assertEquals(StageStatus.NOT_RUN, stagingSnapshot.first { it.stage == ValidationStage.REAL_DEVICE_TEST }.status)
    }
}
