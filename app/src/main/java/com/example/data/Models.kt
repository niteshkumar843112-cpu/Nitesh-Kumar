package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VisibilityOption(val label: String) {
    EVERYONE("Everyone"),
    CONTACTS("My Contacts"),
    NOBODY("Nobody");

    companion object {
        fun fromRaw(raw: String?): VisibilityOption =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class ChatType {
    DIRECT,
    GROUP;

    companion object {
        fun fromRaw(raw: String?): ChatType =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

enum class MessageType(val badge: String) {
    TEXT("Text"),
    PHOTO("Photo"),
    VIDEO("Video"),
    DOCUMENT("Document"),
    VOICE("Voice"),
    CALL("Call");

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class StoryAccentTheme(val label: String) {
    EMERALD("Emerald"),
    SAFFRON("Saffron"),
    PEACOCK("Peacock"),
    SUNSET("Sunset");

    companion object {
        fun fromRaw(raw: String?): StoryAccentTheme =
            entries.firstOrNull { it.name == raw } ?: EMERALD
    }
}

enum class CallType(val label: String) {
    AUDIO("Audio"),
    VIDEO("Video");

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    REVIEWED("Reviewed"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val about: String = "Namaste! Using WhatsApp 2.0 Indian.",
    val phoneNumber: String = "",
    val email: String = "",
    val photoUri: String = "",
    val lastSeenVisibility: String = VisibilityOption.EVERYONE.name,
    val profilePhotoVisibility: String = VisibilityOption.EVERYONE.name,
    val readReceipts: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val twoStepEnabled: Boolean = false,
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val about: String = "",
    val photoInitials: String = "IN",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contactUid: String = "",
    val displayName: String = "",
    val phoneNumber: String = "",
    val about: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Chat(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val chatType: String = ChatType.DIRECT.name,
    val title: String = "",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val attachmentName: String = "",
    val attachmentMeta: String = "",
    val localUri: String = "",
    val durationSec: Long = 0L,
    val replyToText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val caption: String = "",
    val accentTheme: String = StoryAccentTheme.EMERALD.name,
    val storyType: String = "TEXT",
    val visibility: String = "PUBLIC",
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val callType: String = CallType.AUDIO.name,
    val direction: String = "OUTGOING",
    val durationSec: Long = 0L,
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reportedUserName: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ActiveCallSession(
    val peerId: String,
    val peerName: String,
    val callType: CallType,
    val startedAtMillis: Long,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraOn: Boolean = true,
)

fun initialsForName(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "IN"
        parts.size == 1 -> parts.first().take(2).uppercase()
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
    }.take(4)
}

fun formatDurationSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}
