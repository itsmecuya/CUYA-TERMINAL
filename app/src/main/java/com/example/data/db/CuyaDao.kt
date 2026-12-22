package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY isFavorite DESC, lastAccessedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE path = :path LIMIT 1")
    suspend fun getByPath(path: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE projects SET lastAccessedAt = :timestamp WHERE id = :id")
    suspend fun touch(id: String, timestamp: Long)

    @Query("UPDATE projects SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM managed_sessions ORDER BY lastActivityAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM managed_sessions")
    suspend fun getAll(): List<SessionEntity>

    @Query("SELECT * FROM managed_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SessionEntity?

    @Query("SELECT * FROM managed_sessions WHERE projectId = :projectId LIMIT 1")
    suspend fun getByProjectId(projectId: String): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: SessionEntity)

    @Query(
        "UPDATE managed_sessions SET status = :status, pid = :pid, lastExitCode = :exitCode, " +
            "lastError = :error, restartCount = :restartCount, nextRetryAtMillis = :nextRetryAt, " +
            "lastActivityAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateState(
        id: String,
        status: String,
        pid: Long?,
        exitCode: Int?,
        error: String?,
        restartCount: Int,
        nextRetryAt: Long?,
        updatedAt: Long
    )

    @Query("DELETE FROM managed_sessions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomCommandDao {
    @Query("SELECT * FROM custom_commands ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomCommandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(command: CustomCommandEntity)

    @Query("DELETE FROM custom_commands WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ActivityEventDao {
    @Query("SELECT * FROM activity_events ORDER BY timestamp DESC LIMIT 120")
    fun observeRecent(): Flow<List<ActivityEventEntity>>

    @Insert
    suspend fun insert(event: ActivityEventEntity)

    @Query("DELETE FROM activity_events")
    suspend fun clearAll()

    @Query("DELETE FROM activity_events WHERE id NOT IN (SELECT id FROM activity_events ORDER BY timestamp DESC LIMIT 250)")
    suspend fun pruneOld()
}

@Dao
interface FolderBookmarkDao {
    @Query("SELECT * FROM folder_bookmarks ORDER BY isFavorite DESC, lastAccessedAt DESC")
    fun observeAll(): Flow<List<FolderBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: FolderBookmarkEntity)

    @Query("DELETE FROM folder_bookmarks WHERE path = :path")
    suspend fun deleteByPath(path: String)
}
