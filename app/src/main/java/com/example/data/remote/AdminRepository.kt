package com.example.data.remote

import com.example.data.model.ModerationReport
import com.example.data.model.StudyGroup
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class AdminDashboardSnapshot(
    val authorized: Boolean = false,
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val suspendedStudents: Int = 0,
    val totalGroups: Int = 0,
    val students: List<UserProfile> = emptyList(),
    val groups: List<StudyGroup> = emptyList(),
    val reports: List<ModerationReport> = emptyList(),
)

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "xtreamsaurabh777@gmail.com"
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadAdminDashboard(): Result<AdminDashboardSnapshot> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (!checkIsAdmin()) {
            return Result.success(AdminDashboardSnapshot(authorized = false))
        }
        return try {
            val usersSnap = db.collection("users").get().await()
            val users = usersSnap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val groupsSnap = db.collection("groups").get().await()
            val groups = groupsSnap.toObjects(StudyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val reportsSnap = db.collection("reports").get().await()
            val reports = reportsSnap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }

            val sevenDaysAgoSec = (System.currentTimeMillis() / 1000L) - (7L * 86400L)
            val activeCount = users.count { (it.updatedAt?.seconds ?: 0L) >= sevenDaysAgoSec && !it.suspended }
            val suspendedCount = users.count { it.suspended }

            Result.success(
                AdminDashboardSnapshot(
                    authorized = true,
                    totalStudents = users.size,
                    activeStudents = activeCount,
                    suspendedStudents = suspendedCount,
                    totalGroups = groups.size,
                    students = users.sortedByDescending { it.updatedAt?.seconds ?: 0L },
                    groups = groups.sortedByDescending { it.memberCount },
                    reports = reports,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "admin_dashboard/${user.uid}")
            Result.failure(e)
        }
    }

    suspend fun setUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> {
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "suspended" to suspended,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            runCatching {
                db.collection("publicProfiles").document(targetUid).update(
                    mapOf(
                        "suspended" to suspended,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        return try {
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun deleteReportedMessage(groupId: String, messageId: String): Result<Unit> {
        return try {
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

    suspend fun deleteGroupAsAdmin(groupId: String): Result<Unit> {
        return try {
            db.collection("groups").document(groupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "groups/$groupId")
            Result.failure(e)
        }
    }
}
