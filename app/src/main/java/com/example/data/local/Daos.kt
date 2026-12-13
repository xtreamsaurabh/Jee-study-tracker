package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions WHERE userId = :userId AND deleted = 0 ORDER BY startedAtMillis DESC")
    fun observeSessions(userId: String): Flow<List<LocalStudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSyncSessions(userId: String): List<LocalStudySessionEntity>

    @Query("SELECT * FROM study_sessions WHERE clientId = :clientId LIMIT 1")
    suspend fun getById(clientId: String): LocalStudySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: LocalStudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<LocalStudySessionEntity>)

    @Query("UPDATE study_sessions SET syncStatus = :status WHERE clientId = :clientId")
    suspend fun updateSyncStatus(clientId: String, status: String)

    @Query("UPDATE study_sessions SET deleted = 1, syncStatus = :status, updatedAtMillis = :now WHERE clientId = :clientId")
    suspend fun markDeleted(clientId: String, status: String, now: Long)

    @Query("DELETE FROM study_sessions WHERE clientId = :clientId")
    suspend fun hardDelete(clientId: String)

    @Query("SELECT COUNT(*) FROM study_sessions WHERE userId = :userId AND syncStatus != 'SYNCED'")
    fun observePendingCount(userId: String): Flow<Int>
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM study_tasks WHERE userId = :userId AND deleted = 0 ORDER BY completed ASC, dueDateKey ASC, updatedAtMillis DESC")
    fun observeTasks(userId: String): Flow<List<LocalTaskEntity>>

    @Query("SELECT * FROM study_tasks WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSyncTasks(userId: String): List<LocalTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE clientId = :clientId LIMIT 1")
    suspend fun getById(clientId: String): LocalTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: LocalTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<LocalTaskEntity>)

    @Query("UPDATE study_tasks SET syncStatus = :status WHERE clientId = :clientId")
    suspend fun updateSyncStatus(clientId: String, status: String)

    @Query("UPDATE study_tasks SET deleted = 1, syncStatus = :status, updatedAtMillis = :now WHERE clientId = :clientId")
    suspend fun markDeleted(clientId: String, status: String, now: Long)

    @Query("DELETE FROM study_tasks WHERE clientId = :clientId")
    suspend fun hardDelete(clientId: String)

    @Query("SELECT COUNT(*) FROM study_tasks WHERE userId = :userId AND syncStatus != 'SYNCED'")
    fun observePendingCount(userId: String): Flow<Int>
}
