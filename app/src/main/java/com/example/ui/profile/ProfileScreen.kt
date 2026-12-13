package com.example.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.NotificationPreferences
import com.example.data.model.JeeCatalog
import com.example.data.model.StudyAnalyticsSnapshot
import com.example.data.model.UserProfile
import com.example.data.model.formatDurationShort
import com.example.data.model.formatMinutesShort
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ThemePreference
import com.example.util.MediaUtils

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    analytics: StudyAnalyticsSnapshot,
    themePreference: ThemePreference,
    notificationPrefs: NotificationPreferences,
    demoPreviewEnabled: Boolean,
    isAppAdmin: Boolean,
    onUpdateProfile: (
        fullName: String,
        username: String,
        studentClass: String,
        examTarget: String,
        targetYear: Int,
        coachingName: String?,
        dailyGoalMin: Int,
        weeklyGoalMin: Int,
        monthlyGoalMin: Int,
        physicsGoalMin: Int,
        chemistryGoalMin: Int,
        mathsGoalMin: Int,
        photoUrl: String?,
        showOnLeaderboard: Boolean,
    ) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSaveNotificationPrefs: (NotificationPreferences) -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleDemoPreview: (Boolean) -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var showEditProfile by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && profile != null) {
            val encoded = MediaUtils.encodeImageUriToDataUri(context, uri, maxDimension = 260, quality = 68)
            if (encoded != null) {
                onUpdateProfile(
                    profile.fullName,
                    profile.username,
                    profile.studentClass,
                    profile.examTarget,
                    profile.targetYear,
                    profile.coachingName,
                    profile.dailyGoalMinutes,
                    profile.weeklyGoalMinutes,
                    profile.monthlyGoalMinutes,
                    profile.physicsGoalMinutes,
                    profile.chemistryGoalMinutes,
                    profile.mathsGoalMinutes,
                    encoded,
                    profile.showOnLeaderboard,
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Profile Header Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        StudentAvatar(
                            photoUrl = profile?.photoUrl,
                            displayName = profile?.fullName ?: "JEE Student",
                            size = 68.dp,
                            modifier = Modifier.clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.fullName ?: "JEE Student",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "@${profile?.username ?: "student"} • Class ${profile?.studentClass ?: "12th"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${profile?.examTarget ?: "JEE"} ${profile?.targetYear ?: 2027}" +
                                    (profile?.coachingName?.let { " • $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showEditProfile = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_profile_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Profile & Goals")
                        }
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Change avatar", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick Lifetime Metrics Strip
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ProfileStatColumn("Today", formatDurationShort(analytics.todaySeconds))
                        ProfileStatColumn("Weekly", formatDurationShort(analytics.weeklySeconds))
                        ProfileStatColumn("Monthly", formatDurationShort(analytics.monthlySeconds))
                        ProfileStatColumn("Streak", "${analytics.currentStreakDays}d")
                    }
                }
            }
        }

        // Goals & Analytics Shortcut
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Study Targets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = onOpenAnalytics, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Full Analytics & PDF")
                        }
                    }
                    Text(
                        text = "Daily: ${formatMinutesShort(profile?.dailyGoalMinutes ?: 360)}  •  Weekly: ${formatMinutesShort(profile?.weeklyGoalMinutes ?: 2520)}  •  Monthly: ${formatMinutesShort(profile?.monthlyGoalMinutes ?: 10800)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Subject Daily Targets — Physics ${formatMinutesShort(profile?.physicsGoalMinutes ?: 120)}, Chemistry ${formatMinutesShort(profile?.chemistryGoalMinutes ?: 120)}, Maths ${formatMinutesShort(profile?.mathsGoalMinutes ?: 120)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Theme, Privacy & Notifications Settings Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemePreference.entries.forEachIndexed { idx, pref ->
                            SegmentedButton(
                                selected = themePreference == pref,
                                onClick = { onSelectTheme(pref) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemePreference.entries.size),
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}"),
                            ) {
                                Text(pref.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }

                    HorizontalDivider()

                    // Leaderboard Privacy Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text("Show on Group Leaderboards", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Turn off to hide your study stats from group rankings",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = profile?.showOnLeaderboard ?: true,
                            onCheckedChange = { visible ->
                                if (profile != null) {
                                    onUpdateProfile(
                                        profile.fullName,
                                        profile.username,
                                        profile.studentClass,
                                        profile.examTarget,
                                        profile.targetYear,
                                        profile.coachingName,
                                        profile.dailyGoalMinutes,
                                        profile.weeklyGoalMinutes,
                                        profile.monthlyGoalMinutes,
                                        profile.physicsGoalMinutes,
                                        profile.chemistryGoalMinutes,
                                        profile.mathsGoalMinutes,
                                        profile.photoUrl,
                                        visible,
                                    )
                                }
                            },
                        )
                    }

                    HorizontalDivider()

                    // Notifications & Reminders
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showNotificationsDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("Notifications & Reminders", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Daily study, streak, deadline & weekly alerts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = { showNotificationsDialog = true }) { Text("Configure") }
                    }

                    HorizontalDivider()

                    // Isolated Sample Demo Data Preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Demo Sample Data Preview", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Temporarily preview sample analytics & tasks (strictly isolated from your real cloud records)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(checked = demoPreviewEnabled, onCheckedChange = onToggleDemoPreview)
                    }
                }
            }
        }

        // RBAC Admin Dashboard Entry (Only Visible for Authorized Admins)
        if (isAppAdmin) {
            item {
                Button(
                    onClick = onOpenAdminDashboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("open_admin_dashboard_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Moderation Dashboard")
                }
            }
        }

        // 100% Free Guarantee Badge + Sign Out
        item {
            Surface(
                color = SuccessGreen.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = SuccessGreen)
                    Text(
                        text = "JEE Study Tracker is 100% Free — no subscriptions, no paid groups, no locked analytics.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (showEditProfile && profile != null) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditProfile = false },
            onSave = { name, user, cls, target, yr, coach, daily, weekly, monthly, phy, chem, math ->
                onUpdateProfile(
                    name, user, cls, target, yr, coach,
                    daily, weekly, monthly, phy, chem, math,
                    profile.photoUrl, profile.showOnLeaderboard,
                )
                showEditProfile = false
            },
        )
    }

    if (showNotificationsDialog) {
        NotificationSettingsDialog(
            initial = notificationPrefs,
            onDismiss = { showNotificationsDialog = false },
            onSave = { updated ->
                onSaveNotificationPrefs(updated)
                showNotificationsDialog = false
            },
            onSendTest = onSendTestNotification,
        )
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Int, String?, Int, Int, Int, Int, Int, Int) -> Unit,
) {
    var fullName by remember { mutableStateOf(profile.fullName) }
    var username by remember { mutableStateOf(profile.username) }
    var studentClass by remember { mutableStateOf(profile.studentClass) }
    var examTarget by remember { mutableStateOf(profile.examTarget) }
    var targetYear by remember { mutableIntStateOf(profile.targetYear) }
    var coaching by remember { mutableStateOf(profile.coachingName ?: "") }
    var dailyHours by remember { mutableFloatStateOf((profile.dailyGoalMinutes / 60f).coerceIn(2f, 14f)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile & Goals") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it.take(80) }, label = { Text("Full Name") }, singleLine = true)
                }
                item {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.filter { c -> c.isLetterOrDigit() || c == '_' || c == '.' }.take(24) },
                        label = { Text("Unique Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                    )
                }
                item {
                    OutlinedTextField(value = coaching, onValueChange = { coaching = it.take(100) }, label = { Text("School / Coaching") }, singleLine = true)
                }
                item {
                    Text("Class", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JeeCatalog.studentClasses.forEach { cls ->
                            FilterChip(selected = studentClass == cls, onClick = { studentClass = cls }, label = { Text(cls) })
                        }
                    }
                }
                item {
                    Text("Exam Target", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JeeCatalog.examTargets.forEach { tgt ->
                            FilterChip(selected = examTarget == tgt, onClick = { examTarget = tgt }, label = { Text(tgt) })
                        }
                    }
                }
                item {
                    Text("Target Year", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JeeCatalog.targetYears.forEach { yr ->
                            FilterChip(selected = targetYear == yr, onClick = { targetYear = yr }, label = { Text("$yr") })
                        }
                    }
                }
                item {
                    Text("Daily Study Goal: ${dailyHours.toInt()} hrs/day", style = MaterialTheme.typography.labelMedium)
                    Slider(value = dailyHours, onValueChange = { dailyHours = it }, valueRange = 2f..14f, steps = 11)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dailyMin = dailyHours.toInt() * 60
                    val perSubject = dailyMin / 3
                    onSave(
                        fullName,
                        username,
                        studentClass,
                        examTarget,
                        targetYear,
                        coaching.takeIf { it.isNotBlank() },
                        dailyMin,
                        dailyMin * 7,
                        dailyMin * 30,
                        perSubject,
                        perSubject,
                        perSubject,
                    )
                },
                enabled = fullName.isNotBlank() && username.length >= 3,
            ) { Text("Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun NotificationSettingsDialog(
    initial: NotificationPreferences,
    onDismiss: () -> Unit,
    onSave: (NotificationPreferences) -> Unit,
    onSendTest: () -> Unit,
) {
    var prefs by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminders & Notifications") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NotifToggle("Daily Study Reminder (${prefs.dailyReminderHour}:${prefs.dailyReminderMinute.toString().padStart(2, '0')})", prefs.dailyReminderEnabled) {
                    prefs = prefs.copy(dailyReminderEnabled = it)
                }
                NotifToggle("Study Goal Reminders", prefs.goalRemindersEnabled) {
                    prefs = prefs.copy(goalRemindersEnabled = it)
                }
                NotifToggle("Task Deadline Alerts", prefs.taskDeadlineRemindersEnabled) {
                    prefs = prefs.copy(taskDeadlineRemindersEnabled = it)
                }
                NotifToggle("Group Messages", prefs.groupMessagesEnabled) {
                    prefs = prefs.copy(groupMessagesEnabled = it)
                }
                NotifToggle("Group Announcements", prefs.groupAnnouncementsEnabled) {
                    prefs = prefs.copy(groupAnnouncementsEnabled = it)
                }
                NotifToggle("Weekly Progress Reports", prefs.weeklyReportEnabled) {
                    prefs = prefs.copy(weeklyReportEnabled = it)
                }
                NotifToggle("Study Streak & Revision Reminders", prefs.streakReminderEnabled) {
                    prefs = prefs.copy(streakReminderEnabled = it, revisionReminderEnabled = it)
                }
                OutlinedButton(onClick = onSendTest, modifier = Modifier.fillMaxWidth()) {
                    Text("Send Test Notification")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(prefs) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun NotifToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
