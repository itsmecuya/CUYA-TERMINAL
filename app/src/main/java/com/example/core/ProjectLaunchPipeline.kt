package com.example.core

import com.example.data.db.ProjectEntity
import com.example.data.model.RuntimeKind
import java.io.File

data class LaunchPipelineStep(
    val order: Int,
    val name: String,
    val ok: Boolean,
    val detail: String
)

data class LaunchPreflightReport(
    val projectId: String,
    val resolvedDirectory: String,
    val resolvedRuntime: RuntimeKind,
    val resolvedCommand: String,
    val engineMode: RuntimeEngineMode,
    val boundaryKind: StorageBoundaryKind,
    val canProceed: Boolean,
    val blockingReason: String?,
    val steps: List<LaunchPipelineStep>
)

/**
 * Deterministic 10-step preflight pipeline executed when starting a project.
 * Ensures directory access, runtime resolution, storage boundaries, and honest
 * engine mode labeling before spawning any supervised process.
 */
object ProjectLaunchPipeline {

    fun evaluate(
        project: ProjectEntity,
        appHomePath: String,
        engineMode: RuntimeEngineMode,
        runtimeAvailable: Boolean? = null
    ): LaunchPreflightReport {
        val steps = mutableListOf<LaunchPipelineStep>()

        // 1. Resolve project directory
        val resolvedDir = project.workingDirectory.trim().ifBlank { project.path.trim() }
        val dirResolvedOk = resolvedDir.isNotBlank()
        steps += LaunchPipelineStep(1, "Resolve directory", dirResolvedOk, resolvedDir.ifBlank { "Missing path" })

        // 2. Validate directory access & storage boundary
        val inspection = StorageBoundary.inspect(resolvedDir, appHomePath)
        val accessOk = inspection.boundary != StorageBoundaryKind.SAF_CONTENT_URI &&
            inspection.exists && inspection.isDirectory && inspection.canRead
        steps += LaunchPipelineStep(
            2,
            "Validate access (${inspection.boundary.label})",
            accessOk,
            inspection.note
        )

        // 3. Resolve runtime
        val runtime = RuntimeKind.fromName(project.runtime)
        val runtimeNote = when {
            runtimeAvailable == true -> "${runtime.label} binary detected"
            runtimeAvailable == false && !engineMode.supportsTermuxPackages ->
                "${runtime.label} absent in fallback shell (requires Termux bootstrap)"
            runtimeAvailable == false -> "${runtime.label} not found (${runtime.installHint})"
            else -> "${runtime.label} selected"
        }
        steps += LaunchPipelineStep(3, "Resolve runtime", runtimeAvailable != false, runtimeNote)

        // 4. Resolve startup command
        val command = project.startupCommand.trim()
        val commandOk = command.isNotBlank() && !command.contains('\u0000')
        steps += LaunchPipelineStep(
            4,
            "Resolve startup command",
            commandOk,
            if (commandOk) command else "Startup command is empty"
        )

        // 5. Select execution engine
        val isFallback = engineMode == RuntimeEngineMode.ANDROID_POSIX_FALLBACK
        steps += LaunchPipelineStep(
            5,
            "Select engine",
            true,
            if (isFallback) "${engineMode.displayLabel} — NOT native Termux PTY"
            else engineMode.displayLabel
        )

        // 6. Redact environment variables check
        val parsedEnv = EnvRedactor.parseEnvVars(project.envVarsRaw)
        steps += LaunchPipelineStep(
            6,
            "Prepare environment",
            true,
            "${parsedEnv.size} variable(s) validated; secrets redacted in logs"
        )

        val blockingReason = when {
            !dirResolvedOk -> "Project directory path is empty."
            inspection.boundary == StorageBoundaryKind.SAF_CONTENT_URI ->
                "SAF content:// URI cannot be used as a shell working directory."
            !commandOk -> "Set a valid startup command before launching '${project.name}'."
            !accessOk && engineMode == RuntimeEngineMode.ANDROID_POSIX_FALLBACK -> inspection.note
            else -> null
        }

        // Steps 7-10 represent live execution stages handled by ProcessSupervisor
        steps += LaunchPipelineStep(7, "Execute session", blockingReason == null, if (blockingReason == null) "Ready to launch" else "Blocked: $blockingReason")
        steps += LaunchPipelineStep(8, "Track lifecycle", true, "Supervised via ProcessSupervisor (Policy: ${project.restartPolicy})")
        steps += LaunchPipelineStep(9, "Stream logs", true, "Redacted stdout/stderr -> per-session log file")
        steps += LaunchPipelineStep(10, "Sync dashboard", true, "Reactive Room Flow updates UI")

        return LaunchPreflightReport(
            projectId = project.id,
            resolvedDirectory = resolvedDir,
            resolvedRuntime = runtime,
            resolvedCommand = command,
            engineMode = engineMode,
            boundaryKind = inspection.boundary,
            canProceed = blockingReason == null,
            blockingReason = blockingReason,
            steps = steps
        )
    }

    fun isTermuxPackageCommand(command: String): Boolean {
        val firstToken = command.trim().split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return false
        return firstToken == "pkg" || firstToken == "apt" || firstToken == "apt-get" || firstToken == "dpkg"
    }
}
