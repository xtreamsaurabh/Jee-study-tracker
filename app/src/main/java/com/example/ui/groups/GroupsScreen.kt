package com.example.ui.groups

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.StudyGroup
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.MediaUtils

@Composable
fun GroupsScreen(
    currentUserId: String,
    isOnline: Boolean,
    joinedGroups: List<StudyGroup>,
    discoverGroups: List<StudyGroup>,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: (
        name: String,
        description: String,
        rules: String?,
        requiresApproval: Boolean,
        searchable: Boolean,
        photoUrl: String?,
    ) -> Unit,
    onJoinGroup: (String) -> Unit,
    onJoinByInviteCode: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Joined, 1 = Discover
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }

    val filteredDiscover = remember(discoverGroups, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) discoverGroups
        else discoverGroups.filter {
            it.name.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.inviteCode.lowercase().contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("groups_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Free Group Policy Banner + Online Note
            item {
                Surface(
                    color = if (isOnline) SuccessGreen.copy(alpha = 0.12f) else WarningAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.Verified else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) SuccessGreen else WarningAmber,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = if (isOnline) {
                                "100% Free Study Groups • Create or join multiple JEE groups (up to 50 students per group) at zero cost."
                            } else {
                                "You are offline. Joining groups and real-time chat require internet, while your personal study timer and tasks continue working offline."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Tab Switcher + Invite Code Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        listOf("My Groups (${joinedGroups.size})", "Discover").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                                modifier = Modifier.testTag("groups_tab_$idx"),
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = { showJoinCodeDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("join_by_code_button"),
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Code")
                    }
                }
            }

            if (selectedTab == 1) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("Search JEE study groups by name or code…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_search_input"),
                    )
                }
            }

            val listToShow = if (selectedTab == 0) joinedGroups else filteredDiscover
            if (listToShow.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = if (selectedTab == 0) "No study groups joined yet" else "No matching groups found",
                        subtitle = if (selectedTab == 0) {
                            "Create your own free JEE study squad or switch to Discover to join peers."
                        } else {
                            "Try another keyword or create a new free group with the + button."
                        },
                    )
                }
            } else {
                items(listToShow, key = { it.id }) { group ->
                    val isMember = currentUserId in group.memberUids
                    val isFull = group.memberCount >= 50
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isMember) { onOpenGroup(group.id) }
                            .testTag("group_card_${group.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                StudentAvatar(
                                    photoUrl = group.photoUrl,
                                    displayName = group.name,
                                    size = 48.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (group.requiresApproval) {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = "Approval required",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${group.memberCount}/50 students • Code: ${group.inviteCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isMember) {
                                    FilledTonalButton(
                                        onClick = { onOpenGroup(group.id) },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Open")
                                    }
                                } else {
                                    Button(
                                        onClick = { onJoinGroup(group.id) },
                                        enabled = isOnline && !isFull,
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text(
                                            when {
                                                isFull -> "Full (50)"
                                                group.requiresApproval -> "Request"
                                                else -> "Join Free"
                                            }
                                        )
                                    }
                                }
                            }
                            if (group.description.isNotBlank()) {
                                Text(
                                    text = group.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                .testTag("create_group_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create free study group")
        }
    }

    if (showCreateDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, rules, approval, searchable, photoUrl ->
                onCreateGroup(name, desc, rules, approval, searchable, photoUrl)
                showCreateDialog = false
            },
        )
    }

    if (showJoinCodeDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinCodeDialog = false },
            title = { Text("Join via Invite Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the 8-character group invite code shared by your friend.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                        label = { Text("Group Code") },
                        placeholder = { Text("e.g., IIT2027A") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onJoinByInviteCode(code)
                        showJoinCodeDialog = false
                    },
                    enabled = code.length >= 6 && isOnline,
                ) { Text("Join Free") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinCodeDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String?, Boolean, Boolean, String?) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("Stay focused, share doubts respectfully, no spam.") }
    var requiresApproval by remember { mutableStateOf(false) }
    var searchable by remember { mutableStateOf(true) }
    var photoDataUri by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            photoDataUri = MediaUtils.encodeImageUriToDataUri(context, uri, maxDimension = 260, quality = 65)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Free Study Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StudentAvatar(
                        photoUrl = photoDataUri,
                        displayName = name.ifBlank { "JG" },
                        size = 48.dp,
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoDataUri == null) "Group Picture" else "Change Picture")
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Group Name") },
                    placeholder = { Text("e.g., JEE Advanced 2027 Toppers") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Description") },
                    placeholder = { Text("Daily targets, doubt solving & mock test review") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it.take(600) },
                    label = { Text("Group Rules (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require Admin Approval", style = MaterialTheme.typography.bodyMedium)
                        Text("Approve requests before students join", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Discoverable in Search", style = MaterialTheme.typography.bodyMedium)
                        Text("Allow students to find by name or code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = searchable, onCheckedChange = { searchable = it })
                }
                Text(
                    text = "Limit: Up to 50 students per group • 100% Free forever.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessGreen,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description, rules, requiresApproval, searchable, photoDataUri) },
                enabled = name.trim().length >= 3,
                modifier = Modifier.testTag("confirm_create_group_button"),
            ) {
                Text("Create Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
