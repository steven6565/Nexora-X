package com.nexora.x.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM browser_profiles ORDER BY lastUsedAt DESC, id DESC")
    fun observeAll(): Flow<List<BrowserProfileEntity>>

    @Query("SELECT * FROM browser_profiles ORDER BY id ASC")
    suspend fun getAll(): List<BrowserProfileEntity>

    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BrowserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: BrowserProfileEntity): Long

    @Update
    suspend fun update(profile: BrowserProfileEntity)

    @Delete
    suspend fun delete(profile: BrowserProfileEntity)

    @Query("UPDATE browser_profiles SET status = :status, lastUsedAt = :ts WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, ts: Long = System.currentTimeMillis())

    @Query("UPDATE browser_profiles SET lastUrl = :url, lastUsedAt = :ts WHERE id = :id")
    suspend fun updateLastUrl(id: Long, url: String, ts: Long = System.currentTimeMillis())
}

@Dao
interface ProxyDao {
    @Query("SELECT * FROM proxies ORDER BY id DESC")
    fun observeAll(): Flow<List<ProxyEntity>>

    @Query("SELECT * FROM proxies ORDER BY id ASC")
    suspend fun getAll(): List<ProxyEntity>

    @Query("SELECT * FROM proxies WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProxyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(proxy: ProxyEntity): Long

    @Update
    suspend fun update(proxy: ProxyEntity)

    @Delete
    suspend fun delete(proxy: ProxyEntity)

    @Query("SELECT * FROM proxy_history ORDER BY checkedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<ProxyHistoryEntity>>

    @Insert
    suspend fun insertHistory(entry: ProxyHistoryEntity)

    @Query("DELETE FROM proxy_history")
    suspend fun clearHistory()
}

@Dao
interface BrowserDataDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    @Query("SELECT * FROM history_entries ORDER BY visitedAt DESC LIMIT 150")
    fun observeHistory(): Flow<List<HistoryEntryEntity>>

    @Insert
    suspend fun insertHistory(entry: HistoryEntryEntity)

    @Query("DELETE FROM history_entries WHERE profileId = :profileId")
    suspend fun clearHistoryForProfile(profileId: Long)

    @Query("DELETE FROM history_entries")
    suspend fun clearAllHistory()
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automation_tasks ORDER BY id ASC")
    fun observeTasks(): Flow<List<AutomationTaskEntity>>

    @Query("SELECT * FROM automation_tasks ORDER BY id ASC")
    suspend fun getTasks(): List<AutomationTaskEntity>

    @Query("SELECT * FROM automation_tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): AutomationTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AutomationTaskEntity): Long

    @Update
    suspend fun updateTask(task: AutomationTaskEntity)

    @Delete
    suspend fun deleteTask(task: AutomationTaskEntity)

    @Query("SELECT * FROM workflow_logs ORDER BY timestamp DESC LIMIT 120")
    fun observeLogs(): Flow<List<WorkflowLogEntity>>

    @Query("SELECT * FROM workflow_logs ORDER BY timestamp DESC LIMIT 250")
    suspend fun getLogs(): List<WorkflowLogEntity>

    @Insert
    suspend fun insertLog(log: WorkflowLogEntity)

    @Query("DELETE FROM workflow_logs")
    suspend fun clearLogs()
}

@Dao
interface ExtensionDao {
    @Query("SELECT * FROM extensions ORDER BY category, name")
    fun observeAll(): Flow<List<ExtensionEntity>>

    @Query("SELECT * FROM extensions")
    suspend fun getAll(): List<ExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExtensionEntity>)

    @Query("UPDATE extensions SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity_events ORDER BY timestamp DESC LIMIT 80")
    fun observeRecent(): Flow<List<ActivityEventEntity>>

    @Insert
    suspend fun insert(event: ActivityEventEntity)

    @Query("DELETE FROM activity_events")
    suspend fun clear()
}
