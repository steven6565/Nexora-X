package com.nexora.x.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BrowserProfileEntity::class,
        ProxyEntity::class,
        ProxyHistoryEntity::class,
        BookmarkEntity::class,
        HistoryEntryEntity::class,
        AutomationTaskEntity::class,
        WorkflowLogEntity::class,
        ExtensionEntity::class,
        ActivityEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexoraDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun proxyDao(): ProxyDao
    abstract fun browserDataDao(): BrowserDataDao
    abstract fun automationDao(): AutomationDao
    abstract fun extensionDao(): ExtensionDao
    abstract fun activityDao(): ActivityDao

    companion object {
        @Volatile
        private var INSTANCE: NexoraDatabase? = null

        fun getInstance(context: Context): NexoraDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoraDatabase::class.java,
                    "nexora_x.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
