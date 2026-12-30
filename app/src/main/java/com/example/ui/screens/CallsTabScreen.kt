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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.data.CallLog
import com.example.data.CallType
import com.example.data.ContactEntry
import com.example.data.UiState
import com.example.data.formatDurationSeconds
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestampShort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsTabScreen(
    callsState: UiState<List<CallLog>>,
    contactsState: UiState<List<ContactEntry>>,
    onStartCall: (String, String, CallType) -> Unit,
) {
    var showNewCallDialog by remember { mutableStateOf(false) }
    val contacts = (contactsState as? UiState.Success)?.data ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text("Calls", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Audio & Video call logs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Calls open an interactive signaling preview and save history to Firestore. Live media requires a WebRTC server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }

            when (callsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    title = "Could not load calls",
                    subtitle = callsState.message,
                    showIllustration = false,
                )
                is UiState.Success -> {
                    if (callsState.data.isEmpty()) {
                        EmptyStateCard(
                            title = "No call history yet",
                            subtitle = "Place an audio or video call from any chat or tap the button below.",
                            showIllustration = false,
                            action = {
                                Button(onClick = { showNewCallDialog = true }) {
                                    Icon(Icons.Rounded.AddIcCall, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("New Call")
                                }
                            },
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                            items(callsState.data, key = { it.id }) { call ->
                                val type = CallType.fromRaw(call.callType)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onStartCall(call.peerId, call.peerName, type) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AvatarBadge(name = call.peerName, size = 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(call.peerName, style = MaterialTheme.typography.titleMedium)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (call.direction == "INCOMING") Icons.Rounded.CallReceived else Icons.Rounded.CallMade,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${formatTimestampShort(call.createdAt)} · ${formatDurationSeconds(call.durationSec)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onStartCall(call.peerId, call.peerName, type) },
                                    ) {
                                        Icon(
                                            imageVector = if (type == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                            contentDescription = "Redial ${call.peerName}",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewCallDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_call_fab"),
        ) {
            Icon(Icons.Rounded.AddIcCall, contentDescription = "Start new call")
        }
    }

    if (showNewCallDialog) {
        var peerName by remember { mutableStateOf("") }
        var callType by remember { mutableStateOf(CallType.AUDIO) }
        AlertDialog(
            onDismissRequest = { showNewCallDialog = false },
            title = { Text("Start New Call") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = callType == CallType.AUDIO,
                            onClick = { callType = CallType.AUDIO },
                            label = { Text("Audio Call") },
                        )
                        FilterChip(
                            selected = callType == CallType.VIDEO,
                            onClick = { callType = CallType.VIDEO },
                            label = { Text("Video Call") },
                        )
                    }
                    OutlinedTextField(
                        value = peerName,
                        onValueChange = { peerName = it.take(80) },
                        label = { Text("Recipient Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (contacts.isNotEmpty()) {
                        Text("Quick pick from contacts", style = MaterialTheme.typography.labelSmall)
                        contacts.take(4).forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showNewCallDialog = false
                                        onStartCall(contact.contactUid.ifBlank { contact.id }, contact.displayName, callType)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarBadge(name = contact.displayName, size = 34.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(contact.displayName, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = peerName.trim().ifEmpty { "Contact" }
                        showNewCallDialog = false
                        onStartCall("peer_${System.currentTimeMillis()}", finalName, callType)
                    },
                ) {
                    Text("Call Now")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showNewCallDialog = false }) { Text("Cancel") }
            },
        )
    }
}
