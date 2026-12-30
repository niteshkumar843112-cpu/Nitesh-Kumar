package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Story
import com.example.data.StoryAccentTheme
import com.example.data.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StoryRingAvatar
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalChatColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoriesTabScreen(
    currentUserId: String,
    currentUserName: String,
    storiesState: UiState<List<Story>>,
    onPostStory: (String, StoryAccentTheme) -> Unit,
    onStoryViewed: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
) {
    val chatColors = LocalChatColors.current
    var showComposer by remember { mutableStateOf(false) }
    var activeStory by remember { mutableStateOf<Story?>(null) }

    fun themeColor(accent: StoryAccentTheme): Color = when (accent) {
        StoryAccentTheme.EMERALD -> chatColors.storyEmerald
        StoryAccentTheme.SAFFRON -> chatColors.storySaffron
        StoryAccentTheme.PEACOCK -> chatColors.storyPeacock
        StoryAccentTheme.SUNSET -> chatColors.storySunset
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text("Status & Stories", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Share moments with your circle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            // My Status Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showComposer = true }
                    .testTag("add_status_card"),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        AvatarBadge(name = currentUserName, size = 56.dp)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Add status",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My Status", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap to post a new text story update",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            when (storiesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    title = "Could not load stories",
                    subtitle = storiesState.message,
                    showIllustration = false,
                )
                is UiState.Success -> {
                    val list = storiesState.data
                    if (list.isEmpty()) {
                        EmptyStateCard(
                            title = "No stories yet",
                            subtitle = "Be the first to share a status update with a colorful Indian theme.",
                            showIllustration = false,
                            action = {
                                Button(onClick = { showComposer = true }) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Post Status")
                                }
                            },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item {
                                Text(
                                    text = "RECENT UPDATES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                )
                            }
                            items(list, key = { it.id }) { story ->
                                val accent = StoryAccentTheme.fromRaw(story.accentTheme)
                                val viewed = currentUserId in story.viewerUids || story.userId == currentUserId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            activeStory = story
                                            onStoryViewed(story)
                                        },
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StoryRingAvatar(
                                            name = story.authorName,
                                            accentColor = themeColor(accent),
                                            isViewed = viewed,
                                            size = 58.dp,
                                            onClick = {
                                                activeStory = story
                                                onStoryViewed(story)
                                            },
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (story.userId == currentUserId) "You (${story.authorName})" else story.authorName,
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                text = story.caption,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = formatTimestampShort(story.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Icon(
                                                    Icons.Rounded.Visibility,
                                                    null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "${story.viewerUids.size} views",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (story.userId == currentUserId) {
                                            IconButton(onClick = { onDeleteStory(story.id) }) {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = "Delete status",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("post_story_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Post status")
        }
    }

    if (showComposer) {
        var caption by remember { mutableStateOf("") }
        var selectedAccent by remember { mutableStateOf(StoryAccentTheme.EMERALD) }
        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text("Post New Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(300) },
                        label = { Text("What's on your mind?") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_caption_input"),
                    )
                    Text("Card Theme", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StoryAccentTheme.entries.forEach { accent ->
                            FilterChip(
                                selected = selectedAccent == accent,
                                onClick = { selectedAccent = accent },
                                label = { Text(accent.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (caption.isNotBlank()) {
                            onPostStory(caption.trim(), selectedAccent)
                            showComposer = false
                        }
                    },
                    enabled = caption.isNotBlank(),
                    modifier = Modifier.testTag("publish_story_button"),
                ) {
                    Text("Share Status")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showComposer = false }) { Text("Cancel") }
            },
        )
    }

    activeStory?.let { story ->
        val accentColor = themeColor(StoryAccentTheme.fromRaw(story.accentTheme))
        StoryViewerOverlay(
            story = story,
            accentColor = accentColor,
            onDismiss = { activeStory = null },
        )
    }
}

@Composable
private fun StoryViewerOverlay(
    story: Story,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(story.id) {
        val steps = 60
        for (i in 1..steps) {
            delay(85L)
            progress = i / steps.toFloat()
        }
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(accentColor, accentColor.copy(alpha = 0.78f), Color.Black)
                )
            )
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 32.dp)
            .testTag("story_viewer_overlay"),
    ) {
        Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarBadge(name = story.authorName, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        story.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                    Text(
                        formatTimestampShort(story.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close story", tint = Color.White)
                }
            }
        }

        Text(
            text = story.caption,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
        )

        Surface(
            color = Color.Black.copy(alpha = 0.35f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Visibility, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("${story.viewerUids.size} views · Tap anywhere to close", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}
