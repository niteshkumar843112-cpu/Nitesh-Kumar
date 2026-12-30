package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.CallType
import com.example.data.Chat
import com.example.data.ChatMessage
import com.example.data.ChatType
import com.example.data.MessageType
import com.example.data.UiState
import com.example.data.formatDurationSeconds
import com.example.media.VoiceRecorderHelper
import com.example.ui.components.AvatarBadge
import com.example.ui.components.formatTimestampTime
import com.example.ui.theme.LocalChatColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: Chat?,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    blockedUids: List<String>,
    onBack: () -> Unit,
    onSendMessage: (MessageType, String, String?, String?, String?, Long, String?) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onDeleteChat: () -> Unit,
    onStartCall: (String, String, CallType) -> Unit,
    onToggleBlock: (String) -> Unit,
    onSubmitReport: (String, String, String, String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val chatColors = LocalChatColors.current
    val listState = rememberLazyListState()
    val voiceHelper = remember { VoiceRecorderHelper(context.applicationContext) }

    var messageText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableLongStateOf(0L) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { voiceHelper.releaseAll() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0L
            while (isRecording) {
                delay(1000L)
                recordSeconds += 1L
            }
        }
    }

    // Auto-scroll to newest message
    val msgCount = (messagesState as? UiState.Success)?.data?.size ?: 0
    LaunchedEffect(msgCount) {
        if (msgCount > 0) {
            listState.animateScrollToItem(msgCount - 1)
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && chat != null) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val name = queryDisplayName(context, uri) ?: "Media"
            val isVideo = mime.startsWith("video/")
            onSendMessage(
                if (isVideo) MessageType.VIDEO else MessageType.PHOTO,
                if (isVideo) "Video clip" else "Photo",
                name,
                if (isVideo) "Video · Local preview" else "Image · Local preview",
                uri.toString(),
                0L,
                replyTarget?.text,
            )
            replyTarget = null
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && chat != null) {
            val name = queryDisplayName(context, uri) ?: "Document"
            val mime = context.contentResolver.getType(uri) ?: "Document file"
            onSendMessage(
                MessageType.DOCUMENT,
                name,
                name,
                mime.substringAfter('/').uppercase().ifBlank { "DOC" },
                uri.toString(),
                0L,
                replyTarget?.text,
            )
            replyTarget = null
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceHelper.startRecording()) {
                isRecording = true
            } else {
                onShowMessage("Microphone unavailable on this device.")
            }
        } else {
            onShowMessage("Microphone permission is needed to record voice messages.")
        }
    }

    val peerUid = remember(chat, currentUserId) {
        chat?.memberUids?.firstOrNull { it != currentUserId } ?: chat?.ownerId ?: ""
    }
    val isPeerBlocked = peerUid.isNotBlank() && peerUid in blockedUids

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(chatColors.wallpaper)
            .imePadding(),
    ) {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarBadge(
                        name = chat?.title ?: "Chat",
                        size = 40.dp,
                        isGroup = chat?.let { ChatType.fromRaw(it.chatType) == ChatType.GROUP } == true,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = chat?.title ?: "Conversation",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                isPeerBlocked -> "Blocked"
                                chat != null && ChatType.fromRaw(chat.chatType) == ChatType.GROUP ->
                                    "${chat.memberUids.size} members"
                                else -> "Online · Encrypted rules"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeerBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                if (chat != null) {
                    IconButton(
                        onClick = { onStartCall(peerUid, chat.title, CallType.AUDIO) },
                        modifier = Modifier.testTag("chat_audio_call_button"),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Audio call")
                    }
                    IconButton(
                        onClick = { onStartCall(peerUid, chat.title, CallType.VIDEO) },
                        modifier = Modifier.testTag("chat_video_call_button"),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Video call")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            if (peerUid.isNotBlank() && peerUid != currentUserId) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Block, null) },
                                    text = { Text(if (isPeerBlocked) "Unblock User" else "Block User") },
                                    onClick = {
                                        showMenu = false
                                        onToggleBlock(peerUid)
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                                    text = { Text("Report to Admin") },
                                    onClick = {
                                        showMenu = false
                                        showReportDialog = true
                                    },
                                )
                            }
                            if (chat.ownerId == currentUserId) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    text = { Text("Delete Chat", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMenu = false
                                        onDeleteChat()
                                    },
                                )
                            }
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )

        // Messages area with subtle geometric lotus-dot canvas wallpaper
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 36.dp.toPx()
                var y = step / 2
                var rowIdx = 0
                while (y < size.height) {
                    val xOffset = if (rowIdx % 2 == 0) 0f else step / 2
                    var x = xOffset + step / 2
                    while (x < size.width) {
                        drawCircle(color = dotColor, radius = 2.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step
                    rowIdx++
                }
            }

            when (messagesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(messagesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (messagesState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            ) {
                                Text(
                                    text = "Say Namaste! Send a text, photo, video, document, or voice note.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                MessageBubble(
                                    message = msg,
                                    isMine = msg.senderId == currentUserId,
                                    isGroup = chat?.let { ChatType.fromRaw(it.chatType) == ChatType.GROUP } == true,
                                    isPlaying = playingMessageId == msg.id,
                                    onReply = { replyTarget = msg },
                                    onDelete = { onDeleteMessage(msg.id) },
                                    onToggleVoicePlay = {
                                        if (msg.localUri.isBlank()) {
                                            onShowMessage("Voice note metadata synced. Cloud audio storage needs Firebase Storage.")
                                        } else {
                                            val started = voiceHelper.togglePlay(msg.localUri) {
                                                playingMessageId = null
                                            }
                                            playingMessageId = if (started) msg.id else null
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reply preview bar
        AnimatedVisibility(visible = replyTarget != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Reply, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Replying to ${replyTarget?.senderName ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = replyTarget?.text ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { replyTarget = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Recording voice… ${formatDurationSeconds(recordSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                isRecording = false
                                voiceHelper.cancelRecording()
                            },
                        ) {
                            Text("Cancel")
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = {
                            isRecording = false
                            val rec = voiceHelper.stopRecording()
                            if (rec != null && chat != null) {
                                onSendMessage(
                                    MessageType.VOICE,
                                    "Voice message",
                                    rec.fileName,
                                    "AAC · Local audio",
                                    rec.filePath,
                                    rec.durationSec,
                                    replyTarget?.text,
                                )
                                replyTarget = null
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stop_voice_button"),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop and send voice message")
                    }
                } else {
                    IconButton(
                        onClick = { showAttachmentSheet = true },
                        modifier = Modifier.testTag("attach_media_button"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Attach photo, video, or document")
                    }
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it.take(2000) },
                        placeholder = { Text("Message…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_input"),
                    )
                    Spacer(Modifier.width(6.dp))
                    if (messageText.isNotBlank()) {
                        FilledIconButton(
                            onClick = {
                                val textToSend = messageText
                                messageText = ""
                                onSendMessage(
                                    MessageType.TEXT,
                                    textToSend,
                                    null,
                                    null,
                                    null,
                                    0L,
                                    replyTarget?.text,
                                )
                                replyTarget = null
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_message_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    if (voiceHelper.startRecording()) isRecording = true
                                    else onShowMessage("Could not access microphone.")
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("record_voice_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Record voice message")
                        }
                    }
                }
            }
        }
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Send Attachment", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Uses Android Photo Picker & Document Picker (no broad storage permissions).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentOptionTile(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = "Photo / Video",
                        color = MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            showAttachmentSheet = false
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AttachmentOptionTile(
                        icon = Icons.Rounded.Description,
                        label = "Document",
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        onClick = {
                            showAttachmentSheet = false
                            documentPicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showReportDialog && chat != null) {
        var reason by remember { mutableStateOf("Spam") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report ${chat.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Report will be sent to the Admin Panel for review.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(80) },
                        label = { Text("Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(300) },
                        label = { Text("Details (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReportDialog = false
                        onSubmitReport(peerUid, chat.title, reason, details)
                    }
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AttachmentOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = color,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 20.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    isPlaying: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onToggleVoicePlay: () -> Unit,
) {
    val chatColors = LocalChatColors.current
    val bubbleColor = if (isMine) chatColors.sentBubble else chatColors.receivedBubble
    val msgType = MessageType.fromRaw(message.messageType)

    val shape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    ) {
        Box {
            Surface(
                color = bubbleColor,
                shape = shape,
                tonalElevation = if (isMine) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clickable { menuExpanded = true },
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (isGroup && !isMine) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    if (message.replyToText.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = message.replyToText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    when (msgType) {
                        MessageType.PHOTO -> {
                            if (message.localUri.isNotBlank()) {
                                AsyncImage(
                                    model = message.localUri,
                                    contentDescription = message.attachmentName.ifBlank { "Photo" },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = message.attachmentName.ifBlank { message.text },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        MessageType.VIDEO -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Videocam, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(message.attachmentName.ifBlank { "Video" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(message.attachmentMeta.ifBlank { "Local video clip" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        MessageType.DOCUMENT -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(message.attachmentName.ifBlank { "Document" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(message.attachmentMeta.ifBlank { "Document" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        MessageType.VOICE -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = 180.dp),
                            ) {
                                FilledIconButton(
                                    onClick = onToggleVoicePlay,
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Voice Message", style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        text = formatDurationSeconds(message.durationSec),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = formatTimestampTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isMine) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Delivered",
                                tint = chatColors.readTick,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Reply, null) },
                    text = { Text("Reply") },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    },
                )
                if (isMine) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}
