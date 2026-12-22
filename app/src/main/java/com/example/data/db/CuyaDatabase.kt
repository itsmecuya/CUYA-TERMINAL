package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        SessionEntity::class,
        CustomCommandEntity::class,
        ActivityEventEntity::class,
        FolderBookmarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CuyaDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun sessionDao(): SessionDao
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun activityEventDao(): ActivityEventDao
    abstract fun folderBookmarkDao(): FolderBookmarkDao

    companion object {
        @Volatile
        private var instance: CuyaDatabase? = null

        fun getInstance(context: Context): CuyaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CuyaDatabase::class.java,
                    "cuya_terminal.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
