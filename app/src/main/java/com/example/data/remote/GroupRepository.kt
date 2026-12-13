package com.example.data.remote

import com.example.data.model.BlockedUserRecord
import com.example.data.model.GroupJoinRequest
import com.example.data.model.GroupMessage
import com.example.data.model.GroupSharedTask
import com.example.data.model.JeeSubject
import com.example.data.model.PublicProfile
import com.example.data.model.StudyGroup
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GroupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private var lastMessageSentMillis: Long = 0L

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeJoinedGroups(userId: String): Flow<List<StudyGroup>> =
        db.collection("groups")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(StudyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "groups(memberUids)")
                }
                throw error
            }

    fun observeDiscoverableGroups(userId: String): Flow<List<StudyGroup>> =
        db.collection("groups")
            .whereEqualTo("searchable", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(StudyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.memberCount }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "groups(searchable)")
                }
                throw error
            }

    fun observeGroup(groupId: String): Flow<StudyGroup?> =
        db.collection("groups").document(groupId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(StudyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                handleFirestoreError(unwrapped, OperationType.GET, "groups/$groupId")
                throw error
            }

    fun observeMessages(groupId: String): Flow<List<GroupMessage>> =
        db.collection("groups").document(groupId).collection("messages")
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                handleFirestoreError(unwrapped, OperationType.LIST, "groups/$groupId/messages")
                throw error
            }

    fun observeSharedTasks(groupId: String): Flow<List<GroupSharedTask>> =
        db.collection("groups").document(groupId).collection("sharedTasks")
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupSharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                handleFirestoreError(unwrapped, OperationType.LIST, "groups/$groupId/sharedTasks")
                throw error
            }

    fun observeJoinRequests(groupId: String): Flow<List<GroupJoinRequest>> =
        db.collection("groups").document(groupId).collection("joinRequests")
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupJoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "PENDING" }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                handleFirestoreError(unwrapped, OperationType.LIST, "groups/$groupId/joinRequests")
                throw error
            }

    fun observeVisiblePublicProfiles(userId: String): Flow<List<PublicProfile>> =
        db.collection("publicProfiles")
            .whereEqualTo("showOnLeaderboard", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { !it.suspended }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "publicProfiles")
                }
                throw error
            }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUserRecord>> =
        db.collection("users").document(userId).collection("blockedUsers")
            .snapshots()
            .map { snap ->
                snap.toObjects(BlockedUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error) ?: throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/blockedUsers")
                }
                throw error
            }

    // ---------------------------------------------------------
    // Group Creation & Atomic 50-Member Cap Transactions
    // ---------------------------------------------------------
    suspend fun createGroup(
        name: String,
        description: String,
        rulesText: String?,
        requiresApproval: Boolean,
        searchable: Boolean,
        photoUrl: String?,
    ): Result<String> {
        val cleanName = name.trim().take(60)
        val cleanDesc = description.trim().take(300)
        if (cleanName.length < 3) return Result.failure(IllegalArgumentException("Group name must be at least 3 characters."))
        return try {
            val uid = requireUserId()
            val groupId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val inviteCode = UUID.randomUUID().toString().replace("-", "").uppercase().take(8)
            val payload = mapOf<String, Any?>(
                "name" to cleanName,
                "description" to cleanDesc,
                "inviteCode" to inviteCode,
                "photoUrl" to photoUrl?.take(120_000)?.takeIf { it.isNotBlank() },
                "rulesText" to rulesText?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                "creatorId" to uid,
                "adminIds" to listOf(uid),
                "memberUids" to listOf(uid),
                "memberCount" to 1,
                "requiresApproval" to requiresApproval,
                "searchable" to searchable,
                "totalWeeklyMinutes" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("groups").document(groupId).set(payload).await()
            Result.success(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups")
            Result.failure(e)
        }
    }

    /**
     * Joins a group atomically via Firestore transaction, enforcing the strict 50-member limit
     * even under simultaneous joins. If the group requires approval, submits a join request instead.
     */
    suspend fun joinGroupOrRequest(
        groupId: String,
        username: String,
        displayName: String,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val groupRef = db.collection("groups").document(groupId)
            val outcome = db.runTransaction { txn ->
                val snap = txn.get(groupRef)
                if (!snap.exists()) throw IllegalStateException("Study group not found.")
                val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (uid in members) return@runTransaction "ALREADY_MEMBER"
                if (members.size >= 50) throw IllegalStateException("This group has reached the maximum limit of 50 students.")
                val requiresApproval = snap.getBoolean("requiresApproval") ?: false
                if (requiresApproval) {
                    return@runTransaction "NEEDS_APPROVAL"
                }
                val updatedMembers = members + uid
                txn.update(
                    groupRef,
                    mapOf(
                        "memberUids" to updatedMembers,
                        "memberCount" to updatedMembers.size,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                "JOINED"
            }.await()

            if (outcome == "NEEDS_APPROVAL") {
                val reqRef = groupRef.collection("joinRequests").document(uid)
                val existingReq = reqRef.get().await()
                if (existingReq.exists()) {
                    if (existingReq.getString("status") == "PENDING") {
                        return Result.success("Your join request is already pending approval.")
                    }
                    reqRef.delete().await()
                }
                reqRef.set(
                    mapOf(
                        "groupId" to groupId,
                        "userId" to uid,
                        "username" to username.take(24),
                        "displayName" to displayName.take(80),
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success("Join request sent to group admins.")
            } else if (outcome == "ALREADY_MEMBER") {
                Result.success("You are already a member of this group.")
            } else {
                Result.success("Joined study group! Welcome aboard.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun joinByInviteCode(
        inviteCode: String,
        username: String,
        displayName: String,
    ): Result<String> {
        val cleanCode = inviteCode.trim().uppercase()
        if (cleanCode.length < 6) return Result.failure(IllegalArgumentException("Enter a valid 6-12 character group invite code."))
        return try {
            requireUserId()
            val snap = db.collection("groups")
                .whereEqualTo("searchable", true)
                .whereEqualTo("inviteCode", cleanCode)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("No study group found with invite code $cleanCode."))
            joinGroupOrRequest(doc.id, username, displayName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "groups(inviteCode)")
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(groupId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val groupRef = db.collection("groups").document(groupId)
            db.runTransaction { txn ->
                val snap = txn.get(groupRef)
                if (!snap.exists()) throw IllegalStateException("Group not found.")
                val creatorId = snap.getString("creatorId") ?: ""
                if (creatorId == uid) {
                    throw IllegalStateException("As the group creator, delete the group or transfer management first.")
                }
                val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val admins = (snap.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (uid !in members) return@runTransaction
                val nextMembers = members.filterNot { it == uid }
                val nextAdmins = admins.filterNot { it == uid }
                txn.update(
                    groupRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "memberCount" to nextMembers.size,
                        "adminIds" to nextAdmins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Group Admin Operations
    // ---------------------------------------------------------
    suspend fun approveJoinRequest(groupId: String, request: GroupJoinRequest): Result<Unit> {
        return try {
            requireUserId()
            val groupRef = db.collection("groups").document(groupId)
            val reqRef = groupRef.collection("joinRequests").document(request.userId)
            db.runTransaction { txn ->
                val snap = txn.get(groupRef)
                val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (members.size >= 50) throw IllegalStateException("Cannot approve: group is already at 50 members.")
                if (request.userId !in members) {
                    val nextMembers = members + request.userId
                    txn.update(
                        groupRef,
                        mapOf(
                            "memberUids" to nextMembers,
                            "memberCount" to nextMembers.size,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                txn.update(
                    reqRef,
                    mapOf(
                        "status" to "APPROVED",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/joinRequests/${request.userId}")
            Result.failure(e)
        }
    }

    suspend fun rejectJoinRequest(groupId: String, requestUserId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("groups").document(groupId)
                .collection("joinRequests").document(requestUserId)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/joinRequests/$requestUserId")
            Result.failure(e)
        }
    }

    suspend fun removeMember(groupId: String, targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            val groupRef = db.collection("groups").document(groupId)
            db.runTransaction { txn ->
                val snap = txn.get(groupRef)
                val creatorId = snap.getString("creatorId") ?: ""
                if (targetUid == creatorId) throw IllegalStateException("Cannot remove the group creator.")
                val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val admins = (snap.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val nextMembers = members.filterNot { it == targetUid }
                val nextAdmins = admins.filterNot { it == targetUid }
                txn.update(
                    groupRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "memberCount" to nextMembers.size,
                        "adminIds" to nextAdmins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun toggleModerator(groupId: String, targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            val groupRef = db.collection("groups").document(groupId)
            db.runTransaction { txn ->
                val snap = txn.get(groupRef)
                val creatorId = snap.getString("creatorId") ?: ""
                if (targetUid == creatorId) return@runTransaction
                val admins = (snap.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val nextAdmins = if (targetUid in admins) {
                    admins.filterNot { it == targetUid }
                } else {
                    if (admins.size >= 10) throw IllegalStateException("Maximum 10 admins/moderators per group.")
                    admins + targetUid
                }
                txn.update(
                    groupRef,
                    mapOf(
                        "adminIds" to nextAdmins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        groupId: String,
        name: String,
        description: String,
        rulesText: String?,
        announcement: String?,
        activeChallengeTitle: String?,
        requiresApproval: Boolean,
        photoUrl: String?,
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        if (cleanName.length < 3) return Result.failure(IllegalArgumentException("Group name must be at least 3 characters."))
        return try {
            requireUserId()
            db.collection("groups").document(groupId).update(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "rulesText" to rulesText?.trim()?.take(600)?.takeIf { it.isNotEmpty() },
                    "announcement" to announcement?.trim()?.take(400)?.takeIf { it.isNotEmpty() },
                    "activeChallengeTitle" to activeChallengeTitle?.trim()?.take(140)?.takeIf { it.isNotEmpty() },
                    "requiresApproval" to requiresApproval,
                    "photoUrl" to photoUrl?.take(120_000)?.takeIf { it.isNotBlank() },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("groups").document(groupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "groups/$groupId")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Real-Time Messaging, Doubts, Announcements, Reactions, Pinning
    // ---------------------------------------------------------
    suspend fun sendMessage(
        groupId: String,
        senderName: String,
        senderUsername: String,
        senderPhotoUrl: String?,
        text: String,
        channel: String,
        subjectTag: JeeSubject?,
        replyToMessageId: String?,
        replyToPreview: String?,
        attachmentType: String = "NONE",
        attachmentName: String? = null,
        attachmentData: String? = null,
        pinned: Boolean = false,
    ): Result<Unit> {
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))

        // Basic spam protection (1.5-second cooldown)
        val now = System.currentTimeMillis()
        if (now - lastMessageSentMillis < 1500L) {
            return Result.failure(IllegalStateException("Please wait a moment before sending another message."))
        }

        return try {
            val uid = requireUserId()
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val payload = mapOf<String, Any?>(
                "groupId" to groupId,
                "senderId" to uid,
                "senderName" to senderName.take(80),
                "senderUsername" to senderUsername.take(24),
                "senderPhotoUrl" to senderPhotoUrl?.take(120_000)?.takeIf { it.isNotBlank() },
                "text" to cleanText,
                "channel" to channel,
                "subjectTag" to subjectTag?.name,
                "replyToMessageId" to replyToMessageId?.take(128),
                "replyToPreview" to replyToPreview?.take(160),
                "attachmentType" to attachmentType,
                "attachmentName" to attachmentName?.take(140),
                "attachmentData" to attachmentData?.take(140_000),
                "pinned" to pinned,
                "reactionUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("groups").document(groupId)
                .collection("messages").document(msgId)
                .set(payload)
                .await()
            lastMessageSentMillis = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups/$groupId/messages")
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(groupId: String, message: GroupMessage): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = if (uid in message.reactionUids) {
                message.reactionUids.filterNot { it == uid }
            } else {
                (message.reactionUids + uid).distinct().take(50)
            }
            db.collection("groups").document(groupId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactionUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(groupId: String, message: GroupMessage): Result<Unit> {
        return try {
            requireUserId()
            db.collection("groups").document(groupId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "pinned" to !message.pinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(groupId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("groups").document(groupId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "groups/$groupId/messages/$messageId")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Group Shared Tasks & Challenges
    // ---------------------------------------------------------
    suspend fun addGroupSharedTask(
        groupId: String,
        creatorName: String,
        title: String,
        subject: JeeSubject,
        dueDateKey: String,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Challenge title is required."))
        return try {
            val uid = requireUserId()
            val taskId = "gtask_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("groups").document(groupId)
                .collection("sharedTasks").document(taskId)
                .set(
                    mapOf(
                        "groupId" to groupId,
                        "creatorId" to uid,
                        "creatorName" to creatorName.take(80),
                        "title" to cleanTitle,
                        "subject" to subject.name,
                        "dueDateKey" to dueDateKey,
                        "completedByUids" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups/$groupId/sharedTasks")
            Result.failure(e)
        }
    }

    suspend fun toggleGroupSharedTaskCompletion(groupId: String, task: GroupSharedTask): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = if (uid in task.completedByUids) {
                task.completedByUids.filterNot { it == uid }
            } else {
                (task.completedByUids + uid).distinct().take(50)
            }
            db.collection("groups").document(groupId)
                .collection("sharedTasks").document(task.id)
                .update(
                    mapOf(
                        "completedByUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/sharedTasks/${task.id}")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Moderation: Report & Block
    // ---------------------------------------------------------
    suspend fun submitReport(
        reporterUsername: String,
        targetUserId: String?,
        targetGroupId: String?,
        targetMessageId: String?,
        reason: String,
        contentSnippet: String?,
    ): Result<Unit> {
        val cleanReason = reason.trim().take(200)
        if (cleanReason.length < 3) return Result.failure(IllegalArgumentException("Please provide a short reason."))
        return try {
            val uid = requireUserId()
            val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mapOf<String, Any?>(
                "reporterId" to uid,
                "reporterUsername" to reporterUsername.take(24),
                "targetUserId" to targetUserId?.take(128),
                "targetGroupId" to targetGroupId?.take(128),
                "targetMessageId" to targetMessageId?.take(128),
                "reason" to cleanReason,
                "contentSnippet" to contentSnippet?.take(300),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun blockUser(blockedUid: String, blockedUsername: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (uid == blockedUid) return Result.failure(IllegalArgumentException("You cannot block yourself."))
            db.collection("users").document(uid)
                .collection("blockedUsers").document(blockedUid)
                .set(
                    mapOf(
                        "blockedUid" to blockedUid,
                        "blockedUsername" to blockedUsername.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/blockedUsers/$blockedUid")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("blockedUsers").document(blockedUid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/blockedUsers/$blockedUid")
            Result.failure(e)
        }
    }
}
