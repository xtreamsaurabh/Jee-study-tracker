package com.example.data.model

import kotlin.math.roundToInt

object AnalyticsCalculator {

    fun resolveDateRange(
        range: AnalyticsRange,
        customStartKey: String,
        customEndKey: String,
    ): Pair<String, String> {
        val today = DateKeys.todayKey()
        return when (range) {
            AnalyticsRange.TODAY -> today to today
            AnalyticsRange.YESTERDAY -> {
                val y = DateKeys.offsetDaysKey(-1)
                y to y
            }
            AnalyticsRange.LAST_7_DAYS -> DateKeys.offsetDaysKey(-6) to today
            AnalyticsRange.LAST_30_DAYS -> DateKeys.offsetDaysKey(-29) to today
            AnalyticsRange.THIS_WEEK -> DateKeys.startOfThisWeekKey() to today
            AnalyticsRange.THIS_MONTH -> DateKeys.startOfThisMonthKey() to today
            AnalyticsRange.CUSTOM -> {
                if (customStartKey <= customEndKey) customStartKey to customEndKey
                else customEndKey to customStartKey
            }
        }
    }

    fun compute(
        sessions: List<StudySessionRecord>,
        tasks: List<StudyTaskRecord>,
        profile: UserProfile?,
        range: AnalyticsRange,
        customStartKey: String,
        customEndKey: String,
    ): StudyAnalyticsSnapshot {
        val (startKey, endKey) = resolveDateRange(range, customStartKey, customEndKey)
        val today = DateKeys.todayKey()
        val weekStart = DateKeys.offsetDaysKey(-6)
        val monthStart = DateKeys.offsetDaysKey(-29)

        val inRange = sessions.filter { it.dateKey in startKey..endKey }
        val todaySessions = sessions.filter { it.dateKey == today }
        val weekSessions = sessions.filter { it.dateKey in weekStart..today }
        val monthSessions = sessions.filter { it.dateKey in monthStart..today }

        val totalSeconds = inRange.sumOf { it.durationSeconds }
        val todaySeconds = todaySessions.sumOf { it.durationSeconds }
        val weeklySeconds = weekSessions.sumOf { it.durationSeconds }
        val monthlySeconds = monthSessions.sumOf { it.durationSeconds }

        val dayMillis = 86_400_000L
        val spanDays = (((DateKeys.parseToMillis(endKey) - DateKeys.parseToMillis(startKey)) / dayMillis) + 1)
            .coerceIn(1L, 365L)
            .toInt()

        val averageDailySeconds = totalSeconds / spanDays
        val longestSessionSeconds = inRange.maxOfOrNull { it.durationSeconds } ?: 0L

        val byDayInRange = inRange.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val bestDayEntry = byDayInRange.maxByOrNull { it.value }

        val subjectMap = JeeSubject.studySubjects.associateWith { subj ->
            inRange.filter { it.subjectEnum == subj }.sumOf { it.durationSeconds }
        }

        // Daily timeline for chart (up to 14 or 30 points cleanly)
        val chartDays = when (range) {
            AnalyticsRange.TODAY, AnalyticsRange.YESTERDAY -> DateKeys.keysInLastDays(7)
            AnalyticsRange.LAST_7_DAYS, AnalyticsRange.THIS_WEEK -> DateKeys.keysInLastDays(7)
            AnalyticsRange.LAST_30_DAYS, AnalyticsRange.THIS_MONTH -> DateKeys.keysInLastDays(14)
            AnalyticsRange.CUSTOM -> {
                val keys = mutableListOf<String>()
                var cursor = DateKeys.parseToMillis(startKey)
                val endMs = DateKeys.parseToMillis(endKey)
                while (cursor <= endMs && keys.size < 31) {
                    keys += DateKeys.fromMillis(cursor)
                    cursor += dayMillis
                }
                keys.ifEmpty { DateKeys.keysInLastDays(7) }
            }
        }
        val allByDay = sessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val timeline = chartDays.map { key -> key to (allByDay[key] ?: 0L) }

        // Study streak calculation (consecutive days with >= 15 min or any saved session ending today or yesterday)
        var streak = 0
        val startOffset = if ((allByDay[today] ?: 0L) > 0L) 0 else -1
        for (i in 0 until 365) {
            val k = DateKeys.offsetDaysKey(startOffset - i)
            if ((allByDay[k] ?: 0L) > 0L) {
                streak++
            } else {
                break
            }
        }

        // Monthly heatmap (last 30 days)
        val last30Keys = DateKeys.keysInLastDays(30)
        val heatmap = last30Keys.associateWith { allByDay[it] ?: 0L }
        val productiveDays = byDayInRange.values.count { it >= 1800L } // >= 30m counts as productive day
        val consistencyPercent = ((productiveDays.toFloat() / spanDays.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)

        val dailyGoalSec = ((profile?.dailyGoalMinutes ?: 360) * 60L).coerceAtLeast(1800L)
        val weeklyGoalSec = ((profile?.weeklyGoalMinutes ?: 2520) * 60L).coerceAtLeast(3600L)
        val monthlyGoalSec = ((profile?.monthlyGoalMinutes ?: 10800) * 60L).coerceAtLeast(7200L)

        val dailyGoalPct = ((todaySeconds.toFloat() / dailyGoalSec.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val weeklyGoalPct = ((weeklySeconds.toFloat() / weeklyGoalSec.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val monthlyGoalPct = ((monthlySeconds.toFloat() / monthlyGoalSec.toFloat()) * 100f).roundToInt().coerceIn(0, 100)

        val todayTasks = tasks.filter { it.dueDateKey == today }
        val dailyTaskPct = if (todayTasks.isEmpty()) 0 else {
            ((todayTasks.count { it.completed }.toFloat() / todayTasks.size.toFloat()) * 100f).roundToInt()
        }
        val completedTasksInRange = tasks.count { it.completed && it.dueDateKey in startKey..endKey }

        return StudyAnalyticsSnapshot(
            rangeLabel = range.label,
            startDateKey = startKey,
            endDateKey = endKey,
            totalSeconds = totalSeconds,
            todaySeconds = todaySeconds,
            weeklySeconds = weeklySeconds,
            monthlySeconds = monthlySeconds,
            averageDailySeconds = averageDailySeconds,
            longestSessionSeconds = longestSessionSeconds,
            longestDaySeconds = bestDayEntry?.value ?: 0L,
            longestDayKey = bestDayEntry?.key,
            mostProductiveDayKey = bestDayEntry?.key,
            completedSessionsCount = inRange.size,
            completedTasksInRange = completedTasksInRange,
            dailyTaskCompletionPercent = dailyTaskPct,
            dailyGoalPercent = dailyGoalPct,
            weeklyGoalPercent = weeklyGoalPct,
            monthlyGoalPercent = monthlyGoalPct,
            currentStreakDays = streak,
            productiveDaysCount = productiveDays,
            consistencyPercent = consistencyPercent,
            subjectSeconds = subjectMap,
            dailyTimeline = timeline,
            monthHeatmap = heatmap,
        )
    }
}
