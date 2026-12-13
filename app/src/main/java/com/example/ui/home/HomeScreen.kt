package com.example.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DateKeys
import com.example.data.model.JeeCatalog
import com.example.data.model.JeeSubject
import com.example.data.model.StudyAnalyticsSnapshot
import com.example.data.model.StudySessionRecord
import com.example.data.model.StudyTaskRecord
import com.example.data.model.SyncState
import com.example.data.model.UserProfile
import com.example.data.model.formatDurationShort
import com.example.data.model.formatMinutesShort
import com.example.ui.components.DailyStudyBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SubjectBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.subjectColor
import com.example.ui.theme.HeroNavyEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StreakOrange
import com.example.ui.theme.SuccessGreen

@Composable
fun HomeScreen(
    profile: UserProfile?,
    analytics: StudyAnalyticsSnapshot,
    recentSessions: List<StudySessionRecord>,
    tasks: List<StudyTaskRecord>,
    syncState: SyncState,
    isOnline: Boolean,
    pendingSyncCount: Int,
    demoPreviewEnabled: Boolean,
    onSyncClick: () -> Unit,
    onQuickStartSubject: (JeeSubject) -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTimer: () -> Unit,
    onToggleTask: (String) -> Unit,
) {
    val quoteIndex = remember { (DateKeys.todayKey().hashCode().and(0x7FFFFFFF)) % JeeCatalog.motivationalQuotes.size }
    val quote = JeeCatalog.motivationalQuotes[quoteIndex]
    var selectedBar by remember { mutableStateOf<Int?>(null) }

    val upcomingTasks = remember(tasks) {
        tasks.filter { !it.completed }.take(4)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Hero Header Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(HeroNavyStart, HeroNavyEnd))),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_study_1797177104430),
                    contentDescription = "Dashboard hero illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    HeroNavyStart.copy(alpha = 0.94f),
                                    HeroNavyStart.copy(alpha = 0.68f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SyncStatusPill(
                            syncState = syncState,
                            isOnline = isOnline,
                            pendingCount = pendingSyncCount,
                            onClick = onSyncClick,
                        )
                        Surface(
                            color = StreakOrange.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak", tint = StreakOrange, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${analytics.currentStreakDays}d streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFEDD5),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Welcome back, ${profile?.fullName?.split(" ")?.firstOrNull() ?: "Aspirant"}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${profile?.examTarget ?: "JEE"} ${profile?.targetYear ?: 2027} • Class ${profile?.studentClass ?: "12th"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                        )
                    }

                    if (demoPreviewEnabled) {
                        Surface(
                            color = Color(0xFF6D28D9).copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Demo Preview ON — sample study stats shown alongside your real records (toggle off in Profile).",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Today's Study Goal Ring + Quick Metrics
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val progress = (analytics.dailyGoalPercent / 100f).coerceIn(0f, 1f)
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val activeColor = MaterialTheme.colorScheme.primary
                    val secondaryColor = MaterialTheme.colorScheme.secondary

                    Box(
                        modifier = Modifier.size(104.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(activeColor, secondaryColor, activeColor)),
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${analytics.dailyGoalPercent}%",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Daily Goal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Today's Focus",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatDurationShort(analytics.todaySeconds),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Target: ${formatMinutesShort(profile?.dailyGoalMinutes ?: 360)} • Tasks: ${analytics.dailyTaskCompletionPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = onOpenTimer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("home_start_timer_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start Study Timer")
                        }
                    }
                }
            }
        }

        // 3. Quick Start by Subject
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick Start Subject",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    JeeSubject.studySubjects.forEach { subj ->
                        val accent = subjectColor(subj)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onQuickStartSubject(subj) }
                                .testTag("quick_start_${subj.name.lowercase()}"),
                            color = accent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                Text(
                                    text = subj.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatDurationShort(analytics.subjectSeconds[subj] ?: 0L),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Weekly Progress & Analytics Entry Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Weekly Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${formatDurationShort(analytics.weeklySeconds)} this week (${analytics.weeklyGoalPercent}% of goal)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenAnalytics,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("home_open_analytics_button"),
                        ) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analytics")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    DailyStudyBarChart(
                        timeline = analytics.dailyTimeline.takeLast(7),
                        selectedBarIndex = selectedBar,
                        onBarSelected = { selectedBar = if (selectedBar == it) null else it },
                    )
                }
            }
        }

        // 5. Daily Motivation Quote
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Rounded.FormatQuote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = quote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // 6. Upcoming Tasks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Upcoming Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenTasks) {
                    Text("See All")
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            if (upcomingTasks.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.TaskAlt,
                    title = "All caught up!",
                    subtitle = "Add your next Physics, Chemistry, or Maths chapter target.",
                )
            } else {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        upcomingTasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(task.id) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle task",
                                    tint = if (task.completed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${task.subjectEnum.displayName} • Due ${DateKeys.shortLabel(task.dueDateKey)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                SubjectBadge(task.subjectEnum)
                            }
                        }
                    }
                }
            }
        }

        // 7. Recent Study Sessions
        item {
            Text("Recent Sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (recentSessions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Timer,
                    title = "No sessions logged yet",
                    subtitle = "Tap Start Study Timer to log your first focused JEE session.",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    recentSessions.take(4).forEach { sess ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SubjectBadge(sess.subjectEnum)
                                        Text(
                                            text = sess.chapter ?: sess.modeEnum.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!sess.notes.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = sess.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatDurationShort(sess.durationSeconds),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = DateKeys.shortLabel(sess.dateKey),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
