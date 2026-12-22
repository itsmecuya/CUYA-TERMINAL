package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ActivityType
import com.example.data.model.RestartPolicy
import com.example.data.model.RuntimeKind
import com.example.data.model.SessionStatus

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val path: String,
    val runtime: String = RuntimeKind.SHELL.name,
    val startupCommand: String,
    val workingDirectory: String,
    val envVarsRaw: String = "",
    val restartPolicy: String = RestartPolicy.ON_FAILURE.name,
    val maxRestarts: Int = 3,
    val port: Int? = null,
    val manifestFile: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAccessedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "managed_sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val name: String,
    val projectPath: String,
    val runtime: String = RuntimeKind.SHELL.name,
    val startupCommand: String,
    val envVarsRaw: String = "",
    val pid: Long? = null,
    val status: String = SessionStatus.STOPPED.name,
    val port: Int? = null,
    val logFilePath: String = "",
    val restartPolicy: String = RestartPolicy.ON_FAILURE.name,
    val restartCount: Int = 0,
    val maxRestarts: Int = 3,
    val lastExitCode: Int? = null,
    val lastError: String? = null,
    val nextRetryAtMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastActivityAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey val id: String,
    val label: String,
    val command: String,
    val workingDirectory: String = "",
    val projectId: String? = null,
    val isDestructive: Boolean = false,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_events")
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = ActivityType.SYSTEM.name,
    val title: String,
    val detail: String,
    val projectId: String? = null,
    val sessionId: String? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "folder_bookmarks")
data class FolderBookmarkEntity(
    @PrimaryKey val path: String,
    val label: String,
    val isFavorite: Boolean = false,
    val isSafUri: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis()
)
