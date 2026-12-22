package com.example.data.model

enum class SessionStatus(val label: String) {
    STOPPED("STOPPED"),
    STARTING("STARTING"),
    RUNNING("RUNNING"),
    STOPPING("STOPPING"),
    RESTARTING("RESTARTING"),
    CRASHED("CRASHED"),
    ERROR("ERROR");

    val isActive: Boolean
        get() = this == RUNNING || this == STARTING || this == RESTARTING || this == STOPPING

    companion object {
        fun fromName(value: String): SessionStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STOPPED
    }
}

enum class RestartPolicy(val label: String) {
    NEVER("Never"),
    ON_FAILURE("On Failure"),
    ALWAYS("Always");

    companion object {
        fun fromName(value: String): RestartPolicy =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ON_FAILURE
    }
}

enum class RuntimeKind(val label: String, val installHint: String) {
    NODEJS("Node.js", "pkg install nodejs"),
    PYTHON("Python", "pkg install python"),
    PHP("PHP", "pkg install php"),
    RUBY("Ruby", "pkg install ruby"),
    PERL("Perl", "pkg install perl"),
    JAVA("Java", "pkg install openjdk-17"),
    SHELL("Shell", "Built-in POSIX shell (pkg install bash zsh)"),
    CUSTOM("Custom", "Configure startup command manually");

    companion object {
        fun fromName(value: String): RuntimeKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SHELL
    }
}

enum class ActivityType {
    COMMAND,
    PROJECT,
    PROCESS,
    RECOVERY,
    FILE,
    SYSTEM
}

data class DetectedProjectConfig(
    val name: String,
    val path: String,
    val runtime: RuntimeKind,
    val startupCommand: String,
    val manifestFile: String?,
    val port: Int? = null,
    val confidence: String = "Auto-detected"
)

data class RuntimeStatus(
    val id: String,
    val name: String,
    val binaryName: String,
    val installed: Boolean,
    val version: String,
    val resolvedPath: String?,
    val installCommand: String,
    val updateCommand: String,
    val category: String
)

data class SystemTelemetry(
    val cpuCores: Int,
    val cpuLoadPercent: Float?,
    val cpuNote: String,
    val ramUsedBytes: Long,
    val ramTotalBytes: Long,
    val storageUsedBytes: Long,
    val storageTotalBytes: Long,
    val deviceModel: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abi: String,
    val uptimeMillis: Long,
    val termuxInstalled: Boolean,
    val termuxApiInstalled: Boolean,
    val termuxBootInstalled: Boolean,
    val activeShellPath: String,
    val engineModeLabel: String,
    val sampledAtMillis: Long
) {
    val ramPercent: Float
        get() = if (ramTotalBytes > 0) (ramUsedBytes.toFloat() / ramTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val storagePercent: Float
        get() = if (storageTotalBytes > 0) (storageUsedBytes.toFloat() / storageTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val canRead: Boolean,
    val canWrite: Boolean,
    val isHidden: Boolean
)

data class TerminalTab(
    val id: String,
    val title: String,
    val workingDir: String,
    val lines: List<TerminalLine> = emptyList(),
    val isRunningCommand: Boolean = false,
    val lastExitCode: Int? = null
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val isError: Boolean = false,
    val isCommand: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class CommandExecutionResult(
    val command: String,
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMillis: Long,
    val shellUsed: String
)

data class CommandPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val command: String,
    val isDestructive: Boolean = false,
    val confirmationMessage: String? = null
)
