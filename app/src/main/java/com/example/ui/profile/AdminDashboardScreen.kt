package com.example.ui.profile

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.AdminDashboardSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatKpiCard
import com.example.ui.theme.ChemistryColor
import com.example.ui.theme.PhysicsColor
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    snapshot: AdminDashboardSnapshot,
    loading: Boolean,
    onRefresh: () -> Unit,
    onToggleSuspendUser: (uid: String, suspend: Boolean) -> Unit,
    onUpdateReportStatus: (reportId: String, status: String) -> Unit,
    onDeleteReportedMessage: (groupId: String, messageId: String, reportId: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { onRefresh() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Reports, 1=Students, 2=Groups

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Console (RBAC)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh dashboard")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (loading && snapshot.students.isEmpty() && snapshot.reports.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (!snapshot.authorized && !loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Block,
                    title = "Admin Access Restricted",
                    subtitle = "This dashboard is protected by role-based access control.",
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("admin_dashboard_screen"),
        ) {
            // Top KPI Overview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatKpiCard(
                    title = "Students",
                    value = "${snapshot.totalStudents}",
                    subtitle = "${snapshot.activeStudents} active (7d)",
                    icon = Icons.Rounded.People,
                    accent = PhysicsColor,
                    modifier = Modifier.weight(1f),
                )
                StatKpiCard(
                    title = "Study Groups",
                    value = "${snapshot.totalGroups}",
                    subtitle = "${snapshot.reports.count { it.status == "OPEN" }} open reports",
                    icon = Icons.Rounded.Groups,
                    accent = ChemistryColor,
                    modifier = Modifier.weight(1f),
                )
            }

            TabRow(selectedTabIndex = selectedTab) {
                listOf(
                    "Reports (${snapshot.reports.size})",
                    "Students (${snapshot.totalStudents})",
                    "Groups (${snapshot.totalGroups})",
                ).forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        if (snapshot.reports.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.CheckCircle,
                                    title = "No Moderation Reports",
                                    subtitle = "All study groups and messages are clean.",
                                )
                            }
                        } else {
                            items(snapshot.reports, key = { it.id }) { report ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "Reported by @${report.reporterUsername}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Surface(
                                                color = if (report.status == "OPEN") WarningAmber.copy(alpha = 0.2f) else SuccessGreen.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(8.dp),
                                            ) {
                                                Text(
                                                    report.status,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        Text("Reason: ${report.reason}", style = MaterialTheme.typography.bodySmall)
                                        if (!report.contentSnippet.isNullOrBlank()) {
                                            Text(
                                                "Snippet: \"${report.contentSnippet}\"",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (!report.targetGroupId.isNullOrBlank() && !report.targetMessageId.isNullOrBlank()) {
                                                Button(
                                                    onClick = {
                                                        onDeleteReportedMessage(report.targetGroupId, report.targetMessageId, report.id)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                ) { Text("Delete Msg") }
                                            }
                                            if (report.status == "OPEN") {
                                                OutlinedButton(onClick = { onUpdateReportStatus(report.id, "RESOLVED") }) {
                                                    Text("Resolve")
                                                }
                                                TextButton(onClick = { onUpdateReportStatus(report.id, "DISMISSED") }) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        items(snapshot.students, key = { it.userId }) { student ->
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(student.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "@${student.username} • ${student.examTarget} ${student.targetYear}" +
                                                if (student.suspended) " • SUSPENDED" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (student.suspended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onToggleSuspendUser(student.userId, !student.suspended) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = if (student.suspended) SuccessGreen else MaterialTheme.colorScheme.error,
                                        ),
                                    ) {
                                        Text(if (student.suspended) "Restore" else "Suspend")
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        items(snapshot.groups, key = { it.id }) { grp ->
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(grp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${grp.memberCount}/50 members • Code ${grp.inviteCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteGroup(grp.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove group", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
