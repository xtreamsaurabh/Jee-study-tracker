package com.example.ui.groups

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BlockedUserRecord
import com.example.data.model.DateKeys
import com.example.data.model.GroupJoinRequest
import com.example.data.model.GroupMessage
import com.example.data.model.GroupSharedTask
import com.example.data.model.JeeSubject
import com.example.data.model.LeaderboardPeriod
import com.example.data.model.PublicProfile
import com.example.data.model.StudyGroup
import com.example.data.model.formatMinutesShort
import com.example.ui.components.StudentAvatar
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StreakOrange
import com.example.ui.theme.SuccessGreen
import com.example.util.MediaUtils
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupDetailScreen(
    currentUserId: String,
    group: StudyGroup,
    messages: List<GroupMessage>,
    sharedTasks: List<GroupSharedTask>,
    joinRequests: List<GroupJoinRequest>,
    publicProfiles: List<PublicProfile>,
    blockedUsers: List<BlockedUserRecord>,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSendMessage: (
        text: String,
        channel: String,
        subjectTag: JeeSubject?,
        replyTo: GroupMessage?,
        attachmentType: String,
        attachmentName: String?,
        attachmentData: String?,
    ) -> Unit,
    onToggleReaction: (GroupMessage) -> Unit,
    onTogglePin: (GroupMessage) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onAddSharedTask: (title: String, subject: JeeSubject, dueDateKey: String) -> Unit,
    onToggleSharedTask: (GroupSharedTask) -> Unit,
    onApproveRequest: (GroupJoinRequest) -> Unit,
    onRejectRequest: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleModerator: (String) -> Unit,
    onUpdateGroup: (
        name: String,
        desc: String,
        rules: String?,
        announcement: String?,
        challenge: String?,
        requiresApproval: Boolean,
        photoUrl: String?,
    ) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onReportMessage: (GroupMessage, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isGroupAdmin = currentUserId in group.adminIds
    val isCreator = currentUserId == group.creatorId
    val blockedSet = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Chat, 1=Doubts, 2=Ranks, 3=Members
    var reportingMessage by remember { mutableStateOf<GroupMessage?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${group.memberCount}/50 students • Code ${group.inviteCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to groups")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val shareText = "Join my FREE JEE study group \"${group.name}\" on JEE Study Tracker! Use invite code: ${group.inviteCode}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Invite friends"))
                        },
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share group invite code")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .testTag("group_detail_screen"),
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                listOf("Chat", "Doubts", "Ranks", "Info").forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                    )
                }
            }

            when (selectedTab) {
                0 -> GroupChatPane(
                    currentUserId = currentUserId,
                    isGroupAdmin = isGroupAdmin,
                    isOnline = isOnline,
                    groupAnnouncement = group.announcement,
                    messages = messages.filter { it.senderId !in blockedSet && it.channel != "DOUBTS" },
                    isDoubtChannel = false,
                    onSendMessage = onSendMessage,
                    onToggleReaction = onToggleReaction,
                    onTogglePin = onTogglePin,
                    onDeleteMessage = onDeleteMessage,
                    onReportMessage = { reportingMessage = it },
                    onBlockUser = onBlockUser,
                )
                1 -> GroupChatPane(
                    currentUserId = currentUserId,
                    isGroupAdmin = isGroupAdmin,
                    isOnline = isOnline,
                    groupAnnouncement = null,
                    messages = messages.filter { it.senderId !in blockedSet && it.channel == "DOUBTS" },
                    isDoubtChannel = true,
                    onSendMessage = onSendMessage,
                    onToggleReaction = onToggleReaction,
                    onTogglePin = onTogglePin,
                    onDeleteMessage = onDeleteMessage,
                    onReportMessage = { reportingMessage = it },
                    onBlockUser = onBlockUser,
                )
                2 -> GroupLeaderboardAndChallengesPane(
                    currentUserId = currentUserId,
                    group = group,
                    publicProfiles = publicProfiles,
                    sharedTasks = sharedTasks,
                    onAddSharedTask = onAddSharedTask,
                    onToggleSharedTask = onToggleSharedTask,
                )
                3 -> GroupMembersAndSettingsPane(
                    currentUserId = currentUserId,
                    isGroupAdmin = isGroupAdmin,
                    isCreator = isCreator,
                    group = group,
                    publicProfiles = publicProfiles,
                    joinRequests = joinRequests,
                    onApproveRequest = onApproveRequest,
                    onRejectRequest = onRejectRequest,
                    onRemoveMember = onRemoveMember,
                    onToggleModerator = onToggleModerator,
                    onUpdateGroup = onUpdateGroup,
                    onLeaveGroup = onLeaveGroup,
                    onDeleteGroup = onDeleteGroup,
                )
            }
        }
    }

    if (reportingMessage != null) {
        val target = reportingMessage!!
        var reason by remember { mutableStateOf("Spam or off-topic content") }
        AlertDialog(
            onDismissRequest = { reportingMessage = null },
            title = { Text("Report Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "From @${target.senderUsername}: \"${target.text.take(80)}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Reason for Report") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportMessage(target, reason)
                        reportingMessage = null
                    },
                    enabled = reason.trim().length >= 3,
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { reportingMessage = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupChatPane(
    currentUserId: String,
    isGroupAdmin: Boolean,
    isOnline: Boolean,
    groupAnnouncement: String?,
    messages: List<GroupMessage>,
    isDoubtChannel: Boolean,
    onSendMessage: (String, String, JeeSubject?, GroupMessage?, String, String?, String?) -> Unit,
    onToggleReaction: (GroupMessage) -> Unit,
    onTogglePin: (GroupMessage) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onReportMessage: (GroupMessage) -> Unit,
    onBlockUser: (String, String) -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<GroupMessage?>(null) }
    var doubtSubjectFilter by remember { mutableStateOf<JeeSubject?>(null) }
    var postSubjectTag by remember { mutableStateOf(JeeSubject.PHYSICS) }
    var postAsAnnouncement by remember { mutableStateOf(false) }
    var pendingAttachmentType by remember { mutableStateOf("NONE") }
    var pendingAttachmentName by remember { mutableStateOf<String?>(null) }
    var pendingAttachmentData by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val encoded = MediaUtils.encodeImageUriToDataUri(context, uri, maxDimension = 420, quality = 65)
            if (encoded != null) {
                pendingAttachmentType = "IMAGE"
                pendingAttachmentName = "StudyPhoto.jpg"
                pendingAttachmentData = encoded
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingAttachmentType = "PDF"
            pendingAttachmentName = MediaUtils.resolveDisplayFileName(context, uri)
            pendingAttachmentData = "Shared PDF note"
        }
    }

    val pinnedMessages = remember(messages) { messages.filter { it.pinned } }
    val displayMessages = remember(messages, doubtSubjectFilter, isDoubtChannel) {
        if (!isDoubtChannel || doubtSubjectFilter == null) messages
        else messages.filter { it.subjectTag == doubtSubjectFilter!!.name }
    }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Group announcement banner
        if (!groupAnnouncement.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = groupAnnouncement,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Pinned message strip
        if (pinnedMessages.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Pinned: ${pinnedMessages.last().text}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Doubt channel subject filter
        if (isDoubtChannel) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = doubtSubjectFilter == null,
                    onClick = { doubtSubjectFilter = null },
                    label = { Text("All Doubts") },
                )
                JeeSubject.studySubjects.forEach { subj ->
                    FilterChip(
                        selected = doubtSubjectFilter == subj,
                        onClick = { doubtSubjectFilter = if (doubtSubjectFilter == subj) null else subj },
                        label = { Text(subj.displayName) },
                    )
                }
            }
        }

        // Messages Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (displayMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isDoubtChannel) {
                                "Post a Physics, Chemistry, or Maths doubt with photo or notes!"
                            } else {
                                "Start the conversation — share daily goals, strategies, or mock test analysis."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(displayMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val isAnnouncement = msg.channel == "ANNOUNCEMENT"
                    val reacted = currentUserId in msg.reactionUids
                    val decodedImg = remember(msg.attachmentData) {
                        if (msg.attachmentType == "IMAGE") MediaUtils.decodeDataUriToBitmap(msg.attachmentData) else null
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isAnnouncement -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                isMine -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surface
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "@${msg.senderUsername}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (isAnnouncement) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondary,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                "ADMIN",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    msg.subjectTag?.let { SubjectBadge(JeeSubject.fromRaw(it)) }
                                    if (msg.pinned) {
                                        Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                Text(
                                    text = msg.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: "Now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!msg.replyToPreview.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Replying to ${msg.replyToPreview}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)

                            if (decodedImg != null) {
                                Image(
                                    bitmap = decodedImg.asImageBitmap(),
                                    contentDescription = "Shared study image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            } else if (msg.attachmentType == "PDF" && !msg.attachmentName.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                        Text(msg.attachmentName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            // Action Bar: React, Reply, Pin (Admin), Report/Block, Delete
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    color = if (reacted) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onToggleReaction(msg) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ThumbUp,
                                            contentDescription = "Helpful reaction",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (reacted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${msg.reactionUids.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (reacted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(onClick = { replyTo = msg }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = "Reply", modifier = Modifier.size(16.dp))
                                }
                                if (isGroupAdmin) {
                                    IconButton(onClick = { onTogglePin(msg) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.PushPin, contentDescription = "Pin message", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (!isMine) {
                                    IconButton(onClick = { onReportMessage(msg) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Flag, contentDescription = "Report message", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onBlockUser(msg.senderId, msg.senderUsername) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Rounded.Block, contentDescription = "Block user", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (isMine || isGroupAdmin) {
                                    IconButton(onClick = { onDeleteMessage(msg.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete message", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer Strip
        Surface(
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (replyTo != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Replying to @${replyTo!!.senderUsername}: ${replyTo!!.text.take(40)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { replyTo = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (pendingAttachmentType != "NONE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Attached ${pendingAttachmentType}: ${pendingAttachmentName ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        IconButton(
                            onClick = {
                                pendingAttachmentType = "NONE"
                                pendingAttachmentName = null
                                pendingAttachmentData = null
                            },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (isDoubtChannel) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JeeSubject.studySubjects.forEach { subj ->
                            FilterChip(
                                selected = postSubjectTag == subj,
                                onClick = { postSubjectTag = subj },
                                label = { Text(subj.shortCode) },
                            )
                        }
                    }
                } else if (isGroupAdmin) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = postAsAnnouncement,
                            onClick = { postAsAnnouncement = !postAsAnnouncement },
                            label = { Text("Admin Announcement") },
                            leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "Attach study image")
                    }
                    IconButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Attach PDF notes")
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(1000) },
                        placeholder = {
                            Text(
                                if (isDoubtChannel) "Ask a JEE doubt…" else "Message your study group…",
                                maxLines = 1,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_chat_input"),
                    )
                    IconButton(
                        onClick = {
                            val channel = when {
                                isDoubtChannel -> "DOUBTS"
                                postAsAnnouncement && isGroupAdmin -> "ANNOUNCEMENT"
                                else -> "GENERAL"
                            }
                            onSendMessage(
                                text,
                                channel,
                                if (isDoubtChannel) postSubjectTag else null,
                                replyTo,
                                pendingAttachmentType,
                                pendingAttachmentName,
                                pendingAttachmentData,
                            )
                            text = ""
                            replyTo = null
                            pendingAttachmentType = "NONE"
                            pendingAttachmentName = null
                            pendingAttachmentData = null
                            postAsAnnouncement = false
                        },
                        enabled = text.isNotBlank() && isOnline,
                        modifier = Modifier.testTag("group_send_message_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupLeaderboardAndChallengesPane(
    currentUserId: String,
    group: StudyGroup,
    publicProfiles: List<PublicProfile>,
    sharedTasks: List<GroupSharedTask>,
    onAddSharedTask: (String, JeeSubject, String) -> Unit,
    onToggleSharedTask: (GroupSharedTask) -> Unit,
) {
    var period by remember { mutableStateOf(LeaderboardPeriod.WEEKLY) }
    var showAddChallenge by remember { mutableStateOf(false) }

    val memberProfiles = remember(publicProfiles, group.memberUids, period) {
        publicProfiles.filter { it.userId in group.memberUids && it.showOnLeaderboard }
            .sortedByDescending {
                when (period) {
                    LeaderboardPeriod.DAILY -> it.dailyStudyMinutes
                    LeaderboardPeriod.WEEKLY -> it.weeklyStudyMinutes
                    LeaderboardPeriod.MONTHLY -> it.monthlyStudyMinutes
                }
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Group Leaderboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LeaderboardPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.label) },
                        )
                    }
                }
            }
        }

        if (memberProfiles.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = "Members who opt in to leaderboard stats appear here. Students can toggle visibility anytime in Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(memberProfiles.withIndex().toList(), key = { it.value.userId }) { (rankIdx, prof) ->
                val minutes = when (period) {
                    LeaderboardPeriod.DAILY -> prof.dailyStudyMinutes
                    LeaderboardPeriod.WEEKLY -> prof.weeklyStudyMinutes
                    LeaderboardPeriod.MONTHLY -> prof.monthlyStudyMinutes
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (prof.userId == currentUserId) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "#${rankIdx + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (rankIdx == 0) StreakOrange else MaterialTheme.colorScheme.primary,
                        )
                        StudentAvatar(photoUrl = prof.photoUrl, displayName = prof.displayName, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("@${prof.username}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${prof.completedTasksCount} tasks • ${prof.consistencyScore}% consistency • ${prof.streakDays}d streak",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = formatMinutesShort(minutes),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Shared Group Study Challenges
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("Shared Group Challenges", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(onClick = { showAddChallenge = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        items(sharedTasks, key = { it.id }) { task ->
            val doneByMe = currentUserId in task.completedByUids
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSharedTask(task) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (doneByMe) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Complete group challenge",
                        tint = if (doneByMe) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "By ${task.creatorName} • Due ${DateKeys.shortLabel(task.dueDateKey)} • ${task.completedByUids.size} completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SubjectBadge(JeeSubject.fromRaw(task.subject))
                }
            }
        }
    }

    if (showAddChallenge) {
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(JeeSubject.PHYSICS) }
        AlertDialog(
            onDismissRequest = { showAddChallenge = false },
            title = { Text("New Group Study Challenge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(160) },
                        label = { Text("Challenge Title") },
                        placeholder = { Text("e.g., Solve 50 JEE Main Rotational Motion PYQs") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JeeSubject.entries.forEach { subj ->
                            FilterChip(
                                selected = subject == subj,
                                onClick = { subject = subj },
                                label = { Text(subj.displayName) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSharedTask(title, subject, DateKeys.offsetDaysKey(3))
                        showAddChallenge = false
                    },
                    enabled = title.isNotBlank(),
                ) { Text("Post Challenge") }
            },
            dismissButton = {
                TextButton(onClick = { showAddChallenge = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun GroupMembersAndSettingsPane(
    currentUserId: String,
    isGroupAdmin: Boolean,
    isCreator: Boolean,
    group: StudyGroup,
    publicProfiles: List<PublicProfile>,
    joinRequests: List<GroupJoinRequest>,
    onApproveRequest: (GroupJoinRequest) -> Unit,
    onRejectRequest: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleModerator: (String) -> Unit,
    onUpdateGroup: (String, String, String?, String?, String?, Boolean, String?) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
) {
    val profileByUid = remember(publicProfiles) { publicProfiles.associateBy { it.userId } }
    var showEditGroup by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(group.description.ifBlank { "Free JEE preparation study squad." }, style = MaterialTheme.typography.bodySmall)
                    if (!group.rulesText.isNullOrBlank()) {
                        Text("Rules: ${group.rulesText}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text("Invite Code: ${group.inviteCode} • Capacity: ${group.memberCount}/50", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isGroupAdmin) {
                            FilledTonalButton(onClick = { showEditGroup = true }) {
                                Text("Edit Group & Rules")
                            }
                        }
                        if (!isCreator) {
                            OutlinedButton(onClick = onLeaveGroup) { Text("Leave Group") }
                        } else {
                            OutlinedButton(
                                onClick = onDeleteGroup,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) { Text("Delete Group") }
                        }
                    }
                }
            }
        }

        // Pending Join Requests (Admin Only)
        if (isGroupAdmin && joinRequests.isNotEmpty()) {
            item {
                Text("Pending Join Requests (${joinRequests.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(joinRequests, key = { it.userId }) { req ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("@${req.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onApproveRequest(req) }) { Text("Approve") }
                            TextButton(onClick = { onRejectRequest(req.userId) }) { Text("Reject") }
                        }
                    }
                }
            }
        }

        item {
            Text("Members (${group.memberUids.size}/50)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(group.memberUids, key = { it }) { memberUid ->
            val prof = profileByUid[memberUid]
            val memberIsAdmin = memberUid in group.adminIds
            val memberIsCreator = memberUid == group.creatorId
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudentAvatar(
                        photoUrl = prof?.photoUrl,
                        displayName = prof?.displayName ?: "Member",
                        size = 40.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = prof?.displayName ?: if (memberUid == currentUserId) "You" else "JEE Student",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (memberIsAdmin) {
                                Icon(Icons.Rounded.Shield, contentDescription = "Admin", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = buildString {
                                append(if (prof != null) "@${prof.username}" else memberUid.take(10))
                                if (memberIsCreator) append(" • Creator")
                                else if (memberIsAdmin) append(" • Moderator")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isGroupAdmin && !memberIsCreator && memberUid != currentUserId) {
                        TextButton(onClick = { onToggleModerator(memberUid) }) {
                            Text(if (memberIsAdmin) "Demote" else "Make Mod")
                        }
                        IconButton(onClick = { onRemoveMember(memberUid) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showEditGroup) {
        var name by remember { mutableStateOf(group.name) }
        var desc by remember { mutableStateOf(group.description) }
        var rules by remember { mutableStateOf(group.rulesText ?: "") }
        var announcement by remember { mutableStateOf(group.announcement ?: "") }
        var approval by remember { mutableStateOf(group.requiresApproval) }

        AlertDialog(
            onDismissRequest = { showEditGroup = false },
            title = { Text("Edit Group Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Group Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(300) }, label = { Text("Description") })
                    OutlinedTextField(value = rules, onValueChange = { rules = it.take(600) }, label = { Text("Group Rules") })
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it.take(400) }, label = { Text("Pinned Announcement Banner") })
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Require Approval", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = approval, onCheckedChange = { approval = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateGroup(name, desc, rules, announcement, group.activeChallengeTitle, approval, group.photoUrl)
                        showEditGroup = false
                    },
                    enabled = name.trim().length >= 3,
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditGroup = false }) { Text("Cancel") }
            },
        )
    }
}
