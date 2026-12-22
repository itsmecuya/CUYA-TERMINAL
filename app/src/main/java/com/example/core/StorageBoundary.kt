package com.example.core

import java.io.File

/**
 * Classifies storage paths accurately so the app never confuses Android SAF content:// URIs
 * with direct POSIX filesystem paths required by Termux / shell processes.
 */
enum class StorageBoundaryKind(
    val label: String,
    val supportsDirectPosixExec: Boolean,
    val description: String
) {
    TERMUX_PRIVATE_HOME(
        label = "TERMUX HOME",
        supportsDirectPosixExec = true,
        description = "Official Termux private home directory (requires shared UID or embedded fork)."
    ),
    APP_PRIVATE_HOME(
        label = "APP HOME",
        supportsDirectPosixExec = true,
        description = "App-private workspace directory accessible directly by Cuya."
    ),
    SHARED_STORAGE(
        label = "SHARED",
        supportsDirectPosixExec = false,
        description = "Shared Android storage. Execution may be blocked by noexec/Scoped Storage."
    ),
    SAF_CONTENT_URI(
        label = "SAF URI",
        supportsDirectPosixExec = false,
        description = "Storage Access Framework URI (content://). Cannot be used directly as a shell working directory."
    ),
    SYSTEM_OR_OTHER(
        label = "SYSTEM PATH",
        supportsDirectPosixExec = false,
        description = "System or external filesystem path; subject to SELinux and POSIX permissions."
    )
}

data class PathInspection(
    val rawPath: String,
    val boundary: StorageBoundaryKind,
    val exists: Boolean,
    val isDirectory: Boolean,
    val canRead: Boolean,
    val canWrite: Boolean,
    val note: String
)

object StorageBoundary {

    fun classify(path: String, appHomePath: String): StorageBoundaryKind {
        val trimmed = path.trim()
        if (trimmed.startsWith("content://", ignoreCase = true)) {
            return StorageBoundaryKind.SAF_CONTENT_URI
        }
        val normTermux = TermuxContracts.TERMUX_HOME_PATH.trimEnd('/')
        val normTermuxPrefix = TermuxContracts.TERMUX_PREFIX_PATH.trimEnd('/')
        val normApp = appHomePath.trimEnd('/')

        return when {
            trimmed == normTermux || trimmed.startsWith("$normTermux/") ||
                trimmed == normTermuxPrefix || trimmed.startsWith("$normTermuxPrefix/") -> {
                StorageBoundaryKind.TERMUX_PRIVATE_HOME
            }
            normApp.isNotBlank() && (trimmed == normApp || trimmed.startsWith("$normApp/")) -> {
                StorageBoundaryKind.APP_PRIVATE_HOME
            }
            trimmed.startsWith("/storage/") || trimmed.startsWith("/sdcard") -> {
                StorageBoundaryKind.SHARED_STORAGE
            }
            else -> StorageBoundaryKind.SYSTEM_OR_OTHER
        }
    }

    fun inspect(path: String, appHomePath: String): PathInspection {
        val boundary = classify(path, appHomePath)
        if (boundary == StorageBoundaryKind.SAF_CONTENT_URI) {
            return PathInspection(
                rawPath = path,
                boundary = boundary,
                exists = true,
                isDirectory = true,
                canRead = true,
                canWrite = false,
                note = "SAF content:// URIs are document tree references, not POSIX paths. Copy/import files into workspace home before running shell scripts."
            )
        }
        val file = File(path)
        val exists = file.exists()
        val isDir = file.isDirectory
        val readable = file.canRead()
        val writable = file.canWrite()
        val note = when {
            !exists -> "Directory does not exist on local filesystem."
            !isDir -> "Target path is a file, not a directory."
            !readable -> "Directory is not readable under current Android UID / SELinux boundary."
            !writable && boundary == StorageBoundaryKind.TERMUX_PRIVATE_HOME ->
                "Termux home is not writable by this UID. Use RUN_COMMAND IPC or embed Cuya inside the termux-app fork."
            boundary == StorageBoundaryKind.SHARED_STORAGE ->
                "Android shared storage is mounted noexec; move scripts to home for direct execution."
            else -> "Ready for execution."
        }
        return PathInspection(
            rawPath = path,
            boundary = boundary,
            exists = exists,
            isDirectory = isDir,
            canRead = readable,
            canWrite = writable,
            note = note
        )
    }
}
