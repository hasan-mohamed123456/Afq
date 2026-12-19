package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatThread
import com.example.data.model.QuickNoteEntry
import com.example.data.model.SmartDndMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.WebSocketStatus
import com.example.data.network.WebSocketStatusInfo
import com.example.ui.components.LiquidGlassSubMenuPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.QuickNotesStrip
import com.example.ui.components.UnreadCountBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.LocalWatsChatColors
import com.example.ui.viewmodel.ChatFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsListScreen(
    currentUserId: String,
    userProfileState: UiState<UserProfile?>,
    chatsState: UiState<List<ChatThread>>,
    smartDndMode: SmartDndMode = SmartDndMode.OFF,
    chatDrafts: Map<String, String> = emptyMap(),
    quickNotes: List<QuickNoteEntry> = emptyList(),
    onAddQuickNote: (noteText: String, musicTag: String, audience: String) -> Unit = { _, _, _ -> },
    onDeleteQuickNote: (String) -> Unit = {},
    onOpenMiniApps: () -> Unit = {},
    onOpenSmartDnd: () -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenSelfChat: () -> Unit,
    onOpenNewChatSheet: () -> Unit,
    onOpenNewGroupSheet: () -> Unit,
    onOpenNewChannelSheet: () -> Unit = {},
    onOpenNewSecretChatSheet: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onToggleMute: (ChatThread) -> Unit,
    onToggleArchive: (ChatThread) -> Unit,
    onOpenDrawer: () -> Unit = {},
    isCloudBacked: Boolean = false,
    webSocketStatus: WebSocketStatusInfo = WebSocketStatusInfo(),
    onRetry: () -> Unit = {}
) {
    val watsColors = LocalWatsChatColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedChatForActions by remember { mutableStateOf<ChatThread?>(null) }

    val profile = (userProfileState as? UiState.Success)?.data
    val statusPulseTransition = rememberInfiniteTransition(label = "telegramLivePulse")
    val liveDotAlpha by statusPulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("telegram_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "القائمة الجانبية",
                        tint = watsColors.onTopBar
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = watsColors.onTopBar
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isWsConnected = webSocketStatus.status == WebSocketStatus.CONNECTED
                        val isWsConnecting = webSocketStatus.status == WebSocketStatus.CONNECTING ||
                            webSocketStatus.status == WebSocketStatus.RECONNECTING
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCloudBacked || isWsConnected) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = liveDotAlpha)
                                    } else {
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val statusText = when {
                            isCloudBacked -> "متصل الآن • مزامنة سحابية"
                            isWsConnected -> "متصل أونلاين • WebSocket مجاني"
                            isWsConnecting -> "جارٍ الاتصال بـ WebSocket المجاني..."
                            else -> "وضع محلي • غير متصل سحابياً"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("chats_connection_status_label")
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSmartDnd,
                        modifier = Modifier.testTag("smart_dnd_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = "وضع عدم المقاطعة الذكي: ${smartDndMode.labelAr}",
                            tint = if (smartDndMode == SmartDndMode.OFF) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) searchQuery = ""
                        },
                        modifier = Modifier.testTag("chats_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "بحث"
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("chats_overflow_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "المزيد"
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("مجموعة جديدة") },
                                leadingIcon = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenNewGroupSheet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("قناة بث جديدة") },
                                leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenNewChannelSheet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("محادثة سرية جديدة") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenNewSecretChatSheet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("الرسائل المحفوظة (ملاحظاتي)") },
                                leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSelfChat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("إضافة جهة اتصال بالمعرّف") },
                                leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenNewChatSheet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("الروبوتات والتطبيقات المصغرة") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMiniApps()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("الإعدادات والملف الشخصي") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.search_chats_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chats_search_input")
                )
            }
        }

        // Telegram-style Folder Tabs with Unread Counters
        val allChatsList = (chatsState as? UiState.Success)?.data.orEmpty()
        val unreadCountTotal = remember(allChatsList, currentUserId) {
            allChatsList.count { currentUserId !in it.archivedBy && it.unreadCountFor(currentUserId) > 0 }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatFilter.entries.forEach { filter ->
                val isSelected = selectedFilter == filter
                val filterBadge = if (filter == ChatFilter.UNREAD) unreadCountTotal else 0
                LiquidGlassSubMenuPill(
                    label = filter.labelAr,
                    selected = isSelected,
                    badgeCount = filterBadge,
                    onClick = { selectedFilter = filter },
                    testTag = "filter_chip_${filter.name.lowercase()}"
                )
            }
        }

        QuickNotesStrip(
            currentUserId = currentUserId,
            userProfile = profile,
            notes = quickNotes,
            onAddNote = onAddQuickNote,
            onDeleteNote = onDeleteQuickNote
        )

        if (smartDndMode != SmartDndMode.OFF) {
            Surface(
                onClick = onOpenSmartDnd,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.30f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("smart_dnd_active_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = smartDndMode.labelAr,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = smartDndMode.shortHintAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (profile != null && profile.handle.isNotBlank()) {
            Surface(
                color = watsColors.glassSurface,
                border = BorderStroke(1.dp, watsColors.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "معرّفك الخاص: @${profile.handle}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "شارك المعرّف لإضافة الأصدقاء وبدء الدردشات والقنوات والمحادثات السرية",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = chatsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("chats_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إعادة المحاولة")
                    }
                }
            }
            is UiState.Success -> {
                val filteredChats = remember(chatsState.data, selectedFilter, searchQuery, currentUserId) {
                    chatsState.data.filter { chat ->
                        val isArchived = currentUserId in chat.archivedBy
                        val matchesTab = when (selectedFilter) {
                            ChatFilter.ALL -> !isArchived
                            ChatFilter.UNREAD -> !isArchived && chat.unreadCountFor(currentUserId) > 0
                            ChatFilter.PERSONAL -> !isArchived && chat.chatType in setOf("direct", "self", "secret")
                            ChatFilter.GROUPS -> !isArchived && chat.chatType == "group"
                            ChatFilter.CHANNELS -> !isArchived && chat.chatType == "channel"
                            ChatFilter.ARCHIVED -> isArchived
                        }
                        val title = chat.resolveTitle(currentUserId)
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            title.lowercase().contains(q) ||
                            chat.lastMessageText.lowercase().contains(q)
                        matchesTab && matchesQuery
                    }
                }

                if (filteredChats.isEmpty()) {
                    EmptyChatsView(
                        isFilterActive = selectedFilter != ChatFilter.ALL || searchQuery.isNotBlank(),
                        onOpenSelfChat = onOpenSelfChat,
                        onOpenNewChat = onOpenNewChatSheet
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(filteredChats, key = { it.id }) { chat ->
                            ChatThreadRow(
                                chat = chat,
                                currentUserId = currentUserId,
                                draftText = chatDrafts[chat.id].orEmpty(),
                                onClick = { onOpenChat(chat.id) },
                                onLongClick = { selectedChatForActions = chat },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    selectedChatForActions?.let { chat ->
        val isPinned = currentUserId in chat.pinnedBy
        val isMuted = currentUserId in chat.mutedBy
        val isArchived = currentUserId in chat.archivedBy
        ModalBottomSheet(onDismissRequest = { selectedChatForActions = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = chat.resolveTitle(currentUserId),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = watsColors.divider)
                ListItem(
                    headlineContent = { Text(if (isPinned) "إلغاء التثبيت" else "تثبيت المحادثة") },
                    leadingContent = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onTogglePin(chat)
                        selectedChatForActions = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (isMuted) "إلغاء كتم الإشعارات" else "كتم الإشعارات") },
                    leadingContent = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onToggleMute(chat)
                        selectedChatForActions = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (isArchived) "إلغاء الأرشفة" else "أرشفة المحادثة") },
                    leadingContent = {
                        Icon(
                            if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.clickable {
                        onToggleArchive(chat)
                        selectedChatForActions = null
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatThreadRow(
    chat: ChatThread,
    currentUserId: String,
    draftText: String = "",
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    val title = chat.resolveTitle(currentUserId)
    val photoUrl = chat.resolvePhotoUrl(currentUserId)
    val unread = chat.unreadCountFor(currentUserId)
    val isPinned = currentUserId in chat.pinnedBy
    val isMuted = currentUserId in chat.mutedBy
    val isSelf = chat.chatType == "self"
    val isGroup = chat.chatType == "group"
    val isChannel = chat.chatType == "channel"
    val isSecret = chat.chatType == "secret"
    val isSentByMe = chat.lastMessageSenderId == currentUserId && chat.lastMessageType != "system"

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        selected = unread > 0,
        elevation = if (unread > 0) 8.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("chat_row_${chat.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = title,
                photoUrl = photoUrl,
                isGroup = isGroup,
                isSelf = isSelf,
                isChannel = isChannel,
                isSecret = isSecret,
                size = 54.dp
            )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (chat.disappearingSeconds > 0L) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "اختفاء تلقائي",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatChatTimestamp(chat.lastMessageAt ?: chat.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unread > 0) watsColors.unreadBadge else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hasDraft = draftText.isNotBlank()
                if (isSentByMe && !hasDraft) {
                    MessageStatusTicks(
                        isRead = false,
                        isDelivered = true,
                        tintDefault = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                val previewText = when {
                    hasDraft -> "مسودة: $draftText"
                    chat.lastMessageText.isBlank() -> "لا توجد رسائل بعد"
                    isSentByMe -> "أنت: ${chat.lastMessageText}"
                    else -> chat.lastMessageText
                }
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasDraft) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (isMuted) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = "مكتوم",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "مثبت",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                UnreadCountBadge(count = unread)
            }
        }
    }
    }
}

@Composable
private fun EmptyChatsView(
    isFilterActive: Boolean,
    onOpenSelfChat: () -> Unit,
    onOpenNewChat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(78.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Chat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (isFilterActive) "لا توجد نتائج مطابقة" else stringResource(R.string.empty_chats_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isFilterActive) "جرّب تغيير الفلتر أو البحث بكلمات أخرى." else stringResource(R.string.empty_chats_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!isFilterActive) {
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onOpenSelfChat,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_self_chat_button")
            ) {
                Icon(Icons.Filled.Bookmark, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.message_yourself))
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenNewChat,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_add_contact_button")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_by_handle))
            }
        }
    }
}
