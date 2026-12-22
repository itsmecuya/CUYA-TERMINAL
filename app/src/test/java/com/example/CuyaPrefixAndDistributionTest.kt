package com.example

import com.example.core.CuyaPrefixConfig
import com.example.core.DistributionProfile
import com.example.core.PrefixStrategy
import com.example.core.RuntimeEngineMode
import com.example.core.ShebangRiskLevel
import com.example.core.TermuxContracts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CuyaPrefixAndDistributionTest {

    @Test
    fun originalTermuxSpecMatchesUpstreamPathsAndOfficialRepoCompatibility() {
        val spec = CuyaPrefixConfig.originalTermuxSpec()

        assertTrue(spec.isValid())
        assertEquals(PrefixStrategy.ORIGINAL_TERMUX_PREFIX, spec.strategy)
        assertEquals("com.termux", spec.applicationId)
        assertEquals(TermuxContracts.TERMUX_PREFIX_PATH, spec.prefixDir)
        assertEquals(TermuxContracts.TERMUX_HOME_PATH, spec.homeDir)
        assertEquals(TermuxContracts.TERMUX_BIN_PATH, spec.binDir)
        assertEquals("/data/data/com.termux/files", spec.filesDir)
        assertEquals("/data/data/com.termux/files/usr-staging", spec.stagingPrefixDir)
        assertFalse(spec.requiresCustomBootstrapRebuild)
        assertFalse(spec.requiresCustomAptRepository)
        assertFalse(spec.canInstallSideBySideWithOfficialTermux)
        assertEquals(ShebangRiskLevel.SAFE, spec.shebangRisk())
        assertEquals(49, spec.shebangLengthFor("/bin/env python3"))
    }

    @Test
    fun recommendedCustomSpecAllowsSideBySideAndRequiresCustomBootstrapAndApt() {
        val spec = CuyaPrefixConfig.recommendedCustomSpec()

        assertTrue(spec.isValid())
        assertEquals(PrefixStrategy.CUYA_CUSTOM_PREFIX, spec.strategy)
        assertEquals("com.cuya.terminal", spec.applicationId)
        assertEquals("/data/data/com.cuya.terminal/files/usr", spec.prefixDir)
        assertEquals("/data/data/com.cuya.terminal/files/home", spec.homeDir)
        assertEquals("/data/data/com.cuya.terminal/files/usr/bin", spec.binDir)
        assertTrue(spec.requiresCustomBootstrapRebuild)
        assertTrue(spec.requiresCustomAptRepository)
        assertTrue(spec.canInstallSideBySideWithOfficialTermux)
        assertEquals(ShebangRiskLevel.SAFE, spec.shebangRisk())
        assertEquals(56, spec.shebangLengthFor("/bin/env python3"))

        val buildVars = spec.termuxPackagesBuildVars()
        assertEquals("com.cuya.terminal", buildVars["TERMUX_APP__PACKAGE_NAME"])
        assertEquals("/data/data/com.cuya.terminal/files", buildVars["TERMUX__ROOTFS"])
        assertEquals("/data/data/com.cuya.terminal/files/usr", buildVars["TERMUX__PREFIX"])
        assertEquals("/data/data/com.cuya.terminal/files/home", buildVars["TERMUX__HOME"])
    }

    @Test
    fun workspaceCandidateIdFlagsCautionShebangLengthComparedToShortCustomId() {
        val workspaceSpec = CuyaPrefixConfig.workspaceCandidateSpec()
        val shortSpec = CuyaPrefixConfig.recommendedCustomSpec()

        assertTrue(workspaceSpec.isValid())
        assertEquals(ShebangRiskLevel.CAUTION, workspaceSpec.shebangRisk())
        assertTrue(workspaceSpec.shebangLengthFor() > shortSpec.shebangLengthFor())
        assertEquals(71, workspaceSpec.shebangLengthFor("/bin/env python3"))
        assertEquals(CuyaPrefixConfig.UPSTREAM_BOOTSTRAP_JNI_SYMBOL, workspaceSpec.jniBootstrapSymbol)
    }

    @Test
    fun consistencyValidatorRejectsMismatchedPrefixPathsAndStrategyFlags() {
        val valid = CuyaPrefixConfig.recommendedCustomSpec()

        val mismatchedPrefix = valid.copy(prefixDir = TermuxContracts.TERMUX_PREFIX_PATH)
        assertFalse(mismatchedPrefix.isValid())
        assertTrue(mismatchedPrefix.consistencyErrors().any { it.contains("prefixDir mismatch") })

        val trailingSlash = valid.copy(homeDir = "${valid.homeDir}/")
        assertFalse(trailingSlash.isValid())
        assertTrue(trailingSlash.consistencyErrors().any { it.contains("trailing slash") })

        val safUri = valid.copy(appsDir = "content://com.android.externalstorage.documents/tree/primary")
        assertFalse(safUri.isValid())
        assertTrue(safUri.consistencyErrors().any { it.contains("SAF content URI") })

        val wrongFlag = valid.copy(requiresCustomAptRepository = false)
        assertFalse(wrongFlag.isValid())
        assertTrue(wrongFlag.consistencyErrors().any { it.contains("requiresCustomAptRepository") })

        val badStrategy = CuyaPrefixConfig.originalTermuxSpec().copy(strategy = PrefixStrategy.CUYA_CUSTOM_PREFIX)
        assertFalse(badStrategy.isValid())
        assertTrue(badStrategy.consistencyErrors().any { it.contains("must not reuse") })

        val invalidId = CuyaPrefixConfig.fromApplicationId("COM.BAD-ID")
        assertFalse(invalidId.isValid())
        assertTrue(invalidId.consistencyErrors().any { it.contains("Invalid Android applicationId") })
    }

    @Test
    fun overlyLongApplicationIdFailsLinuxShebangLimitCheck() {
        val tooLongId = "com.example." + "a".repeat(95)
        val spec = CuyaPrefixConfig.fromApplicationId(tooLongId)

        assertFalse(spec.isValid())
        assertEquals(ShebangRiskLevel.HIGH_RISK, spec.shebangRisk())
        assertTrue(spec.consistencyErrors().any { it.contains("BINPRM_BUF_SIZE") })
    }

    @Test
    fun distributionReadinessNeverClaimsEmbeddedNativeWithoutLinkedJniAndTargetSdk28() {
        val customSpec = CuyaPrefixConfig.recommendedCustomSpec()

        val nativeNotLinked = CuyaPrefixConfig.evaluateReadiness(
            profile = DistributionProfile.NATIVE_DIRECT,
            prefixSpec = customSpec,
            appTargetSdk = 28,
            embeddedNativeLinked = false
        )
        assertFalse(nativeNotLinked.canClaimEmbeddedNative)
        assertTrue(nativeNotLinked.notes.any { it.contains("not yet linked") })

        val nativeHighTargetSdk = CuyaPrefixConfig.evaluateReadiness(
            profile = DistributionProfile.NATIVE_DIRECT,
            prefixSpec = customSpec,
            appTargetSdk = 37,
            embeddedNativeLinked = true
        )
        assertFalse(nativeHighTargetSdk.canClaimEmbeddedNative)
        assertTrue(nativeHighTargetSdk.notes.any { it.contains("SELinux W^X") })

        val nativeReady = CuyaPrefixConfig.evaluateReadiness(
            profile = DistributionProfile.NATIVE_DIRECT,
            prefixSpec = customSpec,
            appTargetSdk = 28,
            embeddedNativeLinked = true
        )
        assertTrue(nativeReady.canClaimEmbeddedNative)
        assertEquals(RuntimeEngineMode.NATIVE_TERMUX_FORK, nativeReady.profile.targetEngineMode)
        assertFalse(nativeReady.profile.supportsGooglePlay)

        val companion = CuyaPrefixConfig.evaluateReadiness(
            profile = DistributionProfile.COMPANION_PLAY,
            prefixSpec = customSpec,
            appTargetSdk = 37,
            embeddedNativeLinked = true
        )
        assertFalse(companion.canClaimEmbeddedNative)
        assertEquals(RuntimeEngineMode.EXTERNAL_TERMUX_IPC, companion.profile.targetEngineMode)
        assertTrue(companion.profile.supportsGooglePlay)
        assertTrue(companion.profile.requiresExternalTermuxForPackages)
    }
}
