package com.example

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocalShellTermuxBridge
import com.example.core.PendingIpcRegistry
import com.example.core.RuntimeEngineMode
import com.example.core.TermuxCommandResult
import com.example.core.TermuxContracts
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Separated Robolectric integration tests for Termux RUN_COMMAND contracts,
 * anti-replay nonce hardening, credential redaction, engine separation,
 * and honest fallback labeling when Termux is absent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TermuxIntegrationRobolectricTest {

    @After
    fun tearDown() {
        PendingIpcRegistry.clear()
    }

    @Test
    fun `three runtime engine modes stay strictly separated`() {
        assertTrue(RuntimeEngineMode.NATIVE_TERMUX_FORK.isEmbeddedNative)
        assertTrue(RuntimeEngineMode.NATIVE_TERMUX_FORK.isNativeTermux)
        assertTrue(RuntimeEngineMode.NATIVE_TERMUX_FORK.supportsTermuxPackages)

        assertFalse(RuntimeEngineMode.EXTERNAL_TERMUX_IPC.isEmbeddedNative)
        assertFalse(RuntimeEngineMode.EXTERNAL_TERMUX_IPC.isNativeTermux)
        assertTrue(RuntimeEngineMode.EXTERNAL_TERMUX_IPC.supportsTermuxPackages)

        assertFalse(RuntimeEngineMode.ANDROID_POSIX_FALLBACK.isEmbeddedNative)
        assertFalse(RuntimeEngineMode.ANDROID_POSIX_FALLBACK.isNativeTermux)
        assertFalse(RuntimeEngineMode.ANDROID_POSIX_FALLBACK.supportsTermuxPackages)
    }

    @Test
    fun `bridge reports explicit fallback mode and absent native pty when termux not installed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = LocalShellTermuxBridge(context)
        val report = bridge.buildCompatibilityReport()

        assertEquals(RuntimeEngineMode.ANDROID_POSIX_FALLBACK, report.engineMode)
        assertFalse(report.engineMode.isEmbeddedNative)
        assertFalse(report.engineMode.isNativeTermux)
        assertFalse(report.engineMode.supportsTermuxPackages)
        assertFalse(report.embeddedJniPtyAvailable)
        assertFalse(report.termuxInstalled)
        assertFalse(report.runCommandPermissionGranted)
        assertFalse(report.packageIdMatchesTermuxPrefix)
        assertEquals("e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d", TermuxContracts.UPSTREAM_AUDITED_HEAD_SHA)
        assertEquals("29.0.14206865", TermuxContracts.UPSTREAM_NDK_VERSION)
        assertEquals(28, TermuxContracts.UPSTREAM_TARGET_SDK)
        assertTrue(report.engineMode.displayLabel.contains("NOT Termux"))
    }

    @Test
    fun `buildRunCommandIntent populates official extras, redacts label, and issues nonce`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = LocalShellTermuxBridge(context)

        val intent = bridge.buildRunCommandIntent(
            command = "pkg install nodejs",
            workingDir = TermuxContracts.TERMUX_HOME_PATH,
            background = true,
            label = "Run with API_TOKEN=secret123",
            projectId = "proj-1",
            includeResultPendingIntent = true
        )

        assertEquals(TermuxContracts.ACTION_RUN_COMMAND, intent.action)
        assertEquals(TermuxContracts.TERMUX_PACKAGE_NAME, intent.component?.packageName)
        assertEquals(TermuxContracts.RUN_COMMAND_SERVICE_CLASS, intent.component?.className)
        assertEquals("${TermuxContracts.TERMUX_BIN_PATH}/pkg", intent.getStringExtra(TermuxContracts.EXTRA_COMMAND_PATH))
        assertArrayEquals(arrayOf("install", "nodejs"), intent.getStringArrayExtra(TermuxContracts.EXTRA_ARGUMENTS))
        assertEquals(TermuxContracts.TERMUX_HOME_PATH, intent.getStringExtra(TermuxContracts.EXTRA_WORKDIR))
        assertTrue(intent.getBooleanExtra(TermuxContracts.EXTRA_BACKGROUND, false))
        val labelExtra = intent.getStringExtra(TermuxContracts.EXTRA_COMMAND_LABEL).orEmpty()
        assertFalse(labelExtra.contains("secret123"))
        assertTrue(labelExtra.contains("***REDACTED***"))
        assertNotNull(intent.getParcelableExtra(TermuxContracts.EXTRA_PENDING_INTENT, PendingIntent::class.java))
        assertEquals(1, PendingIpcRegistry.activeCount())
    }

    @Test
    fun `buildRunCommandIntent rejects empty command, null bytes, and saf uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = LocalShellTermuxBridge(context)

        assertThrows(IllegalArgumentException::class.java) {
            bridge.buildRunCommandIntent("   ", TermuxContracts.TERMUX_HOME_PATH)
        }
        assertThrows(IllegalArgumentException::class.java) {
            bridge.buildRunCommandIntent("echo hi\u0000bad", TermuxContracts.TERMUX_HOME_PATH)
        }
        assertThrows(IllegalArgumentException::class.java) {
            bridge.buildRunCommandIntent("echo hi", "content://com.android.externalstorage.documents/tree/primary%3ADownload")
        }
    }

    @Test
    fun `pending ipc registry enforces single-use nonce and expiry`() {
        val issued = PendingIpcRegistry.issue(label = "Check", projectId = "p1", nowMillis = 1_000L)
        assertNull(PendingIpcRegistry.consumeAndValidate("forged_nonce", nowMillis = 1_500L))
        assertNotNull(PendingIpcRegistry.consumeAndValidate(issued.nonce, nowMillis = 2_000L))
        // Replay rejected
        assertNull(PendingIpcRegistry.consumeAndValidate(issued.nonce, nowMillis = 2_100L))

        val expiring = PendingIpcRegistry.issue(label = "Late", projectId = "p2", nowMillis = 1_000L)
        assertNull(PendingIpcRegistry.consumeAndValidate(expiring.nonce, nowMillis = 10 * 60 * 1000L))
    }

    @Test
    fun `termux command result parses official bundle and redacts secrets`() {
        val resultBundle = Bundle().apply {
            putString(TermuxContracts.RESULT_STDOUT, "BOT_TOKEN=topsecret99\nv20.11.0\n")
            putString(TermuxContracts.RESULT_STDERR, "Bearer mySecretBearer")
            putInt(TermuxContracts.RESULT_EXIT_CODE, 0)
            putInt(TermuxContracts.RESULT_ERR, 0)
        }
        val callbackIntent = Intent().apply {
            putExtra(TermuxContracts.EXTRA_RESULT_BUNDLE, resultBundle)
        }

        val parsed = TermuxCommandResult.fromIntent(callbackIntent)
        assertNotNull(parsed)
        assertTrue(parsed!!.isSuccess)
        assertFalse(parsed.stdout.contains("topsecret99"))
        assertFalse(parsed.stderr.contains("mySecretBearer"))
        assertTrue(parsed.stdout.contains("***REDACTED***"))
        assertTrue(parsed.stderr.contains("***REDACTED***"))
    }

    @Test
    fun `dispatchToExternalTermux fails gracefully when official termux is not installed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = LocalShellTermuxBridge(context)
        val result = bridge.dispatchToExternalTermux("echo test", TermuxContracts.TERMUX_HOME_PATH)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("not installed") == true)
    }

    private fun <T : Throwable> assertThrows(expected: Class<T>, block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected ${expected.simpleName} to be thrown")
        } catch (t: Throwable) {
            if (!expected.isInstance(t)) throw t
        }
    }
}
