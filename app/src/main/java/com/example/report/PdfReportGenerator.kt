package com.example.report

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.model.DateKeys
import com.example.data.model.JeeSubject
import com.example.data.model.StudyAnalyticsSnapshot
import com.example.data.model.StudySessionRecord
import com.example.data.model.UserProfile
import com.example.data.model.formatDurationShort
import com.example.data.model.formatMinutesShort

object PdfReportGenerator {

    fun writeStudyReportPdf(
        context: Context,
        uri: Uri,
        profile: UserProfile?,
        analytics: StudyAnalyticsSnapshot,
        sessions: List<StudySessionRecord>,
    ): Result<Unit> {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val navyPaint = Paint().apply {
                color = Color.rgb(16, 42, 99)
                style = Paint.Style.FILL
            }
            val violetPaint = Paint().apply {
                color = Color.rgb(109, 40, 217)
                style = Paint.Style.FILL
            }
            val skyPaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                style = Paint.Style.FILL
            }
            val headerTitlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerSubPaint = Paint().apply {
                color = Color.rgb(219, 234, 254)
                textSize = 11f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(16, 42, 99)
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10f
                isAntiAlias = true
            }
            val cardBgPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 108f, navyPaint)
            canvas.drawText("JEE Study Tracker — Performance Report", 36f, 44f, headerTitlePaint)
            val studentLine = buildString {
                append(profile?.fullName?.ifBlank { "JEE Aspirant" } ?: "JEE Aspirant")
                profile?.username?.takeIf { it.isNotBlank() }?.let { append(" (@$it)") }
                append("  •  Class ${profile?.studentClass ?: "12th"}  •  ${profile?.examTarget ?: "JEE"} ${profile?.targetYear ?: 2027}")
            }
            canvas.drawText(studentLine, 36f, 68f, headerSubPaint)
            canvas.drawText(
                "Period: ${analytics.rangeLabel} (${analytics.startDateKey} to ${analytics.endDateKey})  •  Generated: ${DateKeys.todayKey()}",
                36f,
                88f,
                headerSubPaint,
            )

            // Summary KPI Grid
            var y = 136f
            canvas.drawText("Executive Summary", 36f, y, sectionPaint)
            y += 14f

            val kpis = listOf(
                "Total Study Time" to formatDurationShort(analytics.totalSeconds),
                "Daily Average" to formatDurationShort(analytics.averageDailySeconds),
                "Current Streak" to "${analytics.currentStreakDays} days",
                "Consistency" to "${analytics.consistencyPercent}%",
                "Completed Sessions" to "${analytics.completedSessionsCount}",
                "Longest Session" to formatDurationShort(analytics.longestSessionSeconds),
            )
            kpis.chunked(3).forEach { row ->
                row.forEachIndexed { idx, (label, value) ->
                    val left = 36f + idx * 178f
                    canvas.drawRoundRect(left, y, left + 166f, y + 54f, 8f, 8f, cardBgPaint)
                    canvas.drawText(label, left + 12f, y + 20f, mutedPaint)
                    canvas.drawText(value, left + 12f, y + 42f, sectionPaint)
                }
                y += 66f
            }

            // Subject Breakdown
            y += 10f
            canvas.drawText("Subject-Wise Distribution", 36f, y, sectionPaint)
            y += 18f

            val maxSubj = analytics.subjectSeconds.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            val subjectPaints = mapOf(
                JeeSubject.PHYSICS to navyPaint,
                JeeSubject.CHEMISTRY to violetPaint,
                JeeSubject.MATHEMATICS to skyPaint,
            )
            JeeSubject.studySubjects.forEach { subj ->
                val sec = analytics.subjectSeconds[subj] ?: 0L
                val ratio = (sec.toFloat() / maxSubj.toFloat()).coerceIn(0f, 1f)
                canvas.drawText(subj.displayName, 36f, y + 12f, bodyPaint)
                canvas.drawRoundRect(130f, y, 470f, y + 16f, 6f, 6f, cardBgPaint)
                if (ratio > 0f) {
                    canvas.drawRoundRect(130f, y, 130f + (340f * ratio), y + 16f, 6f, 6f, subjectPaints[subj] ?: navyPaint)
                }
                canvas.drawText(formatDurationShort(sec), 482f, y + 12f, bodyPaint)
                y += 28f
            }

            // Goal Progress
            y += 12f
            canvas.drawText("Goal Attainment & Tasks", 36f, y, sectionPaint)
            y += 18f
            canvas.drawText(
                "Daily Goal: ${formatMinutesShort(profile?.dailyGoalMinutes ?: 360)} (${analytics.dailyGoalPercent}% today)   •   Weekly Goal: ${analytics.weeklyGoalPercent}%   •   Monthly Goal: ${analytics.monthlyGoalPercent}%",
                36f,
                y,
                bodyPaint,
            )
            y += 18f
            canvas.drawText(
                "Tasks Completed in Range: ${analytics.completedTasksInRange}   •   Today's Task Completion: ${analytics.dailyTaskCompletionPercent}%   •   Productive Days: ${analytics.productiveDaysCount}",
                36f,
                y,
                bodyPaint,
            )

            // Recent Sessions Table
            y += 30f
            canvas.drawText("Recent Study Sessions (Top 12)", 36f, y, sectionPaint)
            y += 18f
            canvas.drawText("Date", 36f, y, mutedPaint)
            canvas.drawText("Subject", 112f, y, mutedPaint)
            canvas.drawText("Chapter / Notes", 198f, y, mutedPaint)
            canvas.drawText("Duration", 488f, y, mutedPaint)
            y += 8f
            canvas.drawLine(36f, y, 559f, y, mutedPaint)
            y += 16f

            sessions.take(12).forEach { sess ->
                if (y < 790f) {
                    canvas.drawText(sess.dateKey, 36f, y, bodyPaint)
                    canvas.drawText(sess.subjectEnum.displayName, 112f, y, bodyPaint)
                    val desc = (sess.chapter ?: sess.notes ?: sess.modeEnum.label).take(40)
                    canvas.drawText(desc, 198f, y, bodyPaint)
                    canvas.drawText(formatDurationShort(sess.durationSeconds), 488f, y, bodyPaint)
                    y += 20f
                }
            }

            // Footer
            canvas.drawText(
                "100% Free JEE Student Productivity Platform — Stay Consistent & Focused.",
                36f,
                820f,
                mutedPaint,
            )

            document.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: throw IllegalStateException("Unable to open destination file for PDF export.")
            document.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
