package com.example.ui.tasks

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DateKeys
import com.example.data.model.JeeCatalog
import com.example.data.model.JeeSubject
import com.example.data.model.StudyTaskRecord
import com.example.data.model.TaskPriority
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SubjectBadge
import com.example.ui.components.priorityColor
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen

enum class TaskTabFilter(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    PENDING("Pending"),
    COMPLETED("Completed")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    tasks: List<StudyTaskRecord>,
    dailyCompletionPercent: Int,
    onSaveTask: (
        existingId: String?,
        title: String,
        description: String?,
        subject: JeeSubject,
        chapter: String?,
        priority: TaskPriority,
        dueDateKey: String,
        completed: Boolean,
    ) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf(TaskTabFilter.DAILY) }
    var selectedSubjectFilter by remember { mutableStateOf<JeeSubject?>(null) }
    var editingTask by remember { mutableStateOf<StudyTaskRecord?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val todayKey = DateKeys.todayKey()
    val weekEndKey = DateKeys.offsetDaysKey(7)

    val filteredTasks = remember(tasks, selectedFilter, selectedSubjectFilter) {
        tasks.filter { task ->
            val matchesTab = when (selectedFilter) {
                TaskTabFilter.DAILY -> task.dueDateKey == todayKey
                TaskTabFilter.WEEKLY -> task.dueDateKey in todayKey..weekEndKey
                TaskTabFilter.PENDING -> !task.completed
                TaskTabFilter.COMPLETED -> task.completed
            }
            val matchesSubject = selectedSubjectFilter == null || task.subjectEnum == selectedSubjectFilter
            matchesTab && matchesSubject
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Daily Completion Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Daily Task Completion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${tasks.count { it.dueDateKey == todayKey && it.completed }} of ${tasks.count { it.dueDateKey == todayKey }} tasks completed today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "$dailyCompletionPercent%",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (dailyCompletionPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }

            // Filter Tabs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskTabFilter.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedFilter == tab,
                                onClick = { selectedFilter = tab },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("task_filter_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedSubjectFilter == null,
                            onClick = { selectedSubjectFilter = null },
                            label = { Text("All Subjects") },
                        )
                        JeeSubject.entries.forEach { subj ->
                            FilterChip(
                                selected = selectedSubjectFilter == subj,
                                onClick = { selectedSubjectFilter = if (selectedSubjectFilter == subj) null else subj },
                                label = { Text(subj.displayName) },
                            )
                        }
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.TaskAlt,
                        title = "No ${selectedFilter.label.lowercase()} tasks",
                        subtitle = "Tap + to add a JEE chapter target, numerical set, or revision task.",
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val pColor = priorityColor(task.priorityEnum)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTask(task.id) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IconButton(
                                onClick = { onToggleTask(task.id) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle completed",
                                    tint = if (task.completed) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                                if (!task.description.isNullOrBlank()) {
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SubjectBadge(task.subjectEnum)
                                    Surface(
                                        color = pColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(pColor),
                                            )
                                            Text(
                                                text = task.priorityEnum.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = pColor,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.CalendarToday,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = DateKeys.shortLabel(task.dueDateKey),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!task.chapter.isNullOrBlank()) {
                                    Text(
                                        text = "Chapter: ${task.chapter}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                            if (!task.sampleData) {
                                Column {
                                    IconButton(
                                        onClick = { editingTask = task },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit task", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteTask(task.id) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_task_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add new task")
        }
    }

    if (showCreateDialog || editingTask != null) {
        val current = editingTask
        TaskEditorDialog(
            initial = current,
            onDismiss = {
                showCreateDialog = false
                editingTask = null
            },
            onSave = { title, desc, subject, chapter, priority, dueKey ->
                onSaveTask(
                    current?.id,
                    title,
                    desc,
                    subject,
                    chapter,
                    priority,
                    dueKey,
                    current?.completed ?: false,
                )
                showCreateDialog = false
                editingTask = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    initial: StudyTaskRecord?,
    onDismiss: () -> Unit,
    onSave: (String, String?, JeeSubject, String?, TaskPriority, String) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var subject by remember { mutableStateOf(initial?.subjectEnum ?: JeeSubject.PHYSICS) }
    var chapter by remember { mutableStateOf(initial?.chapter ?: "") }
    var priority by remember { mutableStateOf(initial?.priorityEnum ?: TaskPriority.MEDIUM) }
    var dueDateKey by remember { mutableStateOf(initial?.dueDateKey ?: DateKeys.todayKey()) }

    val duePresets = listOf(
        "Today" to DateKeys.todayKey(),
        "Tomorrow" to DateKeys.offsetDaysKey(1),
        "+3 Days" to DateKeys.offsetDaysKey(3),
        "+7 Days" to DateKeys.offsetDaysKey(7),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New JEE Study Task" else "Edit Study Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Task Title") },
                    placeholder = { Text("e.g., Solve 30 Electrostatics numericals") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Notes / Details (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Subject", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JeeSubject.entries.forEach { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it.take(120) },
                    label = { Text("Chapter (Optional)") },
                    placeholder = { Text(JeeCatalog.chaptersBySubject[subject]?.firstOrNull() ?: "Chapter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                        )
                    }
                }
                Text("Deadline", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    duePresets.forEach { (label, key) ->
                        FilterChip(
                            selected = dueDateKey == key,
                            onClick = { dueDateKey = key },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        description.takeIf { it.isNotBlank() },
                        subject,
                        chapter.takeIf { it.isNotBlank() },
                        priority,
                        dueDateKey,
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_confirm_button"),
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
