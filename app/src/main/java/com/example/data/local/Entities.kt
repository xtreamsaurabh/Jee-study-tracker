package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.StudySessionRecord
import com.example.data.model.StudyTaskRecord
import com.example.data.model.SyncState

@Entity(tableName = "study_sessions")
data class LocalStudySessionEntity(
    @PrimaryKey val clientId: String,
    val userId: String,
    val subject: String,
    val chapter: String?,
    val durationSeconds: Long,
    val breakSeconds: Long,
    val mode: String,
    val notes: String?,
    val dateKey: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val syncStatus: String = SyncState.WAITING_FOR_INTERNET.name,
    val deleted: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toDomain(): StudySessionRecord = StudySessionRecord(
        id = clientId,
        userId = userId,
        subject = subject,
        chapter = chapter,
        durationSeconds = durationSeconds,
        breakSeconds = breakSeconds,
        mode = mode,
        notes = notes,
        dateKey = dateKey,
        startedAtMillis = startedAtMillis,
        endedAtMillis = endedAtMillis,
        syncStatus = syncStatus,
        sampleData = false,
    )
}

@Entity(tableName = "study_tasks")
data class LocalTaskEntity(
    @PrimaryKey val clientId: String,
    val userId: String,
    val title: String,
    val description: String?,
    val subject: String,
    val chapter: String?,
    val priority: String,
    val dueDateKey: String,
    val completed: Boolean,
    val completedAtMillis: Long?,
    val syncStatus: String = SyncState.WAITING_FOR_INTERNET.name,
    val deleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toDomain(): StudyTaskRecord = StudyTaskRecord(
        id = clientId,
        userId = userId,
        title = title,
        description = description,
        subject = subject,
        chapter = chapter,
        priority = priority,
        dueDateKey = dueDateKey,
        completed = completed,
        completedAtMillis = completedAtMillis,
        syncStatus = syncStatus,
        sampleData = false,
    )
}
