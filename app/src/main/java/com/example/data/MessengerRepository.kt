package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MessengerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operationType, path)
        }
        throw error
    }

    // ---------- Profile & Directory ----------
    suspend fun ensureUserProfileExists(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val user = auth.currentUser!!
        val userPath = "users/$uid"
        val dirPath = "directory/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Indian User").take(80)
            if (!existing.exists()) {
                val profileMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "about" to "Namaste! Using WhatsApp 2.0 Indian.",
                    "phoneNumber" to "",
                    "email" to (user.email ?: "").take(160),
                    "lastSeenVisibility" to VisibilityOption.EVERYONE.name,
                    "profilePhotoVisibility" to VisibilityOption.EVERYONE.name,
                    "readReceipts" to true,
                    "notificationsEnabled" to true,
                    "twoStepEnabled" to false,
                    "blockedUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(profileMap).await()
            }

            val dirRef = db.collection("directory").document(uid)
            val dirSnap = dirRef.get().await()
            if (!dirSnap.exists()) {
                val dirMap = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "about" to "Namaste! Using WhatsApp 2.0 Indian.",
                    "photoInitials" to initialsForName(displayName),
                    "discoverable" to true,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.set(dirMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $dirPath")
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Profile observation must match signed-in user." }
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, "users/$userId")
        )
    }

    suspend fun updateProfile(
        displayName: String,
        about: String,
        phoneNumber: String,
        photoUri: String?,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Name cannot be empty." }
            val cleanAbout = about.trim().take(200)
            val cleanPhone = phoneNumber.trim().take(25)
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "phoneNumber" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoUri.isNullOrBlank()) {
                updates["photoUri"] = photoUri.take(500)
            }
            db.collection("users").document(uid).update(updates).await()
            db.collection("directory").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "photoInitials" to initialsForName(cleanName),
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

    suspend fun updatePrivacySettings(
        lastSeen: VisibilityOption,
        profilePhoto: VisibilityOption,
        readReceipts: Boolean,
        notificationsEnabled: Boolean,
        twoStepEnabled: Boolean,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "lastSeenVisibility" to lastSeen.name,
                    "profilePhotoVisibility" to profilePhoto.name,
                    "readReceipts" to readReceipts,
                    "notificationsEnabled" to notificationsEnabled,
                    "twoStepEnabled" to twoStepEnabled,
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

    suspend fun toggleBlockUser(targetUid: String, currentlyBlocked: Boolean, currentBlockedList: List<String>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Invalid user to block." }
            path = "users/$uid"
            val updated = if (currentlyBlocked) {
                currentBlockedList.filterNot { it == targetUid }
            } else {
                (currentBlockedList + targetUid).distinct().take(100)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "blockedUids" to updated,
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

    fun observeDirectory(): Flow<List<DirectoryEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("directory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "directory")
        )
    }

    // ---------- Contacts ----------
    fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$userId/contacts")
        )
    }

    suspend fun addContact(
        displayName: String,
        phoneNumber: String,
        about: String,
        contactUid: String = "",
    ): Result<Unit> {
        var path = "users/unknown/contacts"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Contact name is required." }
            val ref = db.collection("users").document(uid).collection("contacts").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "contactUid" to contactUid.trim().take(128).takeIf { it.isNotEmpty() },
                "displayName" to cleanName,
                "phoneNumber" to phoneNumber.trim().take(25),
                "about" to about.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        var path = "users/unknown/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(contactId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------- Chats & Messages ----------
    fun observeChats(userId: String): Flow<List<Chat>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("chats")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "chats")
        )
    }

    suspend fun createChat(
        chatType: ChatType,
        title: String,
        description: String,
        otherMemberUids: List<String>,
        initialMessage: String = "",
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Chat name is required." }
            val members = (listOf(uid) + otherMemberUids.filter { it.isNotBlank() }).distinct().take(50)
            val chatRef = db.collection("chats").document()
            path = chatRef.path
            val lastText = initialMessage.trim().ifEmpty {
                if (chatType == ChatType.GROUP) "Group created" else "Chat started"
            }.take(400)
            val payload = mutableMapOf<String, Any?>(
                "ownerId" to uid,
                "chatType" to chatType.name,
                "title" to cleanTitle,
                "description" to description.trim().take(300).takeIf { it.isNotEmpty() },
                "memberUids" to members,
                "lastMessage" to lastText,
                "lastSenderId" to uid,
                "lastMessageType" to MessageType.TEXT.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            chatRef.set(payload).await()
            Result.success(chatRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        var path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "chats/$chatId/messages")
        )
    }

    suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        messageType: MessageType,
        text: String,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
        localUri: String? = null,
        durationSec: Long = 0L,
        replyToText: String? = null,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty() || !attachmentName.isNullOrBlank() || messageType == MessageType.VOICE) {
                "Message cannot be empty."
            }
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            path = msgRef.path
            val members = if (uid in chat.memberUids) chat.memberUids else (chat.memberUids + uid).distinct().take(50)
            val payload = mutableMapOf<String, Any?>(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName.trim().ifEmpty { "User" }.take(80),
                "memberUids" to members,
                "messageType" to messageType.name,
                "text" to cleanText,
                "attachmentName" to attachmentName?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                "attachmentMeta" to attachmentMeta?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                "localUri" to localUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "durationSec" to durationSec.coerceIn(0L, 7200L),
                "replyToText" to replyToText?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            msgRef.set(payload).await()

            val preview = when (messageType) {
                MessageType.TEXT -> cleanText
                MessageType.PHOTO -> "Photo: ${attachmentName ?: cleanText.ifEmpty { "Image" }}"
                MessageType.VIDEO -> "Video: ${attachmentName ?: cleanText.ifEmpty { "Clip" }}"
                MessageType.DOCUMENT -> "Doc: ${attachmentName ?: "Attachment"}"
                MessageType.VOICE -> "Voice message (${formatDurationSeconds(durationSec)})"
                MessageType.CALL -> cleanText.ifEmpty { "Call log" }
            }.take(400)

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "lastMessageType" to messageType.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        var path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------- Stories / Status ----------
    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "stories")
        )
    }

    suspend fun postStory(
        authorName: String,
        caption: String,
        accentTheme: StoryAccentTheme,
        storyType: String = "TEXT",
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(500)
            require(cleanCaption.isNotEmpty()) { "Status caption cannot be empty." }
            val ref = db.collection("stories").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "authorName" to authorName.trim().ifEmpty { "User" }.take(80),
                "caption" to cleanCaption,
                "accentTheme" to accentTheme.name,
                "storyType" to if (storyType == "PHOTO") "PHOTO" else "TEXT",
                "visibility" to "PUBLIC",
                "viewerUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: Story): Result<Unit> {
        var path = "stories/${story.id}"
        return try {
            val uid = requireUserId()
            if (uid in story.viewerUids || story.userId == uid) return Result.success(Unit)
            val updated = (story.viewerUids + uid).distinct().take(100)
            db.collection("stories").document(story.id).update(
                mapOf("viewerUids" to updated)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        var path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------- Calls ----------
    fun observeCalls(userId: String): Flow<List<CallLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(userId).collection("calls")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$userId/calls")
        )
    }

    suspend fun recordCall(
        peerId: String,
        peerName: String,
        callType: CallType,
        direction: String,
        durationSec: Long,
        status: String,
    ): Result<Unit> {
        var path = "users/unknown/calls"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("calls").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "peerId" to peerId.take(128),
                "peerName" to peerName.trim().ifEmpty { "Contact" }.take(80),
                "callType" to callType.name,
                "direction" to direction,
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---------- Reports & Admin Panel ----------
    fun observeReports(userId: String, isAdmin: Boolean): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "reports")
        )
    }

    suspend fun submitReport(
        reportedUserId: String,
        reportedUserName: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            val payload = mapOf(
                "reporterId" to uid,
                "reportedUserId" to reportedUserId.take(128),
                "reportedUserName" to reportedUserName.trim().ifEmpty { "User" }.take(80),
                "reason" to reason.trim().ifEmpty { "Inappropriate behavior" }.take(80),
                "details" to details.trim().take(500),
                "status" to ReportStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: ReportStatus): Result<Unit> {
        var path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status.name,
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

    suspend fun deleteReport(reportId: String): Result<Unit> {
        var path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAllChatsAdmin(): Flow<List<Chat>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chats")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "chats")
        )
    }

    fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals("niteshkumar843112@gmail.com", ignoreCase = true) && user.isEmailVerified
    }
}
