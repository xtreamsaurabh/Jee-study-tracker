package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.LocalStudySessionEntity
import com.example.data.local.LocalTaskEntity
import com.example.data.model.DateKeys
import com.example.data.model.JeeSubject
import com.example.data.model.PublicProfile
import com.example.data.model.StudySessionRecord
import com.example.data.model.StudyTaskRecord
import com.example.data.model.SyncState
import com.example.data.model.TaskPriority
import com.example.data.model.TimerMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudyRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val localDb: AppDatabase,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = AppDatabase.getInstance(context.applicationContext),
    )

    private val sessionDao = localDb.studySessionDao()
    private val taskDao = localDb.taskDao()

    private val _syncState = MutableStateFlow(SyncState.SYNCED)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isCurrentlyOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }
        trySend(isCurrentlyOnline())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyOnline())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            trySend(isCurrentlyOnline())
        }
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    // ---------------------------------------------------------
    // Offline-First Local Flows (Work 100% Without Internet)
    // ---------------------------------------------------------
    fun observeLocalSessions(userId: String): Flow<List<StudySessionRecord>> =
        sessionDao.observeSessions(userId).map { list -> list.map { it.toDomain() } }

    fun observeLocalTasks(userId: String): Flow<List<StudyTaskRecord>> =
        taskDao.observeTasks(userId).map { list -> list.map { it.toDomain() } }

    fun observePendingSessionCount(userId: String): Flow<Int> = sessionDao.observePendingCount(userId)

    fun observePendingTaskCount(userId: String): Flow<Int> = taskDao.observePendingCount(userId)

    // ---------------------------------------------------------
    // Profile & Unique Username Management
    // ---------------------------------------------------------
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.GET, "users/$userId")
                }
                throw error
            }

    suspend fun isUsernameAvailable(username: String, currentUid: String): Boolean {
        val clean = username.trim().lowercase()
        if (clean.length !in 3..24) return false
        return try {
            val snap = db.collection("usernames").document(clean).get().await()
            !snap.exists() || snap.getString("userId") == currentUid
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$clean")
            false
        }
    }

    suspend fun saveUserProfile(
        fullName: String,
        username: String,
        studentClass: String,
        examTarget: String,
        targetYear: Int,
        coachingName: String?,
        dailyGoalMinutes: Int,
        weeklyGoalMinutes: Int,
        monthlyGoalMinutes: Int,
        physicsGoalMinutes: Int,
        chemistryGoalMinutes: Int,
        mathsGoalMinutes: Int,
        photoUrl: String?,
        showOnLeaderboard: Boolean,
        existingProfile: UserProfile?,
    ): Result<Unit> {
        val cleanName = fullName.trim().take(80)
        val cleanUsername = username.trim().replace(" ", "_").take(24)
        val usernameLower = cleanUsername.lowercase()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Full name is required."))
        if (cleanUsername.length < 3 || !Regex("^[a-zA-Z0-9_.]+$").matches(cleanUsername)) {
            return Result.failure(IllegalArgumentException("Username must be 3-24 letters, digits, _ or ."))
        }

        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            // Reserve unique username if changed or new
            if (existingProfile?.username?.lowercase() != usernameLower) {
                val usernameRef = db.collection("usernames").document(usernameLower)
                val snap = usernameRef.get().await()
                if (snap.exists() && snap.getString("userId") != uid) {
                    return Result.failure(IllegalArgumentException("Username @$cleanUsername is already taken."))
                }
                if (!snap.exists()) {
                    usernameRef.set(
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUsername,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                // Release previous username if owned
                existingProfile?.username?.lowercase()?.takeIf { it.isNotBlank() && it != usernameLower }?.let { oldKey ->
                    runCatching { db.collection("usernames").document(oldKey).delete().await() }
                }
            }

            val userRef = db.collection("users").document(uid)
            val safeDaily = dailyGoalMinutes.coerceIn(30, 1200)
            val safeWeekly = weeklyGoalMinutes.coerceIn(60, 8400)
            val safeMonthly = monthlyGoalMinutes.coerceIn(120, 36000)
            val safePhy = physicsGoalMinutes.coerceIn(0, 720)
            val safeChem = chemistryGoalMinutes.coerceIn(0, 720)
            val safeMath = mathsGoalMinutes.coerceIn(0, 720)
            val safeYear = targetYear.coerceIn(2024, 2035)
            val cleanCoaching = coachingName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = photoUrl?.take(120_000)?.takeIf { it.isNotBlank() }

            val userExistsInCloud = existingProfile != null || userRef.get().await().exists()
            if (!userExistsInCloud) {
                val createPayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "email" to auth.currentUser?.email?.take(160),
                    "username" to cleanUsername,
                    "fullName" to cleanName,
                    "photoUrl" to cleanPhoto,
                    "studentClass" to studentClass,
                    "examTarget" to examTarget,
                    "targetYear" to safeYear,
                    "coachingName" to cleanCoaching,
                    "dailyGoalMinutes" to safeDaily,
                    "weeklyGoalMinutes" to safeWeekly,
                    "monthlyGoalMinutes" to safeMonthly,
                    "physicsGoalMinutes" to safePhy,
                    "chemistryGoalMinutes" to safeChem,
                    "mathsGoalMinutes" to safeMath,
                    "showOnLeaderboard" to showOnLeaderboard,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf<String, Any?>(
                    "username" to cleanUsername,
                    "fullName" to cleanName,
                    "photoUrl" to cleanPhoto,
                    "studentClass" to studentClass,
                    "examTarget" to examTarget,
                    "targetYear" to safeYear,
                    "coachingName" to cleanCoaching,
                    "dailyGoalMinutes" to safeDaily,
                    "weeklyGoalMinutes" to safeWeekly,
                    "monthlyGoalMinutes" to safeMonthly,
                    "physicsGoalMinutes" to safePhy,
                    "chemistryGoalMinutes" to safeChem,
                    "mathsGoalMinutes" to safeMath,
                    "showOnLeaderboard" to showOnLeaderboard,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.update(updatePayload).await()
            }

            // Upsert non-PII public profile
            upsertPublicProfile(
                uid = uid,
                username = cleanUsername,
                displayName = cleanName,
                photoUrl = cleanPhoto,
                studentClass = studentClass,
                examTarget = examTarget,
                targetYear = safeYear,
                showOnLeaderboard = showOnLeaderboard,
                dailyMinutes = null,
                weeklyMinutes = null,
                monthlyMinutes = null,
                completedTasks = null,
                streakDays = null,
                consistencyScore = null,
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPublicProfile(
        uid: String,
        username: String,
        displayName: String,
        photoUrl: String?,
        studentClass: String,
        examTarget: String,
        targetYear: Int,
        showOnLeaderboard: Boolean,
        dailyMinutes: Int?,
        weeklyMinutes: Int?,
        monthlyMinutes: Int?,
        completedTasks: Int?,
        streakDays: Int?,
        consistencyScore: Int?,
    ): Result<Unit> {
        val path = "publicProfiles/$uid"
        return try {
            val docRef = db.collection("publicProfiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "username" to username.take(24),
                    "displayName" to displayName.take(80),
                    "photoUrl" to photoUrl?.take(120_000)?.takeIf { it.isNotBlank() },
                    "studentClass" to studentClass,
                    "examTarget" to examTarget,
                    "targetYear" to targetYear.coerceIn(2024, 2035),
                    "dailyStudyMinutes" to (dailyMinutes ?: 0).coerceIn(0, 1440),
                    "weeklyStudyMinutes" to (weeklyMinutes ?: 0).coerceIn(0, 10080),
                    "monthlyStudyMinutes" to (monthlyMinutes ?: 0).coerceIn(0, 44640),
                    "completedTasksCount" to (completedTasks ?: 0).coerceIn(0, 100000),
                    "streakDays" to (streakDays ?: 0).coerceIn(0, 3650),
                    "consistencyScore" to (consistencyScore ?: 0).coerceIn(0, 100),
                    "showOnLeaderboard" to showOnLeaderboard,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val update = mutableMapOf<String, Any?>(
                    "username" to username.take(24),
                    "displayName" to displayName.take(80),
                    "photoUrl" to photoUrl?.take(120_000)?.takeIf { it.isNotBlank() },
                    "studentClass" to studentClass,
                    "examTarget" to examTarget,
                    "targetYear" to targetYear.coerceIn(2024, 2035),
                    "showOnLeaderboard" to showOnLeaderboard,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dailyMinutes?.let { update["dailyStudyMinutes"] = it.coerceIn(0, 1440) }
                weeklyMinutes?.let { update["weeklyStudyMinutes"] = it.coerceIn(0, 10080) }
                monthlyMinutes?.let { update["monthlyStudyMinutes"] = it.coerceIn(0, 44640) }
                completedTasks?.let { update["completedTasksCount"] = it.coerceIn(0, 100000) }
                streakDays?.let { update["streakDays"] = it.coerceIn(0, 3650) }
                consistencyScore?.let { update["consistencyScore"] = it.coerceIn(0, 100) }
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Offline-First Study Session CRUD + Deduplicated Cloud Sync
    // ---------------------------------------------------------
    suspend fun saveStudySessionOfflineFirst(
        userId: String,
        subject: JeeSubject,
        chapter: String?,
        durationSeconds: Long,
        breakSeconds: Long,
        mode: TimerMode,
        notes: String?,
        startedAtMillis: Long,
        endedAtMillis: Long,
    ): Result<String> {
        val safeDuration = durationSeconds.coerceIn(1L, 86400L)
        val safeBreak = breakSeconds.coerceIn(0L, 43200L)
        val clientId = "sess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val dateKey = DateKeys.fromMillis(startedAtMillis)
        val entity = LocalStudySessionEntity(
            clientId = clientId,
            userId = userId,
            subject = subject.name,
            chapter = chapter?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            durationSeconds = safeDuration,
            breakSeconds = safeBreak,
            mode = mode.name,
            notes = notes?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
            dateKey = dateKey,
            startedAtMillis = startedAtMillis,
            endedAtMillis = endedAtMillis.coerceAtLeast(startedAtMillis),
            syncStatus = if (isCurrentlyOnline()) SyncState.SYNCHRONIZING.name else SyncState.WAITING_FOR_INTERNET.name,
            deleted = false,
        )
        sessionDao.upsert(entity)
        if (isCurrentlyOnline()) {
            syncPendingChanges(userId)
        } else {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
        }
        return Result.success(clientId)
    }

    suspend fun deleteStudySessionOfflineFirst(userId: String, sessionId: String): Result<Unit> {
        sessionDao.markDeleted(
            clientId = sessionId,
            status = if (isCurrentlyOnline()) SyncState.SYNCHRONIZING.name else SyncState.WAITING_FOR_INTERNET.name,
            now = System.currentTimeMillis(),
        )
        if (isCurrentlyOnline()) {
            syncPendingChanges(userId)
        } else {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
        }
        return Result.success(Unit)
    }

    // ---------------------------------------------------------
    // Offline-First Task CRUD + Deduplicated Cloud Sync
    // ---------------------------------------------------------
    suspend fun upsertTaskOfflineFirst(
        userId: String,
        existingId: String?,
        title: String,
        description: String?,
        subject: JeeSubject,
        chapter: String?,
        priority: TaskPriority,
        dueDateKey: String,
        completed: Boolean,
    ): Result<String> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Task title cannot be empty"))
        val clientId = existingId ?: "task_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val prev = existingId?.let { taskDao.getById(it) }
        val now = System.currentTimeMillis()
        val entity = LocalTaskEntity(
            clientId = clientId,
            userId = userId,
            title = cleanTitle,
            description = description?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
            subject = subject.name,
            chapter = chapter?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            priority = priority.name,
            dueDateKey = dueDateKey,
            completed = completed,
            completedAtMillis = if (completed) (prev?.completedAtMillis ?: now) else null,
            syncStatus = if (isCurrentlyOnline()) SyncState.SYNCHRONIZING.name else SyncState.WAITING_FOR_INTERNET.name,
            deleted = false,
            createdAtMillis = prev?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        taskDao.upsert(entity)
        if (isCurrentlyOnline()) {
            syncPendingChanges(userId)
        } else {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
        }
        return Result.success(clientId)
    }

    suspend fun toggleTaskCompletedOfflineFirst(userId: String, taskId: String): Result<Unit> {
        val existing = taskDao.getById(taskId) ?: return Result.failure(IllegalArgumentException("Task not found"))
        val nextDone = !existing.completed
        val now = System.currentTimeMillis()
        taskDao.upsert(
            existing.copy(
                completed = nextDone,
                completedAtMillis = if (nextDone) now else null,
                syncStatus = if (isCurrentlyOnline()) SyncState.SYNCHRONIZING.name else SyncState.WAITING_FOR_INTERNET.name,
                updatedAtMillis = now,
            )
        )
        if (isCurrentlyOnline()) {
            syncPendingChanges(userId)
        } else {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
        }
        return Result.success(Unit)
    }

    suspend fun deleteTaskOfflineFirst(userId: String, taskId: String): Result<Unit> {
        taskDao.markDeleted(
            clientId = taskId,
            status = if (isCurrentlyOnline()) SyncState.SYNCHRONIZING.name else SyncState.WAITING_FOR_INTERNET.name,
            now = System.currentTimeMillis(),
        )
        if (isCurrentlyOnline()) {
            syncPendingChanges(userId)
        } else {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
        }
        return Result.success(Unit)
    }

    // ---------------------------------------------------------
    // Bidirectional Sync Engine (Deduplicated by Deterministic clientId)
    // ---------------------------------------------------------
    suspend fun syncPendingChanges(userId: String): Result<Unit> {
        if (!isCurrentlyOnline()) {
            _syncState.value = SyncState.WAITING_FOR_INTERNET
            return Result.success(Unit)
        }
        if (auth.currentUser?.uid != userId) return Result.success(Unit)

        _syncState.value = SyncState.SYNCHRONIZING
        var anyFailed = false

        // 1. Push pending study sessions
        val pendingSessions = sessionDao.getPendingSyncSessions(userId)
        for (item in pendingSessions) {
            val docRef = db.collection("users").document(userId)
                .collection("studySessions").document(item.clientId)
            try {
                if (item.deleted) {
                    docRef.delete().await()
                    sessionDao.hardDelete(item.clientId)
                } else {
                    val existingDoc = docRef.get().await()
                    if (!existingDoc.exists()) {
                        val payload = mapOf<String, Any?>(
                            "userId" to userId,
                            "subject" to item.subject,
                            "chapter" to item.chapter,
                            "durationSeconds" to item.durationSeconds,
                            "breakSeconds" to item.breakSeconds,
                            "mode" to item.mode,
                            "notes" to item.notes,
                            "dateKey" to item.dateKey,
                            "startedAtMillis" to item.startedAtMillis,
                            "endedAtMillis" to item.endedAtMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        docRef.set(payload).await()
                    } else {
                        docRef.update(
                            mapOf(
                                "chapter" to item.chapter,
                                "notes" to item.notes,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    sessionDao.updateSyncStatus(item.clientId, SyncState.SYNCED.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                anyFailed = true
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                sessionDao.updateSyncStatus(item.clientId, SyncState.SYNC_FAILED.name)
            }
        }

        // 2. Push pending tasks
        val pendingTasks = taskDao.getPendingSyncTasks(userId)
        for (task in pendingTasks) {
            val docRef = db.collection("users").document(userId)
                .collection("tasks").document(task.clientId)
            try {
                if (task.deleted) {
                    docRef.delete().await()
                    taskDao.hardDelete(task.clientId)
                } else {
                    val existingDoc = docRef.get().await()
                    if (!existingDoc.exists()) {
                        val payload = mapOf<String, Any?>(
                            "userId" to userId,
                            "title" to task.title,
                            "description" to task.description,
                            "subject" to task.subject,
                            "chapter" to task.chapter,
                            "priority" to task.priority,
                            "dueDateKey" to task.dueDateKey,
                            "completed" to task.completed,
                            "completedAtMillis" to task.completedAtMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        docRef.set(payload).await()
                    } else {
                        docRef.update(
                            mapOf(
                                "title" to task.title,
                                "description" to task.description,
                                "subject" to task.subject,
                                "chapter" to task.chapter,
                                "priority" to task.priority,
                                "dueDateKey" to task.dueDateKey,
                                "completed" to task.completed,
                                "completedAtMillis" to task.completedAtMillis,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    taskDao.updateSyncStatus(task.clientId, SyncState.SYNCED.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                anyFailed = true
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                taskDao.updateSyncStatus(task.clientId, SyncState.SYNC_FAILED.name)
            }
        }

        _syncState.value = if (anyFailed) SyncState.SYNC_FAILED else SyncState.SYNCED
        return if (anyFailed) Result.failure(IllegalStateException("Some items failed to sync")) else Result.success(Unit)
    }

    suspend fun pullCloudDataToLocal(userId: String): Result<Unit> {
        if (!isCurrentlyOnline() || auth.currentUser?.uid != userId) return Result.success(Unit)
        return try {
            // Pull cloud sessions and merge into Room without clobbering local pending edits
            val sessionSnap = db.collection("users").document(userId)
                .collection("studySessions").get().await()
            val remoteSessions = sessionSnap.documents.mapNotNull { doc ->
                val local = sessionDao.getById(doc.id)
                if (local != null && local.syncStatus != SyncState.SYNCED.name) return@mapNotNull null
                val data = doc.data ?: return@mapNotNull null
                LocalStudySessionEntity(
                    clientId = doc.id,
                    userId = userId,
                    subject = (data["subject"] as? String) ?: JeeSubject.PHYSICS.name,
                    chapter = data["chapter"] as? String,
                    durationSeconds = (data["durationSeconds"] as? Number)?.toLong() ?: 0L,
                    breakSeconds = (data["breakSeconds"] as? Number)?.toLong() ?: 0L,
                    mode = (data["mode"] as? String) ?: TimerMode.STOPWATCH.name,
                    notes = data["notes"] as? String,
                    dateKey = (data["dateKey"] as? String) ?: DateKeys.todayKey(),
                    startedAtMillis = (data["startedAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                    endedAtMillis = (data["endedAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                    syncStatus = SyncState.SYNCED.name,
                    deleted = false,
                )
            }
            if (remoteSessions.isNotEmpty()) {
                sessionDao.upsertAll(remoteSessions)
            }

            // Pull cloud tasks
            val taskSnap = db.collection("users").document(userId)
                .collection("tasks").get().await()
            val remoteTasks = taskSnap.documents.mapNotNull { doc ->
                val local = taskDao.getById(doc.id)
                if (local != null && local.syncStatus != SyncState.SYNCED.name) return@mapNotNull null
                val data = doc.data ?: return@mapNotNull null
                LocalTaskEntity(
                    clientId = doc.id,
                    userId = userId,
                    title = (data["title"] as? String) ?: return@mapNotNull null,
                    description = data["description"] as? String,
                    subject = (data["subject"] as? String) ?: JeeSubject.PHYSICS.name,
                    chapter = data["chapter"] as? String,
                    priority = (data["priority"] as? String) ?: TaskPriority.MEDIUM.name,
                    dueDateKey = (data["dueDateKey"] as? String) ?: DateKeys.todayKey(),
                    completed = (data["completed"] as? Boolean) ?: false,
                    completedAtMillis = (data["completedAtMillis"] as? Number)?.toLong(),
                    syncStatus = SyncState.SYNCED.name,
                    deleted = false,
                )
            }
            if (remoteTasks.isNotEmpty()) {
                taskDao.upsertAll(remoteTasks)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$userId")
            Result.failure(e)
        }
    }
}
