package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class JeeSubject(val displayName: String, val shortCode: String) {
    PHYSICS("Physics", "PHY"),
    CHEMISTRY("Chemistry", "CHEM"),
    MATHEMATICS("Mathematics", "MATH"),
    GENERAL("General", "GEN");

    companion object {
        val studySubjects: List<JeeSubject> = listOf(PHYSICS, CHEMISTRY, MATHEMATICS)
        fun fromRaw(raw: String?): JeeSubject =
            entries.firstOrNull { it.name == raw } ?: PHYSICS
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TimerMode(val label: String) {
    STOPWATCH("Stopwatch"),
    POMODORO("Pomodoro");

    companion object {
        fun fromRaw(raw: String?): TimerMode =
            entries.firstOrNull { it.name == raw } ?: STOPWATCH
    }
}

enum class SyncState {
    SYNCED,
    WAITING_FOR_INTERNET,
    SYNCHRONIZING,
    SYNC_FAILED
}

enum class AnalyticsRange(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom Range")
}

enum class LeaderboardPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

object JeeCatalog {
    val studentClasses = listOf("11th", "12th", "Dropper")
    val examTargets = listOf("JEE Main", "JEE Advanced", "Both")
    val targetYears = listOf(2026, 2027, 2028, 2029)

    val chaptersBySubject: Map<JeeSubject, List<String>> = mapOf(
        JeeSubject.PHYSICS to listOf(
            "Kinematics",
            "Laws of Motion",
            "Work, Energy & Power",
            "Rotational Motion",
            "Gravitation",
            "Thermodynamics",
            "Electrostatics",
            "Current Electricity",
            "Magnetism & EMI",
            "Ray & Wave Optics",
            "Modern Physics",
        ),
        JeeSubject.CHEMISTRY to listOf(
            "Atomic Structure",
            "Chemical Bonding",
            "Chemical Equilibrium",
            "Thermodynamics",
            "Electrochemistry",
            "Chemical Kinetics",
            "Coordination Compounds",
            "GOC & Hydrocarbons",
            "Aldehydes & Ketones",
            "Biomolecules",
            "p-Block Elements",
        ),
        JeeSubject.MATHEMATICS to listOf(
            "Quadratic Equations",
            "Sequences & Series",
            "Permutations & Combinations",
            "Matrices & Determinants",
            "Straight Lines & Circles",
            "Conic Sections",
            "Limits & Continuity",
            "Differential Calculus",
            "Indefinite & Definite Integration",
            "Differential Equations",
            "Vectors & 3D Geometry",
            "Probability",
        ),
        JeeSubject.GENERAL to listOf(
            "Full Syllabus Mock Test",
            "PYQ Revision",
            "Error Notebook Review",
            "Formula Sheet Drill",
        ),
    )

    val motivationalQuotes = listOf(
        "Consistency beats intensity. One focused hour every day builds an IIT rank.",
        "Every tough numerical you struggle through today becomes easy marks in the exam hall.",
        "Discipline is choosing your JEE target over momentary distraction.",
        "Small daily improvements in Physics, Chemistry, and Maths compound into extraordinary results.",
        "Don't watch the clock; track your focus and make every session count.",
        "Revision turns hard-earned knowledge into exam-day speed and accuracy.",
        "Your future self at your dream IIT will thank you for today's study streak.",
    )
}

object DateKeys {
    private fun formatter(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = formatter().format(Date())

    fun offsetDaysKey(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return formatter().format(cal.time)
    }

    fun fromMillis(millis: Long): String = formatter().format(Date(millis))

    fun parseToMillis(dateKey: String): Long {
        return try {
            formatter().parse(dateKey)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun shortLabel(dateKey: String): String {
        return try {
            val date = formatter().parse(dateKey) ?: return dateKey
            SimpleDateFormat("dd MMM", Locale.US).format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun dayOfWeekShort(dateKey: String): String {
        return try {
            val date = formatter().parse(dateKey) ?: return ""
            SimpleDateFormat("EEE", Locale.US).format(date)
        } catch (_: Exception) {
            ""
        }
    }

    fun currentMonthPrefix(): String = todayKey().take(7)

    fun startOfThisWeekKey(): String {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return formatter().format(cal.time)
    }

    fun startOfThisMonthKey(): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return formatter().format(cal.time)
    }

    fun keysInLastDays(days: Int): List<String> {
        return (days - 1 downTo 0).map { offset -> offsetDaysKey(-offset) }
    }
}

fun formatDurationHms(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

fun formatDurationShort(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        m > 0 -> "${m}m"
        safe > 0 -> "${safe}s"
        else -> "0m"
    }
}

fun formatMinutesShort(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val username: String = "",
    val fullName: String = "",
    val photoUrl: String? = null,
    val studentClass: String = "12th",
    val examTarget: String = "Both",
    val targetYear: Int = 2027,
    val coachingName: String? = null,
    val dailyGoalMinutes: Int = 360,
    val weeklyGoalMinutes: Int = 2520,
    val monthlyGoalMinutes: Int = 10800,
    val physicsGoalMinutes: Int = 120,
    val chemistryGoalMinutes: Int = 120,
    val mathsGoalMinutes: Int = 120,
    val showOnLeaderboard: Boolean = true,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val studentClass: String = "12th",
    val examTarget: String = "Both",
    val targetYear: Int = 2027,
    val dailyStudyMinutes: Int = 0,
    val weeklyStudyMinutes: Int = 0,
    val monthlyStudyMinutes: Int = 0,
    val completedTasksCount: Int = 0,
    val streakDays: Int = 0,
    val consistencyScore: Int = 0,
    val showOnLeaderboard: Boolean = true,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = JeeSubject.PHYSICS.name,
    val chapter: String? = null,
    val durationSeconds: Long = 0L,
    val breakSeconds: Long = 0L,
    val mode: String = TimerMode.STOPWATCH.name,
    val notes: String? = null,
    val dateKey: String = DateKeys.todayKey(),
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val syncStatus: String = SyncState.SYNCED.name,
    val sampleData: Boolean = false,
) {
    val subjectEnum: JeeSubject get() = JeeSubject.fromRaw(subject)
    val modeEnum: TimerMode get() = TimerMode.fromRaw(mode)
}

@Keep
@IgnoreExtraProperties
data class StudyTaskRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String? = null,
    val subject: String = JeeSubject.PHYSICS.name,
    val chapter: String? = null,
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDateKey: String = DateKeys.todayKey(),
    val completed: Boolean = false,
    val completedAtMillis: Long? = null,
    val syncStatus: String = SyncState.SYNCED.name,
    val sampleData: Boolean = false,
) {
    val subjectEnum: JeeSubject get() = JeeSubject.fromRaw(subject)
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class StudyGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val inviteCode: String = "",
    val photoUrl: String? = null,
    val rulesText: String? = null,
    val announcement: String? = null,
    val activeChallengeTitle: String? = null,
    val creatorId: String = "",
    val adminIds: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val memberCount: Int = 1,
    val requiresApproval: Boolean = false,
    val searchable: Boolean = true,
    val totalWeeklyMinutes: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GroupJoinRequest(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GroupMessage(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderPhotoUrl: String? = null,
    val text: String = "",
    val channel: String = "GENERAL",
    val subjectTag: String? = null,
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null,
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentData: String? = null,
    val pinned: Boolean = false,
    val reactionUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GroupSharedTask(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val title: String = "",
    val subject: String = JeeSubject.PHYSICS.name,
    val dueDateKey: String = DateKeys.todayKey(),
    val completedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterUsername: String = "",
    val targetUserId: String? = null,
    val targetGroupId: String? = null,
    val targetMessageId: String? = null,
    val reason: String = "",
    val contentSnippet: String? = null,
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockedUserRecord(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class StudyAnalyticsSnapshot(
    val rangeLabel: String = "Last 7 Days",
    val startDateKey: String = DateKeys.offsetDaysKey(-6),
    val endDateKey: String = DateKeys.todayKey(),
    val totalSeconds: Long = 0L,
    val todaySeconds: Long = 0L,
    val weeklySeconds: Long = 0L,
    val monthlySeconds: Long = 0L,
    val averageDailySeconds: Long = 0L,
    val longestSessionSeconds: Long = 0L,
    val longestDaySeconds: Long = 0L,
    val longestDayKey: String? = null,
    val mostProductiveDayKey: String? = null,
    val completedSessionsCount: Int = 0,
    val completedTasksInRange: Int = 0,
    val dailyTaskCompletionPercent: Int = 0,
    val dailyGoalPercent: Int = 0,
    val weeklyGoalPercent: Int = 0,
    val monthlyGoalPercent: Int = 0,
    val currentStreakDays: Int = 0,
    val productiveDaysCount: Int = 0,
    val consistencyPercent: Int = 0,
    val subjectSeconds: Map<JeeSubject, Long> = emptyMap(),
    val dailyTimeline: List<Pair<String, Long>> = emptyList(),
    val monthHeatmap: Map<String, Long> = emptyMap(),
)

/**
 * Sample demonstration dataset — strictly isolated in memory and NEVER synced or mixed
 * into real user Firestore/Room records. Activated only when the student toggles Demo Preview.
 */
object SampleDemoData {
    fun demoSessions(uid: String): List<StudySessionRecord> {
        val now = System.currentTimeMillis()
        return listOf(
            StudySessionRecord(
                id = "demo_s1",
                userId = uid,
                subject = JeeSubject.PHYSICS.name,
                chapter = "Electrostatics",
                durationSeconds = 5400L,
                breakSeconds = 600L,
                mode = TimerMode.POMODORO.name,
                notes = "[Demo] Solved 30 Gauss Law numericals",
                dateKey = DateKeys.todayKey(),
                startedAtMillis = now - 7200_000L,
                endedAtMillis = now - 1800_000L,
                sampleData = true,
            ),
            StudySessionRecord(
                id = "demo_s2",
                userId = uid,
                subject = JeeSubject.CHEMISTRY.name,
                chapter = "Chemical Bonding",
                durationSeconds = 4200L,
                breakSeconds = 300L,
                mode = TimerMode.STOPWATCH.name,
                notes = "[Demo] VSEPR & MOT molecular orbital diagrams",
                dateKey = DateKeys.todayKey(),
                startedAtMillis = now - 15000_000L,
                endedAtMillis = now - 10800_000L,
                sampleData = true,
            ),
            StudySessionRecord(
                id = "demo_s3",
                userId = uid,
                subject = JeeSubject.MATHEMATICS.name,
                chapter = "Indefinite & Definite Integration",
                durationSeconds = 6300L,
                breakSeconds = 600L,
                mode = TimerMode.POMODORO.name,
                notes = "[Demo] 25 JEE Advanced PYQs on King property",
                dateKey = DateKeys.offsetDaysKey(-1),
                startedAtMillis = now - 95000_000L,
                endedAtMillis = now - 88700_000L,
                sampleData = true,
            ),
            StudySessionRecord(
                id = "demo_s4",
                userId = uid,
                subject = JeeSubject.PHYSICS.name,
                chapter = "Rotational Motion",
                durationSeconds = 4800L,
                breakSeconds = 300L,
                mode = TimerMode.STOPWATCH.name,
                notes = "[Demo] Rolling without slipping & angular momentum",
                dateKey = DateKeys.offsetDaysKey(-2),
                startedAtMillis = now - 180000_000L,
                endedAtMillis = now - 175200_000L,
                sampleData = true,
            ),
            StudySessionRecord(
                id = "demo_s5",
                userId = uid,
                subject = JeeSubject.CHEMISTRY.name,
                chapter = "GOC & Hydrocarbons",
                durationSeconds = 5100L,
                breakSeconds = 600L,
                mode = TimerMode.POMODORO.name,
                notes = "[Demo] Reaction mechanism flowchart revision",
                dateKey = DateKeys.offsetDaysKey(-3),
                startedAtMillis = now - 265000_000L,
                endedAtMillis = now - 259900_000L,
                sampleData = true,
            ),
            StudySessionRecord(
                id = "demo_s6",
                userId = uid,
                subject = JeeSubject.MATHEMATICS.name,
                chapter = "Matrices & Determinants",
                durationSeconds = 4500L,
                breakSeconds = 300L,
                mode = TimerMode.STOPWATCH.name,
                notes = "[Demo] Adjoint & system of linear equations",
                dateKey = DateKeys.offsetDaysKey(-4),
                startedAtMillis = now - 350000_000L,
                endedAtMillis = now - 345500_000L,
                sampleData = true,
            ),
        )
    }

    fun demoTasks(uid: String): List<StudyTaskRecord> = listOf(
        StudyTaskRecord(
            id = "demo_t1",
            userId = uid,
            title = "Complete Electrostatics & solve 30 numericals",
            description = "[Demo] Focus on electric dipole and Gauss law shells",
            subject = JeeSubject.PHYSICS.name,
            chapter = "Electrostatics",
            priority = TaskPriority.HIGH.name,
            dueDateKey = DateKeys.todayKey(),
            completed = true,
            completedAtMillis = System.currentTimeMillis() - 3600_000L,
            sampleData = true,
        ),
        StudyTaskRecord(
            id = "demo_t2",
            userId = uid,
            title = "Revise Chemical Bonding & Organic Chemistry notes",
            description = "[Demo] Hybridization, dipole moment, and inductive effect",
            subject = JeeSubject.CHEMISTRY.name,
            chapter = "Chemical Bonding",
            priority = TaskPriority.MEDIUM.name,
            dueDateKey = DateKeys.todayKey(),
            completed = false,
            sampleData = true,
        ),
        StudyTaskRecord(
            id = "demo_t3",
            userId = uid,
            title = "Practice Integration — solve 25 PYQs",
            description = "[Demo] Definite integrals and Leibnitz rule",
            subject = JeeSubject.MATHEMATICS.name,
            chapter = "Indefinite & Definite Integration",
            priority = TaskPriority.HIGH.name,
            dueDateKey = DateKeys.todayKey(),
            completed = false,
            sampleData = true,
        ),
    )
}
