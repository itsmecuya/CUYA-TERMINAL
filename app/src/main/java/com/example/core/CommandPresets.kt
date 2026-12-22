package com.example.core

import com.example.data.db.ProjectEntity
import com.example.data.model.CommandPreset
import com.example.data.model.RuntimeKind

/**
 * Generates One-Click Command Center preset actions tailored to the project runtime.
 * Commands execute through the real shell engine (never mocked).
 */
object CommandPresets {

    fun forProject(project: ProjectEntity): List<CommandPreset> {
        val runtime = RuntimeKind.fromName(project.runtime)
        val installCmd = when (runtime) {
            RuntimeKind.NODEJS -> "npm install"
            RuntimeKind.PYTHON -> "pip install -r requirements.txt"
            RuntimeKind.PHP -> "composer install"
            RuntimeKind.RUBY -> "bundle install"
            RuntimeKind.JAVA -> "./gradlew build"
            else -> "ls -la"
        }
        val updateCmd = when (runtime) {
            RuntimeKind.NODEJS -> "npm update"
            RuntimeKind.PYTHON -> "pip install --upgrade -r requirements.txt"
            RuntimeKind.PHP -> "composer update"
            RuntimeKind.RUBY -> "bundle update"
            else -> "echo 'No dependency updater configured for ${runtime.label}'"
        }
        val checkCmd = when (runtime) {
            RuntimeKind.NODEJS -> "node -v && npm -v"
            RuntimeKind.PYTHON -> "python3 --version && pip --version"
            RuntimeKind.PHP -> "php -v"
            RuntimeKind.RUBY -> "ruby -v"
            RuntimeKind.PERL -> "perl -v | head -n 2"
            RuntimeKind.JAVA -> "java -version"
            else -> "sh --version 2>&1 || uname -a"
        }
        val repairCmd = when (runtime) {
            RuntimeKind.NODEJS -> "rm -rf node_modules && npm install"
            RuntimeKind.PYTHON -> "pip install --force-reinstall -r requirements.txt"
            RuntimeKind.PHP -> "rm -rf vendor && composer install"
            else -> checkCmd
        }
        val clearCacheCmd = when (runtime) {
            RuntimeKind.NODEJS -> "npm cache clean --force"
            RuntimeKind.PYTHON -> "rm -rf __pycache__ .pytest_cache"
            RuntimeKind.PHP -> "rm -rf storage/framework/cache/* 2>/dev/null || true"
            else -> "rm -rf .cache tmp/*"
        }
        val safeName = project.name.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
        val backupCmd = "tar -czf \"../${safeName}_backup_$(date +%Y%m%d_%H%M%S).tar.gz\" ."

        return listOf(
            CommandPreset(
                id = "install",
                title = "Install Deps",
                subtitle = installCmd,
                command = installCmd
            ),
            CommandPreset(
                id = "update",
                title = "Update Deps",
                subtitle = updateCmd,
                command = updateCmd
            ),
            CommandPreset(
                id = "check",
                title = "Check Runtime",
                subtitle = checkCmd,
                command = checkCmd
            ),
            CommandPreset(
                id = "repair",
                title = "Repair Deps",
                subtitle = repairCmd,
                command = repairCmd,
                isDestructive = runtime == RuntimeKind.NODEJS || runtime == RuntimeKind.PHP,
                confirmationMessage = "This will reinstall dependencies and may remove existing dependency folders."
            ),
            CommandPreset(
                id = "clear_cache",
                title = "Clear Cache",
                subtitle = clearCacheCmd,
                command = clearCacheCmd,
                isDestructive = true,
                confirmationMessage = "Clear cached files for ${project.name}?"
            ),
            CommandPreset(
                id = "backup",
                title = "Backup Project",
                subtitle = "Create tar.gz archive in parent folder",
                command = backupCmd
            )
        )
    }

    fun validateCustomCommand(label: String, command: String): String? {
        if (label.isBlank()) return "Button label cannot be empty."
        if (command.isBlank()) return "Command cannot be empty."
        if (command.contains('\u0000')) return "Command contains invalid null characters."
        return null
    }

    fun isPotentiallyDestructive(command: String): Boolean {
        val lower = command.lowercase()
        return listOf("rm -rf", "rm -r ", "mkfs", "dd if=", "chmod -r 777", "drop table", "truncate -s 0", "git reset --hard")
            .any { lower.contains(it) }
    }
}
