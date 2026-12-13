package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.JeeSubject
import com.example.data.model.TimerMode
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "jee_study_prefs")

data class NotificationPreferences(
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 7,
    val dailyReminderMinute: Int = 30,
    val goalRemindersEnabled: Boolean = true,
    val taskDeadlineRemindersEnabled: Boolean = true,
    val groupMessagesEnabled: Boolean = true,
    val groupAnnouncementsEnabled: Boolean = true,
    val weeklyReportEnabled: Boolean = true,
    val streakReminderEnabled: Boolean = true,
    val revisionReminderEnabled: Boolean = true,
)

data class PomodoroConfig(
    val workMinutes: Int = 50,
    val breakMinutes: Int = 10,
)

data class PersistedTimerAnchor(
    val active: Boolean = false,
    val running: Boolean = false,
    val onBreak: Boolean = false,
    val mode: TimerMode = TimerMode.STOPWATCH,
    val subject: JeeSubject = JeeSubject.PHYSICS,
    val chapter: String = "",
    val accumulatedStudySeconds: Long = 0L,
    val accumulatedBreakSeconds: Long = 0L,
    val segmentStartWallMillis: Long = 0L,
    val sessionStartedWallMillis: Long = 0L,
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_pref")
        val DEMO_PREVIEW = booleanPreferencesKey("demo_preview_enabled")
        val POMO_WORK_MIN = intPreferencesKey("pomo_work_min")
        val POMO_BREAK_MIN = intPreferencesKey("pomo_break_min")

        // Notifications
        val NOTIF_DAILY = booleanPreferencesKey("notif_daily")
        val NOTIF_DAILY_HOUR = intPreferencesKey("notif_daily_hour")
        val NOTIF_DAILY_MIN = intPreferencesKey("notif_daily_min")
        val NOTIF_GOAL = booleanPreferencesKey("notif_goal")
        val NOTIF_DEADLINE = booleanPreferencesKey("notif_deadline")
        val NOTIF_GROUP_MSG = booleanPreferencesKey("notif_group_msg")
        val NOTIF_GROUP_ANN = booleanPreferencesKey("notif_group_ann")
        val NOTIF_WEEKLY = booleanPreferencesKey("notif_weekly")
        val NOTIF_STREAK = booleanPreferencesKey("notif_streak")
        val NOTIF_REVISION = booleanPreferencesKey("notif_revision")

        // Timer persistence for background/screen-lock resilience
        val TIMER_ACTIVE = booleanPreferencesKey("timer_active")
        val TIMER_RUNNING = booleanPreferencesKey("timer_running")
        val TIMER_ON_BREAK = booleanPreferencesKey("timer_on_break")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_SUBJECT = stringPreferencesKey("timer_subject")
        val TIMER_CHAPTER = stringPreferencesKey("timer_chapter")
        val TIMER_ACC_STUDY = longPreferencesKey("timer_acc_study")
        val TIMER_ACC_BREAK = longPreferencesKey("timer_acc_break")
        val TIMER_SEG_START = longPreferencesKey("timer_seg_start")
        val TIMER_SESS_START = longPreferencesKey("timer_sess_start")
    }

    val themePreference: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.THEME]) {
            ThemePreference.LIGHT.name -> ThemePreference.LIGHT
            ThemePreference.DARK.name -> ThemePreference.DARK
            else -> ThemePreference.SYSTEM
        }
    }

    val demoPreviewEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DEMO_PREVIEW] ?: false
    }

    val pomodoroConfig: Flow<PomodoroConfig> = context.dataStore.data.map { prefs ->
        PomodoroConfig(
            workMinutes = (prefs[Keys.POMO_WORK_MIN] ?: 50).coerceIn(10, 120),
            breakMinutes = (prefs[Keys.POMO_BREAK_MIN] ?: 10).coerceIn(2, 45),
        )
    }

    val notificationPreferences: Flow<NotificationPreferences> = context.dataStore.data.map { prefs ->
        NotificationPreferences(
            dailyReminderEnabled = prefs[Keys.NOTIF_DAILY] ?: true,
            dailyReminderHour = prefs[Keys.NOTIF_DAILY_HOUR] ?: 7,
            dailyReminderMinute = prefs[Keys.NOTIF_DAILY_MIN] ?: 30,
            goalRemindersEnabled = prefs[Keys.NOTIF_GOAL] ?: true,
            taskDeadlineRemindersEnabled = prefs[Keys.NOTIF_DEADLINE] ?: true,
            groupMessagesEnabled = prefs[Keys.NOTIF_GROUP_MSG] ?: true,
            groupAnnouncementsEnabled = prefs[Keys.NOTIF_GROUP_ANN] ?: true,
            weeklyReportEnabled = prefs[Keys.NOTIF_WEEKLY] ?: true,
            streakReminderEnabled = prefs[Keys.NOTIF_STREAK] ?: true,
            revisionReminderEnabled = prefs[Keys.NOTIF_REVISION] ?: true,
        )
    }

    val timerAnchor: Flow<PersistedTimerAnchor> = context.dataStore.data.map { prefs ->
        PersistedTimerAnchor(
            active = prefs[Keys.TIMER_ACTIVE] ?: false,
            running = prefs[Keys.TIMER_RUNNING] ?: false,
            onBreak = prefs[Keys.TIMER_ON_BREAK] ?: false,
            mode = TimerMode.fromRaw(prefs[Keys.TIMER_MODE]),
            subject = JeeSubject.fromRaw(prefs[Keys.TIMER_SUBJECT]),
            chapter = prefs[Keys.TIMER_CHAPTER] ?: "",
            accumulatedStudySeconds = prefs[Keys.TIMER_ACC_STUDY] ?: 0L,
            accumulatedBreakSeconds = prefs[Keys.TIMER_ACC_BREAK] ?: 0L,
            segmentStartWallMillis = prefs[Keys.TIMER_SEG_START] ?: 0L,
            sessionStartedWallMillis = prefs[Keys.TIMER_SESS_START] ?: 0L,
        )
    }

    suspend fun setTheme(pref: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = pref.name }
    }

    suspend fun setDemoPreview(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_PREVIEW] = enabled }
    }

    suspend fun setPomodoroConfig(workMin: Int, breakMin: Int) {
        context.dataStore.edit {
            it[Keys.POMO_WORK_MIN] = workMin.coerceIn(10, 120)
            it[Keys.POMO_BREAK_MIN] = breakMin.coerceIn(2, 45)
        }
    }

    suspend fun saveNotificationPreferences(prefs: NotificationPreferences) {
        context.dataStore.edit {
            it[Keys.NOTIF_DAILY] = prefs.dailyReminderEnabled
            it[Keys.NOTIF_DAILY_HOUR] = prefs.dailyReminderHour
            it[Keys.NOTIF_DAILY_MIN] = prefs.dailyReminderMinute
            it[Keys.NOTIF_GOAL] = prefs.goalRemindersEnabled
            it[Keys.NOTIF_DEADLINE] = prefs.taskDeadlineRemindersEnabled
            it[Keys.NOTIF_GROUP_MSG] = prefs.groupMessagesEnabled
            it[Keys.NOTIF_GROUP_ANN] = prefs.groupAnnouncementsEnabled
            it[Keys.NOTIF_WEEKLY] = prefs.weeklyReportEnabled
            it[Keys.NOTIF_STREAK] = prefs.streakReminderEnabled
            it[Keys.NOTIF_REVISION] = prefs.revisionReminderEnabled
        }
    }

    suspend fun saveTimerAnchor(anchor: PersistedTimerAnchor) {
        context.dataStore.edit {
            it[Keys.TIMER_ACTIVE] = anchor.active
            it[Keys.TIMER_RUNNING] = anchor.running
            it[Keys.TIMER_ON_BREAK] = anchor.onBreak
            it[Keys.TIMER_MODE] = anchor.mode.name
            it[Keys.TIMER_SUBJECT] = anchor.subject.name
            it[Keys.TIMER_CHAPTER] = anchor.chapter
            it[Keys.TIMER_ACC_STUDY] = anchor.accumulatedStudySeconds
            it[Keys.TIMER_ACC_BREAK] = anchor.accumulatedBreakSeconds
            it[Keys.TIMER_SEG_START] = anchor.segmentStartWallMillis
            it[Keys.TIMER_SESS_START] = anchor.sessionStartedWallMillis
        }
    }
}
