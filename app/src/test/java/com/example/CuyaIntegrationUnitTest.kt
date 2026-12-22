package com.example

import com.example.core.BootstrapVerifier
import com.example.core.ProjectLaunchPipeline
import com.example.core.RuntimeEngineMode
import com.example.core.StorageBoundary
import com.example.core.StorageBoundaryKind
import com.example.data.db.ProjectEntity
import com.example.data.model.RuntimeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * Separated JVM integration tests covering real OS shell execution,
 * working directories, env vars, concurrent processes, termination,
 * storage boundaries, and the 10-step ProjectLaunchPipeline.
 *
 * NOTE: These verify POSIX host shell execution, NOT Termux pkg/apt or JNI PTY.
 */
class CuyaIntegrationUnitTest {

    @Test
    fun `storage boundary strictly separates saf uri termux home app home and shared storage`() {
        val appHome = "/data/user/0/com.aistudio.cuyaterminal.kxmpvz/files/home"
        assertEquals(StorageBoundaryKind.SAF_CONTENT_URI, StorageBoundary.classify("content://com.android.externalstorage.documents/tree/primary%3ADownload", appHome))
        assertEquals(StorageBoundaryKind.TERMUX_PRIVATE_HOME, StorageBoundary.classify("/data/data/com.termux/files/home/bot", appHome))
        assertEquals(StorageBoundaryKind.APP_PRIVATE_HOME, StorageBoundary.classify("$appHome/projects/demo", appHome))
        assertEquals(StorageBoundaryKind.SHARED_STORAGE, StorageBoundary.classify("/storage/emulated/0/Download", appHome))

        val safInspection = StorageBoundary.inspect("content://example/tree/1", appHome)
        assertFalse(safInspection.boundary.supportsDirectPosixExec)
    }

    @Test
    fun `project launch pipeline runs 10 steps and blocks saf uri and empty command`() {
        val tempDir = Files.createTempDirectory("cuya_pipe_").toFile()
        try {
            val validProject = ProjectEntity(
                id = "p-ok",
                name = "Echo App",
                path = tempDir.absolutePath,
                runtime = RuntimeKind.SHELL.name,
                startupCommand = "echo hello",
                workingDirectory = tempDir.absolutePath
            )
            val okReport = ProjectLaunchPipeline.evaluate(
                project = validProject,
                appHomePath = tempDir.parentFile!!.absolutePath,
                engineMode = RuntimeEngineMode.ANDROID_POSIX_FALLBACK,
                runtimeAvailable = true
            )
            assertEquals(10, okReport.steps.size)
            assertTrue(okReport.canProceed)

            val safProject = validProject.copy(
                id = "p-saf",
                workingDirectory = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
            )
            val safReport = ProjectLaunchPipeline.evaluate(
                project = safProject,
                appHomePath = tempDir.absolutePath,
                engineMode = RuntimeEngineMode.ANDROID_POSIX_FALLBACK
            )
            assertFalse(safReport.canProceed)
            assertNotNull(safReport.blockingReason)

            val emptyCmdProject = validProject.copy(id = "p-empty", startupCommand = "   ")
            assertFalse(
                ProjectLaunchPipeline.evaluate(
                    emptyCmdProject,
                    tempDir.absolutePath,
                    RuntimeEngineMode.ANDROID_POSIX_FALLBACK
                ).canProceed
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `package manager command detector identifies termux package tools`() {
        assertTrue(ProjectLaunchPipeline.isTermuxPackageCommand("pkg install nodejs"))
        assertTrue(ProjectLaunchPipeline.isTermuxPackageCommand("apt update && apt upgrade"))
        assertTrue(ProjectLaunchPipeline.isTermuxPackageCommand("dpkg -l"))
        assertFalse(ProjectLaunchPipeline.isTermuxPackageCommand("ls -la"))
    }

    @Test
    fun `real shell execution supports working directory env vars concurrent processes and termination`() {
        val dirA = Files.createTempDirectory("cuya_sh_a_").toFile()
        val dirB = Files.createTempDirectory("cuya_sh_b_").toFile()
        try {
            val procA = ProcessBuilder("/bin/sh", "-c", "pwd; echo \$CUYA_TEST_VAR; sleep 5")
                .directory(dirA)
                .apply { environment()["CUYA_TEST_VAR"] = "alpha_ok" }
                .start()

            val procB = ProcessBuilder("/bin/sh", "-c", "pwd; echo \$CUYA_TEST_VAR; sleep 5")
                .directory(dirB)
                .apply { environment()["CUYA_TEST_VAR"] = "beta_ok" }
                .start()

            assertTrue("Both concurrent processes should start", procA.isAlive && procB.isAlive)

            val outA = procA.inputStream.bufferedReader().let { r -> "${r.readLine()}|${r.readLine()}" }
            val outB = procB.inputStream.bufferedReader().let { r -> "${r.readLine()}|${r.readLine()}" }

            assertEquals("${dirA.canonicalPath}|alpha_ok", outA)
            assertEquals("${dirB.canonicalPath}|beta_ok", outB)

            // Graceful termination isolation: stopping A must not kill B
            procA.destroy()
            procA.waitFor(3, TimeUnit.SECONDS)
            assertFalse(procA.isAlive)
            assertTrue("Stopping process A must not terminate process B", procB.isAlive)

            procB.destroy()
            procB.waitFor(3, TimeUnit.SECONDS)
            assertFalse(procB.isAlive)
        } finally {
            dirA.deleteRecursively()
            dirB.deleteRecursively()
        }
    }

    @Test
    fun `bootstrap verifier maps supported abis and detects hash mismatch or missing file`() {
        assertEquals("aarch64", BootstrapVerifier.mapAbiToTermuxArch("arm64-v8a"))
        assertEquals("arm", BootstrapVerifier.mapAbiToTermuxArch("armeabi-v7a"))
        assertEquals("x86_64", BootstrapVerifier.mapAbiToTermuxArch("x86_64"))
        assertEquals("i686", BootstrapVerifier.mapAbiToTermuxArch("x86"))
        assertNull(BootstrapVerifier.mapAbiToTermuxArch("mips64"))

        val spec = BootstrapVerifier.specForAbi("arm64-v8a")
        assertNotNull(spec)
        assertEquals(64, spec!!.sha256.length)
        assertEquals("ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3", spec.sha256)

        val shaEmpty = BootstrapVerifier.computeSha256(ByteArrayInputStream(ByteArray(0)))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", shaEmpty)

        val tmp = Files.createTempFile("cuya_bs_", ".zip").toFile()
        try {
            tmp.writeBytes("not a real bootstrap".toByteArray())
            val mismatch = BootstrapVerifier.verifyFile(tmp, "arm64-v8a")
            assertFalse(mismatch.valid)
            assertEquals("SHA-256 mismatch", mismatch.detail)
        } finally {
            tmp.delete()
        }
    }
}
