package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.onGoogleWebOAuthClicked
import com.example.auth.safeCurrentUser
import com.example.auth.safeFirebaseAuth
import com.example.auth.signOut
import com.example.ui.components.UserAvatar
import com.example.data.firebase.ChatDataSource
import com.example.data.firebase.UnifiedChatDataSource
import com.example.data.firebase.WatsChatRepository
import com.example.data.local.LocalChatDataSource
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.WebSocketChatClient
import com.example.data.network.WebSocketFeedEvent
import com.example.data.network.WebSocketStatus
import com.example.data.model.MarketplaceItem
import com.example.data.model.SocialEventItem
import com.example.data.preferences.ThemePreferences
import com.example.ui.auth.AuthMode
import com.example.ui.auth.AuthScreen
import com.example.ui.components.LiquidDockItem
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassFloatingDock
import com.example.ui.components.LiquidGlassNavRail
import com.example.ui.components.LiquidGlassSubMenuPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MiniAppsAndBotsSheet
import com.example.ui.components.SmartDndDialog
import com.example.ui.components.StickerMakerSheet
import com.example.ui.screens.ActiveCallDialog
import com.example.ui.screens.IncomingCallDialog
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MediaGalleryScreen
import com.example.ui.screens.NewChatMode
import com.example.ui.screens.NewChatSheet
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SettingsAndProfileScreen
import com.example.ui.screens.SocialCommunityScreen
import com.example.ui.screens.SocialProfileScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.theme.LocalWatsChatColors
import com.example.ui.theme.WatsChatTheme
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object Routes {
    const val CHATS_HUB = "chats_hub"
    const val COMMUNITY = "community"
    const val MEDIA = "media"
    const val REELS = "reels"
    const val EXPLORE = "explore"
    const val SOCIAL_PROFILE = "social_profile"
    const val SETTINGS = "settings"
    const val CHAT_DETAIL = "chat/{chatId}"
    fun chatDetail(chatId: String) = "chat/$chatId"
}

private data class TopSectionDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopSections = listOf(
    TopSectionDest(Routes.CHATS_HUB, R.string.tab_chats, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_chats"),
    TopSectionDest(Routes.COMMUNITY, R.string.tab_community, Icons.Filled.Public, Icons.Outlined.Public, "nav_community"),
    TopSectionDest(Routes.MEDIA, R.string.tab_media, Icons.Filled.Collections, Icons.Outlined.Collections, "nav_media"),
    TopSectionDest(Routes.REELS, R.string.tab_reels, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_reels"),
    TopSectionDest(Routes.EXPLORE, R.string.tab_explore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    TopSectionDest(Routes.SOCIAL_PROFILE, R.string.tab_social_profile, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, "nav_profile")
)

@Composable
fun WatsChatRootApp() {
    val context = LocalContext.current
    val themePreferences = remember(context) { ThemePreferences(context) }
    val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val localSession by themePreferences.localSessionProfile.collectAsStateWithLifecycle(initialValue = null)
    val savedAccounts by themePreferences.registeredAccountProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    WatsChatTheme(darkTheme = darkTheme) {
        val firebaseAuth = remember(context) { safeFirebaseAuth(context) }
        var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
        DisposableEffect(firebaseAuth) {
            if (firebaseAuth != null) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                firebaseAuth.addAuthStateListener(listener)
                onDispose { firebaseAuth.removeAuthStateListener(listener) }
            } else {
                onDispose { }
            }
        }

        when {
            currentUser != null -> {
                val uid = currentUser!!.uid
                key("cloud_$uid") {
                    AuthenticatedWatsChatShell(
                        currentUserId = uid,
                        localSessionProfile = null,
                        themePreferences = themePreferences
                    )
                }
            }
            localSession != null -> {
                val session = localSession!!
                key("local_${session.uid}") {
                    AuthenticatedWatsChatShell(
                        currentUserId = session.uid,
                        localSessionProfile = session,
                        themePreferences = themePreferences
                    )
                }
            }
            else -> {
                AuthScreen(
                    initialMode = AuthMode.SIGN_IN,
                    savedAccounts = savedAccounts,
                    onAuthSuccess = {
                        currentUser = safeCurrentUser(context)
                    },
                    onSignInWithCredentials = { identifier, password ->
                        themePreferences.signInWithAccount(identifier, password)
                    },
                    onRegisterAccount = { profile, password ->
                        themePreferences.registerAccount(profile, password)
                    },
                    onInstantRegister = { profile ->
                        scope.launch {
                            themePreferences.saveLocalSession(profile)
                        }
                    },
                    onSavePendingRegistration = { name, phone, photo ->
                        themePreferences.savePendingRegistration(name, phone, photo)
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWatsChatShell(
    currentUserId: String,
    localSessionProfile: UserProfile?,
    themePreferences: ThemePreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val dataSource: ChatDataSource = remember(currentUserId, localSessionProfile == null) {
        if (localSessionProfile == null) {
            val db = runCatching {
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            }.getOrNull()
            if (db != null) {
                val publicRelayStore = LocalChatDataSource(
                    context = context,
                    themePreferences = themePreferences,
                    initialProfile = UserProfile(
                        id = currentUserId,
                        uid = currentUserId,
                        displayName = "عضو أفق",
                        online = true
                    ),
                    persistSessionToPrefs = false,
                    prefsNameOverride = "watschat_public_shared_v1"
                )
                UnifiedChatDataSource(
                    primary = WatsChatRepository(db = db, themePreferences = themePreferences),
                    publicStore = publicRelayStore
                )
            } else {
                LocalChatDataSource(
                    context = context,
                    themePreferences = themePreferences,
                    initialProfile = UserProfile(
                        id = currentUserId,
                        uid = currentUserId,
                        displayName = "عضو أفق",
                        online = true
                    )
                )
            }
        } else {
            LocalChatDataSource(
                context = context,
                themePreferences = themePreferences,
                initialProfile = localSessionProfile
            )
        }
    }

    val webSocketClient = remember(currentUserId) { WebSocketChatClient() }
    DisposableEffect(webSocketClient) {
        onDispose { webSocketClient.close() }
    }
    val webSocketStatus by webSocketClient.status.collectAsStateWithLifecycle()

    val mainViewModel: MainViewModel = viewModel(
        key = "${currentUserId}_${localSessionProfile == null}",
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    repository = dataSource,
                    themePreferences = themePreferences,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userProfileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val contactsState by mainViewModel.contacts.collectAsStateWithLifecycle()
    val chatsState by mainViewModel.chats.collectAsStateWithLifecycle()
    val statusesState by mainViewModel.statuses.collectAsStateWithLifecycle()
    val callsState by mainViewModel.calls.collectAsStateWithLifecycle()
    val socialPostsState by mainViewModel.socialPosts.collectAsStateWithLifecycle()
    val socialStoriesState by mainViewModel.socialStories.collectAsStateWithLifecycle()
    val socialGroupsState by mainViewModel.socialGroups.collectAsStateWithLifecycle()
    val socialFollowsState by mainViewModel.socialFollows.collectAsStateWithLifecycle()
    val activeCall by mainViewModel.activeCall.collectAsStateWithLifecycle()
    val incomingCall by mainViewModel.incomingCall.collectAsStateWithLifecycle()
    val isActionBusy by mainViewModel.isActionBusy.collectAsStateWithLifecycle()
    val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
    val chatWallpaper by mainViewModel.chatWallpaper.collectAsStateWithLifecycle()
    val chatWallpaperPhotos by mainViewModel.chatWallpaperPhotos.collectAsStateWithLifecycle()
    val readReceiptsEnabled by mainViewModel.readReceiptsEnabled.collectAsStateWithLifecycle()
    val enterToSend by mainViewModel.enterToSend.collectAsStateWithLifecycle()
    val lastSeenVisible by mainViewModel.lastSeenVisible.collectAsStateWithLifecycle()
    val hidePreviewWhenLocked by mainViewModel.hidePreviewWhenLocked.collectAsStateWithLifecycle()
    val appLockPin by mainViewModel.appLockPin.collectAsStateWithLifecycle()
    val customStickers by mainViewModel.customStickers.collectAsStateWithLifecycle()
    val webSocketUrl by mainViewModel.webSocketUrl.collectAsStateWithLifecycle()
    val webSocketEnabled by mainViewModel.webSocketEnabled.collectAsStateWithLifecycle()
    val turnServerConfig by mainViewModel.turnServerConfig.collectAsStateWithLifecycle()
    val smartDndMode by mainViewModel.smartDndMode.collectAsStateWithLifecycle()
    val smartDndAutoReply by mainViewModel.smartDndAutoReply.collectAsStateWithLifecycle()
    val vaultPasscode by mainViewModel.vaultPasscode.collectAsStateWithLifecycle()
    val moodAura by mainViewModel.moodAura.collectAsStateWithLifecycle()
    val moodNote by mainViewModel.moodNote.collectAsStateWithLifecycle()
    val timeCapsules by mainViewModel.timeCapsules.collectAsStateWithLifecycle()
    val chatDrafts by mainViewModel.chatDrafts.collectAsStateWithLifecycle()
    val viewedOnceMessageIds by mainViewModel.viewedOnceMessageIds.collectAsStateWithLifecycle()
    val quickNotes by mainViewModel.quickNotes.collectAsStateWithLifecycle()
    val unifiedPrivacyConfig by mainViewModel.unifiedPrivacyConfig.collectAsStateWithLifecycle()
    val profileExtendedInfo by mainViewModel.profileExtendedInfo.collectAsStateWithLifecycle()
    val connectedDevices by mainViewModel.connectedDevices.collectAsStateWithLifecycle()
    val socialEvents by mainViewModel.socialEvents.collectAsStateWithLifecycle()
    val marketplaceItems by mainViewModel.marketplaceItems.collectAsStateWithLifecycle()

    var pinUnlocked by remember(currentUserId) { mutableStateOf(false) }

    if (!appLockPin.isNullOrBlank() && !pinUnlocked) {
        AppLockPinGateScreen(
            expectedPin = appLockPin!!,
            hidePreviewWhenLocked = hidePreviewWhenLocked,
            onUnlocked = { pinUnlocked = true }
        )
        return
    }

    val profile = (userProfileState as? UiState.Success)?.data
    val effectiveWsUrl = if (webSocketUrl.isNotBlank()) {
        webSocketUrl
    } else {
        WebSocketChatClient.BUILTIN_FREE_WS_URL
    }
    val effectiveWsEnabled = if (webSocketUrl.isNotBlank()) {
        webSocketEnabled
    } else {
        true
    }
    val activeUserHandle = profile?.handle ?: localSessionProfile?.handle.orEmpty()
    val activeUserName = profile?.displayName ?: localSessionProfile?.displayName ?: "أنا"
    val activeUserAbout = profile?.about ?: localSessionProfile?.about.orEmpty()

    LaunchedEffect(effectiveWsEnabled, effectiveWsUrl, currentUserId, activeUserName, activeUserHandle, activeUserAbout) {
        if (effectiveWsEnabled && effectiveWsUrl.isNotBlank()) {
            webSocketClient.connect(
                rawUrl = effectiveWsUrl,
                userId = currentUserId,
                displayName = activeUserName,
                userHandle = activeUserHandle,
                about = activeUserAbout
            )
        } else {
            webSocketClient.disconnect()
        }
    }

    LaunchedEffect(dataSource, webSocketClient, themePreferences) {
        val relayStore = (dataSource as? LocalChatDataSource)
            ?: (dataSource as? UnifiedChatDataSource)?.publicStore
        launch {
            webSocketClient.incomingFeedEvents.collect { evt ->
                when (evt.eventType) {
                    "social_event" -> {
                        val parts = evt.description.split("||")
                        themePreferences.upsertRemoteSocialEvent(
                            SocialEventItem(
                                id = evt.targetId.ifBlank { evt.id },
                                title = evt.title,
                                dateLabel = parts.getOrNull(0).orEmpty().ifBlank { "قريباً" },
                                location = parts.getOrNull(1).orEmpty().ifBlank { "عبر الإنترنت" },
                                organizerName = evt.senderName.ifBlank { "عضو أفق" },
                                rsvpStatus = "none",
                                attendeeCount = 1
                            )
                        )
                    }
                    "social_market" -> {
                        val parts = evt.description.split("||")
                        themePreferences.upsertRemoteMarketplaceItem(
                            MarketplaceItem(
                                id = evt.targetId.ifBlank { evt.id },
                                title = evt.title,
                                priceLabel = parts.getOrNull(0).orEmpty().ifBlank { "تواصل للسعر" },
                                city = parts.getOrNull(1).orEmpty().ifBlank { "المدينة" },
                                sellerName = evt.senderName.ifBlank { "بائع" },
                                category = evt.categoryTag.ifBlank { "عام" }
                            )
                        )
                    }
                    else -> relayStore?.recordIncomingWebSocketFeedEvent(evt)
                }
            }
        }
        if (relayStore != null) {
            launch {
                webSocketClient.incomingMessages.collect { incoming ->
                    relayStore.recordIncomingWebSocketMessage(incoming)
                }
            }
            launch {
                webSocketClient.incomingMessageMutations.collect { mut ->
                    relayStore.recordIncomingWebSocketMutation(mut)
                }
            }
            launch {
                webSocketClient.incomingPresence.collect { presence ->
                    relayStore.recordIncomingWebSocketPresence(presence)
                }
            }
            launch {
                relayStore.outgoingFeedEvents.collect { evt ->
                    webSocketClient.sendFeedEvent(evt)
                }
            }
            launch {
                webSocketClient.incomingCallRings.collect { ring ->
                    relayStore.recordIncomingWebSocketCallRing(ring)
                }
            }
            launch {
                webSocketClient.incomingCallStates.collect { evt ->
                    relayStore.recordIncomingWebSocketCallState(evt)
                }
            }
            launch {
                webSocketClient.incomingCallSignals.collect { evt ->
                    relayStore.recordIncomingWebSocketCallSignal(evt.callId, evt.signal)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        mainViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.CHATS_HUB
    val topRouteSet = remember { TopSections.map { it.route }.toSet() }
    val isTopLevelRoute = currentRoute in topRouteSet

    var chatHubSubTab by rememberSaveable { mutableIntStateOf(0) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var newChatInitialMode by remember { mutableStateOf(NewChatMode.MAIN) }
    var showStatusComposer by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var showNewCallPicker by remember { mutableStateOf(false) }
    var showSettingsStickerMaker by remember { mutableStateOf(false) }
    var showSmartDndDialog by remember { mutableStateOf(false) }
    var showMiniAppsGlobal by remember { mutableStateOf(false) }
    val watsColors = LocalWatsChatColors.current

    val contactsList = (contactsState as? UiState.Success)?.data.orEmpty()
    val chatsList = (chatsState as? UiState.Success)?.data.orEmpty()
    val channelsList = remember(chatsList) { chatsList.filter { it.chatType == "channel" } }
    val totalUnreadChats = remember(chatsList, currentUserId) {
        chatsList.count {
            currentUserId !in it.archivedBy && it.unreadCountFor(currentUserId) > 0
        }
    }

    fun resolvePeerHandleForCall(peerUid: String): String =
        contactsList.firstOrNull { it.contactUid == peerUid }?.handle?.takeIf { it.isNotBlank() }
            ?: peerUid.takeIf { it.startsWith("ws_peer_") }?.removePrefix("ws_peer_")
            ?: ""

    fun startCallWithRelay(
        callerProfile: UserProfile,
        receiverUid: String,
        receiverName: String,
        callType: String
    ) {
        mainViewModel.startCall(callerProfile, receiverUid, receiverName, callType) { startedCall ->
            if ((!mainViewModel.isCloudBacked || receiverUid.startsWith("ws_peer_")) && receiverUid != currentUserId) {
                val peerHandle = resolvePeerHandleForCall(receiverUid)
                if (peerHandle.isNotBlank()) {
                    webSocketClient.sendCallRing(
                        callId = startedCall.id,
                        callerId = currentUserId,
                        callerHandle = activeUserHandle,
                        callerName = activeUserName,
                        callType = startedCall.callType,
                        targetHandle = peerHandle
                    )
                }
            }
        }
    }

    fun navigateTopSection(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.CHATS_HUB) { inclusive = false }
            launchSingleTop = true
        }
    }

    val dockItems = remember(totalUnreadChats) {
        TopSections.map { dest ->
            LiquidDockItem(
                id = dest.route,
                label = when (dest.route) {
                    Routes.CHATS_HUB -> "الدردشات"
                    Routes.COMMUNITY -> "المجتمع"
                    Routes.MEDIA -> "الوسائط"
                    Routes.REELS -> "الريلز"
                    Routes.EXPLORE -> "استكشاف"
                    else -> "حسابي"
                },
                selectedIcon = dest.selectedIcon,
                unselectedIcon = dest.unselectedIcon,
                testTag = dest.testTag,
                badgeCount = if (dest.route == Routes.CHATS_HUB) totalUnreadChats else 0
            )
        }
    }

    fun sectionOrder(route: String?): Int = when (route) {
        Routes.CHATS_HUB -> 0
        Routes.COMMUNITY -> 1
        Routes.MEDIA -> 2
        Routes.REELS -> 3
        Routes.EXPLORE -> 4
        Routes.SOCIAL_PROFILE -> 5
        Routes.SETTINGS -> 6
        else -> 7
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val isDarkActive = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isTopLevelRoute,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .testTag("telegram_drawer_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Telegram-style Drawer Hero Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            )
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                UserAvatar(
                                    name = profile?.displayName ?: localSessionProfile?.displayName ?: "عضو أفق",
                                    photoUrl = profile?.photoUrl ?: localSessionProfile?.photoUrl,
                                    photoBase64 = profile?.photoBase64 ?: localSessionProfile?.photoBase64,
                                    size = 64.dp
                                )
                                IconButton(
                                    onClick = {
                                        val nextMode = if (isDarkActive) ThemeMode.LIGHT else ThemeMode.DARK
                                        mainViewModel.setThemeMode(nextMode)
                                    },
                                    modifier = Modifier.testTag("drawer_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isDarkActive) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                        contentDescription = "تبديل المظهر الفاتح والداكن",
                                        tint = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = profile?.displayName?.ifBlank { "عضو أفق" } ?: localSessionProfile?.displayName ?: "عضو أفق",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            val subtitle = profile?.phoneNumber?.takeIf { it.isNotBlank() }
                                ?: profile?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ?: localSessionProfile?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ?: "حساب أفق الفوري"
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    NavigationDrawerItem(
                        label = { Text("مجموعة جديدة") },
                        icon = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            newChatInitialMode = NewChatMode.GROUP
                            showNewChatSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("قناة بث جديدة") },
                        icon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            newChatInitialMode = NewChatMode.CHANNEL
                            showNewChatSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("محادثة سرية مشفّرة") },
                        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            newChatInitialMode = NewChatMode.SECRET
                            showNewChatSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavigationDrawerItem(
                        label = { Text("جهات الاتصال") },
                        icon = { Icon(Icons.Filled.Contacts, contentDescription = null) },
                        selected = currentRoute == Routes.CHATS_HUB && chatHubSubTab == 1,
                        onClick = {
                            scope.launch { drawerState.close() }
                            chatHubSubTab = 1
                            navigateTopSection(Routes.CHATS_HUB)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("المكالمات") },
                        icon = { Icon(Icons.Filled.Call, contentDescription = null) },
                        selected = currentRoute == Routes.CHATS_HUB && chatHubSubTab == 3,
                        onClick = {
                            scope.launch { drawerState.close() }
                            chatHubSubTab = 3
                            navigateTopSection(Routes.CHATS_HUB)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("الرسائل المحفوظة") },
                        icon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            val p = profile ?: localSessionProfile ?: return@NavigationDrawerItem
                            mainViewModel.openSelfChat(p) { chatId ->
                                navController.navigate(Routes.chatDetail(chatId))
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavigationDrawerItem(
                        label = { Text("الروبوتات والتطبيقات المصغرة") },
                        icon = { Icon(Icons.Filled.SmartToy, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showMiniAppsGlobal = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("المجتمع والمنشورات") },
                        icon = { Icon(Icons.Filled.Public, contentDescription = null) },
                        selected = currentRoute == Routes.COMMUNITY,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navigateTopSection(Routes.COMMUNITY)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("الريلز والوسائط") },
                        icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                        selected = currentRoute == Routes.REELS,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navigateTopSection(Routes.REELS)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("الإعدادات والخصوصية") },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navController.navigate(Routes.SETTINGS)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_settings_item")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    ) {
    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (isTopLevelRoute && !useNavigationRail) {
                        LiquidGlassFloatingDock(
                            items = dockItems,
                            selectedId = currentRoute,
                            onSelect = ::navigateTopSection
                        )
                    }
                },
                floatingActionButton = {
                    if (currentRoute == Routes.CHATS_HUB) {
                        AnimatedContent(
                            targetState = chatHubSubTab,
                            transitionSpec = {
                                (scaleIn(tween(240), initialScale = 0.78f) + fadeIn(tween(200))) togetherWith
                                    (scaleOut(tween(180), targetScale = 0.78f) + fadeOut(tween(150)))
                            },
                            label = "chatHubFabAnim"
                        ) { activeTab ->
                            when (activeTab) {
                                0 -> FloatingActionButton(
                                    onClick = {
                                        newChatInitialMode = NewChatMode.MAIN
                                        showNewChatSheet = true
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("new_chat_fab")
                                ) {
                                    Icon(Icons.Filled.AddComment, contentDescription = stringResource(R.string.new_chat))
                                }
                                1 -> FloatingActionButton(
                                    onClick = { showAddContactDialog = true },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("contacts_add_fab")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = stringResource(R.string.add_by_handle))
                                }
                                2 -> FloatingActionButton(
                                    onClick = { showStatusComposer = true },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("new_status_fab")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "لحظة جديدة")
                                }
                                else -> FloatingActionButton(
                                    onClick = { showNewCallPicker = true },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("new_call_fab")
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = "مكالمة جديدة")
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevelRoute && useNavigationRail) {
                        LiquidGlassNavRail(
                            items = dockItems,
                            selectedId = currentRoute,
                            onSelect = ::navigateTopSection,
                            extraBottomAction = {
                                NavigationRailItem(
                                    selected = currentRoute == Routes.SETTINGS,
                                    onClick = { navigateTopSection(Routes.SETTINGS) },
                                    icon = { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.tab_settings)) },
                                    label = { Text(stringResource(R.string.tab_settings), fontSize = 10.sp) }
                                )
                            }
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.CHATS_HUB,
                        modifier = Modifier.weight(1f),
                        enterTransition = {
                            if (targetState.destination.route == Routes.CHAT_DETAIL) {
                                slideInHorizontally(
                                    animationSpec = tween(360, easing = FastOutSlowInEasing),
                                    initialOffsetX = { (it * 0.48f).toInt() }
                                ) + scaleIn(
                                    animationSpec = tween(360, easing = FastOutSlowInEasing),
                                    initialScale = 0.90f
                                ) + fadeIn(tween(260))
                            } else {
                                val forward = sectionOrder(targetState.destination.route) >= sectionOrder(initialState.destination.route)
                                slideInHorizontally(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                                    initialOffsetX = { full -> if (forward) (full * 0.22f).toInt() else -(full * 0.22f).toInt() }
                                ) + scaleIn(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                                    initialScale = 0.96f
                                ) + fadeIn(tween(240))
                            }
                        },
                        exitTransition = {
                            if (targetState.destination.route == Routes.CHAT_DETAIL) {
                                scaleOut(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                                    targetScale = 0.93f
                                ) + slideOutHorizontally(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                                    targetOffsetX = { -(it * 0.14f).toInt() }
                                ) + fadeOut(tween(220))
                            } else {
                                val forward = sectionOrder(targetState.destination.route) >= sectionOrder(initialState.destination.route)
                                slideOutHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    targetOffsetX = { full -> if (forward) -(full * 0.16f).toInt() else (full * 0.16f).toInt() }
                                ) + fadeOut(tween(200))
                            }
                        },
                        popEnterTransition = {
                            if (initialState.destination.route == Routes.CHAT_DETAIL) {
                                scaleIn(
                                    animationSpec = tween(340, easing = FastOutSlowInEasing),
                                    initialScale = 0.93f
                                ) + slideInHorizontally(
                                    animationSpec = tween(340, easing = FastOutSlowInEasing),
                                    initialOffsetX = { -(it * 0.14f).toInt() }
                                ) + fadeIn(tween(240))
                            } else {
                                slideInHorizontally(
                                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                                    initialOffsetX = { -(it * 0.20f).toInt() }
                                ) + fadeIn(tween(220))
                            }
                        },
                        popExitTransition = {
                            if (initialState.destination.route == Routes.CHAT_DETAIL) {
                                slideOutHorizontally(
                                    animationSpec = tween(340, easing = FastOutSlowInEasing),
                                    targetOffsetX = { (it * 0.45f).toInt() }
                                ) + scaleOut(
                                    animationSpec = tween(340, easing = FastOutSlowInEasing),
                                    targetScale = 0.90f
                                ) + fadeOut(tween(220))
                            } else {
                                slideOutHorizontally(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    targetOffsetX = { (it * 0.22f).toInt() }
                                ) + fadeOut(tween(200))
                            }
                        }
                    ) {
                        // SECTION 1: UNIFIED CHAT HUB (Chats + Contacts + Updates/Channels + Calls)
                        composable(Routes.CHATS_HUB) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(26.dp),
                                    elevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LiquidGlassSubMenuPill(
                                            label = "المحادثات",
                                            icon = Icons.AutoMirrored.Filled.Chat,
                                            selected = chatHubSubTab == 0,
                                            badgeCount = totalUnreadChats,
                                            onClick = { chatHubSubTab = 0 },
                                            testTag = "chat_subtab_chats"
                                        )
                                        LiquidGlassSubMenuPill(
                                            label = "جهات الاتصال",
                                            icon = Icons.Filled.Contacts,
                                            selected = chatHubSubTab == 1,
                                            onClick = { chatHubSubTab = 1 },
                                            testTag = "chat_subtab_contacts"
                                        )
                                        LiquidGlassSubMenuPill(
                                            label = "اللحظات والقنوات",
                                            icon = Icons.Filled.AutoAwesome,
                                            selected = chatHubSubTab == 2,
                                            onClick = { chatHubSubTab = 2 },
                                            testTag = "chat_subtab_updates"
                                        )
                                        LiquidGlassSubMenuPill(
                                            label = "المكالمات",
                                            icon = Icons.Filled.Call,
                                            selected = chatHubSubTab == 3,
                                            onClick = { chatHubSubTab = 3 },
                                            testTag = "chat_subtab_calls"
                                        )
                                    }
                                }

                                AnimatedContent(
                                    targetState = chatHubSubTab,
                                    transitionSpec = {
                                        val forward = targetState > initialState
                                        (slideInHorizontally(
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            initialOffsetX = { if (forward) (it * 0.25f).toInt() else -(it * 0.25f).toInt() }
                                        ) + scaleIn(
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            initialScale = 0.96f
                                        ) + fadeIn(tween(240))) togetherWith
                                            (slideOutHorizontally(
                                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                                                targetOffsetX = { if (forward) -(it * 0.18f).toInt() else (it * 0.18f).toInt() }
                                            ) + fadeOut(tween(180)))
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = "chatHubSubTabAnim"
                                ) { activeSubTab ->
                                    when (activeSubTab) {
                                    0 -> ChatsListScreen(
                                        currentUserId = currentUserId,
                                        userProfileState = userProfileState,
                                        chatsState = chatsState,
                                        smartDndMode = smartDndMode,
                                        chatDrafts = chatDrafts,
                                        quickNotes = quickNotes,
                                        onAddQuickNote = { noteTxt, musicTag, audience ->
                                            mainViewModel.addQuickNote(
                                                authorName = profile?.displayName?.ifBlank { "أنت" } ?: "أنت",
                                                noteText = noteTxt,
                                                musicTag = musicTag,
                                                audience = audience
                                            )
                                        },
                                        onDeleteQuickNote = mainViewModel::deleteQuickNote,
                                        onOpenMiniApps = { showMiniAppsGlobal = true },
                                        onOpenSmartDnd = { showSmartDndDialog = true },
                                        onOpenChat = { chatId ->
                                            navController.navigate(Routes.chatDetail(chatId))
                                        },
                                        onOpenSelfChat = {
                                            val p = profile ?: return@ChatsListScreen
                                            mainViewModel.openSelfChat(p) { chatId ->
                                                navController.navigate(Routes.chatDetail(chatId))
                                            }
                                        },
                                        onOpenNewChatSheet = {
                                            newChatInitialMode = NewChatMode.MAIN
                                            showNewChatSheet = true
                                        },
                                        onOpenNewGroupSheet = {
                                            newChatInitialMode = NewChatMode.GROUP
                                            showNewChatSheet = true
                                        },
                                        onOpenNewChannelSheet = {
                                            newChatInitialMode = NewChatMode.CHANNEL
                                            showNewChatSheet = true
                                        },
                                        onOpenNewSecretChatSheet = {
                                            newChatInitialMode = NewChatMode.SECRET
                                            showNewChatSheet = true
                                        },
                                        onOpenSettings = {
                                            navController.navigate(Routes.SETTINGS)
                                        },
                                        onTogglePin = mainViewModel::toggleChatPin,
                                        onToggleMute = mainViewModel::toggleChatMute,
                                        onToggleArchive = mainViewModel::toggleChatArchive,
                                        onOpenDrawer = {
                                            scope.launch { drawerState.open() }
                                        },
                                        isCloudBacked = mainViewModel.isCloudBacked,
                                        webSocketStatus = webSocketStatus,
                                        onRetry = mainViewModel::retryInitialization
                                    )

                                    1 -> ContactsScreen(
                                        currentUserId = currentUserId,
                                        userProfile = profile,
                                        contactsState = contactsState,
                                        statusesState = statusesState,
                                        isBusy = isActionBusy,
                                        showAddDialogExternal = showAddContactDialog,
                                        onDismissAddDialogExternal = { showAddContactDialog = false },
                                        onOpenAddDialog = { showAddContactDialog = true },
                                        onAddContactByHandle = { handle, onAdded ->
                                            mainViewModel.addContactByHandle(handle) {
                                                onAdded()
                                            }
                                        },
                                        onStartChat = { p, contact ->
                                            mainViewModel.openDirectChat(p, contact) { chatId ->
                                                navController.navigate(Routes.chatDetail(chatId))
                                            }
                                        },
                                        onOpenSelfChat = { p ->
                                            mainViewModel.openSelfChat(p) { chatId ->
                                                navController.navigate(Routes.chatDetail(chatId))
                                            }
                                        },
                                        onStartCall = { receiverUid, receiverName, callType ->
                                            val p = profile ?: return@ContactsScreen
                                            startCallWithRelay(p, receiverUid, receiverName, callType)
                                        },
                                        onToggleBlock = mainViewModel::toggleBlockContact,
                                        onDeleteContact = mainViewModel::deleteContact,
                                        onRetryInit = mainViewModel::retryInitialization
                                    )

                                    2 -> UpdatesScreen(
                                        currentUserId = currentUserId,
                                        userProfile = profile,
                                        contacts = contactsList,
                                        statusesState = statusesState,
                                        channels = channelsList,
                                        isBusy = isActionBusy,
                                        showComposerExternal = showStatusComposer,
                                        onDismissComposerExternal = { showStatusComposer = false },
                                        onOpenComposer = { showStatusComposer = true },
                                        onPostStatus = mainViewModel::postStatus,
                                        onPostRichStatus = mainViewModel::postRichStatus,
                                        onReplyToStatus = { myProf, st, txt ->
                                            mainViewModel.replyToStatus(myProf, st, txt) { chatId ->
                                                navController.navigate(Routes.chatDetail(chatId))
                                            }
                                        },
                                        onOpenChannel = { channelId ->
                                            navController.navigate(Routes.chatDetail(channelId))
                                        },
                                        onOpenCreateChannel = {
                                            newChatInitialMode = NewChatMode.CHANNEL
                                            showNewChatSheet = true
                                        },
                                        onMarkSeen = mainViewModel::markStatusSeen,
                                        onDeleteStatus = mainViewModel::deleteStatus
                                    )

                                    else -> CallsScreen(
                                        currentUserId = currentUserId,
                                        callsState = callsState,
                                        contacts = contactsList,
                                        showNewCallPickerExternal = showNewCallPicker,
                                        onDismissNewCallPickerExternal = { showNewCallPicker = false },
                                        onCopiedCallLink = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("تم نسخ رابط المكالمة للمشاركة")
                                            }
                                        },
                                        onRedial = { receiverUid, receiverName, callType ->
                                            val p = profile ?: return@CallsScreen
                                            startCallWithRelay(p, receiverUid, receiverName, callType)
                                        },
                                        onDeleteCall = mainViewModel::deleteCall
                                    )
                                    }
                                }
                            }
                        }

                    // SECTION 2: COMMUNITY FEED, GROUPS, STORIES, FRIENDS & FOLLOWERS
                    composable(Routes.COMMUNITY) {
                        SocialCommunityScreen(
                            currentUserId = currentUserId,
                            userProfile = profile,
                            postsState = socialPostsState,
                            storiesState = socialStoriesState,
                            groupsState = socialGroupsState,
                            followsState = socialFollowsState,
                            contacts = contactsList,
                            availableChats = chatsList,
                            observeComments = mainViewModel::observePostComments,
                            onCreatePost = { caption, images, videoUri, group, category ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.createSocialPost(
                                    author = p,
                                    sectionType = "community",
                                    caption = caption,
                                    mediaImagesBase64 = images,
                                    videoUri = videoUri,
                                    groupId = group?.id,
                                    groupName = group?.name,
                                    categoryTag = category
                                )
                            },
                            onToggleReaction = mainViewModel::togglePostReaction,
                            onToggleSave = mainViewModel::toggleSavePost,
                            onAddComment = { post, txt ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.addSocialComment(post, p, txt)
                            },
                            onShareToSection = { post, targetSection ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.crossPostToSection(post, targetSection, p)
                            },
                            onShareToChat = { post, chat ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.sharePostToChat(post, chat, p.displayName.ifBlank { "أنا" })
                            },
                            onDeletePost = mainViewModel::deleteSocialPost,
                            onCreateStory = { mediaType, text, bgHex, img, vid ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.createSocialStory(p, mediaType, text, bgHex, img, vid)
                            },
                            onMarkStorySeen = mainViewModel::markSocialStorySeen,
                            onDeleteStory = mainViewModel::deleteSocialStory,
                            onCreateGroup = { name, desc, cat ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.createSocialGroup(p, name, desc, cat)
                            },
                            onToggleJoinGroup = mainViewModel::toggleJoinSocialGroup,
                            onToggleFollow = { targetUid, targetName, targetHandle ->
                                val p = profile ?: return@SocialCommunityScreen
                                mainViewModel.toggleFollowUser(p, targetUid, targetName, targetHandle)
                            },
                            moodAura = moodAura,
                            moodNote = moodNote,
                            onSaveMoodAura = mainViewModel::setMoodAura,
                            blockedKeywords = unifiedPrivacyConfig.blockedKeywords,
                            socialEvents = socialEvents,
                            marketplaceItems = marketplaceItems,
                            onAddEvent = { title, date, location ->
                                val orgName = profile?.displayName?.ifBlank { "عضو أفق" } ?: "عضو أفق"
                                mainViewModel.addSocialEvent(
                                    title = title,
                                    dateLabel = date,
                                    location = location,
                                    organizerName = orgName,
                                    onCreated = { created ->
                                        webSocketClient.sendFeedEvent(
                                            WebSocketFeedEvent(
                                                id = "fe_${created.id}",
                                                eventType = "social_event",
                                                senderId = currentUserId,
                                                senderName = orgName,
                                                senderHandle = activeUserHandle,
                                                targetId = created.id,
                                                title = created.title,
                                                description = "${created.dateLabel}||${created.location}"
                                            )
                                        )
                                    }
                                )
                            },
                            onToggleEventRsvp = mainViewModel::toggleEventRsvp,
                            onAddMarketplaceItem = { title, price, city, category ->
                                val seller = profile?.displayName?.ifBlank { "عضو أفق" } ?: "عضو أفق"
                                mainViewModel.addMarketplaceItem(
                                    title = title,
                                    priceLabel = price,
                                    city = city,
                                    sellerName = seller,
                                    category = category,
                                    onCreated = { created ->
                                        webSocketClient.sendFeedEvent(
                                            WebSocketFeedEvent(
                                                id = "fe_${created.id}",
                                                eventType = "social_market",
                                                senderId = currentUserId,
                                                senderName = seller,
                                                senderHandle = activeUserHandle,
                                                targetId = created.id,
                                                title = created.title,
                                                description = "${created.priceLabel}||${created.city}",
                                                categoryTag = created.category
                                            )
                                        )
                                    }
                                )
                            },
                            onToggleMarketplaceSaved = mainViewModel::toggleMarketplaceSaved
                        )
                    }

                    // SECTION 3: MEDIA GALLERY (PHOTOS, CAROUSEL ALBUMS, VIDEO POSTS, STORIES)
                    composable(Routes.MEDIA) {
                        MediaGalleryScreen(
                            currentUserId = currentUserId,
                            userProfile = profile,
                            postsState = socialPostsState,
                            storiesState = socialStoriesState,
                            availableChats = chatsList,
                            observeComments = mainViewModel::observePostComments,
                            onCreateMediaPost = { caption, images, videoUri, category ->
                                val p = profile ?: return@MediaGalleryScreen
                                mainViewModel.createSocialPost(
                                    author = p,
                                    sectionType = "media",
                                    caption = caption,
                                    mediaImagesBase64 = images,
                                    videoUri = videoUri,
                                    categoryTag = category
                                )
                            },
                            onToggleReaction = mainViewModel::togglePostReaction,
                            onToggleSave = mainViewModel::toggleSavePost,
                            onAddComment = { post, txt ->
                                val p = profile ?: return@MediaGalleryScreen
                                mainViewModel.addSocialComment(post, p, txt)
                            },
                            onShareToSection = { post, targetSection ->
                                val p = profile ?: return@MediaGalleryScreen
                                mainViewModel.crossPostToSection(post, targetSection, p)
                            },
                            onShareToChat = { post, chat ->
                                val p = profile ?: return@MediaGalleryScreen
                                mainViewModel.sharePostToChat(post, chat, p.displayName.ifBlank { "أنا" })
                            },
                            onDeletePost = mainViewModel::deleteSocialPost,
                            onCreateStory = { mediaType, text, bgHex, img, vid ->
                                val p = profile ?: return@MediaGalleryScreen
                                mainViewModel.createSocialStory(p, mediaType, text, bgHex, img, vid)
                            },
                            onMarkStorySeen = mainViewModel::markSocialStorySeen,
                            onDeleteStory = mainViewModel::deleteSocialStory
                        )
                    }

                    // SECTION 4: VERTICAL SHORT VIDEOS / REELS
                    composable(Routes.REELS) {
                        ReelsScreen(
                            currentUserId = currentUserId,
                            userProfile = profile,
                            postsState = socialPostsState,
                            availableChats = chatsList,
                            observeComments = mainViewModel::observePostComments,
                            onCreateReel = { caption, videoUri, audioTitle, category ->
                                val p = profile ?: return@ReelsScreen
                                mainViewModel.createSocialPost(
                                    author = p,
                                    sectionType = "reel",
                                    caption = caption,
                                    videoUri = videoUri,
                                    reelAudioTitle = audioTitle,
                                    categoryTag = category
                                )
                            },
                            onToggleReaction = mainViewModel::togglePostReaction,
                            onToggleSave = mainViewModel::toggleSavePost,
                            onAddComment = { post, txt ->
                                val p = profile ?: return@ReelsScreen
                                mainViewModel.addSocialComment(post, p, txt)
                            },
                            onShareToSection = { post, targetSection ->
                                val p = profile ?: return@ReelsScreen
                                mainViewModel.crossPostToSection(post, targetSection, p)
                            },
                            onShareAsStory = { post ->
                                val p = profile ?: return@ReelsScreen
                                mainViewModel.createSocialStory(
                                    author = p,
                                    mediaType = if (!post.videoUri.isNullOrBlank()) "video" else "text",
                                    text = post.caption.ifBlank { "ريل من ${post.authorName}" },
                                    videoUri = post.videoUri
                                )
                            },
                            onShareToChat = { post, chat ->
                                val p = profile ?: return@ReelsScreen
                                mainViewModel.sharePostToChat(post, chat, p.displayName.ifBlank { "أنا" })
                            },
                            onDeleteReel = mainViewModel::deleteSocialPost
                        )
                    }

                    // SECTION 5: UNIFIED EXPLORE & SEARCH
                    composable(Routes.EXPLORE) {
                        ExploreScreen(
                            currentUserId = currentUserId,
                            userProfile = profile,
                            postsState = socialPostsState,
                            groupsState = socialGroupsState,
                            followsState = socialFollowsState,
                            availableChats = chatsList,
                            observeComments = mainViewModel::observePostComments,
                            onToggleReaction = mainViewModel::togglePostReaction,
                            onToggleSave = mainViewModel::toggleSavePost,
                            onAddComment = { post, txt ->
                                val p = profile ?: return@ExploreScreen
                                mainViewModel.addSocialComment(post, p, txt)
                            },
                            onShareToSection = { post, targetSection ->
                                val p = profile ?: return@ExploreScreen
                                mainViewModel.crossPostToSection(post, targetSection, p)
                            },
                            onShareAsStory = { post ->
                                val p = profile ?: return@ExploreScreen
                                mainViewModel.createSocialStory(
                                    author = p,
                                    mediaType = if (!post.videoUri.isNullOrBlank()) "video" else if (post.mediaImagesBase64.isNotEmpty()) "image" else "text",
                                    text = post.caption.ifBlank { "مشاركة من ${post.authorName}" },
                                    imageBase64 = post.mediaImagesBase64.firstOrNull(),
                                    videoUri = post.videoUri
                                )
                            },
                            onShareToChat = { post, chat ->
                                val p = profile ?: return@ExploreScreen
                                mainViewModel.sharePostToChat(post, chat, p.displayName.ifBlank { "أنا" })
                            },
                            onDeletePost = mainViewModel::deleteSocialPost,
                            onToggleJoinGroup = mainViewModel::toggleJoinSocialGroup,
                            onToggleFollow = { targetUid, targetName, targetHandle ->
                                val p = profile ?: return@ExploreScreen
                                mainViewModel.toggleFollowUser(p, targetUid, targetName, targetHandle)
                            },
                            onOpenReels = { navigateTopSection(Routes.REELS) }
                        )
                    }

                    // SECTION 6: UNIFIED SOCIAL PROFILE
                    composable(Routes.SOCIAL_PROFILE) {
                        SocialProfileScreen(
                            currentUserId = currentUserId,
                            userProfile = profile,
                            postsState = socialPostsState,
                            groupsState = socialGroupsState,
                            followsState = socialFollowsState,
                            availableChats = chatsList,
                            observeComments = mainViewModel::observePostComments,
                            onCreatePost = { sec, caption, images, videoUri, audioTitle, group, category ->
                                val p = profile ?: return@SocialProfileScreen
                                mainViewModel.createSocialPost(
                                    author = p,
                                    sectionType = sec,
                                    caption = caption,
                                    mediaImagesBase64 = images,
                                    videoUri = videoUri,
                                    reelAudioTitle = audioTitle,
                                    groupId = group?.id,
                                    groupName = group?.name,
                                    categoryTag = category
                                )
                            },
                            onToggleReaction = mainViewModel::togglePostReaction,
                            onToggleSave = mainViewModel::toggleSavePost,
                            onAddComment = { post, txt ->
                                val p = profile ?: return@SocialProfileScreen
                                mainViewModel.addSocialComment(post, p, txt)
                            },
                            onShareToSection = { post, targetSection ->
                                val p = profile ?: return@SocialProfileScreen
                                mainViewModel.crossPostToSection(post, targetSection, p)
                            },
                            onShareAsStory = { post ->
                                val p = profile ?: return@SocialProfileScreen
                                mainViewModel.createSocialStory(
                                    author = p,
                                    mediaType = if (!post.videoUri.isNullOrBlank()) "video" else if (post.mediaImagesBase64.isNotEmpty()) "image" else "text",
                                    text = post.caption.ifBlank { "مشاركة من ${post.authorName}" },
                                    imageBase64 = post.mediaImagesBase64.firstOrNull(),
                                    videoUri = post.videoUri
                                )
                            },
                            onShareToChat = { post, chat ->
                                val p = profile ?: return@SocialProfileScreen
                                mainViewModel.sharePostToChat(post, chat, p.displayName.ifBlank { "أنا" })
                            },
                            onDeletePost = mainViewModel::deleteSocialPost,
                            onOpenSettings = {
                                navController.navigate(Routes.SETTINGS)
                            },
                            moodAura = moodAura,
                            moodNote = moodNote,
                            timeCapsules = timeCapsules,
                            onSaveMoodAura = mainViewModel::setMoodAura,
                            onCreateTimeCapsule = mainViewModel::createTimeCapsule,
                            onDeleteTimeCapsule = mainViewModel::deleteTimeCapsule,
                            onCopyHandle = { handle ->
                                scope.launch {
                                    snackbarHostState.showSnackbar("تم نسخ المعرّف @$handle")
                                }
                            },
                            storiesState = socialStoriesState,
                            extendedInfo = profileExtendedInfo,
                            onUpdateExtendedInfo = mainViewModel::updateProfileExtendedInfo
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsAndProfileScreen(
                            userProfile = profile,
                            themeMode = themeMode,
                            chatWallpaper = chatWallpaper,
                            readReceiptsEnabled = readReceiptsEnabled,
                            enterToSend = enterToSend,
                            lastSeenVisible = lastSeenVisible,
                            hidePreviewWhenLocked = hidePreviewWhenLocked,
                            hasAppLockPin = !appLockPin.isNullOrBlank(),
                            customStickersCount = customStickers.size,
                            webSocketUrl = effectiveWsUrl,
                            webSocketEnabled = effectiveWsEnabled,
                            webSocketStatus = webSocketStatus,
                            isCloudBacked = mainViewModel.isCloudBacked,
                            isBusy = isActionBusy,
                            onChangeThemeMode = mainViewModel::setThemeMode,
                            onChangeChatWallpaper = mainViewModel::setChatWallpaper,
                            hasGlobalWallpaperPhoto = !chatWallpaperPhotos["global"].isNullOrBlank(),
                            onPickGlobalWallpaperPhoto = { uri -> mainViewModel.setChatWallpaperPhoto(null, uri) },
                            onClearGlobalWallpaperPhoto = { mainViewModel.clearChatWallpaperPhoto(null) },
                            onToggleReadReceipts = mainViewModel::setReadReceipts,
                            onToggleEnterToSend = mainViewModel::setEnterToSend,
                            onToggleLastSeen = mainViewModel::setLastSeenVisible,
                            onToggleHidePreview = mainViewModel::setHidePreviewWhenLocked,
                            onSetAppLockPin = { newPin ->
                                pinUnlocked = true
                                mainViewModel.setAppLockPin(newPin)
                            },
                            onOpenStickerStudio = { showSettingsStickerMaker = true },
                            onSaveWebSocketConfig = mainViewModel::setWebSocketConfig,
                            turnServerConfig = turnServerConfig,
                            onSaveTurnServerConfig = mainViewModel::setTurnServerConfig,
                            onUpdateProfile = mainViewModel::updateProfile,
                            onCopyHandle = { handle ->
                                scope.launch {
                                    snackbarHostState.showSnackbar("تم نسخ المعرّف @$handle")
                                }
                            },
                            onSignOutClick = {
                                scope.launch {
                                    webSocketClient.disconnect()
                                    themePreferences.clearLocalSession()
                                }
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeAuthSignOut = {
                                        mainViewModel.prepareSignOutCleanup()
                                    }
                                )
                            },
                            onBack = { navController.popBackStack() },
                            unifiedPrivacyConfig = unifiedPrivacyConfig,
                            connectedDevices = connectedDevices,
                            onUpdateUnifiedPrivacy = mainViewModel::updateUnifiedPrivacyConfig,
                            onTerminateOtherSessions = mainViewModel::terminateOtherSessions,
                            onLinkNewDevice = mainViewModel::linkDeviceSession,
                            onClearCache = { mainViewModel.notifyMessage("تم تنظيف الذاكرة المؤقتة بنجاح") },
                            onExportDataCopied = { mainViewModel.notifyMessage("تم نسخ ملخص بيانات حسابك إلى الحافظة") },
                            onOpenMiniApps = { showMiniAppsGlobal = true },
                            onLinkGoogleCloudClick = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("تم ربط حسابك السحابي بنجاح! التطبيق متصل الآن أونلاين.")
                                        }
                                    },
                                    onAuthError = { msg ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    scope = scope,
                                    onAuthCancelled = { note ->
                                        if (!note.isNullOrBlank()) {
                                            scope.launch { snackbarHostState.showSnackbar(note) }
                                        }
                                    }
                                )
                            },
                            onLinkGoogleWebOAuthClick = {
                                onGoogleWebOAuthClicked(
                                    context = context,
                                    onAuthSuccess = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("تم ربط حسابك السحابي بنجاح! التطبيق متصل الآن أونلاين.")
                                        }
                                    },
                                    onAuthError = { msg ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    scope = scope
                                )
                            }
                        )
                    }

                    composable(
                        route = Routes.CHAT_DETAIL,
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { entry ->
                        val chatId = entry.arguments?.getString("chatId").orEmpty()
                        val chatDetailVm: ChatDetailViewModel = viewModel(
                            key = "${currentUserId}_$chatId",
                            factory = viewModelFactory {
                                initializer {
                                    ChatDetailViewModel(
                                        repository = dataSource,
                                        currentUserId = currentUserId,
                                        chatId = chatId,
                                        webSocketClient = webSocketClient
                                    )
                                }
                            }
                        )

                        ChatDetailScreen(
                            viewModel = chatDetailVm,
                            userProfile = profile,
                            readReceiptsEnabled = readReceiptsEnabled,
                            enterToSend = enterToSend,
                            wallpaperPreset = chatWallpaper,
                            wallpaperPhotoPath = chatWallpaperPhotos[chatId] ?: chatWallpaperPhotos["global"],
                            contacts = contactsList,
                            availableChats = chatsList.filter { it.id != chatId },
                            customStickers = customStickers,
                            webSocketUrl = effectiveWsUrl,
                            webSocketEnabled = effectiveWsEnabled,
                            isCloudBacked = mainViewModel.isCloudBacked,
                            smartDndMode = smartDndMode,
                            vaultPasscode = vaultPasscode,
                            initialDraft = chatDrafts[chatId].orEmpty(),
                            viewedOnceIds = viewedOnceMessageIds,
                            onSaveDraft = { draft -> mainViewModel.saveChatDraft(chatId, draft) },
                            onMarkViewedOnce = mainViewModel::markMessageViewedOnce,
                            onSetVaultPasscode = mainViewModel::setVaultPasscode,
                            onOpenSmartDnd = { showSmartDndDialog = true },
                            onSaveWebSocketConfig = mainViewModel::setWebSocketConfig,
                            onAddCustomSticker = mainViewModel::addCustomSticker,
                            onDeleteCustomSticker = mainViewModel::deleteCustomSticker,
                            onPickWallpaperPhoto = { uri -> mainViewModel.setChatWallpaperPhoto(chatId, uri) },
                            onClearWallpaperPhoto = { mainViewModel.clearChatWallpaperPhoto(chatId) },
                            onOpenContactChat = { targetContact ->
                                val p = profile ?: return@ChatDetailScreen
                                mainViewModel.openDirectChat(p, targetContact) { newChatId ->
                                    navController.navigate(Routes.chatDetail(newChatId))
                                }
                            },
                            onBack = { navController.popBackStack() },
                            onStartCall = { receiverUid, receiverName, callType ->
                                val p = profile ?: return@ChatDetailScreen
                                startCallWithRelay(p, receiverUid, receiverName, callType)
                            }
                        )
                    }
                }
            }
        }
        }
    }
    }

    if (showNewChatSheet) {
        NewChatSheet(
            userProfile = profile,
            contactsState = contactsState,
            isBusy = isActionBusy,
            initialMode = newChatInitialMode,
            onDismiss = { showNewChatSheet = false },
            onOpenSelfChat = { p ->
                showNewChatSheet = false
                mainViewModel.openSelfChat(p) { chatId ->
                    navController.navigate(Routes.chatDetail(chatId))
                }
            },
            onOpenDirectChat = { p, contact ->
                showNewChatSheet = false
                mainViewModel.openDirectChat(p, contact) { chatId ->
                    navController.navigate(Routes.chatDetail(chatId))
                }
            },
            onAddContactByHandle = { handle ->
                mainViewModel.addContactByHandle(handle)
            },
            onCreateGroup = { p, title, members, description ->
                showNewChatSheet = false
                mainViewModel.createGroupChat(p, title, members, description) { chatId ->
                    navController.navigate(Routes.chatDetail(chatId))
                }
            },
            onCreateChannel = { p, title, description, subscribers ->
                showNewChatSheet = false
                mainViewModel.createChannelChat(p, title, description, subscribers) { chatId ->
                    navController.navigate(Routes.chatDetail(chatId))
                }
            },
            onCreateSecretChat = { p, contact, timerSec ->
                showNewChatSheet = false
                mainViewModel.createSecretChat(p, contact, timerSec) { chatId ->
                    navController.navigate(Routes.chatDetail(chatId))
                }
            }
        )
    }

    if (showSettingsStickerMaker) {
        StickerMakerSheet(
            onDismiss = { showSettingsStickerMaker = false },
            onStickerCreated = { base64, label, _ ->
                mainViewModel.addCustomSticker(base64, label) {
                    showSettingsStickerMaker = false
                }
            }
        )
    }

    activeCall?.let { call ->
        val peerUid = if (call.callerId == currentUserId) call.receiverId else call.callerId
        val peerHandle = resolvePeerHandleForCall(peerUid)
        ActiveCallDialog(
            call = call,
            currentUserId = currentUserId,
            isCloudBacked = mainViewModel.isCloudBacked,
            isWebSocketConnected = webSocketStatus.status == WebSocketStatus.CONNECTED,
            protectCallIp = unifiedPrivacyConfig.protectCallIp,
            turnServerConfig = turnServerConfig,
            observeCallSignals = mainViewModel::observeCallSignals,
            sendCallSignal = { callId, signal ->
                val res = mainViewModel.sendCallSignal(callId, signal)
                if ((!mainViewModel.isCloudBacked || peerUid.startsWith("ws_peer_")) && peerHandle.isNotBlank()) {
                    webSocketClient.sendCallSignal(
                        callId = callId,
                        signal = signal,
                        senderHandle = activeUserHandle,
                        targetHandle = peerHandle
                    )
                }
                res
            },
            onEndCall = { duration ->
                if ((!mainViewModel.isCloudBacked || peerUid.startsWith("ws_peer_")) && peerHandle.isNotBlank()) {
                    webSocketClient.sendCallState(
                        callId = call.id,
                        senderId = currentUserId,
                        senderHandle = activeUserHandle,
                        status = "ended",
                        durationSeconds = duration,
                        targetHandle = peerHandle
                    )
                }
                mainViewModel.endActiveCall(duration)
            }
        )
    }

    if (activeCall == null) {
        incomingCall?.let { incoming ->
            val peerHandle = resolvePeerHandleForCall(incoming.callerId)
            IncomingCallDialog(
                call = incoming,
                onAccept = {
                    if ((!mainViewModel.isCloudBacked || incoming.callerId.startsWith("ws_peer_")) && peerHandle.isNotBlank()) {
                        webSocketClient.sendCallState(
                            callId = incoming.id,
                            senderId = currentUserId,
                            senderHandle = activeUserHandle,
                            status = "connected",
                            targetHandle = peerHandle
                        )
                    }
                    mainViewModel.acceptIncomingCall(incoming)
                },
                onDecline = {
                    if ((!mainViewModel.isCloudBacked || incoming.callerId.startsWith("ws_peer_")) && peerHandle.isNotBlank()) {
                        webSocketClient.sendCallState(
                            callId = incoming.id,
                            senderId = currentUserId,
                            senderHandle = activeUserHandle,
                            status = "missed",
                            targetHandle = peerHandle
                        )
                    }
                    mainViewModel.declineIncomingCall(incoming)
                }
            )
        }
    }

    if (showSmartDndDialog) {
        SmartDndDialog(
            currentMode = smartDndMode,
            currentAutoReply = smartDndAutoReply,
            onDismiss = { showSmartDndDialog = false },
            onSave = { mode, autoReply ->
                mainViewModel.setSmartDndConfig(mode, autoReply)
                showSmartDndDialog = false
            }
        )
    }

    if (showMiniAppsGlobal) {
        MiniAppsAndBotsSheet(
            userProfile = profile,
            onShareOutputToChat = null,
            onDismiss = { showMiniAppsGlobal = false }
        )
    }
}

@Composable
private fun AppLockPinGateScreen(
    expectedPin: String,
    hidePreviewWhenLocked: Boolean,
    onUnlocked: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 400.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "قفل التطبيق",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "أفق مقفول",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hidePreviewWhenLocked) {
                    "أدخل رمز PIN المكوّن من 4 أرقام لعرض محادثاتك وإشعاراتك المحمية"
                } else {
                    "أدخل رمز PIN المكوّن من 4 أرقام للمتابعة"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            OutlinedTextField(
                value = enteredPin,
                onValueChange = { ch ->
                    val digits = ch.filter { it.isDigit() }
                    if (digits.length <= 4) {
                        enteredPin = digits
                        errorMsg = null
                        if (digits.length == 4 && digits == expectedPin) {
                            onUnlocked()
                        }
                    }
                },
                label = { Text("رمز PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unlock_pin_input")
            )
            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    if (enteredPin == expectedPin) {
                        onUnlocked()
                    } else {
                        errorMsg = "الرمز غير صحيح، حاول مرة أخرى"
                        enteredPin = ""
                    }
                },
                enabled = enteredPin.length == 4,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("unlock_pin_button")
            ) {
                Text("فتح التطبيق")
            }
        }
    }
}
