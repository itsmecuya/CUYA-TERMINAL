package com.example.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.CommandExecutionResult
import com.example.data.model.RuntimeStatus
import com.example.supervisor.TermuxCommandResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Clean abstraction between Cuya Terminal Mod UI/Supervisor and the underlying shell engine.
 * In a full fork of https://github.com/termux/termux-app, implement this interface directly
 * on top of TermuxService, TerminalSession, and TerminalView (NATIVE_TERMUX_FORK).
 */
interface TermuxBridge {
    val homeDirectory: File
    val prefixDirectory: File
    val logsDirectory: File
    val activeShellPath: String
    val engineMode: RuntimeEngineMode
    val engineModeLabel: String

    fun isPackageInstalled(packageName: String): Boolean
    fun isRunCommandPermissionGranted(): Boolean
    fun buildCompatibilityReport(): TermuxCompatibilityReport
    fun buildRunCommandIntent(
        command: String,
        workingDir: String,
        background: Boolean = false,
        label: String? = null,
        projectId: String? = null,
        includeResultPendingIntent: Boolean = false
    ): Intent

    fun dispatchToExternalTermux(
        command: String,
        workingDir: String,
        background: Boolean = true,
        label: String = "Cuya Command",
        projectId: String? = null
    ): Result<Unit>

    suspend fun executeCommand(
        command: String,
        workingDir: File = homeDirectory,
        envVars: Map<String, String> = emptyMap(),
        timeoutSeconds: Long = 30L
    ): CommandExecutionResult

    fun startManagedProcess(
        command: String,
        workingDir: File,
        envVars: Map<String, String> = emptyMap()
    ): Process

    suspend fun detectRuntimes(): List<RuntimeStatus>
}

/**
 * Standalone adapter when compiled outside the termux/termux-app multi-module repo.
 * - Uses EXTERNAL_TERMUX_IPC when com.termux is installed and RUN_COMMAND permission is granted.
 * - Falls back explicitly to ANDROID_POSIX_FALLBACK (/system/bin/sh via ProcessBuilder) otherwise,
 *   never pretending to provide Termux bootstrap/pkg/apt or JNI PTY emulation.
 */
class LocalShellTermuxBridge(private val context: Context) : TermuxBridge {

    private val termuxHome = File(TermuxContracts.TERMUX_HOME_PATH)
    private val termuxPrefix = File(TermuxContracts.TERMUX_PREFIX_PATH)

    override val homeDirectory: File by lazy {
        val candidate = if (termuxHome.exists() && termuxHome.canWrite()) {
            termuxHome
        } else {
            File(context.filesDir, "home")
        }
        candidate.mkdirs()
        ensureWorkspaceDirectories(candidate)
        candidate
    }

    override val prefixDirectory: File by lazy {
        if (termuxPrefix.exists() && termuxPrefix.canRead()) {
            termuxPrefix
        } else {
            File(context.filesDir, "usr").apply { mkdirs() }
        }
    }

    override val logsDirectory: File by lazy {
        File(context.filesDir, "logs").apply { mkdirs() }
    }

    override val activeShellPath: String
        get() = listOf(
            File(prefixDirectory, "bin/bash"),
            File(termuxPrefix, "bin/bash"),
            File("/system/bin/sh"),
            File("/bin/sh")
        ).firstOrNull { it.exists() && it.canExecute() }?.absolutePath ?: "/system/bin/sh"

    override val engineMode: RuntimeEngineMode
        get() = when {
            isEmbeddedTermuxAvailable() -> RuntimeEngineMode.NATIVE_TERMUX_FORK
            isPackageInstalled(TermuxContracts.TERMUX_PACKAGE_NAME) &&
                isRunCommandPermissionGranted() -> RuntimeEngineMode.EXTERNAL_TERMUX_IPC
            else -> RuntimeEngineMode.ANDROID_POSIX_FALLBACK
        }

    override val engineModeLabel: String
        get() = engineMode.displayLabel

    private fun isEmbeddedTermuxAvailable(): Boolean {
        return runCatching {
            Class.forName("com.termux.terminal.TerminalSession")
            Class.forName("com.termux.view.TerminalView")
            true
        }.getOrDefault(false)
    }

    private fun ensureWorkspaceDirectories(home: File) {
        File(home, "projects").mkdirs()
        File(home, "scripts").mkdirs()
        File(home, "backups").mkdirs()
        val readme = File(home, "README.txt")
        if (!readme.exists()) {
            readme.writeText(
                "CUYA TERMINAL MOD — Local Workspace\n" +
                    "Engine: ${engineMode.displayLabel}\n" +
                    "Home:   ${home.absolutePath}\n" +
                    "Shell:  $activeShellPath\n\n" +
                    "NOTE: This workspace uses fallback /system/bin/sh unless built inside\n" +
                    "the official termux/termux-app fork or linked via Termux RUN_COMMAND.\n"
            )
        }
    }

    override fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun isRunCommandPermissionGranted(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            TermuxContracts.PERMISSION_RUN_COMMAND
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun buildCompatibilityReport(): TermuxCompatibilityReport {
        val targetSdk = context.applicationInfo.targetSdkVersion
        val termuxInstalled = isPackageInstalled(TermuxContracts.TERMUX_PACKAGE_NAME)
        val embedded = isEmbeddedTermuxAvailable()
        return TermuxCompatibilityReport(
            engineMode = engineMode,
            termuxInstalled = termuxInstalled,
            termuxApiInstalled = isPackageInstalled(TermuxContracts.TERMUX_API_PACKAGE_NAME),
            termuxBootInstalled = isPackageInstalled(TermuxContracts.TERMUX_BOOT_PACKAGE_NAME),
            runCommandPermissionGranted = isRunCommandPermissionGranted(),
            termuxHomeReadable = termuxHome.exists() && termuxHome.canRead(),
            termuxHomeWritable = termuxHome.exists() && termuxHome.canWrite(),
            termuxPrefixAccessible = termuxPrefix.exists() && termuxPrefix.canRead(),
            embeddedJniPtyAvailable = embedded,
            embeddedBootstrapAvailable = File(prefixDirectory, "bin/pkg").exists() ||
                File(termuxPrefix, "bin/pkg").exists(),
            packageIdMatchesTermuxPrefix = context.packageName == TermuxContracts.TERMUX_PACKAGE_NAME,
            appTargetSdk = targetSdk,
            // Android 10+ (targetSdk >= 29) enforces W^X and blocks execve() on app data dir binaries
            execveTargetSdkWarning = targetSdk >= 29
        )
    }

    override fun buildRunCommandIntent(
        command: String,
        workingDir: String,
        background: Boolean,
        label: String?,
        projectId: String?,
        includeResultPendingIntent: Boolean
    ): Intent {
        val cleaned = command.trim()
        require(cleaned.isNotEmpty() && !cleaned.contains('\u0000')) {
            "Command must be non-empty and free of null bytes."
        }
        require(!workingDir.trim().startsWith("content://", ignoreCase = true)) {
            "SAF content:// URI cannot be passed as Termux RUN_COMMAND working directory."
        }

        val parts = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        val executable = parts.firstOrNull() ?: "${TermuxContracts.TERMUX_BIN_PATH}/sh"
        val resolvedExec = if (executable.startsWith("/")) executable else "${TermuxContracts.TERMUX_BIN_PATH}/$executable"
        val args = if (parts.size > 1) parts.drop(1).toTypedArray() else emptyArray()
        val safeLabel = label?.let { EnvRedactor.redact(it) }

        return Intent(TermuxContracts.ACTION_RUN_COMMAND).apply {
            setClassName(TermuxContracts.TERMUX_PACKAGE_NAME, TermuxContracts.RUN_COMMAND_SERVICE_CLASS)
            putExtra(TermuxContracts.EXTRA_COMMAND_PATH, resolvedExec)
            putExtra(TermuxContracts.EXTRA_ARGUMENTS, args)
            putExtra(TermuxContracts.EXTRA_WORKDIR, workingDir)
            putExtra(TermuxContracts.EXTRA_BACKGROUND, background)
            if (!background) {
                putExtra(TermuxContracts.EXTRA_SESSION_ACTION, TermuxContracts.SESSION_ACTION_SWITCH_NEW_AND_OPEN)
            }
            if (!safeLabel.isNullOrBlank()) {
                putExtra(TermuxContracts.EXTRA_COMMAND_LABEL, safeLabel)
            }
            if (includeResultPendingIntent) {
                val nonceEntry = PendingIpcRegistry.issue(safeLabel ?: executable, projectId)
                val callbackIntent = Intent(context, TermuxCommandResultReceiver::class.java).apply {
                    putExtra(TermuxContracts.EXTRA_CALLBACK_NONCE, nonceEntry.nonce)
                    putExtra(TermuxCommandResultReceiver.EXTRA_LABEL, nonceEntry.label)
                    if (!projectId.isNullOrBlank()) {
                        putExtra(TermuxCommandResultReceiver.EXTRA_PROJECT_ID, projectId)
                    }
                }
                val flags = PendingIntent.FLAG_ONE_SHOT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_MUTABLE
                } else {
                    0
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
                    callbackIntent,
                    flags
                )
                putExtra(TermuxContracts.EXTRA_PENDING_INTENT, pending)
            }
        }
    }

    override fun dispatchToExternalTermux(
        command: String,
        workingDir: String,
        background: Boolean,
        label: String,
        projectId: String?
    ): Result<Unit> = runCatching {
        if (!isPackageInstalled(TermuxContracts.TERMUX_PACKAGE_NAME)) {
            throw IllegalStateException("Official Termux (com.termux) is not installed on this device.")
        }
        if (!isRunCommandPermissionGranted()) {
            throw SecurityException("Grant 'com.termux.permission.RUN_COMMAND' in App Settings and enable allow-external-apps=true in ~/.termux/termux.properties.")
        }
        val safeWorkDir = when {
            workingDir.startsWith(TermuxContracts.TERMUX_HOME_PATH) -> workingDir
            workingDir.startsWith("content://", ignoreCase = true) ->
                throw IllegalArgumentException("Cannot dispatch SAF content:// URI as Termux working directory.")
            else -> TermuxContracts.TERMUX_HOME_PATH
        }
        val intent = buildRunCommandIntent(
            command = command,
            workingDir = safeWorkDir,
            background = background,
            label = label,
            projectId = projectId,
            includeResultPendingIntent = true
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    override fun startManagedProcess(
        command: String,
        workingDir: File,
        envVars: Map<String, String>
    ): Process {
        if (!workingDir.exists()) {
            workingDir.mkdirs()
        }
        val builder = ProcessBuilder(activeShellPath, "-c", command)
            .directory(workingDir)
            .redirectErrorStream(true)

        val env = builder.environment()
        env["HOME"] = homeDirectory.absolutePath
        env["PREFIX"] = prefixDirectory.absolutePath
        val existingPath = env["PATH"] ?: "/system/bin:/system/xbin"
        val termuxBin = File(prefixDirectory, "bin").absolutePath
        env["PATH"] = if (existingPath.contains(termuxBin)) existingPath else "$termuxBin:$existingPath"
        env["TERM"] = "xterm-256color"
        envVars.forEach { (k, v) -> env[k] = v }

        return builder.start()
    }

    override suspend fun executeCommand(
        command: String,
        workingDir: File,
        envVars: Map<String, String>,
        timeoutSeconds: Long
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        try {
            val safeDir = if (workingDir.exists() && workingDir.isDirectory) workingDir else homeDirectory
            val builder = ProcessBuilder(activeShellPath, "-c", command)
                .directory(safeDir)
            val env = builder.environment()
            env["HOME"] = homeDirectory.absolutePath
            env["PREFIX"] = prefixDirectory.absolutePath
            val existingPath = env["PATH"] ?: "/system/bin:/system/xbin"
            val termuxBin = File(prefixDirectory, "bin").absolutePath
            env["PATH"] = if (existingPath.contains(termuxBin)) existingPath else "$termuxBin:$existingPath"
            env["TERM"] = "xterm-256color"
            envVars.forEach { (k, v) -> env[k] = v }

            val process = builder.start()
            val stdoutBuilder = StringBuilder()
            val stderrBuilder = StringBuilder()

            val stdoutThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.take(500).forEach { stdoutBuilder.appendLine(it) }
                }
            }
            val stderrThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                    lines.take(200).forEach { stderrBuilder.appendLine(it) }
                }
            }
            stdoutThread.start()
            stderrThread.start()

            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                stderrBuilder.appendLine("Command timed out after ${timeoutSeconds}s.")
            }
            stdoutThread.join(1000)
            stderrThread.join(1000)

            val exitCode = if (finished) process.exitValue() else 124
            CommandExecutionResult(
                command = command,
                stdout = stdoutBuilder.toString().trimEnd(),
                stderr = stderrBuilder.toString().trimEnd(),
                exitCode = exitCode,
                durationMillis = System.currentTimeMillis() - started,
                shellUsed = activeShellPath
            )
        } catch (e: Exception) {
            CommandExecutionResult(
                command = command,
                stdout = "",
                stderr = e.message ?: "Execution failed",
                exitCode = 1,
                durationMillis = System.currentTimeMillis() - started,
                shellUsed = activeShellPath
            )
        }
    }

    override suspend fun detectRuntimes(): List<RuntimeStatus> = withContext(Dispatchers.IO) {
        val specs = listOf(
            RuntimeSpec("nodejs", "Node.js", "node", "node -v", "pkg install nodejs", "pkg upgrade nodejs", "Languages"),
            RuntimeSpec("npm", "npm", "npm", "npm -v", "pkg install nodejs", "npm install -g npm@latest", "Package Tools"),
            RuntimeSpec("python", "Python", "python3", "python3 --version", "pkg install python", "pkg upgrade python", "Languages"),
            RuntimeSpec("pip", "pip", "pip", "pip --version", "pkg install python", "pip install --upgrade pip", "Package Tools"),
            RuntimeSpec("git", "Git", "git", "git --version", "pkg install git", "pkg upgrade git", "Dev Tools"),
            RuntimeSpec("ffmpeg", "FFmpeg", "ffmpeg", "ffmpeg -version | head -n 1", "pkg install ffmpeg", "pkg upgrade ffmpeg", "Media"),
            RuntimeSpec("php", "PHP", "php", "php -v | head -n 1", "pkg install php", "pkg upgrade php", "Languages"),
            RuntimeSpec("ruby", "Ruby", "ruby", "ruby -v", "pkg install ruby", "pkg upgrade ruby", "Languages"),
            RuntimeSpec("java", "Java", "java", "java -version 2>&1 | head -n 1", "pkg install openjdk-17", "pkg upgrade openjdk-17", "Languages"),
            RuntimeSpec("perl", "Perl", "perl", "perl -v | grep -m1 version", "pkg install perl", "pkg upgrade perl", "Languages"),
            RuntimeSpec("tmux", "tmux", "tmux", "tmux -V", "pkg install tmux", "pkg upgrade tmux", "Terminal"),
            RuntimeSpec("ssh", "OpenSSH", "ssh", "ssh -V 2>&1", "pkg install openssh", "pkg upgrade openssh", "Networking"),
            RuntimeSpec("pkg", "Termux pkg", "pkg", "pkg --help 2>&1 | head -n 1", "Requires Termux Bootstrap", "pkg update && pkg upgrade", "Termux Core"),
            RuntimeSpec("apt", "APT", "apt", "apt --version | head -n 1", "Requires Termux Bootstrap", "apt update && apt upgrade", "Termux Core")
        )

        specs.map { spec ->
            val path = locateBinary(spec.binaryName)
            val version = if (path != null) {
                val res = executeCommand(spec.versionCmd, timeoutSeconds = 5L)
                val out = (res.stdout.ifBlank { res.stderr }).lineSequence().firstOrNull()?.trim().orEmpty()
                out.ifBlank { "Installed" }
            } else if (spec.id == "pkg" || spec.id == "apt") {
                "Unavailable (requires Termux bootstrap)"
            } else {
                "Not detected in ${activeShellPath.substringAfterLast('/')}"
            }
            RuntimeStatus(
                id = spec.id,
                name = spec.name,
                binaryName = spec.binaryName,
                installed = path != null,
                version = version,
                resolvedPath = path,
                installCommand = spec.installCmd,
                updateCommand = spec.updateCmd,
                category = spec.category
            )
        }
    }

    private fun locateBinary(binaryName: String): String? {
        val searchDirs = listOf(
            File(prefixDirectory, "bin"),
            File(termuxPrefix, "bin"),
            File("/system/bin"),
            File("/system/xbin"),
            File("/usr/bin"),
            File("/bin")
        )
        return searchDirs
            .map { File(it, binaryName) }
            .firstOrNull { it.exists() && it.canExecute() }
            ?.absolutePath
    }

    private data class RuntimeSpec(
        val id: String,
        val name: String,
        val binaryName: String,
        val versionCmd: String,
        val installCmd: String,
        val updateCmd: String,
        val category: String
    )
}
