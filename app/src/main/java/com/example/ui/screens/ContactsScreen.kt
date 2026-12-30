package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CallType
import com.example.data.ChatType
import com.example.data.ContactEntry
import com.example.data.DirectoryEntry
import com.example.data.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchBarField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    currentUserId: String,
    contactsState: UiState<List<ContactEntry>>,
    directoryState: UiState<List<DirectoryEntry>>,
    onBack: () -> Unit,
    onAddContact: (String, String, String, String) -> Unit,
    onDeleteContact: (String) -> Unit,
    onStartChat: (ChatType, String, String, List<String>) -> Unit,
    onStartCall: (String, String, CallType) -> Unit,
) {
    BackHandler(onBack = onBack)

    var query by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val contacts = (contactsState as? UiState.Success)?.data ?: emptyList()
    val directory = ((directoryState as? UiState.Success)?.data ?: emptyList())
        .filter { it.userId != currentUserId }

    val filteredContacts = remember(contacts, query) {
        val q = query.trim().lowercase()
        contacts.filter { q.isEmpty() || it.displayName.lowercase().contains(q) || it.phoneNumber.contains(q) }
    }
    val filteredDirectory = remember(directory, query) {
        val q = query.trim().lowercase()
        directory.filter { q.isEmpty() || it.displayName.lowercase().contains(q) || it.about.lowercase().contains(q) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Contacts & Directory", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )

            SearchBarField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search contacts or app users…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                testTag = "contacts_search_input",
            )

            if (filteredContacts.isEmpty() && filteredDirectory.isEmpty()) {
                EmptyStateCard(
                    title = "No contacts found",
                    subtitle = "Save an Indian contact (+91) or invite friends so they appear in Directory.",
                    showIllustration = false,
                    action = {
                        Button(onClick = { showAddDialog = true }) {
                            Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Contact")
                        }
                    },
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    if (filteredContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = "SAVED CONTACTS (${filteredContacts.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        items(filteredContacts, key = { "c_${it.id}" }) { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onStartChat(
                                            ChatType.DIRECT,
                                            contact.displayName,
                                            contact.phoneNumber,
                                            listOf(contact.contactUid).filter { it.isNotBlank() },
                                        )
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarBadge(name = contact.displayName, size = 46.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        contact.phoneNumber.ifBlank { contact.about.ifBlank { "Saved contact" } },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onStartCall(contact.contactUid.ifBlank { contact.id }, contact.displayName, CallType.AUDIO) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Audio call", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onStartCall(contact.contactUid.ifBlank { contact.id }, contact.displayName, CallType.VIDEO) }) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteContact(contact.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete contact", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            HorizontalDivider(Modifier.padding(start = 74.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }

                    if (filteredDirectory.isNotEmpty()) {
                        item {
                            Text(
                                text = "ON WHATSAPP 2.0 INDIAN (${filteredDirectory.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        items(filteredDirectory, key = { "d_${it.userId}" }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onStartChat(ChatType.DIRECT, user.displayName, user.about, listOf(user.userId))
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarBadge(name = user.displayName, size = 46.dp, showOnlineDot = user.online)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        user.about.ifBlank { "Available" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onStartChat(ChatType.DIRECT, user.displayName, user.about, listOf(user.userId)) },
                                ) {
                                    Icon(Icons.Rounded.Chat, contentDescription = "Chat with ${user.displayName}", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            HorizontalDivider(Modifier.padding(start = 74.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_contact_fab"),
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = "Add contact")
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("+91 ") }
        var about by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add New Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contact_name_input"),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(25) },
                        label = { Text("Indian Mobile Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contact_phone_input"),
                    )
                    OutlinedTextField(
                        value = about,
                        onValueChange = { about = it.take(150) },
                        label = { Text("Note / About (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddContact(name.trim(), phone.trim(), about.trim(), "")
                            showAddDialog = false
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("save_contact_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
