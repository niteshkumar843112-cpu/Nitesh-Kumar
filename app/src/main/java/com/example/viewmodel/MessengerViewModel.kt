package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveCallSession
import com.example.data.CallLog
import com.example.data.CallType
import com.example.data.Chat
import com.example.data.ChatMessage
import com.example.data.ChatType
import com.example.data.ContactEntry
import com.example.data.DirectoryEntry
import com.example.data.MessageType
import com.example.data.MessengerRepository
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.Story
import com.example.data.StoryAccentTheme
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VisibilityOption
import com.example.data.unwrapFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MessengerViewModel(
    private val repository: MessengerRepository,
    val currentUserId: String,
    val databaseId: String,
) : ViewModel() {

    val isAdmin: Boolean = repository.checkIsAdmin()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallSession?>(null)
    val activeCall: StateFlow<ActiveCallSession?> = _activeCall.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists()
                .onFailure { emitEvent("Could not initialize profile: ${it.localizedMessage}") }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (unwrapped === error && error is CancellationException) throw error
                Log.w(TAG, "Stream error [$tag]", unwrapped)
                emit(UiState.Error(unwrapped.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val directoryState: StateFlow<UiState<List<DirectoryEntry>>> =
        repository.observeDirectory().toUiStateFlow("directory")

    val contactsState: StateFlow<UiState<List<ContactEntry>>> =
        repository.observeContacts(currentUserId).toUiStateFlow("contacts")

    val chatsState: StateFlow<UiState<List<Chat>>> =
        repository.observeChats(currentUserId).toUiStateFlow("chats")

    val storiesState: StateFlow<UiState<List<Story>>> =
        repository.observeStories().toUiStateFlow("stories")

    val callsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCalls(currentUserId).toUiStateFlow("calls")

    val reportsState: StateFlow<UiState<List<SafetyReport>>> =
        repository.observeReports(currentUserId, isAdmin).toUiStateFlow("reports")

    val adminChatsState: StateFlow<UiState<List<Chat>>> =
        if (isAdmin) {
            repository.observeAllChatsAdmin().toUiStateFlow("admin_chats")
        } else {
            MutableStateFlow<UiState<List<Chat>>>(UiState.Success(emptyList())).asStateFlow()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val unwrapped = unwrapFirestoreError(error)
                        if (unwrapped === error && error is CancellationException) throw error
                        Log.w(TAG, "Messages stream error", unwrapped)
                        emit(UiState.Error(unwrapped.message ?: "Failed to load messages"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun emitEvent(message: String) {
        _events.tryEmit(message)
    }

    // ---------- Actions ----------
    fun createDirectOrGroupChat(
        chatType: ChatType,
        title: String,
        description: String,
        otherMemberUids: List<String>,
        initialMessage: String = "",
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.createChat(chatType, title, description, otherMemberUids, initialMessage)
                .onSuccess { chatId ->
                    emitEvent(if (chatType == ChatType.GROUP) "Group created" else "Chat ready")
                    onCreated(chatId)
                }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to create chat") }
        }
    }

    fun sendMessage(
        chat: Chat,
        messageType: MessageType,
        text: String,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
        localUri: String? = null,
        durationSec: Long = 0L,
        replyToText: String? = null,
    ) {
        val senderName = (profileState.value as? UiState.Success)?.data?.displayName ?: "User"
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = messageType,
                text = text,
                attachmentName = attachmentName,
                attachmentMeta = attachmentMeta,
                localUri = localUri,
                durationSec = durationSec,
                replyToText = replyToText,
            ).onFailure {
                emitEvent(it.localizedMessage ?: "Could not send message")
            }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
                .onSuccess { emitEvent("Message deleted") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to delete message") }
        }
    }

    fun deleteChat(chatId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
                .onSuccess {
                    emitEvent("Chat deleted")
                    onDeleted()
                }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to delete chat") }
        }
    }

    fun postStory(caption: String, accentTheme: StoryAccentTheme, storyType: String = "TEXT") {
        val authorName = (profileState.value as? UiState.Success)?.data?.displayName ?: "User"
        viewModelScope.launch {
            repository.postStory(authorName, caption, accentTheme, storyType)
                .onSuccess { emitEvent("Status posted") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to post status") }
        }
    }

    fun markStoryViewed(story: Story) {
        viewModelScope.launch {
            repository.markStoryViewed(story)
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess { emitEvent("Status deleted") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to delete status") }
        }
    }

    fun addContact(name: String, phone: String, about: String, contactUid: String = "") {
        viewModelScope.launch {
            repository.addContact(name, phone, about, contactUid)
                .onSuccess { emitEvent("Contact saved") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to save contact") }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
                .onSuccess { emitEvent("Contact removed") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to remove contact") }
        }
    }

    fun updateProfile(name: String, about: String, phone: String, photoUri: String?) {
        viewModelScope.launch {
            repository.updateProfile(name, about, phone, photoUri)
                .onSuccess { emitEvent("Profile updated") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun updatePrivacy(
        lastSeen: VisibilityOption,
        profilePhoto: VisibilityOption,
        readReceipts: Boolean,
        notificationsEnabled: Boolean,
        twoStepEnabled: Boolean,
    ) {
        viewModelScope.launch {
            repository.updatePrivacySettings(
                lastSeen,
                profilePhoto,
                readReceipts,
                notificationsEnabled,
                twoStepEnabled,
            ).onSuccess { emitEvent("Privacy & notification settings saved") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to update settings") }
        }
    }

    fun toggleBlockUser(targetUid: String) {
        val blocked = (profileState.value as? UiState.Success)?.data?.blockedUids ?: emptyList()
        val isBlocked = targetUid in blocked
        viewModelScope.launch {
            repository.toggleBlockUser(targetUid, isBlocked, blocked)
                .onSuccess { emitEvent(if (isBlocked) "User unblocked" else "User blocked") }
                .onFailure { emitEvent(it.localizedMessage ?: "Action failed") }
        }
    }

    fun submitReport(reportedUid: String, reportedName: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(reportedUid, reportedName, reason, details)
                .onSuccess { emitEvent("Report submitted to Admin Panel") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to submit report") }
        }
    }

    fun updateReportStatus(reportId: String, status: ReportStatus) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status)
                .onSuccess { emitEvent("Report marked ${status.label}") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to update report") }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
                .onSuccess { emitEvent("Report removed") }
                .onFailure { emitEvent(it.localizedMessage ?: "Failed to remove report") }
        }
    }

    // ---------- Call Session ----------
    fun startCall(peerId: String, peerName: String, callType: CallType) {
        _activeCall.value = ActiveCallSession(
            peerId = peerId,
            peerName = peerName,
            callType = callType,
            startedAtMillis = System.currentTimeMillis(),
            isCameraOn = callType == CallType.VIDEO,
        )
    }

    fun toggleCallMute() {
        _activeCall.value = _activeCall.value?.let { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleCallSpeaker() {
        _activeCall.value = _activeCall.value?.let { it.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun toggleCallCamera() {
        _activeCall.value = _activeCall.value?.let { it.copy(isCameraOn = !it.isCameraOn) }
    }

    fun endCall() {
        val session = _activeCall.value ?: return
        _activeCall.value = null
        val durationSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).coerceAtLeast(1L)
        viewModelScope.launch {
            repository.recordCall(
                peerId = session.peerId,
                peerName = session.peerName,
                callType = session.callType,
                direction = "OUTGOING",
                durationSec = durationSec,
                status = "COMPLETED",
            ).onSuccess {
                emitEvent("${session.callType.label} call logged")
            }
        }
    }

    private companion object {
        const val TAG = "MessengerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
