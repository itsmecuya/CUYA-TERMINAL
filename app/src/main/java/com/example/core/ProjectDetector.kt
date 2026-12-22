package com.example.core

import com.example.data.model.DetectedProjectConfig
import com.example.data.model.RuntimeKind
import java.io.File

/**
 * Detects project type and startup entry point from real files on disk.
 * Always falls back cleanly to manual shell configuration when ambiguous.
 */
object ProjectDetector {

    private val portRegex = Regex("""(?:PORT|port)"?\s*[:=]\s*"?(\d{2,5})""")

    fun detect(directory: File): DetectedProjectConfig {
        val safeName = directory.name.ifBlank { "project" }
        val path = directory.absolutePath

        if (!directory.exists() || !directory.isDirectory) {
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.CUSTOM,
                startupCommand = "",
                manifestFile = null,
                confidence = "Manual setup required (directory missing)"
            )
        }

        val packageJson = File(directory, "package.json")
        if (packageJson.isFile) {
            val content = runCatching { packageJson.readText() }.getOrDefault("")
            val hasStartScript = Regex(""""start"\s*:\s*"([^"]+)"""").find(content)
            val mainField = Regex(""""main"\s*:\s*"([^"]+)"""").find(content)?.groupValues?.getOrNull(1)
            val port = extractPort(content) ?: 3000
            val startup = when {
                hasStartScript != null -> "npm start"
                !mainField.isNullOrBlank() -> "node $mainField"
                File(directory, "index.js").isFile -> "node index.js"
                File(directory, "app.js").isFile -> "node app.js"
                File(directory, "server.js").isFile -> "node server.js"
                else -> "node ."
            }
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.NODEJS,
                startupCommand = startup,
                manifestFile = "package.json",
                port = port,
                confidence = if (hasStartScript != null) "Auto-detected (npm start)" else "Auto-detected (Node.js)"
            )
        }

        val requirementsTxt = File(directory, "requirements.txt")
        val pyprojectToml = File(directory, "pyproject.toml")
        if (requirementsTxt.isFile || pyprojectToml.isFile) {
            val manifest = if (pyprojectToml.isFile) "pyproject.toml" else "requirements.txt"
            val entry = listOf("main.py", "bot.py", "app.py", "server.py", "run.py")
                .firstOrNull { File(directory, it).isFile }
            val startup = if (entry != null) "python3 $entry" else "python3 main.py"
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.PYTHON,
                startupCommand = startup,
                manifestFile = manifest,
                port = if (entry == "app.py" || entry == "server.py") 8000 else null,
                confidence = if (entry != null) "Auto-detected ($entry)" else "Partial detection (verify entry point)"
            )
        }

        val composerJson = File(directory, "composer.json")
        if (composerJson.isFile) {
            val entry = listOf("artisan", "index.php", "public/index.php", "server.php")
                .firstOrNull { File(directory, it).isFile }
            val startup = when (entry) {
                "artisan" -> "php artisan serve --host=0.0.0.0 --port=8000"
                null -> "php -S 0.0.0.0:8080"
                else -> "php $entry"
            }
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.PHP,
                startupCommand = startup,
                manifestFile = "composer.json",
                port = 8080,
                confidence = "Auto-detected (Composer / PHP)"
            )
        }

        val gemfile = File(directory, "Gemfile")
        if (gemfile.isFile) {
            val entry = listOf("app.rb", "main.rb", "bot.rb", "config.ru")
                .firstOrNull { File(directory, it).isFile }
            val startup = if (entry == "config.ru") "bundle exec rackup" else "ruby ${entry ?: "app.rb"}"
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.RUBY,
                startupCommand = startup,
                manifestFile = "Gemfile",
                confidence = "Auto-detected (Ruby)"
            )
        }

        val shellScript = directory.listFiles()
            ?.filter { it.isFile && it.extension.equals("sh", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.firstOrNull()
        if (shellScript != null) {
            return DetectedProjectConfig(
                name = safeName,
                path = path,
                runtime = RuntimeKind.SHELL,
                startupCommand = "sh ./${shellScript.name}",
                manifestFile = shellScript.name,
                confidence = "Auto-detected (Shell script)"
            )
        }

        return DetectedProjectConfig(
            name = safeName,
            path = path,
            runtime = RuntimeKind.CUSTOM,
            startupCommand = "",
            manifestFile = null,
            confidence = "Manual configuration required"
        )
    }

    private fun extractPort(text: String): Int? {
        return portRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 }
    }

    fun detectFromFileNames(projectName: String, path: String, fileNames: Set<String>): DetectedProjectConfig {
        val lower = fileNames.map { it.lowercase() }.toSet()
        return when {
            "package.json" in lower -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.NODEJS,
                startupCommand = "npm start",
                manifestFile = "package.json",
                port = 3000
            )
            "pyproject.toml" in lower -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.PYTHON,
                startupCommand = "python3 main.py",
                manifestFile = "pyproject.toml"
            )
            "requirements.txt" in lower -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.PYTHON,
                startupCommand = "python3 main.py",
                manifestFile = "requirements.txt"
            )
            "composer.json" in lower -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.PHP,
                startupCommand = "php -S 0.0.0.0:8080",
                manifestFile = "composer.json",
                port = 8080
            )
            "gemfile" in lower -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.RUBY,
                startupCommand = "ruby app.rb",
                manifestFile = "Gemfile"
            )
            lower.any { it.endsWith(".sh") } -> {
                val script = fileNames.first { it.endsWith(".sh", ignoreCase = true) }
                DetectedProjectConfig(
                    name = projectName,
                    path = path,
                    runtime = RuntimeKind.SHELL,
                    startupCommand = "sh ./$script",
                    manifestFile = script
                )
            }
            else -> DetectedProjectConfig(
                name = projectName,
                path = path,
                runtime = RuntimeKind.CUSTOM,
                startupCommand = "",
                manifestFile = null,
                confidence = "Manual configuration required"
            )
        }
    }
}
