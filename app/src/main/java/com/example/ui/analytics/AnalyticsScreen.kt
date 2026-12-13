package com.example.ui.analytics

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AnalyticsRange
import com.example.data.model.DateKeys
import com.example.data.model.StudyAnalyticsSnapshot
import com.example.data.model.formatDurationShort
import com.example.ui.components.DailyStudyBarChart
import com.example.ui.components.StatKpiCard
import com.example.ui.components.SubjectDistributionRows
import com.example.ui.theme.ChemistryColor
import com.example.ui.theme.MathsColor
import com.example.ui.theme.PhysicsColor
import com.example.ui.theme.StreakOrange
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    analytics: StudyAnalyticsSnapshot,
    selectedRange: AnalyticsRange,
    customStartKey: String,
    customEndKey: String,
    onSelectRange: (AnalyticsRange) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onExportPdf: (Uri) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedBar by remember { mutableStateOf<Int?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) onExportPdf(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study Analytics", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            pdfLauncher.launch("JEE_Study_Report_${DateKeys.todayKey()}.pdf")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("export_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("analytics_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Date Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${analytics.startDateKey} → ${analytics.endDateKey}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AnalyticsRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = {
                                    if (range == AnalyticsRange.CUSTOM) {
                                        showCustomDialog = true
                                    } else {
                                        onSelectRange(range)
                                    }
                                },
                                label = { Text(range.label) },
                                modifier = Modifier.testTag("analytics_filter_${range.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // KPI Grid Row 1
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatKpiCard(
                        title = "Total Study",
                        value = formatDurationShort(analytics.totalSeconds),
                        subtitle = "${analytics.completedSessionsCount} sessions",
                        icon = Icons.Rounded.Schedule,
                        accent = PhysicsColor,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        title = "Daily Average",
                        value = formatDurationShort(analytics.averageDailySeconds),
                        subtitle = "Goal ${analytics.weeklyGoalPercent}% wk",
                        icon = Icons.Rounded.TrendingUp,
                        accent = ChemistryColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // KPI Grid Row 2
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatKpiCard(
                        title = "Consistency",
                        value = "${analytics.consistencyPercent}%",
                        subtitle = "${analytics.productiveDaysCount} productive days",
                        icon = Icons.Rounded.LocalFireDepartment,
                        accent = StreakOrange,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        title = "Longest Session",
                        value = formatDurationShort(analytics.longestSessionSeconds),
                        subtitle = analytics.mostProductiveDayKey?.let { "Best: ${DateKeys.shortLabel(it)}" } ?: "No data yet",
                        icon = Icons.Rounded.EmojiEvents,
                        accent = MathsColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // KPI Grid Row 3 (Monthly + Tasks)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatKpiCard(
                        title = "Monthly Total",
                        value = formatDurationShort(analytics.monthlySeconds),
                        subtitle = "${analytics.monthlyGoalPercent}% monthly goal",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        title = "Tasks Done",
                        value = "${analytics.completedTasksInRange}",
                        subtitle = "${analytics.dailyTaskCompletionPercent}% done today",
                        icon = Icons.Rounded.TaskAlt,
                        accent = SuccessGreen,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Daily Study Graph
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Daily Study Time Graph",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap any bar to inspect exact hours",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        DailyStudyBarChart(
                            timeline = analytics.dailyTimeline,
                            selectedBarIndex = selectedBar,
                            onBarSelected = { selectedBar = if (selectedBar == it) null else it },
                        )
                    }
                }
            }

            // Subject Distribution
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Subject-Wise Performance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(14.dp))
                        SubjectDistributionRows(analytics.subjectSeconds)
                    }
                }
            }

            // 30-Day Study Calendar Consistency Heatmap
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "30-Day Study Calendar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Streak: ${analytics.currentStreakDays}d",
                                style = MaterialTheme.typography.labelMedium,
                                color = StreakOrange,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        val entries = analytics.monthHeatmap.entries.toList()
                        val rows = entries.chunked(6)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    row.forEach { (key, sec) ->
                                        val intensity = when {
                                            sec >= 14400L -> 1.0f // >= 4h
                                            sec >= 7200L -> 0.72f // >= 2h
                                            sec >= 1800L -> 0.42f // >= 30m
                                            sec > 0L -> 0.22f
                                            else -> 0f
                                        }
                                        val tileColor = if (intensity == 0f) {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = intensity)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.3f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(tileColor),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = key.takeLast(2),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (intensity >= 0.7f) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    repeat(6 - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        var startInput by remember { mutableStateOf(customStartKey) }
        var endInput by remember { mutableStateOf(customEndKey) }
        val regex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Custom Date Range") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter ISO dates (YYYY-MM-DD)", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { startInput = it.take(10) },
                        label = { Text("Start Date") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = endInput,
                        onValueChange = { endInput = it.take(10) },
                        label = { Text("End Date") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetCustomRange(startInput, endInput)
                        showCustomDialog = false
                    },
                    enabled = regex.matches(startInput) && regex.matches(endInput),
                ) { Text("Apply Range") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            },
        )
    }
}
