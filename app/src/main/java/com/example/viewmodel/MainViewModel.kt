package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.NotificationPreferences
import com.example.data.local.PersistedTimerAnchor
import com.example.data.local.PomodoroConfig
import com.example.data.local.PreferencesManager
import com.example.data.model.AnalyticsCalculator
import com.example.data.model.AnalyticsRange
import com.example.data.model.BlockedUserRecord
import com.example.data.model.DateKeys
import com.example.data.model.GroupJoinRequest
import com.example.data.model.GroupMessage
import com.example.data.model.GroupSharedTask
import com.example.data.model.JeeSubject
import com.example.data.model.PublicProfile
import com.example.data.model.SampleDemoData
import com.example.data.model.StudyAnalyticsSnapshot
import com.example.data.model.StudyGroup
import com.example.data.model.StudySessionRecord
import com.example.data.model.StudyTaskRecord
import com.example.data.model.SyncState
import com.example.data.model.TaskPriority
import com.example.data.model.TimerMode
import com.example.data.model.UserProfile
import com.example.data.remote.AdminDashboardSnapshot
import com.example.data.remote.AdminRepository
import com.example.data.remote.GroupRepository
import com.example.data.remote.StudyRepository
import com.example.data.remote.unwrapFirestoreError
import com.example.notifications.StudyReminderScheduler
import com.example.report.PdfReportGenerator
import com.example.timer.StudyTimerService
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimerUiState(
    val active: Boolean = false,
    val running: Boolean = false,
    val onBreak: Boolean = false,
    val focusMode: Boolean = false,
    val mode: TimerMode = TimerMode.STOPWATCH,
    val subject: JeeSubject = JeeSubject.PHYSICS,
    val chapter: String = "",
    val elapsedStudySeconds: Long = 0L,
    val elapsedBreakSeconds: Long = 0L,
    val pomodoroWorkMinutes: Int = 50,
    val pomodoroBreakMinutes: Int = 10,
    val sessionStartedMillis: Long = 0L,
    val pendingSavePrompt: Boolean = false,
) {
    val pomodoroRemainingSeconds: Long
        get() {
            val target = if (onBreak) pomodoroBreakMinutes * 60L else pomodoroWorkMinutes * 60L
            val currentCycle = if (onBreak) elapsedBreakSeconds else elapsedStudySeconds
            val mod = currentCycle % target.coerceAtLeast(60L)
            return (target - mod).coerceAtLeast(0L)
        }
}

class MainViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val studyRepository: StudyRepository,
    private val groupRepository: GroupRepository,
    private val adminRepository: AdminRepository,
    private val preferencesManager: PreferencesManager,
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isOnline = MutableStateFlow(studyRepository.isCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    val syncState: StateFlow<SyncState> = studyRepository.syncState

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _isAppAdmin = MutableStateFlow(false)
    val isAppAdmin: StateFlow<Boolean> = _isAppAdmin.asStateFlow()

    private val _adminSnapshot = MutableStateFlow(AdminDashboardSnapshot())
    val adminSnapshot: StateFlow<AdminDashboardSnapshot> = _adminSnapshot.asStateFlow()

    private val _adminLoading = MutableStateFlow(false)
    val adminLoading: StateFlow<Boolean> = _adminLoading.asStateFlow()

    // Preferences
    val themePreference: StateFlow<ThemePreference> = preferencesManager.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemePreference.SYSTEM)

    val demoPreviewEnabled: StateFlow<Boolean> = preferencesManager.demoPreviewEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val notificationPreferences: StateFlow<NotificationPreferences> = preferencesManager.notificationPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationPreferences())

    val pomodoroConfig: StateFlow<PomodoroConfig> = preferencesManager.pomodoroConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PomodoroConfig())

    // Offline-first real user records
    private val realSessions: StateFlow<List<StudySessionRecord>> = studyRepository
        .observeLocalSessions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val realTasks: StateFlow<List<StudyTaskRecord>> = studyRepository
        .observeLocalTasks(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = combine(
        studyRepository.observePendingSessionCount(currentUserId),
        studyRepository.observePendingTaskCount(currentUserId),
    ) { s, t -> s + t }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    // Combined view streams: Demo sample records are strictly separated & only shown if toggled ON
    val sessions: StateFlow<List<StudySessionRecord>> = combine(realSessions, demoPreviewEnabled) { real, demo ->
        if (demo) SampleDemoData.demoSessions(currentUserId) + real else real
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tasks: StateFlow<List<StudyTaskRecord>> = combine(realTasks, demoPreviewEnabled) { real, demo ->
        if (demo) SampleDemoData.demoTasks(currentUserId) + real else real
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Analytics Filters & Computed Snapshot
    private val _analyticsRange = MutableStateFlow(AnalyticsRange.LAST_7_DAYS)
    val analyticsRange: StateFlow<AnalyticsRange> = _analyticsRange.asStateFlow()

    private val _customStartDateKey = MutableStateFlow(DateKeys.offsetDaysKey(-13))
    val customStartDateKey: StateFlow<String> = _customStartDateKey.asStateFlow()

    private val _customEndDateKey = MutableStateFlow(DateKeys.todayKey())
    val customEndDateKey: StateFlow<String> = _customEndDateKey.asStateFlow()

    val analytics: StateFlow<StudyAnalyticsSnapshot> = combine(
        sessions,
        tasks,
        userProfile,
        analyticsRange,
        combine(_customStartDateKey, _customEndDateKey) { s, e -> s to e },
    ) { sess, tsk, prof, range, custom ->
        AnalyticsCalculator.compute(sess, tsk, prof, range, custom.first, custom.second)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudyAnalyticsSnapshot())

    // Groups & Real-time Social Streams
    val joinedGroups: StateFlow<List<StudyGroup>> = groupRepository.observeJoinedGroups(currentUserId)
        .catch { err ->
            val unwrapped = unwrapFirestoreError(err) ?: throw err
            Log.w(TAG, "Error observing joined groups", unwrapped)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val discoverGroups: StateFlow<List<StudyGroup>> = groupRepository.observeDiscoverableGroups(currentUserId)
        .catch { err ->
            val unwrapped = unwrapFirestoreError(err) ?: throw err
            Log.w(TAG, "Error observing discoverable groups", unwrapped)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicProfiles: StateFlow<List<PublicProfile>> = groupRepository.observeVisiblePublicProfiles(currentUserId)
        .catch { err ->
            val unwrapped = unwrapFirestoreError(err) ?: throw err
            Log.w(TAG, "Error observing public profiles", unwrapped)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<BlockedUserRecord>> = groupRepository.observeBlockedUsers(currentUserId)
        .catch { err ->
            val unwrapped = unwrapFirestoreError(err) ?: throw err
            Log.w(TAG, "Error observing blocked users", unwrapped)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Active Selected Group Detail Streams
    private val _activeGroupId = MutableStateFlow<String?>(null)
    val activeGroupId: StateFlow<String?> = _activeGroupId.asStateFlow()

    private val _activeGroup = MutableStateFlow<StudyGroup?>(null)
    val activeGroup: StateFlow<StudyGroup?> = _activeGroup.asStateFlow()

    private val _activeGroupMessages = MutableStateFlow<List<GroupMessage>>(emptyList())
    val activeGroupMessages: StateFlow<List<GroupMessage>> = _activeGroupMessages.asStateFlow()

    private val _activeGroupTasks = MutableStateFlow<List<GroupSharedTask>>(emptyList())
    val activeGroupTasks: StateFlow<List<GroupSharedTask>> = _activeGroupTasks.asStateFlow()

    private val _activeGroupRequests = MutableStateFlow<List<GroupJoinRequest>>(emptyList())
    val activeGroupRequests: StateFlow<List<GroupJoinRequest>> = _activeGroupRequests.asStateFlow()

    private var groupDetailJobs: List<Job> = emptyList()

    // Timer State & Anchor
    private val _timerState = MutableStateFlow(TimerUiState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()
    private var timerAnchor = PersistedTimerAnchor()
    private var tickerJob: Job? = null

    init {
        observeProfileAndAdmin()
        observeNetworkAndAutoSync()
        restoreTimerFromAnchor()
        observePomodoroConfig()
    }

    private fun observeProfileAndAdmin() {
        viewModelScope.launch {
            _isAppAdmin.value = adminRepository.checkIsAdmin()
        }
        viewModelScope.launch {
            studyRepository.observeUserProfile(currentUserId)
                .catch { err ->
                    val unwrapped = unwrapFirestoreError(err) ?: throw err
                    Log.w(TAG, "Error observing profile", unwrapped)
                    _profileLoaded.value = true
                }
                .collect { profile ->
                    _userProfile.value = profile
                    _profileLoaded.value = true
                }
        }
    }

    private fun observeNetworkAndAutoSync() {
        viewModelScope.launch {
            studyRepository.observeConnectivity().collect { online ->
                _isOnline.value = online
                if (online) {
                    studyRepository.syncPendingChanges(currentUserId)
                    studyRepository.pullCloudDataToLocal(currentUserId)
                    syncPublicLeaderboardStats()
                }
            }
        }
    }

    private fun observePomodoroConfig() {
        viewModelScope.launch {
            preferencesManager.pomodoroConfig.collect { cfg ->
                _timerState.value = _timerState.value.copy(
                    pomodoroWorkMinutes = cfg.workMinutes,
                    pomodoroBreakMinutes = cfg.breakMinutes,
                )
            }
        }
    }

    private fun restoreTimerFromAnchor() {
        viewModelScope.launch {
            val saved = preferencesManager.timerAnchor.first()
            timerAnchor = saved
            if (saved.active) {
                refreshTimerDisplayFromAnchor()
                if (saved.running) {
                    startTickerLoop()
                }
            }
        }
    }

    // ---------------------------------------------------------
    // Study Timer Engine (Wall-Clock Anchored + Foreground Service)
    // ---------------------------------------------------------
    fun selectTimerMode(mode: TimerMode) {
        if (_timerState.value.active) return
        _timerState.value = _timerState.value.copy(mode = mode)
    }

    fun selectTimerSubject(subject: JeeSubject) {
        _timerState.value = _timerState.value.copy(subject = subject, chapter = "")
    }

    fun selectTimerChapter(chapter: String) {
        _timerState.value = _timerState.value.copy(chapter = chapter)
    }

    fun setFocusMode(enabled: Boolean) {
        _timerState.value = _timerState.value.copy(focusMode = enabled)
    }

    fun updatePomodoroIntervals(workMin: Int, breakMin: Int) {
        viewModelScope.launch {
            preferencesManager.setPomodoroConfig(workMin, breakMin)
        }
    }

    fun startOrResumeTimer() {
        val now = System.currentTimeMillis()
        val current = _timerState.value
        if (!current.active) {
            timerAnchor = PersistedTimerAnchor(
                active = true,
                running = true,
                onBreak = false,
                mode = current.mode,
                subject = current.subject,
                chapter = current.chapter,
                accumulatedStudySeconds = 0L,
                accumulatedBreakSeconds = 0L,
                segmentStartWallMillis = now,
                sessionStartedWallMillis = now,
            )
        } else if (!current.running) {
            timerAnchor = timerAnchor.copy(
                running = true,
                segmentStartWallMillis = now,
                subject = current.subject,
                chapter = current.chapter,
            )
        } else {
            return
        }
        persistAndTick()
        StudyTimerService.startOrUpdate(
            appContext,
            "${current.subject.displayName} • ${current.mode.label}",
            if (timerAnchor.onBreak) "Break timer active" else "Tracking JEE study session",
        )
    }

    fun pauseTimer() {
        if (!timerAnchor.running) return
        val delta = ((System.currentTimeMillis() - timerAnchor.segmentStartWallMillis) / 1000L).coerceAtLeast(0L)
        timerAnchor = if (timerAnchor.onBreak) {
            timerAnchor.copy(
                running = false,
                accumulatedBreakSeconds = timerAnchor.accumulatedBreakSeconds + delta,
                segmentStartWallMillis = 0L,
            )
        } else {
            timerAnchor.copy(
                running = false,
                accumulatedStudySeconds = timerAnchor.accumulatedStudySeconds + delta,
                segmentStartWallMillis = 0L,
            )
        }
        tickerJob?.cancel()
        persistAndRefresh()
        StudyTimerService.stop(appContext)
    }

    fun toggleBreakMode() {
        if (!timerAnchor.active) return
        val now = System.currentTimeMillis()
        val delta = if (timerAnchor.running) {
            ((now - timerAnchor.segmentStartWallMillis) / 1000L).coerceAtLeast(0L)
        } else 0L
        timerAnchor = if (timerAnchor.onBreak) {
            timerAnchor.copy(
                onBreak = false,
                accumulatedBreakSeconds = timerAnchor.accumulatedBreakSeconds + delta,
                segmentStartWallMillis = if (timerAnchor.running) now else 0L,
            )
        } else {
            timerAnchor.copy(
                onBreak = true,
                accumulatedStudySeconds = timerAnchor.accumulatedStudySeconds + delta,
                segmentStartWallMillis = if (timerAnchor.running) now else 0L,
            )
        }
        persistAndRefresh()
        if (timerAnchor.running) {
            StudyTimerService.startOrUpdate(
                appContext,
                "${timerAnchor.subject.displayName} • ${if (timerAnchor.onBreak) "Break" else "Focus"}",
                if (timerAnchor.onBreak) "Break time tracking" else "Focus study running",
            )
        }
    }

    fun requestStopAndSave() {
        pauseTimer()
        if (_timerState.value.elapsedStudySeconds < 1L) {
            resetTimer()
            postMessage("Timer was under 1 second — discarded.")
            return
        }
        _timerState.value = _timerState.value.copy(pendingSavePrompt = true)
    }

    fun dismissSavePrompt() {
        _timerState.value = _timerState.value.copy(pendingSavePrompt = false)
    }

    fun confirmSaveSession(notes: String, chapterOverride: String?) {
        val state = _timerState.value
        val studySeconds = state.elapsedStudySeconds.coerceAtLeast(1L)
        val breakSeconds = state.elapsedBreakSeconds
        val startedMs = timerAnchor.sessionStartedWallMillis.takeIf { it > 0L }
            ?: (System.currentTimeMillis() - studySeconds * 1000L)
        val endedMs = System.currentTimeMillis()
        val chosenChapter = chapterOverride?.trim()?.takeIf { it.isNotEmpty() } ?: state.chapter.takeIf { it.isNotBlank() }

        viewModelScope.launch {
            studyRepository.saveStudySessionOfflineFirst(
                userId = currentUserId,
                subject = state.subject,
                chapter = chosenChapter,
                durationSeconds = studySeconds,
                breakSeconds = breakSeconds,
                mode = state.mode,
                notes = notes,
                startedAtMillis = startedMs,
                endedAtMillis = endedMs,
            )
            resetTimer()
            syncPublicLeaderboardStats()
            postMessage(
                if (_isOnline.value) "Study session saved & synced to cloud!"
                else "Study session saved offline — will auto-sync when online."
            )
        }
    }

    fun resetTimer() {
        tickerJob?.cancel()
        timerAnchor = PersistedTimerAnchor(
            mode = _timerState.value.mode,
            subject = _timerState.value.subject,
            chapter = _timerState.value.chapter,
        )
        _timerState.value = _timerState.value.copy(
            active = false,
            running = false,
            onBreak = false,
            focusMode = false,
            elapsedStudySeconds = 0L,
            elapsedBreakSeconds = 0L,
            sessionStartedMillis = 0L,
            pendingSavePrompt = false,
        )
        viewModelScope.launch { preferencesManager.saveTimerAnchor(timerAnchor) }
        StudyTimerService.stop(appContext)
    }

    private fun persistAndTick() {
        persistAndRefresh()
        startTickerLoop()
    }

    private fun persistAndRefresh() {
        refreshTimerDisplayFromAnchor()
        viewModelScope.launch { preferencesManager.saveTimerAnchor(timerAnchor) }
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive && timerAnchor.running) {
                refreshTimerDisplayFromAnchor()
                delay(1000L)
            }
        }
    }

    private fun refreshTimerDisplayFromAnchor() {
        val liveDelta = if (timerAnchor.running && timerAnchor.segmentStartWallMillis > 0L) {
            ((System.currentTimeMillis() - timerAnchor.segmentStartWallMillis) / 1000L).coerceAtLeast(0L)
        } else 0L
        val studySec = timerAnchor.accumulatedStudySeconds + if (!timerAnchor.onBreak) liveDelta else 0L
        val breakSec = timerAnchor.accumulatedBreakSeconds + if (timerAnchor.onBreak) liveDelta else 0L
        _timerState.value = _timerState.value.copy(
            active = timerAnchor.active,
            running = timerAnchor.running,
            onBreak = timerAnchor.onBreak,
            mode = timerAnchor.mode,
            subject = timerAnchor.subject,
            chapter = timerAnchor.chapter,
            elapsedStudySeconds = studySec,
            elapsedBreakSeconds = breakSec,
            sessionStartedMillis = timerAnchor.sessionStartedWallMillis,
        )
    }

    fun deleteSession(sessionId: String) {
        if (sessionId.startsWith("demo_")) {
            postMessage("Demo preview sessions are read-only. Disable Demo Preview in Profile.")
            return
        }
        viewModelScope.launch {
            studyRepository.deleteStudySessionOfflineFirst(currentUserId, sessionId)
            syncPublicLeaderboardStats()
            postMessage("Session deleted.")
        }
    }

    // ---------------------------------------------------------
    // Tasks & Manual Sync
    // ---------------------------------------------------------
    fun saveTask(
        existingId: String?,
        title: String,
        description: String?,
        subject: JeeSubject,
        chapter: String?,
        priority: TaskPriority,
        dueDateKey: String,
        completed: Boolean = false,
    ) {
        viewModelScope.launch {
            val res = studyRepository.upsertTaskOfflineFirst(
                userId = currentUserId,
                existingId = existingId,
                title = title,
                description = description,
                subject = subject,
                chapter = chapter,
                priority = priority,
                dueDateKey = dueDateKey,
                completed = completed,
            )
            res.onSuccess {
                syncPublicLeaderboardStats()
                postMessage(if (existingId == null) "Task added." else "Task updated.")
            }.onFailure {
                postMessage(it.message ?: "Failed to save task.")
            }
        }
    }

    fun toggleTask(taskId: String) {
        if (taskId.startsWith("demo_")) {
            postMessage("Demo tasks are read-only. Create your own task or toggle off Demo Preview.")
            return
        }
        viewModelScope.launch {
            studyRepository.toggleTaskCompletedOfflineFirst(currentUserId, taskId)
            syncPublicLeaderboardStats()
        }
    }

    fun deleteTask(taskId: String) {
        if (taskId.startsWith("demo_")) return
        viewModelScope.launch {
            studyRepository.deleteTaskOfflineFirst(currentUserId, taskId)
            syncPublicLeaderboardStats()
            postMessage("Task removed.")
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            if (!studyRepository.isCurrentlyOnline()) {
                postMessage("You are offline. Changes are safely saved locally.")
                return@launch
            }
            val res = studyRepository.syncPendingChanges(currentUserId)
            studyRepository.pullCloudDataToLocal(currentUserId)
            syncPublicLeaderboardStats()
            postMessage(if (res.isSuccess) "All study data synced!" else "Some items could not sync. Retry later.")
        }
    }

    // ---------------------------------------------------------
    // Profile, Goals, Theme, Notifications & PDF Export
    // ---------------------------------------------------------
    fun saveProfile(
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
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val res = studyRepository.saveUserProfile(
                fullName = fullName,
                username = username,
                studentClass = studentClass,
                examTarget = examTarget,
                targetYear = targetYear,
                coachingName = coachingName,
                dailyGoalMinutes = dailyGoalMinutes,
                weeklyGoalMinutes = weeklyGoalMinutes,
                monthlyGoalMinutes = monthlyGoalMinutes,
                physicsGoalMinutes = physicsGoalMinutes,
                chemistryGoalMinutes = chemistryGoalMinutes,
                mathsGoalMinutes = mathsGoalMinutes,
                photoUrl = photoUrl,
                showOnLeaderboard = showOnLeaderboard,
                existingProfile = _userProfile.value,
            )
            res.onSuccess {
                syncPublicLeaderboardStats()
                postMessage("Profile saved!")
                onComplete(true)
            }.onFailure { err ->
                postMessage(err.message ?: "Could not save profile.")
                onComplete(false)
            }
        }
    }

    private fun syncPublicLeaderboardStats() {
        viewModelScope.launch {
            val prof = _userProfile.value ?: return@launch
            if (!studyRepository.isCurrentlyOnline()) return@launch
            val realStats = AnalyticsCalculator.compute(
                sessions = realSessions.value,
                tasks = realTasks.value,
                profile = prof,
                range = AnalyticsRange.LAST_30_DAYS,
                customStartKey = DateKeys.offsetDaysKey(-29),
                customEndKey = DateKeys.todayKey(),
            )
            studyRepository.upsertPublicProfile(
                uid = currentUserId,
                username = prof.username,
                displayName = prof.fullName,
                photoUrl = prof.photoUrl,
                studentClass = prof.studentClass,
                examTarget = prof.examTarget,
                targetYear = prof.targetYear,
                showOnLeaderboard = prof.showOnLeaderboard,
                dailyMinutes = (realStats.todaySeconds / 60L).toInt(),
                weeklyMinutes = (realStats.weeklySeconds / 60L).toInt(),
                monthlyMinutes = (realStats.monthlySeconds / 60L).toInt(),
                completedTasks = realTasks.value.count { it.completed },
                streakDays = realStats.currentStreakDays,
                consistencyScore = realStats.consistencyPercent,
            )
        }
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { preferencesManager.setTheme(pref) }
    }

    fun setDemoPreviewEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDemoPreview(enabled) }
    }

    fun updateNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            preferencesManager.saveNotificationPreferences(prefs)
            StudyReminderScheduler.applySchedule(appContext, prefs)
            postMessage("Notification preferences saved.")
        }
    }

    fun sendTestNotification() {
        StudyReminderScheduler.postNotification(
            appContext,
            5201,
            "JEE Study Tracker Reminder",
            "Daily goal: ${(_userProfile.value?.dailyGoalMinutes ?: 360) / 60}h. Keep your streak going!",
        )
        postMessage("Test reminder sent.")
    }

    fun selectAnalyticsRange(range: AnalyticsRange) {
        _analyticsRange.value = range
    }

    fun setCustomDateRange(startKey: String, endKey: String) {
        _customStartDateKey.value = startKey
        _customEndDateKey.value = endKey
        _analyticsRange.value = AnalyticsRange.CUSTOM
    }

    fun exportPdfReport(uri: Uri) {
        viewModelScope.launch {
            val snap = analytics.value
            val filteredSessions = sessions.value.filter { it.dateKey in snap.startDateKey..snap.endDateKey }
            val res = PdfReportGenerator.writeStudyReportPdf(
                context = appContext,
                uri = uri,
                profile = _userProfile.value,
                analytics = snap,
                sessions = filteredSessions,
            )
            postMessage(
                if (res.isSuccess) "PDF study report exported successfully!"
                else "PDF export failed: ${res.exceptionOrNull()?.message ?: "Unknown error"}"
            )
        }
    }

    // ---------------------------------------------------------
    // Study Groups, Chat, Doubts, Challenges & Moderation
    // ---------------------------------------------------------
    fun openGroupDetail(groupId: String) {
        closeGroupDetail()
        _activeGroupId.value = groupId
        groupDetailJobs = listOf(
            viewModelScope.launch {
                groupRepository.observeGroup(groupId)
                    .catch { err -> if (unwrapFirestoreError(err) == null) throw err }
                    .collect { _activeGroup.value = it }
            },
            viewModelScope.launch {
                groupRepository.observeMessages(groupId)
                    .catch { err -> if (unwrapFirestoreError(err) == null) throw err }
                    .collect { _activeGroupMessages.value = it }
            },
            viewModelScope.launch {
                groupRepository.observeSharedTasks(groupId)
                    .catch { err -> if (unwrapFirestoreError(err) == null) throw err }
                    .collect { _activeGroupTasks.value = it }
            },
            viewModelScope.launch {
                groupRepository.observeJoinRequests(groupId)
                    .catch { err -> if (unwrapFirestoreError(err) == null) throw err }
                    .collect { _activeGroupRequests.value = it }
            },
        )
    }

    fun closeGroupDetail() {
        groupDetailJobs.forEach { it.cancel() }
        groupDetailJobs = emptyList()
        _activeGroupId.value = null
        _activeGroup.value = null
        _activeGroupMessages.value = emptyList()
        _activeGroupTasks.value = emptyList()
        _activeGroupRequests.value = emptyList()
    }

    fun createGroup(
        name: String,
        description: String,
        rulesText: String?,
        requiresApproval: Boolean,
        searchable: Boolean,
        photoUrl: String?,
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            if (!studyRepository.isCurrentlyOnline()) {
                postMessage("Creating a study group requires an internet connection.")
                return@launch
            }
            groupRepository.createGroup(name, description, rulesText, requiresApproval, searchable, photoUrl)
                .onSuccess { id ->
                    postMessage("Free study group created!")
                    onCreated(id)
                }
                .onFailure { postMessage(it.message ?: "Failed to create group.") }
        }
    }

    fun joinGroup(groupId: String) {
        viewModelScope.launch {
            if (!studyRepository.isCurrentlyOnline()) {
                postMessage("Joining a study group requires an internet connection.")
                return@launch
            }
            val prof = _userProfile.value
            val username = prof?.username?.ifBlank { "student" } ?: "student"
            val displayName = prof?.fullName?.ifBlank { "JEE Aspirant" } ?: "JEE Aspirant"
            groupRepository.joinGroupOrRequest(groupId, username, displayName)
                .onSuccess { msg -> postMessage(msg) }
                .onFailure { postMessage(it.message ?: "Could not join group.") }
        }
    }

    fun joinByInviteCode(code: String) {
        viewModelScope.launch {
            if (!studyRepository.isCurrentlyOnline()) {
                postMessage("Joining by code requires an internet connection.")
                return@launch
            }
            val prof = _userProfile.value
            groupRepository.joinByInviteCode(
                inviteCode = code,
                username = prof?.username?.ifBlank { "student" } ?: "student",
                displayName = prof?.fullName?.ifBlank { "JEE Aspirant" } ?: "JEE Aspirant",
            ).onSuccess { postMessage(it) }
                .onFailure { postMessage(it.message ?: "Invalid invite code.") }
        }
    }

    fun leaveGroup(groupId: String, onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            groupRepository.leaveGroup(groupId)
                .onSuccess {
                    closeGroupDetail()
                    postMessage("You left the study group.")
                    onLeft()
                }
                .onFailure { postMessage(it.message ?: "Unable to leave group.") }
        }
    }

    fun sendGroupMessage(
        groupId: String,
        text: String,
        channel: String,
        subjectTag: JeeSubject?,
        replyTo: GroupMessage?,
        attachmentType: String = "NONE",
        attachmentName: String? = null,
        attachmentData: String? = null,
    ) {
        viewModelScope.launch {
            if (!studyRepository.isCurrentlyOnline()) {
                postMessage("Group messaging requires an internet connection.")
                return@launch
            }
            val prof = _userProfile.value
            groupRepository.sendMessage(
                groupId = groupId,
                senderName = prof?.fullName?.ifBlank { "JEE Student" } ?: "JEE Student",
                senderUsername = prof?.username?.ifBlank { "student" } ?: "student",
                senderPhotoUrl = prof?.photoUrl,
                text = text,
                channel = channel,
                subjectTag = subjectTag,
                replyToMessageId = replyTo?.id,
                replyToPreview = replyTo?.let { "@${it.senderUsername}: ${it.text.take(90)}" },
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachmentData = attachmentData,
            ).onFailure { postMessage(it.message ?: "Failed to send message.") }
        }
    }

    fun toggleReaction(groupId: String, msg: GroupMessage) {
        viewModelScope.launch { groupRepository.toggleMessageReaction(groupId, msg) }
    }

    fun togglePin(groupId: String, msg: GroupMessage) {
        viewModelScope.launch {
            groupRepository.togglePinMessage(groupId, msg)
                .onFailure { postMessage(it.message ?: "Only group admins can pin messages.") }
        }
    }

    fun deleteGroupMessage(groupId: String, msgId: String) {
        viewModelScope.launch {
            groupRepository.deleteMessage(groupId, msgId)
                .onFailure { postMessage(it.message ?: "Could not delete message.") }
        }
    }

    fun addGroupSharedTask(groupId: String, title: String, subject: JeeSubject, dueDateKey: String) {
        viewModelScope.launch {
            val name = _userProfile.value?.fullName?.ifBlank { "Student" } ?: "Student"
            groupRepository.addGroupSharedTask(groupId, name, title, subject, dueDateKey)
                .onSuccess { postMessage("Group challenge added!") }
                .onFailure { postMessage(it.message ?: "Could not add shared task.") }
        }
    }

    fun toggleGroupSharedTask(groupId: String, task: GroupSharedTask) {
        viewModelScope.launch { groupRepository.toggleGroupSharedTaskCompletion(groupId, task) }
    }

    fun approveRequest(groupId: String, req: GroupJoinRequest) {
        viewModelScope.launch {
            groupRepository.approveJoinRequest(groupId, req)
                .onSuccess { postMessage("Approved @${req.username}.") }
                .onFailure { postMessage(it.message ?: "Could not approve request.") }
        }
    }

    fun rejectRequest(groupId: String, reqUserId: String) {
        viewModelScope.launch {
            groupRepository.rejectJoinRequest(groupId, reqUserId)
                .onSuccess { postMessage("Request rejected.") }
        }
    }

    fun removeGroupMember(groupId: String, targetUid: String) {
        viewModelScope.launch {
            groupRepository.removeMember(groupId, targetUid)
                .onSuccess { postMessage("Member removed.") }
                .onFailure { postMessage(it.message ?: "Could not remove member.") }
        }
    }

    fun toggleGroupModerator(groupId: String, targetUid: String) {
        viewModelScope.launch {
            groupRepository.toggleModerator(groupId, targetUid)
                .onSuccess { postMessage("Moderator role updated.") }
                .onFailure { postMessage(it.message ?: "Could not update role.") }
        }
    }

    fun updateGroupSettings(
        groupId: String,
        name: String,
        description: String,
        rulesText: String?,
        announcement: String?,
        activeChallengeTitle: String?,
        requiresApproval: Boolean,
        photoUrl: String?,
    ) {
        viewModelScope.launch {
            groupRepository.updateGroupInfo(
                groupId, name, description, rulesText, announcement, activeChallengeTitle, requiresApproval, photoUrl
            ).onSuccess { postMessage("Group details updated.") }
                .onFailure { postMessage(it.message ?: "Could not update group.") }
        }
    }

    fun deleteGroup(groupId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            groupRepository.deleteGroup(groupId)
                .onSuccess {
                    closeGroupDetail()
                    postMessage("Group deleted.")
                    onDeleted()
                }
                .onFailure { postMessage(it.message ?: "Could not delete group.") }
        }
    }

    fun reportContent(
        targetUserId: String?,
        targetGroupId: String?,
        targetMessageId: String?,
        reason: String,
        snippet: String?,
    ) {
        viewModelScope.launch {
            val username = _userProfile.value?.username?.ifBlank { "student" } ?: "student"
            groupRepository.submitReport(username, targetUserId, targetGroupId, targetMessageId, reason, snippet)
                .onSuccess { postMessage("Report submitted to moderators.") }
                .onFailure { postMessage(it.message ?: "Could not submit report.") }
        }
    }

    fun blockUser(targetUid: String, targetUsername: String) {
        viewModelScope.launch {
            groupRepository.blockUser(targetUid, targetUsername)
                .onSuccess { postMessage("Blocked @$targetUsername. Their messages are now hidden.") }
                .onFailure { postMessage(it.message ?: "Could not block user.") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            groupRepository.unblockUser(targetUid)
                .onSuccess { postMessage("User unblocked.") }
        }
    }

    // ---------------------------------------------------------
    // Admin Dashboard (RBAC)
    // ---------------------------------------------------------
    fun loadAdminDashboard() {
        viewModelScope.launch {
            _adminLoading.value = true
            adminRepository.loadAdminDashboard()
                .onSuccess { _adminSnapshot.value = it }
                .onFailure { postMessage(it.message ?: "Admin access denied.") }
            _adminLoading.value = false
        }
    }

    fun adminToggleSuspendUser(targetUid: String, suspend: Boolean) {
        viewModelScope.launch {
            adminRepository.setUserSuspended(targetUid, suspend)
                .onSuccess {
                    postMessage(if (suspend) "Account suspended." else "Account restored.")
                    loadAdminDashboard()
                }
                .onFailure { postMessage(it.message ?: "Failed to update account status.") }
        }
    }

    fun adminUpdateReportStatus(reportId: String, status: String) {
        viewModelScope.launch {
            adminRepository.updateReportStatus(reportId, status)
                .onSuccess {
                    postMessage("Report marked $status.")
                    loadAdminDashboard()
                }
        }
    }

    fun adminDeleteReportedMessage(groupId: String, messageId: String, reportId: String) {
        viewModelScope.launch {
            adminRepository.deleteReportedMessage(groupId, messageId)
            adminRepository.updateReportStatus(reportId, "RESOLVED")
            postMessage("Message removed and report resolved.")
            loadAdminDashboard()
        }
    }

    fun adminDeleteGroup(groupId: String) {
        viewModelScope.launch {
            adminRepository.deleteGroupAsAdmin(groupId)
                .onSuccess {
                    postMessage("Group deleted by admin.")
                    loadAdminDashboard()
                }
        }
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
        groupDetailJobs.forEach { it.cancel() }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
