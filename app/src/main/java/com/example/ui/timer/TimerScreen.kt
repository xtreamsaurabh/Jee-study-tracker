package com.example.ui.timer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateKeys
import com.example.data.model.JeeCatalog
import com.example.data.model.JeeSubject
import com.example.data.model.StudySessionRecord
import com.example.data.model.SyncState
import com.example.data.model.TimerMode
import com.example.data.model.formatDurationHms
import com.example.data.model.formatDurationShort
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SubjectBadge
import com.example.ui.components.subjectColor
import com.example.ui.theme.HeroNavyEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.TimerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    timerState: TimerUiState,
    sessions: List<StudySessionRecord>,
    isOnline: Boolean,
    onSelectMode: (TimerMode) -> Unit,
    onSelectSubject: (JeeSubject) -> Unit,
    onSelectChapter: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onToggleBreak: () -> Unit,
    onRequestStopAndSave: () -> Unit,
    onDismissSavePrompt: () -> Unit,
    onConfirmSave: (notes: String, chapterOverride: String?) -> Unit,
    onReset: () -> Unit,
    onToggleFocusMode: (Boolean) -> Unit,
    onUpdatePomodoro: (workMin: Int, breakMin: Int) -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    var showPomodoroDialog by remember { mutableStateOf(false) }
    var showChapterPicker by remember { mutableStateOf(false) }

    if (timerState.focusMode) {
        BackHandler { onToggleFocusMode(false) }
        FocusModeOverlay(
            timerState = timerState,
            onStartOrResume = onStartOrResume,
            onPause = onPause,
            onToggleBreak = onToggleBreak,
            onRequestStopAndSave = onRequestStopAndSave,
            onExitFocusMode = { onToggleFocusMode(false) },
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("timer_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Mode Switcher & Focus Mode Action
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        TimerMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = timerState.mode == mode,
                                onClick = { onSelectMode(mode) },
                                enabled = !timerState.active,
                                shape = SegmentedButtonDefaults.itemShape(idx, TimerMode.entries.size),
                                modifier = Modifier.testTag("timer_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (timerState.mode == TimerMode.POMODORO) {
                        IconButton(
                            onClick = { showPomodoroDialog = true },
                            modifier = Modifier.testTag("pomodoro_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Pomodoro intervals")
                        }
                    }
                    IconButton(
                        onClick = { onToggleFocusMode(true) },
                        modifier = Modifier.testTag("focus_mode_button"),
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Enter Focus Mode")
                    }
                }
            }

            // Offline Resilience Banner
            if (!isOnline) {
                item {
                    Surface(
                        color = WarningAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Offline mode active — your study timer and session history are stored locally and will sync automatically when online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // Subject Selection
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Subject", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        JeeSubject.studySubjects.forEach { subj ->
                            val selected = timerState.subject == subj
                            val accent = subjectColor(subj)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectSubject(subj) }
                                    .testTag("timer_subject_${subj.name.lowercase()}"),
                                color = if (selected) accent else accent.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = subj.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showChapterPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (timerState.chapter.isBlank()) "Select Chapter (Optional)"
                            else "Chapter: ${timerState.chapter}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Live Timer Dial Card
            item {
                val accent = subjectColor(timerState.subject)
                val displaySeconds = if (timerState.mode == TimerMode.POMODORO) {
                    timerState.pomodoroRemainingSeconds
                } else if (timerState.onBreak) {
                    timerState.elapsedBreakSeconds
                } else {
                    timerState.elapsedStudySeconds
                }
                val sweepProgress = if (timerState.mode == TimerMode.POMODORO) {
                    val total = (if (timerState.onBreak) timerState.pomodoroBreakMinutes else timerState.pomodoroWorkMinutes) * 60f
                    ((total - timerState.pomodoroRemainingSeconds) / total.coerceAtLeast(60f)).coerceIn(0f, 1f)
                } else {
                    ((timerState.elapsedStudySeconds % 3600L) / 3600f).coerceIn(0f, 1f)
                }

                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            color = if (timerState.onBreak) WarningAmber.copy(alpha = 0.16f) else accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = when {
                                    timerState.onBreak -> "BREAK TIME • ${timerState.subject.displayName}"
                                    timerState.mode == TimerMode.POMODORO -> "POMODORO ${timerState.pomodoroWorkMinutes}/${timerState.pomodoroBreakMinutes} • ${timerState.subject.displayName}"
                                    else -> "STOPWATCH • ${timerState.subject.displayName}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (timerState.onBreak) WarningAmber else accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        Box(
                            modifier = Modifier.size(230.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                drawArc(
                                    color = if (timerState.onBreak) WarningAmber else accent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * sweepProgress.coerceAtLeast(if (timerState.active) 0.03f else 0f),
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatDurationHms(displaySeconds),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 36.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("timer_readout"),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (timerState.mode == TimerMode.POMODORO) {
                                        "Focused: ${formatDurationShort(timerState.elapsedStudySeconds)}"
                                    } else {
                                        "Break: ${formatDurationShort(timerState.elapsedBreakSeconds)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        // Primary Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!timerState.running) {
                                Button(
                                    onClick = onStartOrResume,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("timer_start_resume_button"),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (timerState.active) "Resume" else "Start Study")
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = onPause,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("timer_pause_button"),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause")
                                }
                            }

                            if (timerState.active) {
                                Button(
                                    onClick = onRequestStopAndSave,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("timer_stop_save_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop & Save")
                                }
                            }
                        }

                        AnimatedVisibility(visible = timerState.active) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onToggleBreak,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("timer_break_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (timerState.onBreak) "Back to Study" else "Take Break")
                                }
                                OutlinedButton(
                                    onClick = onReset,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("timer_reset_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            }

            // Session History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Session History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${sessions.size} total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (sessions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Timer,
                        title = "Ready for your first session",
                        subtitle = "Your completed Physics, Chemistry, and Mathematics sessions appear here.",
                    )
                }
            } else {
                items(sessions, key = { it.id }) { sess ->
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
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(DateKeys.shortLabel(sess.dateKey))
                                        if (sess.breakSeconds > 0) append(" • Break ${formatDurationShort(sess.breakSeconds)}")
                                        if (sess.syncStatus != SyncState.SYNCED.name) append(" • Pending sync")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatDurationShort(sess.durationSeconds),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(onClick = { onDeleteSession(sess.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete session",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Save Session Dialog
    if (timerState.pendingSavePrompt) {
        var notes by remember { mutableStateOf("") }
        var chapter by remember { mutableStateOf(timerState.chapter) }
        AlertDialog(
            onDismissRequest = onDismissSavePrompt,
            title = { Text("Save Study Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${timerState.subject.displayName} • Focused ${formatDurationShort(timerState.elapsedStudySeconds)}" +
                            if (timerState.elapsedBreakSeconds > 0L) " (Break ${formatDurationShort(timerState.elapsedBreakSeconds)})" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it.take(120) },
                        label = { Text("Chapter (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(600) },
                        label = { Text("Session Notes (Optional)") },
                        placeholder = { Text("e.g., Solved 25 PYQs, revised formulas") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmSave(notes, chapter) },
                    modifier = Modifier.testTag("confirm_save_session_button"),
                ) {
                    Text("Save Session")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSavePrompt) { Text("Keep Timing") }
            },
        )
    }

    // Chapter Picker Dialog
    if (showChapterPicker) {
        var customChapter by remember { mutableStateOf(timerState.chapter) }
        val chapters = JeeCatalog.chaptersBySubject[timerState.subject].orEmpty()
        AlertDialog(
            onDismissRequest = { showChapterPicker = false },
            title = { Text("${timerState.subject.displayName} Chapters") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customChapter,
                        onValueChange = { customChapter = it.take(120) },
                        label = { Text("Custom or Selected Chapter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        chapters.forEach { ch ->
                            FilterChip(
                                selected = customChapter == ch,
                                onClick = { customChapter = ch },
                                label = { Text(ch) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSelectChapter(customChapter)
                    showChapterPicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSelectChapter("")
                    showChapterPicker = false
                }) { Text("Clear") }
            },
        )
    }

    // Pomodoro Interval Customizer Dialog
    if (showPomodoroDialog) {
        var workMin by remember { mutableFloatStateOf(timerState.pomodoroWorkMinutes.toFloat()) }
        var breakMin by remember { mutableFloatStateOf(timerState.pomodoroBreakMinutes.toFloat()) }
        AlertDialog(
            onDismissRequest = { showPomodoroDialog = false },
            title = { Text("Pomodoro Intervals") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Study Interval: ${workMin.toInt()} minutes", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = workMin,
                        onValueChange = { workMin = it },
                        valueRange = 15f..90f,
                        steps = 14,
                    )
                    Text("Break Interval: ${breakMin.toInt()} minutes", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = breakMin,
                        onValueChange = { breakMin = it },
                        valueRange = 5f..30f,
                        steps = 4,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePomodoro(workMin.toInt(), breakMin.toInt())
                    showPomodoroDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPomodoroDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun FocusModeOverlay(
    timerState: TimerUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onToggleBreak: () -> Unit,
    onRequestStopAndSave: () -> Unit,
    onExitFocusMode: () -> Unit,
) {
    val displaySeconds = if (timerState.mode == TimerMode.POMODORO) {
        timerState.pomodoroRemainingSeconds
    } else if (timerState.onBreak) {
        timerState.elapsedBreakSeconds
    } else {
        timerState.elapsedStudySeconds
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(HeroNavyStart, Color(0xFF040814), HeroNavyEnd)))
            .statusBarsPadding()
            .padding(24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = "FOCUS MODE • ${timerState.subject.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
            IconButton(
                onClick = onExitFocusMode,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Icon(Icons.Rounded.CloseFullscreen, contentDescription = "Exit Focus Mode", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (timerState.onBreak) "Recharge Break" else (timerState.chapter.ifBlank { "Deep JEE Focus" }),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF93C5FD),
            )
            Text(
                text = formatDurationHms(displaySeconds),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 56.sp,
                ),
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Stay locked in. Notifications and distractions muted visually.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = if (timerState.running) onPause else onStartOrResume,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(if (timerState.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (timerState.running) "Pause" else "Start")
            }
            if (timerState.active) {
                FilledTonalButton(
                    onClick = onToggleBreak,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(if (timerState.onBreak) "Study" else "Break")
                }
                Button(
                    onClick = onRequestStopAndSave,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                ) {
                    Text("Save")
                }
            }
        }
    }
}
