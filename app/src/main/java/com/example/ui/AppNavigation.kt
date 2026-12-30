package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutFromGoogle
import com.example.data.LocalAppPreferences
import com.example.data.MessengerRepository
import com.example.data.UiState
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoriesTabScreen
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.MessengerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CHATS("Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    STORIES("Stories", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    CALLS("Calls", Icons.Rounded.Call, Icons.Outlined.Call),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

private sealed interface AppScreen {
    data object Home : AppScreen
    data class ChatDetail(val chatId: String) : AppScreen
    data object Contacts : AppScreen
    data object AdminPanel : AppScreen
}

@Composable
fun WhatsAppIndianApp(
    preferences: LocalAppPreferences,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetNotificationTone: (Boolean) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedMessengerHost(
                currentUserId = uid,
                preferences = preferences,
                onSetThemeMode = onSetThemeMode,
                onSetNotificationTone = onSetNotificationTone,
            )
        }
    }
}

@Composable
private fun AuthenticatedMessengerHost(
    currentUserId: String,
    preferences: LocalAppPreferences,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetNotificationTone: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: MessengerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MessengerViewModel(
                    repository = MessengerRepository(db),
                    currentUserId = currentUserId,
                    databaseId = databaseId,
                )
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val adminChatsState by viewModel.adminChatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.CHATS) }
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openChat: (String) -> Unit = { chatId ->
        viewModel.selectChat(chatId)
        currentScreen = AppScreen.ChatDetail(chatId)
    }

    val backHome: () -> Unit = {
        viewModel.selectChat(null)
        currentScreen = AppScreen.Home
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val screen = currentScreen) {
            is AppScreen.ChatDetail -> {
                val activeChat = (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == screen.chatId }
                val blockedUids = (profileState as? UiState.Success)?.data?.blockedUids ?: emptyList()
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        ChatDetailScreen(
                            chat = activeChat,
                            messagesState = messagesState,
                            currentUserId = currentUserId,
                            blockedUids = blockedUids,
                            onBack = backHome,
                            onSendMessage = { type, text, name, meta, uri, dur, reply ->
                                activeChat?.let {
                                    viewModel.sendMessage(it, type, text, name, meta, uri, dur, reply)
                                }
                            },
                            onDeleteMessage = { msgId -> viewModel.deleteMessage(screen.chatId, msgId) },
                            onDeleteChat = { viewModel.deleteChat(screen.chatId, onDeleted = backHome) },
                            onStartCall = { peerId, peerName, type -> viewModel.startCall(peerId, peerName, type) },
                            onToggleBlock = { targetUid -> viewModel.toggleBlockUser(targetUid) },
                            onSubmitReport = { uid, name, reason, details ->
                                viewModel.submitReport(uid, name, reason, details)
                            },
                            onShowMessage = { viewModel.emitEvent(it) },
                        )
                    }
                }
            }

            is AppScreen.Contacts -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        ContactsScreen(
                            currentUserId = currentUserId,
                            contactsState = contactsState,
                            directoryState = directoryState,
                            onBack = backHome,
                            onAddContact = { name, phone, about, uid ->
                                viewModel.addContact(name, phone, about, uid)
                            },
                            onDeleteContact = { viewModel.deleteContact(it) },
                            onStartChat = { type, title, desc, members ->
                                viewModel.createDirectOrGroupChat(type, title, desc, members, onCreated = openChat)
                            },
                            onStartCall = { peerId, peerName, type -> viewModel.startCall(peerId, peerName, type) },
                        )
                    }
                }
            }

            is AppScreen.AdminPanel -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        AdminPanelScreen(
                            isAdmin = viewModel.isAdmin,
                            databaseId = viewModel.databaseId,
                            directoryState = directoryState,
                            chatsState = if (viewModel.isAdmin) adminChatsState else chatsState,
                            storiesState = storiesState,
                            reportsState = reportsState,
                            onBack = backHome,
                            onUpdateReportStatus = { id, status -> viewModel.updateReportStatus(id, status) },
                            onDeleteReport = { viewModel.deleteReport(it) },
                        )
                    }
                }
            }

            is AppScreen.Home -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useNavRail) {
                                NavigationRail {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label) },
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (selectedTab) {
                                    MainTab.CHATS -> ChatsTabScreen(
                                        currentUserId = currentUserId,
                                        chatsState = chatsState,
                                        directoryState = directoryState,
                                        searchQuery = searchQuery,
                                        onSearchChange = { viewModel.setSearchQuery(it) },
                                        onOpenChat = openChat,
                                        onOpenContacts = { currentScreen = AppScreen.Contacts },
                                        onCreateChat = { type, title, desc, members, onDone ->
                                            viewModel.createDirectOrGroupChat(type, title, desc, members, onCreated = onDone)
                                        },
                                    )

                                    MainTab.STORIES -> StoriesTabScreen(
                                        currentUserId = currentUserId,
                                        currentUserName = (profileState as? UiState.Success)?.data?.displayName ?: "You",
                                        storiesState = storiesState,
                                        onPostStory = { caption, accent -> viewModel.postStory(caption, accent) },
                                        onStoryViewed = { viewModel.markStoryViewed(it) },
                                        onDeleteStory = { viewModel.deleteStory(it) },
                                    )

                                    MainTab.CALLS -> CallsTabScreen(
                                        callsState = callsState,
                                        contactsState = contactsState,
                                        onStartCall = { peerId, peerName, type -> viewModel.startCall(peerId, peerName, type) },
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        profileState = profileState,
                                        preferences = preferences,
                                        isAdmin = viewModel.isAdmin,
                                        databaseId = viewModel.databaseId,
                                        onUpdateProfile = { name, about, phone, photoUri ->
                                            viewModel.updateProfile(name, about, phone, photoUri)
                                        },
                                        onUpdatePrivacy = { lastSeen, photoVis, receipts, notif, twoStep ->
                                            viewModel.updatePrivacy(lastSeen, photoVis, receipts, notif, twoStep)
                                        },
                                        onSetThemeMode = onSetThemeMode,
                                        onSetNotificationTone = onSetNotificationTone,
                                        onUnblockUser = { viewModel.toggleBlockUser(it) },
                                        onOpenAdminPanel = { currentScreen = AppScreen.AdminPanel },
                                        onSignOut = {
                                            signOutFromGoogle(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        activeCall?.let { session ->
            ActiveCallOverlay(
                session = session,
                onToggleMute = { viewModel.toggleCallMute() },
                onToggleSpeaker = { viewModel.toggleCallSpeaker() },
                onToggleCamera = { viewModel.toggleCallCamera() },
                onEndCall = { viewModel.endCall() },
            )
        }
    }
}
