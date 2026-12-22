package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.CuyaDatabase
import com.example.data.db.CustomCommandEntity
import com.example.data.db.ProjectEntity
import com.example.data.db.SessionEntity
import com.example.data.model.ActivityType
import com.example.data.model.RestartPolicy
import com.example.data.model.RuntimeKind
import com.example.data.model.SessionStatus
import com.example.data.repository.CuyaRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: CuyaDatabase
    private lateinit var repository: CuyaRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CuyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CuyaRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches Cuya Terminal Mod`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Cuya Terminal Mod", context.getString(R.string.app_name))
    }

    @Test
    fun `room persists projects sessions custom commands and redacts activity secrets`() = runBlocking {
        val project = ProjectEntity(
            id = "proj-1",
            name = "WA Bot",
            path = "/data/user/0/app/files/home/projects/wa-bot",
            runtime = RuntimeKind.NODEJS.name,
            startupCommand = "npm start",
            workingDirectory = "/data/user/0/app/files/home/projects/wa-bot",
            restartPolicy = RestartPolicy.ON_FAILURE.name,
            maxRestarts = 3,
            port = 3000,
            isFavorite = true
        )
        repository.upsertProject(project)
        val projects = repository.projects.first()
        assertEquals(1, projects.size)
        assertEquals("WA Bot", projects.first().name)

        val session = SessionEntity(
            id = "sess-1",
            projectId = project.id,
            name = project.name,
            projectPath = project.workingDirectory,
            runtime = project.runtime,
            startupCommand = project.startupCommand,
            status = SessionStatus.RUNNING.name,
            pid = 12345L,
            port = 3000
        )
        repository.upsertSession(session)
        repository.updateSessionState(
            id = "sess-1",
            status = SessionStatus.CRASHED.name,
            pid = null,
            exitCode = 137,
            error = "Killed",
            restartCount = 1,
            nextRetryAt = 999L
        )
        val updatedSession = repository.getSessionById("sess-1")
        assertEquals(SessionStatus.CRASHED.name, updatedSession?.status)
        assertEquals(137, updatedSession?.lastExitCode)

        repository.upsertCustomCommand(
            CustomCommandEntity(
                id = "cmd-1",
                label = "Git Status",
                command = "git status"
            )
        )
        assertEquals(1, repository.customCommands.first().size)

        repository.logActivity(
            type = ActivityType.COMMAND,
            title = "Run bot",
            detail = "BOT_TOKEN=secret999 npm start"
        )
        val logged = repository.recentActivities.first().first()
        assertFalse(logged.detail.contains("secret999"))
        assertTrue(logged.detail.contains("***REDACTED***"))
    }
}
