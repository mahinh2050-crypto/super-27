package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AccountStatus
import com.example.core.model.AdminLog
import com.example.core.model.AdminRecord
import com.example.core.model.COMMUNITY_MAIN_ID
import com.example.core.model.CallMode
import com.example.core.model.CommunityConfig
import com.example.core.model.MAX_REGULAR_ADMINS
import com.example.core.model.NotifType
import com.example.core.model.NotificationItem
import com.example.core.model.SYSTEM_CLAIM_DOC
import com.example.core.model.UserPrivateInfo
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class Super27Repository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeSuperAdminClaimed(): Flow<Boolean> =
        db.collection("system").document(SYSTEM_CLAIM_DOC)
            .snapshots()
            .map { snap -> snap.exists() }

    fun observeIsServerAdmin(uid: String): Flow<Boolean> =
        db.collection("admins").document(uid)
            .snapshots()
            .map { snap -> snap.exists() }

    suspend fun claimSuperAdmin(displayName: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val email = user.email?.trim()
            ?: return Result.failure(IllegalStateException("Verified Google email is required"))
        val claimRef = db.collection("system").document(SYSTEM_CLAIM_DOC)
        return try {
            val cleanName = displayName.trim().ifBlank {
                user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: email.substringBefore("@")
            }.take(80)
            val userRef = db.collection("users").document(user.uid)
            val adminRef = db.collection("admins").document(user.uid)
            val commRef = db.collection("community").document(COMMUNITY_MAIN_ID)

            val claimExists = claimRef.get().await().exists()
            if (claimExists) {
                return Result.failure(IllegalStateException("Super Admin has already been claimed."))
            }
            val userExists = userRef.get().await().exists()
            val commExists = commRef.get().await().exists()

            val batch = db.batch()
            batch.set(
                claimRef,
                mapOf(
                    "uid" to user.uid,
                    "email" to email.take(160),
                    "claimedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                adminRef,
                mapOf(
                    "role" to UserRole.SUPER_ADMIN.name,
                    "displayName" to cleanName,
                    "assignedBy" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf(
                        "role" to UserRole.SUPER_ADMIN.name,
                        "status" to AccountStatus.APPROVED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to user.uid,
                        "displayName" to cleanName,
                        "studentInfo" to "Founder & Super Admin",
                        "avatarUrl" to (user.photoUrl?.toString()?.take(500) ?: ""),
                        "role" to UserRole.SUPER_ADMIN.name,
                        "status" to AccountStatus.APPROVED.name,
                        "completedLessonIds" to emptyList<String>(),
                        "totalScore" to 0.0,
                        "totalCorrect" to 0L,
                        "totalAttempted" to 0L,
                        "examsTaken" to 0L,
                        "bestTimeSeconds" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            if (!commExists) {
                batch.set(
                    commRef,
                    mapOf(
                        "name" to "SUPER 27",
                        "tagline" to "ONE COMMUNITY. ONE GROUP. ONE SSC MISSION.",
                        "logoUrl" to "",
                        "pinnedAnnouncement" to "Welcome to SUPER 27! Use this single group for SSC study help, classes, PDFs, and exam updates.",
                        "activeCallRoom" to "",
                        "activeCallMode" to CallMode.NONE.name,
                        "activeCallHostUid" to "",
                        "stageSpeakers" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, claimRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileExists(): Result<UserProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val userDoc = db.collection("users").document(user.uid)
        val privateDoc = userDoc.collection("private").document("info")
        return try {
            val snap = userDoc.get().await()
            val profile = if (!snap.exists()) {
                val initialName = (user.displayName?.trim().takeUnless { it.isNullOrBlank() }
                    ?: user.email?.substringBefore("@") ?: "Student").take(80)
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to initialName,
                    "studentInfo" to "",
                    "avatarUrl" to (user.photoUrl?.toString()?.take(500) ?: ""),
                    "role" to UserRole.MEMBER.name,
                    "status" to AccountStatus.PENDING.name,
                    "completedLessonIds" to emptyList<String>(),
                    "totalScore" to 0.0,
                    "totalCorrect" to 0L,
                    "totalAttempted" to 0L,
                    "examsTaken" to 0L,
                    "bestTimeSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userDoc.set(payload).await()

                userDoc.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(
                        id = user.uid,
                        userId = user.uid,
                        displayName = initialName,
                        role = UserRole.MEMBER.name,
                        status = AccountStatus.PENDING.name,
                    )
            } else {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = user.uid, userId = user.uid)
            }

            val privateSnap = privateDoc.get().await()
            if (!privateSnap.exists()) {
                val email = (user.email ?: "${user.uid}@google.local").take(160)
                privateDoc.set(
                    mapOf(
                        "email" to email,
                        "notifAnnouncements" to true,
                        "notifLessons" to true,
                        "notifExams" to true,
                        "notifResults" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDoc.path)
            Result.failure(e)
        }
    }

    fun observeCurrentUser(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePrivateInfo(uid: String): Flow<UserPrivateInfo?> =
        db.collection("users").document(uid).collection("private").document("info")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeCommunityConfig(): Flow<CommunityConfig?> =
        db.collection("community").document(COMMUNITY_MAIN_ID)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(CommunityConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeApprovedMembers(): Flow<List<UserProfile>> =
        db.collection("users")
            .whereEqualTo("status", AccountStatus.APPROVED.name)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.totalScore }
            }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<UserProfile> {
                            when (it.parsedStatus) {
                                AccountStatus.PENDING -> 0
                                AccountStatus.APPROVED -> 1
                                AccountStatus.SUSPENDED -> 2
                                AccountStatus.REJECTED -> 3
                            }
                        }.thenBy { it.displayName.lowercase() }
                    )
            }

    fun observeAdmins(): Flow<List<AdminRecord>> =
        db.collection("admins")
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeNotifications(uid: String, isAdmin: Boolean): Flow<List<NotificationItem>> {
        val query = if (isAdmin) {
            db.collection("notifications")
        } else {
            db.collection("notifications").whereIn("targetUid", listOf("ALL", uid))
        }
        return query.snapshots().map { snap ->
            snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    fun observeAdminLogs(): Flow<List<AdminLog>> =
        db.collection("adminLogs")
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .take(60)
            }

    suspend fun updateOwnProfile(displayName: String, studentInfo: String, avatarUrl: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = displayName.trim().take(80)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "studentInfo" to studentInfo.trim().take(200),
                    "avatarUrl" to avatarUrl.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLessonCompleted(lessonId: String, currentlyCompleted: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid"
        return try {
            val op = if (currentlyCompleted) FieldValue.arrayRemove(lessonId) else FieldValue.arrayUnion(lessonId)
            db.collection("users").document(uid).update(
                mapOf(
                    "completedLessonIds" to op,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPreferences(
        email: String,
        announcements: Boolean,
        lessons: Boolean,
        exams: Boolean,
        results: Boolean,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/private/info"
        return try {
            val safeEmail = email.ifBlank { auth.currentUser?.email ?: "$uid@google.local" }.take(160)
            db.collection("users").document(uid).collection("private").document("info").set(
                mapOf(
                    "email" to safeEmail,
                    "notifAnnouncements" to announcements,
                    "notifLessons" to lessons,
                    "notifExams" to exams,
                    "notifResults" to results,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberStatus(
        targetUser: UserProfile,
        newStatus: AccountStatus,
        actor: UserProfile,
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            requireUserId()
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            sendNotification(
                title = "Account ${newStatus.name.lowercase().replaceFirstChar { it.uppercase() }}",
                body = when (newStatus) {
                    AccountStatus.APPROVED -> "Welcome to SUPER 27! Your account is now approved."
                    AccountStatus.REJECTED -> "Your registration request was declined by an admin."
                    AccountStatus.SUSPENDED -> "Your SUPER 27 account has been suspended."
                    AccountStatus.PENDING -> "Your account status was set back to pending."
                },
                type = NotifType.ACCOUNT,
                targetUid = targetUser.userId,
            )
            writeAdminLog(actor, "STATUS_${newStatus.name}", "USER", targetUser.userId, "${targetUser.displayName} -> ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRegularAdminRole(
        targetUser: UserProfile,
        makeAdmin: Boolean,
        actor: UserProfile,
        currentRegularAdminCount: Int,
    ): Result<Unit> {
        val path = "admins/${targetUser.userId}"
        return try {
            val actorUid = requireUserId()
            if (makeAdmin && currentRegularAdminCount >= MAX_REGULAR_ADMINS) {
                return Result.failure(IllegalStateException("Maximum $MAX_REGULAR_ADMINS regular admins allowed."))
            }
            if (targetUser.parsedRole == UserRole.SUPER_ADMIN) {
                return Result.failure(IllegalStateException("Cannot modify the Super Admin role."))
            }
            val newRole = if (makeAdmin) UserRole.ADMIN else UserRole.MEMBER
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to newRole.name,
                    "status" to AccountStatus.APPROVED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (makeAdmin) {
                db.collection("admins").document(targetUser.userId).set(
                    mapOf(
                        "role" to UserRole.ADMIN.name,
                        "displayName" to targetUser.displayName.take(80),
                        "assignedBy" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                db.collection("admins").document(targetUser.userId).delete().await()
            }
            writeAdminLog(actor, if (makeAdmin) "GRANT_ADMIN" else "REVOKE_ADMIN", "USER", targetUser.userId, targetUser.displayName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityBranding(
        name: String,
        tagline: String,
        pinnedAnnouncement: String,
        logoUrl: String,
        actor: UserProfile,
    ): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID"
        return try {
            requireUserId()
            val ref = db.collection("community").document(COMMUNITY_MAIN_ID)
            val exists = ref.get().await().exists()
            val fields = mapOf(
                "name" to name.trim().ifBlank { "SUPER 27" }.take(60),
                "tagline" to tagline.trim().take(160),
                "pinnedAnnouncement" to pinnedAnnouncement.trim().take(500),
                "logoUrl" to logoUrl.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(fields).await()
            } else {
                ref.set(
                    fields + mapOf(
                        "activeCallRoom" to "",
                        "activeCallMode" to CallMode.NONE.name,
                        "activeCallHostUid" to "",
                        "stageSpeakers" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            writeAdminLog(actor, "UPDATE_BRANDING", "COMMUNITY", COMMUNITY_MAIN_ID, "Updated name/tagline/announcement")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallState(mode: CallMode, actor: UserProfile): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID"
        return try {
            val uid = requireUserId()
            val ref = db.collection("community").document(COMMUNITY_MAIN_ID)
            val exists = ref.get().await().exists()
            val roomName = if (mode == CallMode.NONE) "" else "super27-main-${mode.name.lowercase()}"
            val host = if (mode == CallMode.NONE) "" else uid
            if (exists) {
                ref.update(
                    mapOf(
                        "activeCallMode" to mode.name,
                        "activeCallRoom" to roomName,
                        "activeCallHostUid" to host,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "name" to "SUPER 27",
                        "tagline" to "ONE COMMUNITY. ONE GROUP. ONE SSC MISSION.",
                        "logoUrl" to "",
                        "pinnedAnnouncement" to "",
                        "activeCallMode" to mode.name,
                        "activeCallRoom" to roomName,
                        "activeCallHostUid" to host,
                        "stageSpeakers" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            writeAdminLog(actor, "CALL_${mode.name}", "COMMUNITY", COMMUNITY_MAIN_ID, "Call mode -> ${mode.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        title: String,
        body: String,
        type: NotifType,
        targetUid: String = "ALL",
    ): Result<Unit> {
        val path = "notifications"
        return try {
            val uid = requireUserId()
            db.collection("notifications").document().set(
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(600),
                    "notifType" to type.name,
                    "targetUid" to targetUid.take(128),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun writeAdminLog(
        actor: UserProfile,
        action: String,
        targetType: String,
        targetId: String,
        details: String,
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            db.collection("adminLogs").document().set(
                mapOf(
                    "actorUid" to uid,
                    "actorName" to actor.displayName.ifBlank { "Admin" }.take(80),
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "details" to details.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "adminLogs")
        }
    }
}
