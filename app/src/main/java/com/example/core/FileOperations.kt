package com.example.core

import com.example.data.model.FileItem
import java.io.File
import java.io.IOException

/**
 * Safe real filesystem operations for the integrated Visual File Explorer.
 */
object FileOperations {

    const val MAX_PREVIEW_BYTES = 128 * 1024L

    fun listDirectory(directory: File, showHidden: Boolean = false): Result<List<FileItem>> = runCatching {
        if (!directory.exists()) throw IOException("Directory does not exist: ${directory.absolutePath}")
        if (!directory.isDirectory) throw IOException("Not a directory: ${directory.absolutePath}")
        val children = directory.listFiles()
            ?: throw IOException("Access denied or unreadable directory: ${directory.absolutePath}")

        children
            .filter { showHidden || !it.name.startsWith(".") }
            .map { file ->
                FileItem(
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    lastModifiedMillis = file.lastModified(),
                    canRead = file.canRead(),
                    canWrite = file.canWrite(),
                    isHidden = file.isHidden || file.name.startsWith(".")
                )
            }
            .sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun breadcrumbs(currentPath: String, rootPath: String): List<Pair<String, String>> {
        val normalizedRoot = rootPath.trimEnd('/')
        val normalizedCurrent = currentPath.trimEnd('/')
        if (normalizedCurrent == normalizedRoot) {
            return listOf("home" to normalizedRoot)
        }
        val crumbs = mutableListOf<Pair<String, String>>()
        if (normalizedCurrent.startsWith(normalizedRoot)) {
            crumbs += "home" to normalizedRoot
            val relative = normalizedCurrent.removePrefix(normalizedRoot).trim('/')
            var acc = normalizedRoot
            relative.split('/').filter { it.isNotBlank() }.forEach { segment ->
                acc = "$acc/$segment"
                crumbs += segment to acc
            }
        } else {
            crumbs += "/" to "/"
            var acc = ""
            normalizedCurrent.trim('/').split('/').filter { it.isNotBlank() }.forEach { segment ->
                acc = "$acc/$segment"
                crumbs += segment to acc
            }
        }
        return crumbs
    }

    fun createDirectory(parent: File, name: String): Result<File> = runCatching {
        val trimmed = validateFileName(name)
        val target = File(parent, trimmed)
        if (target.exists()) throw IOException("Already exists: $trimmed")
        if (!target.mkdirs()) throw IOException("Unable to create folder: $trimmed")
        target
    }

    fun createFile(parent: File, name: String, content: String = ""): Result<File> = runCatching {
        val trimmed = validateFileName(name)
        val target = File(parent, trimmed)
        if (target.exists()) throw IOException("Already exists: $trimmed")
        target.writeText(content)
        target
    }

    fun rename(source: File, newName: String): Result<File> = runCatching {
        val trimmed = validateFileName(newName)
        val target = File(source.parentFile ?: throw IOException("No parent directory"), trimmed)
        if (target.exists()) throw IOException("Target already exists: $trimmed")
        if (!source.renameTo(target)) throw IOException("Rename failed for ${source.name}")
        target
    }

    fun copy(source: File, destinationDir: File): Result<File> = runCatching {
        if (!destinationDir.isDirectory) throw IOException("Destination is not a directory")
        val target = uniqueDestination(destinationDir, source.name)
        if (source.isDirectory) {
            source.copyRecursively(target, overwrite = false)
        } else {
            source.copyTo(target, overwrite = false)
        }
        target
    }

    fun move(source: File, destinationDir: File): Result<File> = runCatching {
        if (!destinationDir.isDirectory) throw IOException("Destination is not a directory")
        val target = uniqueDestination(destinationDir, source.name)
        if (source.renameTo(target)) {
            target
        } else {
            if (source.isDirectory) {
                source.copyRecursively(target, overwrite = false)
                if (!source.deleteRecursively()) throw IOException("Moved copy succeeded but failed to remove source")
            } else {
                source.copyTo(target, overwrite = false)
                if (!source.delete()) throw IOException("Moved copy succeeded but failed to remove source")
            }
            target
        }
    }

    fun delete(target: File): Result<Unit> = runCatching {
        if (!target.exists()) throw IOException("File does not exist: ${target.name}")
        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
        if (!deleted) throw IOException("Failed to delete ${target.name}")
    }

    fun readPreview(file: File): Result<String> = runCatching {
        if (!file.isFile) throw IOException("Not a readable file")
        val bytes = file.inputStream().use { input ->
            val buf = ByteArray(MAX_PREVIEW_BYTES.toInt())
            val read = input.read(buf)
            if (read <= 0) ByteArray(0) else buf.copyOf(read)
        }
        val text = bytes.toString(Charsets.UTF_8)
        if (file.length() > MAX_PREVIEW_BYTES) {
            "$text\n\n... [truncated at ${MAX_PREVIEW_BYTES / 1024} KB]"
        } else {
            text
        }
    }

    fun writeTextFile(file: File, content: String): Result<Unit> = runCatching {
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    fun validateFileName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("Name cannot be empty")
        if (trimmed == "." || trimmed == "..") throw IllegalArgumentException("Invalid name")
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) {
            throw IllegalArgumentException("Name cannot contain path separators")
        }
        return trimmed
    }

    private fun uniqueDestination(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dotIndex = name.lastIndexOf('.')
        val base = if (dotIndex > 0) name.substring(0, dotIndex) else name
        val ext = if (dotIndex > 0) name.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_copy$counter$ext")
            counter++
        }
        return candidate
    }
}
