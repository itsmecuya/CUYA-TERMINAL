package com.example.data.repository

import com.example.core.EnvRedactor
import com.example.data.db.ActivityEventEntity
import com.example.data.db.CuyaDatabase
import com.example.data.db.CustomCommandEntity
import com.example.data.db.FolderBookmarkEntity
import com.example.data.db.ProjectEntity
import com.example.data.db.SessionEntity
import com.example.data.model.ActivityType
import kotlinx.coroutines.flow.Flow

class CuyaRepository(private val database: CuyaDatabase) {
    private val projectDao = database.projectDao()
    private val sessionDao = database.sessionDao()
    private val commandDao = database.customCommandDao()
    private val activityDao = database.activityEventDao()
    private val bookmarkDao = database.folderBookmarkDao()

    val projects: Flow<List<ProjectEntity>> = projectDao.observeAll()
    val sessions: Flow<List<SessionEntity>> = sessionDao.observeAll()
    val customCommands: Flow<List<CustomCommandEntity>> = commandDao.observeAll()
    val recentActivities: Flow<List<ActivityEventEntity>> = activityDao.observeRecent()
    val bookmarks: Flow<List<FolderBookmarkEntity>> = bookmarkDao.observeAll()

    suspend fun getProjectById(id: String): ProjectEntity? = projectDao.getById(id)
    suspend fun getProjectByPath(path: String): ProjectEntity? = projectDao.getByPath(path)

    suspend fun upsertProject(project: ProjectEntity) {
        projectDao.upsert(project)
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteById(id)
    }

    suspend fun touchProject(id: String) {
        projectDao.touch(id, System.currentTimeMillis())
    }

    suspend fun setProjectFavorite(id: String, favorite: Boolean) {
        projectDao.setFavorite(id, favorite)
    }

    suspend fun getAllSessions(): List<SessionEntity> = sessionDao.getAll()
    suspend fun getSessionById(id: String): SessionEntity? = sessionDao.getById(id)
    suspend fun getSessionByProjectId(projectId: String): SessionEntity? = sessionDao.getByProjectId(projectId)

    suspend fun upsertSession(session: SessionEntity) {
        sessionDao.upsert(session)
    }

    suspend fun updateSessionState(
        id: String,
        status: String,
        pid: Long?,
        exitCode: Int?,
        error: String?,
        restartCount: Int,
        nextRetryAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        sessionDao.updateState(id, status, pid, exitCode, error, restartCount, nextRetryAt, updatedAt)
    }

    suspend fun deleteSession(id: String) {
        sessionDao.deleteById(id)
    }

    suspend fun upsertCustomCommand(command: CustomCommandEntity) {
        commandDao.upsert(command)
    }

    suspend fun deleteCustomCommand(id: String) {
        commandDao.deleteById(id)
    }

    suspend fun logActivity(
        type: ActivityType,
        title: String,
        detail: String,
        projectId: String? = null,
        sessionId: String? = null,
        isError: Boolean = false
    ) {
        activityDao.insert(
            ActivityEventEntity(
                type = type.name,
                title = EnvRedactor.redact(title),
                detail = EnvRedactor.redact(detail),
                projectId = projectId,
                sessionId = sessionId,
                isError = isError,
                timestamp = System.currentTimeMillis()
            )
        )
        activityDao.pruneOld()
    }

    suspend fun clearActivities() {
        activityDao.clearAll()
    }

    suspend fun upsertBookmark(bookmark: FolderBookmarkEntity) {
        bookmarkDao.upsert(bookmark)
    }

    suspend fun deleteBookmark(path: String) {
        bookmarkDao.deleteByPath(path)
    }
}
