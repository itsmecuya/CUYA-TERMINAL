package com.example

import com.example.core.CommandPresets
import com.example.core.EnvRedactor
import com.example.core.FileOperations
import com.example.core.ProjectDetector
import com.example.data.model.RestartPolicy
import com.example.data.model.RuntimeKind
import com.example.data.model.SessionStatus
import com.example.supervisor.BackoffPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CuyaCoreUnitTest {

    @Test
    fun `project detector identifies nodejs package json with start script and port`() {
        val dir = Files.createTempDirectory("cuya_node_").toFile()
        try {
            File(dir, "package.json").writeText(
                """{"name":"bot","scripts":{"start":"node index.js"},"port":4500}"""
            )
            val detected = ProjectDetector.detect(dir)
            assertEquals(RuntimeKind.NODEJS, detected.runtime)
            assertEquals("npm start", detected.startupCommand)
            assertEquals("package.json", detected.manifestFile)
            assertEquals(4500, detected.port)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `project detector identifies python composer gemfile shell and manual fallback`() {
        val pyDir = Files.createTempDirectory("cuya_py_").toFile()
        val phpDir = Files.createTempDirectory("cuya_php_").toFile()
        val rbDir = Files.createTempDirectory("cuya_rb_").toFile()
        val shDir = Files.createTempDirectory("cuya_sh_").toFile()
        val emptyDir = Files.createTempDirectory("cuya_empty_").toFile()
        try {
            File(pyDir, "requirements.txt").writeText("requests\n")
            File(pyDir, "bot.py").writeText("print('ok')")
            assertEquals(RuntimeKind.PYTHON, ProjectDetector.detect(pyDir).runtime)
            assertEquals("python3 bot.py", ProjectDetector.detect(pyDir).startupCommand)

            File(phpDir, "composer.json").writeText("{}")
            assertEquals(RuntimeKind.PHP, ProjectDetector.detect(phpDir).runtime)

            File(rbDir, "Gemfile").writeText("source 'https://rubygems.org'")
            assertEquals(RuntimeKind.RUBY, ProjectDetector.detect(rbDir).runtime)

            File(shDir, "start.sh").writeText("#!/bin/sh\necho hi")
            val shDetected = ProjectDetector.detect(shDir)
            assertEquals(RuntimeKind.SHELL, shDetected.runtime)
            assertEquals("sh ./start.sh", shDetected.startupCommand)

            val emptyDetected = ProjectDetector.detect(emptyDir)
            assertEquals(RuntimeKind.CUSTOM, emptyDetected.runtime)
            assertEquals("", emptyDetected.startupCommand)
        } finally {
            listOf(pyDir, phpDir, rbDir, shDir, emptyDir).forEach { it.deleteRecursively() }
        }
    }

    @Test
    fun `backoff policy computes bounded exponential delays and guards restarts`() {
        assertEquals(2_000L, BackoffPolicy.calculateDelayMs(1))
        assertEquals(4_000L, BackoffPolicy.calculateDelayMs(2))
        assertEquals(8_000L, BackoffPolicy.calculateDelayMs(3))
        assertEquals(60_000L, BackoffPolicy.calculateDelayMs(10))

        assertTrue(
            BackoffPolicy.shouldAutoRestart(
                policy = RestartPolicy.ON_FAILURE,
                userRequestedStop = false,
                exitCode = 1,
                currentRestartCount = 0,
                maxRestarts = 3,
                autoRecoveryEnabled = true
            )
        )
        assertFalse(
            BackoffPolicy.shouldAutoRestart(
                policy = RestartPolicy.ON_FAILURE,
                userRequestedStop = false,
                exitCode = 0,
                currentRestartCount = 0,
                maxRestarts = 3,
                autoRecoveryEnabled = true
            )
        )
        assertFalse(
            BackoffPolicy.shouldAutoRestart(
                policy = RestartPolicy.ALWAYS,
                userRequestedStop = true,
                exitCode = 1,
                currentRestartCount = 0,
                maxRestarts = 3,
                autoRecoveryEnabled = true
            )
        )
        assertFalse(
            BackoffPolicy.shouldAutoRestart(
                policy = RestartPolicy.ALWAYS,
                userRequestedStop = false,
                exitCode = 1,
                currentRestartCount = 3,
                maxRestarts = 3,
                autoRecoveryEnabled = true
            )
        )
        assertFalse(
            BackoffPolicy.shouldAutoRestart(
                policy = RestartPolicy.NEVER,
                userRequestedStop = false,
                exitCode = 1,
                currentRestartCount = 0,
                maxRestarts = 3,
                autoRecoveryEnabled = true
            )
        )
    }

    @Test
    fun `duplicate process prevention and state transitions`() {
        assertTrue(BackoffPolicy.canStart(SessionStatus.STOPPED, hasActiveHandle = false))
        assertTrue(BackoffPolicy.canStart(SessionStatus.CRASHED, hasActiveHandle = false))
        assertFalse(BackoffPolicy.canStart(SessionStatus.RUNNING, hasActiveHandle = false))
        assertFalse(BackoffPolicy.canStart(SessionStatus.STOPPED, hasActiveHandle = true))

        assertTrue(BackoffPolicy.isValidTransition(SessionStatus.STOPPED, SessionStatus.STARTING))
        assertTrue(BackoffPolicy.isValidTransition(SessionStatus.STARTING, SessionStatus.RUNNING))
        assertTrue(BackoffPolicy.isValidTransition(SessionStatus.RUNNING, SessionStatus.CRASHED))
        assertFalse(BackoffPolicy.isValidTransition(SessionStatus.STOPPED, SessionStatus.RUNNING))
    }

    @Test
    fun `env redactor masks secrets and parses valid key values`() {
        val raw = "PORT=3000\nAPI_TOKEN=supersecret123\n# comment\nINVALID"
        val parsed = EnvRedactor.parseEnvVars(raw)
        assertEquals(mapOf("PORT" to "3000", "API_TOKEN" to "supersecret123"), parsed)

        val redacted = EnvRedactor.redact("Running with API_TOKEN=supersecret123 and Bearer abcDEF123")
        assertFalse(redacted.contains("supersecret123"))
        assertFalse(redacted.contains("abcDEF123"))
        assertTrue(redacted.contains("***REDACTED***"))
    }

    @Test
    fun `command validation detects empty and destructive commands`() {
        assertNotNull(CommandPresets.validateCustomCommand("", "ls"))
        assertNotNull(CommandPresets.validateCustomCommand("List", ""))
        assertNull(CommandPresets.validateCustomCommand("List", "ls -la"))
        assertTrue(CommandPresets.isPotentiallyDestructive("rm -rf node_modules"))
        assertFalse(CommandPresets.isPotentiallyDestructive("npm start"))
    }

    @Test
    fun `file operations support create rename copy move preview and delete`() {
        val root = Files.createTempDirectory("cuya_fs_").toFile()
        try {
            val sub = FileOperations.createDirectory(root, "app").getOrThrow()
            val file = FileOperations.createFile(sub, "index.js", "console.log('hi')").getOrThrow()
            val renamed = FileOperations.rename(file, "main.js").getOrThrow()
            assertEquals("main.js", renamed.name)

            val copied = FileOperations.copy(renamed, root).getOrThrow()
            assertTrue(copied.exists())

            val preview = FileOperations.readPreview(copied).getOrThrow()
            assertEquals("console.log('hi')", preview)

            val crumbs = FileOperations.breadcrumbs(sub.absolutePath, root.absolutePath)
            assertEquals(listOf("home", "app"), crumbs.map { it.first })

            val movedDir = FileOperations.createDirectory(root, "archive").getOrThrow()
            val moved = FileOperations.move(copied, movedDir).getOrThrow()
            assertTrue(moved.exists())

            assertTrue(FileOperations.createFile(root, "../bad.txt").isFailure)
            assertTrue(FileOperations.delete(movedDir).isSuccess)
            assertFalse(movedDir.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
