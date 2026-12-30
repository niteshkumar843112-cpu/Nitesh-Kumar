package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Chat
import com.example.data.ChatType
import com.example.data.DirectoryEntry
import com.example.data.MessageType
import com.example.data.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.formatTimestampShort

private enum class ChatFilter(val label: String) {
    ALL("All"),
    DIRECT("Personal"),
    GROUPS("Groups"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsTabScreen(
    currentUserId: String,
    chatsState: UiState<List<Chat>>,
    directoryState: UiState<List<DirectoryEntry>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenContacts: () -> Unit,
    onCreateChat: (ChatType, String, String, List<String>, (String) -> Unit) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val directory = (directoryState as? UiState.Success)?.data ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "WhatsApp 2.0",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Indian Edition · Real-time Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenContacts,
                        modifier = Modifier.testTag("open_contacts_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = "Contacts",
                        )
                    }
                    IconButton(
                        onClick = { showNewChatDialog = true },
                        modifier = Modifier.testTag("new_group_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = "New chat or group",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            SearchBarField(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Search chats, groups, or messages…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                testTag = "chats_search_input",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChatFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("chat_filter_${filter.name.lowercase()}"),
                    )
                }
            }

            when (chatsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyStateCard(
                        title = "Unable to load chats",
                        subtitle = chatsState.message,
                        showIllustration = false,
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(chatsState.data, selectedFilter, searchQuery) {
                        chatsState.data.filter { chat ->
                            val matchesFilter = when (selectedFilter) {
                                ChatFilter.ALL -> true
                                ChatFilter.DIRECT -> ChatType.fromRaw(chat.chatType) == ChatType.DIRECT
                                ChatFilter.GROUPS -> ChatType.fromRaw(chat.chatType) == ChatType.GROUP
                            }
                            val q = searchQuery.trim().lowercase()
                            val matchesQuery = q.isEmpty() ||
                                chat.title.lowercase().contains(q) ||
                                chat.lastMessage.lowercase().contains(q)
                            matchesFilter && matchesQuery
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            title = if (searchQuery.isBlank()) "Start a conversation" else "No matching chats",
                            subtitle = if (searchQuery.isBlank()) {
                                "Create a personal chat or group with friends, family, or your team."
                            } else {
                                "Try a different keyword or switch the filter tab."
                            },
                            action = {
                                Button(
                                    onClick = { showNewChatDialog = true },
                                    modifier = Modifier.testTag("empty_new_chat_button"),
                                ) {
                                    Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("New Chat or Group")
                                }
                            },
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { chat ->
                                ChatListRow(
                                    chat = chat,
                                    currentUserId = currentUserId,
                                    onClick = { onOpenChat(chat.id) },
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showNewChatDialog = true },
            icon = { Icon(Icons.Rounded.AddComment, contentDescription = null) },
            text = { Text("New Chat") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("new_chat_fab"),
        )
    }

    if (showNewChatDialog) {
        NewChatDialog(
            currentUserId = currentUserId,
            directory = directory,
            onDismiss = { showNewChatDialog = false },
            onCreate = { type, title, desc, members ->
                showNewChatDialog = false
                onCreateChat(type, title, desc, members) { newId ->
                    onOpenChat(newId)
                }
            },
        )
    }
}

@Composable
private fun ChatListRow(
    chat: Chat,
    currentUserId: String,
    onClick: () -> Unit,
) {
    val isGroup = ChatType.fromRaw(chat.chatType) == ChatType.GROUP
    val msgType = MessageType.fromRaw(chat.lastMessageType)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("chat_item_${chat.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(
            name = chat.title,
            size = 52.dp,
            isGroup = isGroup,
            showOnlineDot = !isGroup,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isGroup) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = "GROUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTimestampShort(chat.updatedAt ?: chat.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (msgType) {
                    MessageType.PHOTO -> Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    MessageType.VIDEO -> Icon(Icons.Rounded.Videocam, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    MessageType.DOCUMENT -> Icon(Icons.Rounded.Description, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                    MessageType.VOICE -> Icon(Icons.Rounded.Mic, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.secondary)
                    else -> Unit
                }
                if (msgType in setOf(MessageType.PHOTO, MessageType.VIDEO, MessageType.DOCUMENT, MessageType.VOICE)) {
                    Spacer(Modifier.width(4.dp))
                }
                val prefix = if (chat.lastSenderId == currentUserId) "You: " else ""
                Text(
                    text = prefix + chat.lastMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun NewChatDialog(
    currentUserId: String,
    directory: List<DirectoryEntry>,
    onDismiss: () -> Unit,
    onCreate: (ChatType, String, String, List<String>) -> Unit,
) {
    var selectedType by remember { mutableStateOf(ChatType.DIRECT) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }
    val otherUsers = remember(directory, currentUserId) {
        directory.filter { it.userId != currentUserId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (selectedType == ChatType.GROUP) "Create Group Chat" else "Start Personal Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == ChatType.DIRECT,
                        onClick = { selectedType = ChatType.DIRECT },
                        label = { Text("Personal") },
                    )
                    FilterChip(
                        selected = selectedType == ChatType.GROUP,
                        onClick = { selectedType = ChatType.GROUP },
                        label = { Text("Group") },
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text(if (selectedType == ChatType.GROUP) "Group Name" else "Chat Title / Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_chat_title_input"),
                )
                if (selectedType == ChatType.GROUP) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(200) },
                        label = { Text("Group Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (otherUsers.isNotEmpty()) {
                    Text(
                        text = "Select members from Directory",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    otherUsers.take(6).forEach { entry ->
                        val checked = entry.userId in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedUids.remove(entry.userId)
                                    else {
                                        if (selectedType == ChatType.DIRECT) selectedUids.clear()
                                        selectedUids.add(entry.userId)
                                        if (selectedType == ChatType.DIRECT && title.isBlank()) {
                                            title = entry.displayName
                                        }
                                    }
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) {
                                        if (selectedType == ChatType.DIRECT) selectedUids.clear()
                                        selectedUids.add(entry.userId)
                                    } else {
                                        selectedUids.remove(entry.userId)
                                    }
                                },
                            )
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "No other users in Directory yet — you can create this space now and invite teammates once they sign in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTitle = title.trim().ifEmpty {
                        if (selectedType == ChatType.GROUP) "My Indian Group" else "New Chat"
                    }
                    onCreate(selectedType, finalTitle, description.trim(), selectedUids.toList())
                },
                modifier = Modifier.testTag("create_chat_confirm_button"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
