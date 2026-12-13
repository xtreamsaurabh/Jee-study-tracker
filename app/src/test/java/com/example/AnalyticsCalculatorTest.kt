package com.example

import com.example.data.model.AnalyticsCalculator
import com.example.data.model.AnalyticsRange
import com.example.data.model.DateKeys
import com.example.data.model.JeeSubject
import com.example.data.model.SampleDemoData
import com.example.data.model.StudySessionRecord
import com.example.data.model.StudyTaskRecord
import com.example.data.model.TaskPriority
import com.example.data.model.TimerMode
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsCalculatorTest {

    private fun makeSession(
        id: String,
        subject: JeeSubject,
        seconds: Long,
        dateKey: String,
    ): StudySessionRecord = StudySessionRecord(
        id = id,
        userId = "student_1",
        subject = subject.name,
        chapter = "Electrostatics",
        durationSeconds = seconds,
        breakSeconds = 300L,
        mode = TimerMode.POMODORO.name,
        notes = "Test notes",
        dateKey = dateKey,
        startedAtMillis = 1000L,
        endedAtMillis = 1000L + seconds * 1000L,
    )

    private fun makeTask(
        id: String,
        dueDateKey: String,
        completed: Boolean,
    ): StudyTaskRecord = StudyTaskRecord(
        id = id,
        userId = "student_1",
        title = "Task $id",
        subject = JeeSubject.PHYSICS.name,
        priority = TaskPriority.HIGH.name,
        dueDateKey = dueDateKey,
        completed = completed,
    )

    @Test
    fun compute_aggregatesDailyWeeklySubjectAndStreaksAccurately() {
        val today = DateKeys.todayKey()
        val yesterday = DateKeys.offsetDaysKey(-1)
        val twoDaysAgo = DateKeys.offsetDaysKey(-2)

        val sessions = listOf(
            makeSession("s1", JeeSubject.PHYSICS, 3600L, today),
            makeSession("s2", JeeSubject.CHEMISTRY, 1800L, today),
            makeSession("s3", JeeSubject.MATHEMATICS, 7200L, yesterday),
            makeSession("s4", JeeSubject.PHYSICS, 5400L, twoDaysAgo),
        )
        val tasks = listOf(
            makeTask("t1", today, completed = true),
            makeTask("t2", today, completed = false),
            makeTask("t3", yesterday, completed = true),
        )
        val profile = UserProfile(
            userId = "student_1",
            username = "jee_topper",
            fullName = "Aarav",
            dailyGoalMinutes = 180,
            weeklyGoalMinutes = 1260,
            monthlyGoalMinutes = 5400,
        )

        val snapshot = AnalyticsCalculator.compute(
            sessions = sessions,
            tasks = tasks,
            profile = profile,
            range = AnalyticsRange.LAST_7_DAYS,
            customStartKey = twoDaysAgo,
            customEndKey = today,
        )

        assertEquals(5400L, snapshot.todaySeconds)
        assertEquals(18000L, snapshot.weeklySeconds)
        assertEquals(7200L, snapshot.longestSessionSeconds)
        assertEquals(4, snapshot.completedSessionsCount)
        assertEquals(9000L, snapshot.subjectSeconds[JeeSubject.PHYSICS])
        assertEquals(1800L, snapshot.subjectSeconds[JeeSubject.CHEMISTRY])
        assertEquals(7200L, snapshot.subjectSeconds[JeeSubject.MATHEMATICS])
        assertEquals(3, snapshot.currentStreakDays)
        assertEquals(50, snapshot.dailyTaskCompletionPercent)
        assertEquals(50, snapshot.dailyGoalPercent)
        assertEquals(yesterday, snapshot.mostProductiveDayKey)
        assertEquals(30, snapshot.monthHeatmap.size)
    }

    @Test
    fun compute_customDateRangeFiltersSessionsCorrectly() {
        val d0 = DateKeys.todayKey()
        val d2 = DateKeys.offsetDaysKey(-2)
        val d10 = DateKeys.offsetDaysKey(-10)

        val sessions = listOf(
            makeSession("s1", JeeSubject.PHYSICS, 3600L, d0),
            makeSession("s2", JeeSubject.CHEMISTRY, 2400L, d2),
            makeSession("s3", JeeSubject.MATHEMATICS, 5000L, d10),
        )

        val snapshot = AnalyticsCalculator.compute(
            sessions = sessions,
            tasks = emptyList(),
            profile = null,
            range = AnalyticsRange.CUSTOM,
            customStartKey = d2,
            customEndKey = d0,
        )

        assertEquals(6000L, snapshot.totalSeconds)
        assertEquals(2, snapshot.completedSessionsCount)
    }

    @Test
    fun demoData_isStrictlyTaggedAsDemoRecords() {
        val demoSessions = SampleDemoData.demoSessions("u1")
        val demoTasks = SampleDemoData.demoTasks("u1")
        assertTrue(demoSessions.isNotEmpty())
        assertTrue(demoTasks.isNotEmpty())
        assertTrue(demoSessions.all { it.id.startsWith("demo_") })
        assertTrue(demoTasks.all { it.id.startsWith("demo_") })
    }
}
