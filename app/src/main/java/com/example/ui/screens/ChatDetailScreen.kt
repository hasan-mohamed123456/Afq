package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFormat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.Contact
import com.example.data.model.CustomSticker
import com.example.data.model.SmartDndMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.WebSocketStatus
import com.example.data.network.WebSocketStatusInfo
import com.example.ui.components.AttachmentOptionsSheet
import com.example.ui.components.ChatInfoBottomSheet
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.ContactSharePickerDialog
import com.example.ui.components.DoodleCanvasDialog
import com.example.ui.components.EditMessageDialog
import com.example.ui.components.EmojiAndStickerTray
import com.example.ui.components.ForwardMessageDialog
import com.example.ui.components.HiddenVaultBottomSheet
import com.example.ui.components.InteractiveTimelineArchiveSheet
import com.example.ui.components.KeyLockedComposerDialog
import com.example.ui.components.LocationShareDialog
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.MoodDelayedComposerDialog
import com.example.ui.components.MultiEndingComposerDialog
import com.example.ui.components.PollCreatorDialog
import com.example.ui.components.RichMessageBody
import com.example.ui.components.SequenceComposerDialog
import com.example.ui.components.SmartFeaturePickerSheet
import com.example.ui.components.SpecialFlaggedComposerDialog
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.LiquidGlassLikeAndCommentBar
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ComposerFormatBar
import com.example.ui.components.MessageTranslationDialog
import com.example.ui.components.MiniAppsAndBotsSheet
import com.example.ui.components.ScheduledMessageDialog
import com.example.ui.components.StickerMakerSheet
import com.example.ui.components.SubChatBottomSheet
import com.example.ui.components.SubChatThreadPill
import com.example.ui.components.UserAvatar
import com.example.ui.components.VoiceNotePlayer
import com.example.ui.components.VoiceNoteRecorder
import com.example.ui.components.compressUriToBase64
import com.example.ui.components.decodeBase64ToBitmap
import com.example.ui.components.decodeUriToBitmap
import com.example.ui.components.formatDuration
import com.example.ui.components.formatMessageDayKey
import com.example.ui.components.formatMessageDayLabel
import com.example.ui.components.formatMessageTime
import com.example.ui.components.formatTimerLabel
import com.example.ui.theme.LocalWatsChatColors
import com.example.ui.theme.StarGold
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QuickReactionEmojis = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    userProfile: UserProfile?,
    readReceiptsEnabled: Boolean,
    enterToSend: Boolean,
    wallpaperPreset: ChatWallpaperPreset = ChatWallpaperPreset.CLASSIC,
    wallpaperPhotoPath: String? = null,
    contacts: List<Contact> = emptyList(),
    availableChats: List<ChatThread> = emptyList(),
    customStickers: List<CustomSticker> = emptyList(),
    webSocketUrl: String = "",
    webSocketEnabled: Boolean = false,
    isCloudBacked: Boolean = true,
    smartDndMode: SmartDndMode = SmartDndMode.OFF,
    vaultPasscode: String? = null,
    initialDraft: String = "",
    viewedOnceIds: Set<String> = emptySet(),
    onSaveDraft: (String) -> Unit = {},
    onMarkViewedOnce: (String) -> Unit = {},
    onSetVaultPasscode: (String?) -> Unit = {},
    onOpenSmartDnd: () -> Unit = {},
    onSaveWebSocketConfig: (url: String, enabled: Boolean) -> Unit = { _, _ -> },
    onAddCustomSticker: (base64: String, label: String, onSaved: (CustomSticker) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteCustomSticker: (String) -> Unit = {},
    onPickWallpaperPhoto: (Uri) -> Unit = {},
    onClearWallpaperPhoto: () -> Unit = {},
    onOpenContactChat: (Contact) -> Unit = {},
    onBack: () -> Unit,
    onStartCall: (receiverUid: String, receiverName: String, callType: String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val chatState by viewModel.chat.collectAsStateWithLifecycle()
    val messagesState by viewModel.messages.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val typingIndicator by viewModel.typingIndicator.collectAsStateWithLifecycle()
    val webSocketStatus by viewModel.webSocketStatus.collectAsStateWithLifecycle()

    val senderDisplayName = userProfile?.displayName ?: "أنا"
    val senderHandle = userProfile?.handle.orEmpty()
    LaunchedEffect(senderDisplayName, senderHandle, contacts) {
        viewModel.syncSocketContext(senderDisplayName, senderHandle, contacts)
    }
    DisposableEffect(viewModel.chatId, senderDisplayName) {
        viewModel.joinSocketChat(senderDisplayName)
        onDispose {
            viewModel.leaveSocketChat(senderDisplayName)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val currentChat = (chatState as? UiState.Success)?.data
        if (uri != null && currentChat != null) {
            scope.launch {
                val base64 = compressUriToBase64(context, uri)
                if (base64 != null) {
                    viewModel.sendImage(
                        chatThread = currentChat,
                        senderName = senderDisplayName,
                        caption = "",
                        imageBase64 = base64
                    )
                } else {
                    snackbarHostState.showSnackbar("تعذر معالجة الصورة المختارة")
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val currentChat = (chatState as? UiState.Success)?.data
        if (uri != null && currentChat != null) {
            val (name, size) = resolveDocumentMeta(context, uri)
            viewModel.sendFile(currentChat, senderDisplayName, name, size)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    ChatDetailContent(
        currentUserId = viewModel.currentUserId,
        userProfile = userProfile,
        chatState = chatState,
        messagesState = messagesState,
        replyingTo = replyingTo,
        isSendingImage = isSending,
        readReceiptsEnabled = readReceiptsEnabled,
        enterToSend = enterToSend,
        wallpaperPreset = wallpaperPreset,
        wallpaperPhotoPath = wallpaperPhotoPath,
        contacts = contacts,
        availableChats = availableChats,
        customStickers = customStickers,
        typingIndicator = typingIndicator,
        webSocketStatus = webSocketStatus,
        webSocketUrl = webSocketUrl,
        webSocketEnabled = webSocketEnabled,
        isCloudBacked = isCloudBacked,
        snackbarHostState = snackbarHostState,
        initialDraft = initialDraft,
        viewedOnceIds = viewedOnceIds,
        onSaveDraft = onSaveDraft,
        onMarkViewedOnce = onMarkViewedOnce,
        onBack = onBack,
        onStartCall = onStartCall,
        onMarkRead = { chat, messages ->
            viewModel.markRead(chat, messages, readReceiptsEnabled)
        },
        onSendText = { chat, text ->
            viewModel.sendText(
                chatThread = chat,
                senderName = senderDisplayName,
                text = text,
                senderHandle = userProfile?.handle.orEmpty(),
                contacts = contacts
            )
            onSaveDraft("")
        },
        onComposerChanged = { text ->
            onSaveDraft(text)
            viewModel.onComposerTextChanged(
                senderName = senderDisplayName,
                text = text,
                senderHandle = userProfile?.handle.orEmpty(),
                contacts = contacts
            )
        },
        onSaveWebSocketConfig = onSaveWebSocketConfig,
        onPickImage = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onSendDoodleImage = { chat, base64 ->
            viewModel.sendImage(
                chatThread = chat,
                senderName = senderDisplayName,
                caption = "🎨 لوحة رسم فورية",
                imageBase64 = base64
            )
        },
        onPickFile = {
            filePickerLauncher.launch(arrayOf("*/*"))
        },
        onSendSticker = { chat, base64, label ->
            viewModel.sendSticker(chat, senderDisplayName, base64, label)
        },
        onAddCustomSticker = onAddCustomSticker,
        onDeleteCustomSticker = onDeleteCustomSticker,
        onPickWallpaperPhoto = onPickWallpaperPhoto,
        onClearWallpaperPhoto = onClearWallpaperPhoto,
        onSendAudio = { chat, audioBase64, durationSec ->
            viewModel.sendAudio(chat, senderDisplayName, audioBase64, durationSec)
        },
        onSendPoll = { chat, question, options ->
            viewModel.sendPoll(chat, senderDisplayName, question, options)
        },
        onVotePoll = { msg, idx ->
            viewModel.votePoll(msg, idx)
        },
        onSendLocation = { chat, label, lat, lng ->
            viewModel.sendLocation(chat, senderDisplayName, label, lat, lng)
        },
        onSendContactCard = { chat, contact ->
            viewModel.sendContactCard(chat, senderDisplayName, contact.displayName, contact.handle)
        },
        onOpenSharedContact = { name, handle ->
            val matched = contacts.firstOrNull {
                it.handle.equals(handle, ignoreCase = true) || it.displayName == name
            }
            if (matched != null) {
                onOpenContactChat(matched)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("أضف @$handle إلى جهات اتصالك لبدء المحادثة")
                }
            }
        },
        onSetReplyTarget = { viewModel.setReplyTarget(it) },
        onEditMessage = { msg, newText -> viewModel.editMessage(msg, newText) },
        onForwardMessage = { targetChat, msg -> viewModel.forwardMessage(targetChat, senderDisplayName, msg) },
        onPinMessage = { chat, msg -> viewModel.pinMessage(chat, msg) },
        onSetDisappearingTimer = { chat, sec -> viewModel.setDisappearingTimer(chat, sec) },
        onAddMembers = { chat, members -> viewModel.addMembers(chat, members) },
        onClearChat = { chat -> viewModel.clearChat(chat) },
        onToggleReaction = { msg, emoji -> viewModel.toggleReaction(msg, emoji) },
        onToggleStar = { msg -> viewModel.toggleStar(msg) },
        onDeleteForEveryone = { msg -> viewModel.deleteForEveryone(msg) },
        smartDndMode = smartDndMode,
        vaultPasscode = vaultPasscode,
        onSetVaultPasscode = onSetVaultPasscode,
        onOpenSmartDnd = onOpenSmartDnd,
        onSendMoodDelayed = { chat, text, mood, delayMins, hideVault ->
            viewModel.sendMoodDelayedMessage(chat, senderDisplayName, text, mood, delayMins, hideVault)
        },
        onSendMultiEnding = { chat, intro, opts, outs ->
            viewModel.sendMultiEndingMessage(chat, senderDisplayName, intro, opts, outs)
        },
        onSendSequence = { chat, title, steps ->
            viewModel.sendSequenceMessage(chat, senderDisplayName, title, steps)
        },
        onSendKeyLocked = { chat, text, hint, key, urgent, hideVault ->
            viewModel.sendKeyLockedMessage(chat, senderDisplayName, text, hint, key, urgent, hideVault)
        },
        onSendSubThreadMessage = { chat, parentId, text ->
            viewModel.sendSubThreadMessage(chat, senderDisplayName, parentId, text)
        },
        onSendSpecialFlaggedText = { chat, text, hideVault, urgent ->
            viewModel.sendSpecialFlaggedText(chat, senderDisplayName, text, hideVault, urgent)
        },
        onUnlockMoodMessage = { msg -> viewModel.unlockMoodMessage(msg) },
        onVerifyAndUnlockKeyMessage = { msg, key -> viewModel.verifyAndUnlockKeyMessage(msg, key) },
        onToggleVaultHidden = { msg, hide -> viewModel.toggleVaultHidden(msg, hide) },
        onChooseMessageEnding = { msg, idx -> viewModel.chooseMessageEnding(msg, idx) },
        onAdvanceMessageSequence = { msg -> viewModel.advanceMessageSequence(msg) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailContent(
    currentUserId: String,
    userProfile: UserProfile?,
    chatState: UiState<ChatThread?>,
    messagesState: UiState<List<ChatMessage>>,
    replyingTo: ChatMessage?,
    isSendingImage: Boolean,
    readReceiptsEnabled: Boolean,
    enterToSend: Boolean,
    wallpaperPreset: ChatWallpaperPreset = ChatWallpaperPreset.CLASSIC,
    contacts: List<Contact> = emptyList(),
    availableChats: List<ChatThread> = emptyList(),
    customStickers: List<CustomSticker> = emptyList(),
    wallpaperPhotoPath: String? = null,
    typingIndicator: String? = null,
    webSocketStatus: WebSocketStatusInfo = WebSocketStatusInfo(),
    webSocketUrl: String = "",
    webSocketEnabled: Boolean = false,
    isCloudBacked: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    initialDraft: String = "",
    viewedOnceIds: Set<String> = emptySet(),
    onSaveDraft: (String) -> Unit = {},
    onMarkViewedOnce: (String) -> Unit = {},
    onBack: () -> Unit,
    onStartCall: (receiverUid: String, receiverName: String, callType: String) -> Unit,
    onMarkRead: (ChatThread, List<ChatMessage>) -> Unit,
    onSendText: (ChatThread, String) -> Unit,
    onComposerChanged: (String) -> Unit = {},
    onSaveWebSocketConfig: (String, Boolean) -> Unit = { _, _ -> },
    onPickImage: () -> Unit,
    onSendDoodleImage: (ChatThread, String) -> Unit = { _, _ -> },
    onPickFile: () -> Unit = {},
    onSendSticker: (ChatThread, String, String) -> Unit = { _, _, _ -> },
    onAddCustomSticker: (base64: String, label: String, onSaved: (CustomSticker) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteCustomSticker: (String) -> Unit = {},
    onPickWallpaperPhoto: (Uri) -> Unit = {},
    onClearWallpaperPhoto: () -> Unit = {},
    onSendAudio: (ChatThread, String, Long) -> Unit = { _, _, _ -> },
    onSendPoll: (ChatThread, String, List<String>) -> Unit = { _, _, _ -> },
    onVotePoll: (ChatMessage, Int) -> Unit = { _, _ -> },
    onSendLocation: (ChatThread, String, Double?, Double?) -> Unit = { _, _, _, _ -> },
    onSendContactCard: (ChatThread, Contact) -> Unit = { _, _ -> },
    onOpenSharedContact: (String, String) -> Unit = { _, _ -> },
    onSetReplyTarget: (ChatMessage?) -> Unit,
    onEditMessage: (ChatMessage, String) -> Unit = { _, _ -> },
    onForwardMessage: (ChatThread, ChatMessage) -> Unit = { _, _ -> },
    onPinMessage: (ChatThread, ChatMessage?) -> Unit = { _, _ -> },
    onSetDisappearingTimer: (ChatThread, Long) -> Unit = { _, _ -> },
    onAddMembers: (ChatThread, List<Contact>) -> Unit = { _, _ -> },
    onClearChat: (ChatThread) -> Unit = {},
    onToggleReaction: (ChatMessage, String) -> Unit,
    onToggleStar: (ChatMessage) -> Unit,
    onDeleteForEveryone: (ChatMessage) -> Unit,
    smartDndMode: SmartDndMode = SmartDndMode.OFF,
    vaultPasscode: String? = null,
    onSetVaultPasscode: (String?) -> Unit = {},
    onOpenSmartDnd: () -> Unit = {},
    onSendMoodDelayed: (ChatThread, String, String, Int, Boolean) -> Unit = { _, _, _, _, _ -> },
    onSendMultiEnding: (ChatThread, String, List<String>, List<String>) -> Unit = { _, _, _, _ -> },
    onSendSequence: (ChatThread, String, List<String>) -> Unit = { _, _, _ -> },
    onSendKeyLocked: (ChatThread, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onSendSubThreadMessage: (ChatThread, String, String) -> Unit = { _, _, _ -> },
    onSendSpecialFlaggedText: (ChatThread, String, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    onUnlockMoodMessage: (ChatMessage) -> Unit = {},
    onVerifyAndUnlockKeyMessage: (ChatMessage, String) -> Unit = { _, _ -> },
    onToggleVaultHidden: (ChatMessage, Boolean) -> Unit = { _, _ -> },
    onChooseMessageEnding: (ChatMessage, Int) -> Unit = { _, _ -> },
    onAdvanceMessageSequence: (ChatMessage) -> Unit = {}
) {
    val watsColors = LocalWatsChatColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var messageText by remember { mutableStateOf(initialDraft) }
    var draftSynced by remember { mutableStateOf(initialDraft.isNotBlank()) }
    LaunchedEffect(initialDraft) {
        if (!draftSynced && messageText.isEmpty() && initialDraft.isNotBlank()) {
            messageText = initialDraft
            draftSynced = true
        }
    }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchTypeFilter by remember { mutableStateOf("all") }
    var showFormatBar by remember { mutableStateOf(false) }
    var showQuickReplies by remember { mutableStateOf(false) }
    var silentSendMode by remember { mutableStateOf(false) }
    var viewOnceSendMode by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showMiniAppsSheet by remember { mutableStateOf(false) }
    var translatingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showStickerMaker by remember { mutableStateOf(false) }
    var stickerMakerInitialPhoto by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var showDoodleDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val wallpaperPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickWallpaperPhoto(uri)
        }
    }
    val photoToStickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = decodeUriToBitmap(context, uri, 360)
                if (bmp != null) {
                    stickerMakerInitialPhoto = bmp
                    showStickerMaker = true
                } else {
                    snackbarHostState.showSnackbar("تعذر فتح الصورة لتحويلها إلى ملصق")
                }
            }
        }
    }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showContactShareDialog by remember { mutableStateOf(false) }
    var showWebSocketDialog by remember { mutableStateOf(false) }
    var showChatInfoSheet by remember { mutableStateOf(false) }
    var selectedMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showSmartPicker by remember { mutableStateOf(false) }
    var showMoodComposer by remember { mutableStateOf(false) }
    var showMultiEndingComposer by remember { mutableStateOf(false) }
    var showSequenceComposer by remember { mutableStateOf(false) }
    var showKeyComposer by remember { mutableStateOf(false) }
    var specialFlaggedVaultMode by remember { mutableStateOf<Boolean?>(null) }
    var activeSubThreadParent by remember { mutableStateOf<ChatMessage?>(null) }
    var showVaultSheet by remember { mutableStateOf(false) }
    var showTimelineArchive by remember { mutableStateOf(false) }

    // Voice note recorder + player
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoiceNotePlayer(context, scope) }
    val playingAudioId by voicePlayer.playingId.collectAsStateWithLifecycle()
    val playingAudioProgress by voicePlayer.progress.collectAsStateWithLifecycle()
    val audioPlaybackSpeed by voicePlayer.playbackSpeed.collectAsStateWithLifecycle()
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            recordingSeconds = 0L
            while (isRecordingAudio) {
                delay(1000L)
                recordingSeconds++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voicePlayer.stop()
            voiceRecorder.release()
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceRecorder.startRecording()) {
                isRecordingAudio = true
            } else {
                scope.launch { snackbarHostState.showSnackbar("تعذر بدء تسجيل الصوت") }
            }
        } else {
            scope.launch { snackbarHostState.showSnackbar("يلزم منح إذن الميكروفون لتسجيل رسالة صوتية") }
        }
    }

    var pendingLocationCallback by remember { mutableStateOf<((String, Double, Double) -> Unit)?>(null) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val cb = pendingLocationCallback
        pendingLocationCallback = null
        if (granted && cb != null) {
            resolveBestEffortLocation(context, cb) {
                scope.launch { snackbarHostState.showSnackbar("تعذر قراءة إحداثيات GPS الحالية؛ يمكنك كتابة العنوان يدوياً") }
            }
        } else if (!granted) {
            scope.launch { snackbarHostState.showSnackbar("تم رفض إذن الموقع؛ يمكنك كتابة اسم المكان يدوياً") }
        }
    }

    val listState = rememberLazyListState()
    val currentChat = (chatState as? UiState.Success)?.data
    val messageList = (messagesState as? UiState.Success)?.data.orEmpty()
    val mainMessages = remember(messageList, currentUserId) {
        messageList.filter { it.parentThreadId == null && currentUserId !in it.vaultHiddenBy }
    }
    val vaultMessages = remember(messageList, currentUserId) {
        messageList.filter { !it.deleted && currentUserId in it.vaultHiddenBy }
    }
    val subThreadByParent = remember(messageList) {
        messageList.filter { !it.deleted && it.parentThreadId != null }.groupBy { it.parentThreadId!! }
    }
    var previousMessageCount by remember(currentChat?.id) { mutableIntStateOf(0) }
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }

    LaunchedEffect(currentChat?.id, mainMessages.size, readReceiptsEnabled) {
        if (currentChat != null) {
            onMarkRead(currentChat, mainMessages)
        }
        if (mainMessages.isNotEmpty() && searchQuery.isBlank()) {
            val isInitialLoad = previousMessageCount == 0
            val sentByMe = mainMessages.lastOrNull()?.senderId == currentUserId
            if (isInitialLoad) {
                listState.scrollToItem(mainMessages.lastIndex)
            } else if (mainMessages.size > previousMessageCount && (!listState.canScrollForward || sentByMe)) {
                listState.animateScrollToItem(mainMessages.lastIndex)
            }
        }
        previousMessageCount = mainMessages.size
    }

    val chatTitle = currentChat?.resolveTitle(currentUserId) ?: "المحادثة"
    val otherUid = currentChat?.memberUids?.firstOrNull { it != currentUserId }
    val isChannelReadOnly = currentChat?.chatType == "channel" &&
        currentChat.createdBy.isNotBlank() &&
        currentChat.createdBy != currentUserId

    val chatSubtitle = when {
        !typingIndicator.isNullOrBlank() -> typingIndicator
        webSocketStatus.status == WebSocketStatus.CONNECTED ->
            if (webSocketStatus.isBuiltinRelay) "متصل أونلاين • WebSocket مجاني" else "متصل مباشرة عبر WebSocket"
        currentChat?.chatType == "channel" -> "قناة بث • ${currentChat.memberUids.size} مشترك"
        currentChat?.chatType == "secret" -> "🔒 محادثة سرية • ${formatTimerLabel(currentChat.disappearingSeconds)}"
        currentChat?.chatType == "self" -> "الرسائل والملاحظات المحفوظة"
        currentChat?.chatType == "group" -> "${currentChat.memberUids.size} أعضاء"
        currentChat != null && currentChat.disappearingSeconds > 0L -> "⏱ الاختفاء التلقائي: ${formatTimerLabel(currentChat.disappearingSeconds)}"
        isCloudBacked -> "متصل عبر أفق"
        else -> "وضع محلي • غير متصل بالخادم"
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LiquidGlassSurface(
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                elevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع"
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(enabled = currentChat != null) { showChatInfoSheet = true }
                                .testTag("chat_header_info_button")
                        ) {
                            UserAvatar(
                                name = chatTitle,
                                photoUrl = currentChat?.resolvePhotoUrl(currentUserId),
                                isGroup = currentChat?.chatType == "group",
                                isChannel = currentChat?.chatType == "channel",
                                isSelf = currentChat?.chatType == "self",
                                isSecret = currentChat?.chatType == "secret",
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = chatTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = chatSubtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = if (!typingIndicator.isNullOrBlank() || webSocketStatus.status == WebSocketStatus.CONNECTED) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    actions = {
                        IconButton(
                            onClick = { showWebSocketDialog = true },
                            modifier = Modifier.testTag("websocket_status_button")
                        ) {
                            val tint = when (webSocketStatus.status) {
                                WebSocketStatus.CONNECTED -> watsColors.unreadBadge
                                WebSocketStatus.ERROR -> MaterialTheme.colorScheme.error
                                WebSocketStatus.CONNECTING, WebSocketStatus.RECONNECTING -> MaterialTheme.colorScheme.primary
                                WebSocketStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Icon(
                                imageVector = Icons.Filled.Hub,
                                contentDescription = "حالة WebSocket: ${webSocketStatus.status.labelAr}",
                                tint = tint
                            )
                        }
                        if ((currentChat?.chatType == "direct" || currentChat?.chatType == "secret") && otherUid != null) {
                            IconButton(
                                onClick = { onStartCall(otherUid, chatTitle, "video") },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = "مكالمة فيديو")
                            }
                            IconButton(
                                onClick = { onStartCall(otherUid, chatTitle, "voice") },
                                modifier = Modifier.testTag("chat_voice_call_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "مكالمة صوتية")
                            }
                        }
                        IconButton(
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                            modifier = Modifier.testTag("chat_search_button")
                        ) {
                            Icon(
                                if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "بحث في المحادثة"
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        ChatWallpaperBackground(
            preset = wallpaperPreset,
            customPhotoPath = wallpaperPhotoPath,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = searchOpen) {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("ابحث بالنص أو اسم المرسل أو #الوسم...") },
                                singleLine = true,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("in_chat_search_input")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "all" to "الكل",
                                    "media" to "الوسائط",
                                    "files" to "الملفات",
                                    "links" to "الروابط والوسوم",
                                    "starred" to "المميزة"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = searchTypeFilter == key,
                                        onClick = { searchTypeFilter = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Pinned Message Banner (Telegram / WhatsApp style)
                val pinnedText = currentChat?.pinnedMessageText
                AnimatedVisibility(visible = !pinnedText.isNullOrBlank()) {
                    if (currentChat != null && !pinnedText.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val idx = messageList.indexOfFirst { it.id == currentChat.pinnedMessageId }
                                    if (idx >= 0) {
                                        scope.launch { listState.animateScrollToItem(idx) }
                                    }
                                }
                                .testTag("pinned_message_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "رسالة مثبتة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "رسالة مثبتة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = pinnedText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onPinMessage(currentChat, null) }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "إلغاء التثبيت")
                                }
                            }
                        }
                    }
                }

                // Smart Tools Strip (Hidden Vault + Interactive Timeline Archive + Smart DND)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showVaultSheet = true },
                        shape = RoundedCornerShape(20.dp),
                        color = watsColors.glassSurface,
                        border = BorderStroke(1.dp, VaultViolet.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vault_open_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EnhancedEncryption,
                                contentDescription = "صندوق الرسائل المخفية",
                                tint = VaultViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "صندوق المخفية (${vaultMessages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultViolet,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        onClick = { showTimelineArchive = true },
                        shape = RoundedCornerShape(20.dp),
                        color = watsColors.glassSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("timeline_archive_open_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = "الأرشيف الزمني التفاعلي",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "الأرشيف الزمني",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenSmartDnd,
                        shape = RoundedCornerShape(20.dp),
                        color = if (smartDndMode == SmartDndMode.OFF) {
                            watsColors.glassSurface
                        } else {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (smartDndMode == SmartDndMode.OFF) watsColors.glassBorder
                            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.40f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_smart_dnd_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "عدم المقاطعة الذكي",
                                tint = if (smartDndMode == SmartDndMode.OFF) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = smartDndMode.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (smartDndMode == SmartDndMode.OFF) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Honest local-mode notice when neither Firestore Cloud nor WebSocket is connected
                AnimatedVisibility(
                    visible = !isCloudBacked &&
                        webSocketStatus.status != WebSocketStatus.CONNECTED &&
                        currentChat != null &&
                        currentChat.chatType != "self"
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("local_mode_chat_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showWebSocketDialog = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Hub,
                                contentDescription = "الوضع المحلي",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "الوضع المحلي: تُحفظ رسائلك على جهازك فقط. اضغط لربط خادم WebSocket للرسائل المباشرة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Messages List
                Box(modifier = Modifier.weight(1f)) {
                    when (messagesState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is UiState.Error -> {
                            Text(
                                text = messagesState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp)
                            )
                        }
                        is UiState.Success -> {
                            val displayedMessages = remember(mainMessages, searchQuery, searchTypeFilter, currentUserId) {
                                val q = searchQuery.trim().lowercase()
                                mainMessages.filter { msg ->
                                    val matchesType = when (searchTypeFilter) {
                                        "media" -> !msg.deleted && (!msg.imageBase64.isNullOrBlank() || msg.audioBase64 != null)
                                        "files" -> !msg.deleted && msg.messageType == "file"
                                        "links" -> !msg.deleted && (msg.text.contains("http", true) || msg.text.contains("#"))
                                        "starred" -> !msg.deleted && currentUserId in msg.starredBy
                                        else -> true
                                    }
                                    val matchesQuery = q.isEmpty() ||
                                        msg.text.lowercase().contains(q) ||
                                        msg.senderName.lowercase().contains(q) ||
                                        msg.pollQuestion.orEmpty().lowercase().contains(q) ||
                                        msg.fileName.orEmpty().lowercase().contains(q) ||
                                        msg.moodCondition.orEmpty().lowercase().contains(q)
                                    matchesType && matchesQuery
                                }
                            }
                            if (displayedMessages.isEmpty()) {
                                Surface(
                                    color = watsColors.glassSurface,
                                    border = BorderStroke(1.dp, watsColors.glassBorder),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp)
                                ) {
                                    Text(
                                        text = if (isChannelReadOnly) {
                                            "لا توجد منشورات في هذه القناة بعد."
                                        } else {
                                            "اكتب رسالتك الأولى أدناه، أو جرّب أيقونة ✨ للمحادثات الذكية!"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("messages_lazy_list")
                                ) {
                                    itemsIndexed(
                                        items = displayedMessages,
                                        key = { _, it -> it.id }
                                    ) { index, msg ->
                                        val currentDayKey = formatMessageDayKey(msg.createdAt)
                                        val previousDayKey = if (index > 0) {
                                            formatMessageDayKey(displayedMessages[index - 1].createdAt)
                                        } else {
                                            null
                                        }
                                        val subRepliesCount = subThreadByParent[msg.id]?.size ?: 0
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                        ) {
                                            if (index == 0 || currentDayKey != previousDayKey) {
                                                DayDividerChip(
                                                    label = formatMessageDayLabel(msg.createdAt)
                                                )
                                            }
                                            MessageBubbleItem(
                                                message = msg,
                                                isMine = msg.senderId == currentUserId,
                                                isGroupOrChannel = currentChat?.chatType == "group" || currentChat?.chatType == "channel",
                                                currentUserId = currentUserId,
                                                memberCount = currentChat?.memberUids?.size ?: 1,
                                                isPlayingAudio = playingAudioId == msg.id,
                                                audioProgress = if (playingAudioId == msg.id) playingAudioProgress else 0f,
                                                audioPlaybackSpeed = audioPlaybackSpeed,
                                                onCycleAudioSpeed = { voicePlayer.cyclePlaybackSpeed() },
                                                subThreadCount = subRepliesCount,
                                                viewedOnceIds = viewedOnceIds,
                                                onMarkViewedOnce = onMarkViewedOnce,
                                                onToggleLike = { onToggleReaction(msg, "❤️") },
                                                onOpenSubThread = { activeSubThreadParent = msg },
                                                onTogglePlayAudio = {
                                                    msg.audioBase64?.let { b64 ->
                                                        voicePlayer.togglePlay(msg.id, b64)
                                                    }
                                                },
                                                onVotePoll = { optIdx -> onVotePoll(msg, optIdx) },
                                                onContactCardClick = onOpenSharedContact,
                                                onUnlockMood = { onUnlockMoodMessage(msg) },
                                                onChooseEnding = { optIdx -> onChooseMessageEnding(msg, optIdx) },
                                                onAdvanceSequence = { onAdvanceMessageSequence(msg) },
                                                onVerifyKeyUnlock = { entered -> onVerifyAndUnlockKeyMessage(msg, entered) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    selectedMessageForMenu = msg
                                                }
                                            )
                                        }
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showScrollToBottom && searchQuery.isBlank(),
                                    enter = scaleIn(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        initialScale = 0.75f
                                    ) + fadeIn(tween(180)),
                                    exit = scaleOut(tween(160), targetScale = 0.75f) + fadeOut(tween(140)),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    SmallFloatingActionButton(
                                        onClick = {
                                            scope.launch {
                                                listState.animateScrollToItem(displayedMessages.lastIndex)
                                            }
                                        },
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("scroll_to_bottom_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "الانتقال إلى أحدث رسالة"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Collapsible Rich Formatting + Silent / View-Once / Schedule / Mini Apps Bar
                AnimatedVisibility(visible = showFormatBar && !isChannelReadOnly) {
                    ComposerFormatBar(
                        silentMode = silentSendMode,
                        viewOnceMode = viewOnceSendMode,
                        onToggleSilent = { silentSendMode = !silentSendMode },
                        onToggleViewOnce = { viewOnceSendMode = !viewOnceSendMode },
                        onWrapToken = { prefix, suffix ->
                            val updated = if (messageText.isBlank()) {
                                "${prefix}نص${suffix}"
                            } else {
                                "$messageText $prefix$suffix"
                            }
                            messageText = updated
                            onComposerChanged(updated)
                        },
                        onOpenSchedule = { showScheduleDialog = true },
                        onOpenMiniApps = { showMiniAppsSheet = true }
                    )
                }

                // One-Tap Smart Quick Replies Strip
                AnimatedVisibility(
                    visible = showQuickReplies && !isChannelReadOnly,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
                ) {
                    val quickReplies = remember(currentChat?.chatType) {
                        if (currentChat?.chatType == "self") {
                            listOf("📌 تذكير مهم", "🛒 قائمة مشتريات", "💡 فكرة جديدة", "📝 ملخص اليوم", "🔗 رابط محفوظ")
                        } else {
                            listOf("تمام ✅", "شكراً لك 🙏", "أكيد 👍", "لاحقاً ⏳", "سأتصل بك 📞", "جاري المتابعة 🚀")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("quick_replies_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickReplies.forEachIndexed { idx, snippet ->
                            Surface(
                                onClick = {
                                    val updated = if (messageText.isBlank()) snippet else "$messageText $snippet"
                                    messageText = updated
                                    onComposerChanged(updated)
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = watsColors.glassSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, watsColors.glassBorder),
                                modifier = Modifier.testTag("quick_reply_chip_$idx")
                            ) {
                                Text(
                                    text = snippet,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Emoji & Sticker Tray (with built-in Sticker Maker trigger)
                AnimatedVisibility(visible = showEmojiTray && !isChannelReadOnly) {
                    EmojiAndStickerTray(
                        customStickers = customStickers,
                        onEmojiClick = { emoji ->
                            messageText += emoji
                            onComposerChanged(messageText)
                        },
                        onSendStickerBase64 = { base64, label ->
                            if (currentChat != null) {
                                onSendSticker(currentChat, base64, label)
                                showEmojiTray = false
                            }
                        },
                        onDeleteCustomSticker = onDeleteCustomSticker,
                        onOpenStickerMaker = {
                            stickerMakerInitialPhoto = null
                            showStickerMaker = true
                        },
                        onOpenPhotoToSticker = {
                            photoToStickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                // Reply Preview Bar
                AnimatedVisibility(visible = replyingTo != null && !isChannelReadOnly) {
                    replyingTo?.let { replyMsg ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .padding(top = 4.dp),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(36.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = replyMsg.senderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = replyMsg.text.ifBlank {
                                            when (replyMsg.messageType) {
                                                "sticker" -> "✨ ملصق"
                                                "audio" -> "🎤 رسالة صوتية"
                                                "poll" -> "📊 ${replyMsg.pollQuestion ?: "استطلاع"}"
                                                "file" -> "📎 ${replyMsg.fileName ?: "ملف"}"
                                                "location" -> "📍 ${replyMsg.locationLabel ?: "موقع"}"
                                                "contact" -> "👤 ${replyMsg.sharedContactName ?: "جهة اتصال"}"
                                                else -> "📷 صورة"
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onSetReplyTarget(null) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد")
                                }
                            }
                        }
                    }
                }

                if (isChannelReadOnly) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .testTag("channel_readonly_banner")
                    ) {
                        Text(
                            text = "هذه قناة بث — يمكن لمشرفي القناة فقط النشر هنا",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    // Composer Row (or Active Voice Recording Row)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (isRecordingAudio) {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            voiceRecorder.release()
                                            isRecordingAudio = false
                                        }
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "إلغاء التسجيل",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "● جارٍ التسجيل ${formatDuration(recordingSeconds)}",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                onClick = {
                                    isRecordingAudio = false
                                    val recorded = voiceRecorder.stopAndEncode()
                                    if (recorded != null && currentChat != null) {
                                        onSendAudio(currentChat, recorded.first, recorded.second)
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("التسجيل قصير جداً أو تعذر حفظ الصوت") }
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("stop_and_send_audio_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "إرسال الرسالة الصوتية",
                                        tint = Color.White
                                    )
                                }
                            }
                        } else {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(26.dp),
                                elevation = 4.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Row 1: Spacious full-width Arabic/RTL message input row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { showEmojiTray = !showEmojiTray },
                                            modifier = Modifier.testTag("composer_emoji_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEmotions,
                                                contentDescription = "إيموجي وملصقات",
                                                tint = if (showEmojiTray) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedTextField(
                                            value = messageText,
                                            onValueChange = {
                                                messageText = it
                                                onComposerChanged(it)
                                            },
                                            placeholder = {
                                                Text(
                                                    text = stringResource(R.string.type_message_hint),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                )
                                            },
                                            maxLines = 4,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color.Transparent,
                                                unfocusedBorderColor = Color.Transparent,
                                                disabledBorderColor = Color.Transparent,
                                                focusedContainerColor = Color.Transparent,
                                                unfocusedContainerColor = Color.Transparent,
                                                disabledContainerColor = Color.Transparent
                                            ),
                                            keyboardOptions = KeyboardOptions(
                                                imeAction = if (enterToSend) ImeAction.Send else ImeAction.Default
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onSend = {
                                                    if (enterToSend && currentChat != null && messageText.isNotBlank()) {
                                                        val decorated = buildString {
                                                            if (silentSendMode) append("🔕 [صامت] ")
                                                            if (viewOnceSendMode) append("👁️ [مرة واحدة] ")
                                                            append(messageText.trim())
                                                        }
                                                        onSendText(currentChat, decorated)
                                                        messageText = ""
                                                        silentSendMode = false
                                                        viewOnceSendMode = false
                                                    }
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("message_composer_input")
                                        )
                                        if (messageText.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    messageText = ""
                                                    onComposerChanged("")
                                                },
                                                modifier = Modifier.testTag("composer_clear_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "مسح النص",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = onPickImage,
                                            enabled = !isSendingImage,
                                            modifier = Modifier.testTag("composer_photo_button")
                                        ) {
                                            if (isSendingImage) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoLibrary,
                                                    contentDescription = "إرسال صورة",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = watsColors.glassBorder.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )

                                    // Row 2: Clean Telegram-style quick tools bar
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { showSmartPicker = true },
                                                enabled = !isSendingImage && currentChat != null,
                                                modifier = Modifier.testTag("smart_composer_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AutoAwesome,
                                                    contentDescription = "المحادثات الذكية",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { showFormatBar = !showFormatBar },
                                                modifier = Modifier.testTag("composer_format_toggle_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.TextFormat,
                                                    contentDescription = "تنسيق النص والأدوات السريعة",
                                                    tint = if (showFormatBar || silentSendMode || viewOnceSendMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { showQuickReplies = !showQuickReplies },
                                                modifier = Modifier.testTag("composer_quick_replies_toggle_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Bolt,
                                                    contentDescription = "ردود سريعة جاهزة",
                                                    tint = if (showQuickReplies) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { showAttachmentSheet = true },
                                                enabled = !isSendingImage && currentChat != null,
                                                modifier = Modifier.testTag("composer_attach_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AttachFile,
                                                    contentDescription = "إرفاق ملف أو استطلاع أو ملصق",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(end = 6.dp)
                                        ) {
                                            if (silentSendMode) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Text(
                                                        text = "صامت",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (viewOnceSendMode) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Text(
                                                        text = "مرة واحدة",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (messageText.length >= 20) {
                                                Text(
                                                    text = "${messageText.length} حرف",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.testTag("composer_char_count")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            AnimatedContent(
                                targetState = messageText.isNotBlank(),
                                transitionSpec = {
                                    (scaleIn(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        initialScale = 0.72f
                                    ) + fadeIn(tween(160))) togetherWith
                                        (scaleOut(tween(120), targetScale = 0.72f) + fadeOut(tween(110)))
                                },
                                label = "sendOrRecordAnim"
                            ) { hasText ->
                                if (hasText) {
                                    Surface(
                                        onClick = {
                                            if (currentChat != null) {
                                                val decorated = buildString {
                                                    if (silentSendMode) append("🔕 [صامت] ")
                                                    if (viewOnceSendMode) append("👁️ [مرة واحدة] ")
                                                    append(messageText.trim())
                                                }
                                                onSendText(currentChat, decorated)
                                                messageText = ""
                                                silentSendMode = false
                                                viewOnceSendMode = false
                                            }
                                        },
                                        enabled = currentChat != null,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondary,
                                        shadowElevation = 3.dp,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .testTag("send_message_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "إرسال",
                                                tint = Color.White
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                if (voiceRecorder.startRecording()) {
                                                    isRecordingAudio = true
                                                } else {
                                                    scope.launch { snackbarHostState.showSnackbar("تعذر بدء تسجيل الصوت على هذا الجهاز") }
                                                }
                                            } else {
                                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        enabled = currentChat != null,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        shadowElevation = 3.dp,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .testTag("record_audio_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Mic,
                                                contentDescription = "تسجيل رسالة صوتية",
                                                tint = Color.White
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

    // Message Long-Press Actions Sheet
    selectedMessageForMenu?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMessageForMenu = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("long_press_reaction_row"),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickReactionEmojis.forEachIndexed { idx, emoji ->
                        val isPicked = msg.reactions[currentUserId] == emoji
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleReaction(msg, emoji)
                                selectedMessageForMenu = null
                            },
                            shape = CircleShape,
                            color = if (isPicked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isPicked) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quick_reaction_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = watsColors.divider)
                ListItem(
                    headlineContent = { Text("رد") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onSetReplyTarget(msg)
                        selectedMessageForMenu = null
                    }
                )
                if (!msg.deleted && availableChats.isNotEmpty()) {
                    ListItem(
                        headlineContent = { Text("إعادة توجيه (Forward)") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            forwardingMessage = msg
                            selectedMessageForMenu = null
                        }
                    )
                }
                if (msg.senderId == currentUserId && !msg.deleted && msg.messageType == "text" && msg.text.isNotBlank()) {
                    ListItem(
                        headlineContent = { Text("تعديل الرسالة") },
                        leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        modifier = Modifier.clickable {
                            editingMessage = msg
                            selectedMessageForMenu = null
                        }
                    )
                }
                if (currentChat != null && !msg.deleted) {
                    val isCurrentlyPinned = currentChat.pinnedMessageId == msg.id
                    ListItem(
                        headlineContent = { Text(if (isCurrentlyPinned) "إلغاء تثبيت الرسالة" else "تثبيت الرسالة في المحادثة") },
                        leadingContent = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onPinMessage(currentChat, if (isCurrentlyPinned) null else msg)
                            selectedMessageForMenu = null
                        }
                    )
                }
                val isStarred = currentUserId in msg.starredBy
                ListItem(
                    headlineContent = { Text(if (isStarred) "إزالة التمييز بنجمة" else "تمييز بنجمة") },
                    leadingContent = { Icon(Icons.Filled.Star, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onToggleStar(msg)
                        selectedMessageForMenu = null
                    }
                )
                if (!msg.deleted && currentChat != null) {
                    ListItem(
                        headlineContent = { Text("بدء محادثة داخل محادثة (نقاش فرعي)") },
                        leadingContent = { Icon(Icons.Filled.Forum, contentDescription = null) },
                        modifier = Modifier
                            .clickable {
                                activeSubThreadParent = msg
                                selectedMessageForMenu = null
                            }
                            .testTag("msg_action_subchat")
                    )
                    ListItem(
                        headlineContent = { Text("إخفاء في صندوق المخفية") },
                        leadingContent = { Icon(Icons.Filled.EnhancedEncryption, contentDescription = null, tint = VaultViolet) },
                        modifier = Modifier
                            .clickable {
                                onToggleVaultHidden(msg, true)
                                selectedMessageForMenu = null
                            }
                            .testTag("msg_action_vault_hide")
                    )
                }
                if (msg.text.isNotBlank() && !msg.deleted) {
                    ListItem(
                        headlineContent = { Text("ترجمة الرسالة فوراً") },
                        leadingContent = { Icon(Icons.Filled.Translate, contentDescription = null) },
                        modifier = Modifier
                            .clickable {
                                translatingMessage = msg
                                selectedMessageForMenu = null
                            }
                            .testTag("msg_action_translate")
                    )
                    ListItem(
                        headlineContent = { Text("نسخ النص") },
                        leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        modifier = Modifier.clickable {
                            clipboard.setText(AnnotatedString(msg.text))
                            selectedMessageForMenu = null
                            scope.launch { snackbarHostState.showSnackbar("تم نسخ الرسالة") }
                        }
                    )
                }
                if (!msg.deleted && !msg.imageBase64.isNullOrBlank() && msg.messageType != "sticker") {
                    ListItem(
                        headlineContent = { Text("تحويل الصورة إلى ملصق ✨") },
                        leadingContent = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier
                            .clickable {
                                val bmp = decodeBase64ToBitmap(msg.imageBase64)
                                selectedMessageForMenu = null
                                if (bmp != null) {
                                    stickerMakerInitialPhoto = bmp
                                    showStickerMaker = true
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("تعذر فتح الصورة لتحويلها إلى ملصق") }
                                }
                            }
                            .testTag("msg_action_convert_to_sticker")
                    )
                }
                if (msg.senderId == currentUserId && !msg.deleted) {
                    ListItem(
                        headlineContent = { Text("حذف لدى الجميع", color = MaterialTheme.colorScheme.error) },
                        leadingContent = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        modifier = Modifier.clickable {
                            onDeleteForEveryone(msg)
                            selectedMessageForMenu = null
                        }
                    )
                }
            }
        }
    }

    if (showAttachmentSheet) {
        AttachmentOptionsSheet(
            onDismiss = { showAttachmentSheet = false },
            onPickPhoto = onPickImage,
            onOpenDoodle = { showDoodleDialog = true },
            onOpenStickerMaker = { showStickerMaker = true },
            onPickFile = onPickFile,
            onOpenPollCreator = { showPollDialog = true },
            onOpenLocationPicker = { showLocationDialog = true },
            onOpenContactPicker = { showContactShareDialog = true }
        )
    }

    if (showDoodleDialog && currentChat != null) {
        DoodleCanvasDialog(
            confirmLabel = "إرسال اللوحة",
            onDismiss = { showDoodleDialog = false },
            onExportImageBase64 = { encoded ->
                onSendDoodleImage(currentChat, encoded)
                showDoodleDialog = false
            }
        )
    }

    if (showStickerMaker) {
        StickerMakerSheet(
            initialPhotoBitmap = stickerMakerInitialPhoto,
            onDismiss = {
                showStickerMaker = false
                stickerMakerInitialPhoto = null
            },
            onStickerCreated = { base64, label, sendNow ->
                onAddCustomSticker(base64, label) {}
                if (sendNow && currentChat != null) {
                    onSendSticker(currentChat, base64, label)
                    showEmojiTray = false
                }
                showStickerMaker = false
                stickerMakerInitialPhoto = null
            }
        )
    }

    if (showPollDialog && currentChat != null) {
        PollCreatorDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { question, options ->
                onSendPoll(currentChat, question, options)
                showPollDialog = false
            }
        )
    }

    if (showLocationDialog && currentChat != null) {
        LocationShareDialog(
            onDismiss = { showLocationDialog = false },
            onRequestGps = { callback ->
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    resolveBestEffortLocation(context, callback) {
                        scope.launch { snackbarHostState.showSnackbar("تعذر تحديد الموقع تلقائياً؛ أدخل العنوان يدوياً") }
                    }
                } else {
                    pendingLocationCallback = callback
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onShareLocation = { label, lat, lng ->
                onSendLocation(currentChat, label, lat, lng)
                showLocationDialog = false
            }
        )
    }

    if (showContactShareDialog && currentChat != null) {
        ContactSharePickerDialog(
            contacts = contacts,
            onDismiss = { showContactShareDialog = false },
            onShareContact = { contact ->
                onSendContactCard(currentChat, contact)
                showContactShareDialog = false
            }
        )
    }

    editingMessage?.let { targetMsg ->
        EditMessageDialog(
            initialText = targetMsg.text,
            onDismiss = { editingMessage = null },
            onConfirmEdit = { newText ->
                onEditMessage(targetMsg, newText)
                editingMessage = null
            }
        )
    }

    forwardingMessage?.let { sourceMsg ->
        ForwardMessageDialog(
            chats = availableChats,
            currentUserId = currentUserId,
            onDismiss = { forwardingMessage = null },
            onForwardToChat = { targetChat ->
                onForwardMessage(targetChat, sourceMsg)
                forwardingMessage = null
            }
        )
    }

    if (showChatInfoSheet && currentChat != null) {
        ChatInfoBottomSheet(
            chat = currentChat,
            messages = messageList,
            contacts = contacts,
            currentUserId = currentUserId,
            onDismiss = { showChatInfoSheet = false },
            onAddMembers = { members -> onAddMembers(currentChat, members) },
            onSetDisappearingTimer = { sec -> onSetDisappearingTimer(currentChat, sec) },
            onClearChat = { onClearChat(currentChat) },
            onCopiedInviteLink = {
                scope.launch { snackbarHostState.showSnackbar("تم نسخ رابط الدعوة") }
            },
            hasCustomWallpaperPhoto = !wallpaperPhotoPath.isNullOrBlank(),
            onPickWallpaperPhoto = {
                showChatInfoSheet = false
                wallpaperPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClearWallpaperPhoto = {
                onClearWallpaperPhoto()
            }
        )
    }

    if (showWebSocketDialog) {
        WebSocketConfigDialog(
            initialUrl = webSocketUrl,
            initialEnabled = webSocketEnabled,
            statusInfo = webSocketStatus,
            onDismiss = { showWebSocketDialog = false },
            onSave = { url, enabled ->
                onSaveWebSocketConfig(url, enabled)
                showWebSocketDialog = false
            }
        )
    }

    if (showSmartPicker) {
        SmartFeaturePickerSheet(
            onDismiss = { showSmartPicker = false },
            onPickMoodDelayed = { showMoodComposer = true },
            onPickMultiEnding = { showMultiEndingComposer = true },
            onPickSequence = { showSequenceComposer = true },
            onPickKeyLocked = { showKeyComposer = true },
            onPickVaultMessage = { specialFlaggedVaultMode = true },
            onPickUrgentMessage = { specialFlaggedVaultMode = false }
        )
    }

    if (showMoodComposer && currentChat != null) {
        MoodDelayedComposerDialog(
            onDismiss = { showMoodComposer = false },
            onSend = { text, mood, delayMins, hideVault ->
                onSendMoodDelayed(currentChat, text, mood, delayMins, hideVault)
                showMoodComposer = false
            }
        )
    }

    if (showMultiEndingComposer && currentChat != null) {
        MultiEndingComposerDialog(
            onDismiss = { showMultiEndingComposer = false },
            onSend = { intro, opts, outs ->
                onSendMultiEnding(currentChat, intro, opts, outs)
                showMultiEndingComposer = false
            }
        )
    }

    if (showSequenceComposer && currentChat != null) {
        SequenceComposerDialog(
            onDismiss = { showSequenceComposer = false },
            onSend = { title, steps ->
                onSendSequence(currentChat, title, steps)
                showSequenceComposer = false
            }
        )
    }

    if (showKeyComposer && currentChat != null) {
        KeyLockedComposerDialog(
            onDismiss = { showKeyComposer = false },
            onSend = { text, hint, key, urgent, hideVault ->
                onSendKeyLocked(currentChat, text, hint, key, urgent, hideVault)
                showKeyComposer = false
            }
        )
    }

    if (specialFlaggedVaultMode != null && currentChat != null) {
        val vaultMode = specialFlaggedVaultMode!!
        SpecialFlaggedComposerDialog(
            isVaultMode = vaultMode,
            onDismiss = { specialFlaggedVaultMode = null },
            onSend = { text ->
                onSendSpecialFlaggedText(currentChat, text, vaultMode, !vaultMode)
                specialFlaggedVaultMode = null
            }
        )
    }

    activeSubThreadParent?.let { parentMsg ->
        if (currentChat != null) {
            SubChatBottomSheet(
                parentMessage = parentMsg,
                subMessages = subThreadByParent[parentMsg.id].orEmpty(),
                currentUserId = currentUserId,
                onDismiss = { activeSubThreadParent = null },
                onSendSubMessage = { subText ->
                    onSendSubThreadMessage(currentChat, parentMsg.id, subText)
                }
            )
        }
    }

    if (showVaultSheet) {
        HiddenVaultBottomSheet(
            vaultMessages = vaultMessages,
            configuredPasscode = vaultPasscode,
            onSetPasscode = onSetVaultPasscode,
            onRestoreMessage = { msg -> onToggleVaultHidden(msg, false) },
            onDismiss = { showVaultSheet = false }
        )
    }

    if (showTimelineArchive) {
        InteractiveTimelineArchiveSheet(
            messages = messageList,
            currentUserId = currentUserId,
            onDismiss = { showTimelineArchive = false },
            onJumpToMessage = { target ->
                val targetIndex = mainMessages.indexOfFirst { it.id == target.id }
                if (targetIndex >= 0) {
                    scope.launch { listState.animateScrollToItem(targetIndex) }
                }
            }
        )
    }

    if (showScheduleDialog && currentChat != null) {
        ScheduledMessageDialog(
            initialText = messageText,
            onDismiss = { showScheduleDialog = false },
            onScheduleSend = { text, delayMins ->
                onSendMoodDelayed(currentChat, text, "رسالة مجدولة ⏰", delayMins, false)
                messageText = ""
                onSaveDraft("")
                showScheduleDialog = false
            }
        )
    }

    translatingMessage?.let { targetMsg ->
        MessageTranslationDialog(
            sourceText = targetMsg.text,
            onDismiss = { translatingMessage = null },
            onCopyResult = {
                scope.launch { snackbarHostState.showSnackbar("تم نسخ الترجمة") }
            }
        )
    }

    if (showMiniAppsSheet) {
        MiniAppsAndBotsSheet(
            userProfile = userProfile,
            onShareOutputToChat = if (currentChat != null) { out ->
                onSendText(currentChat, out)
            } else null,
            onDismiss = { showMiniAppsSheet = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    isGroupOrChannel: Boolean,
    currentUserId: String,
    memberCount: Int,
    isPlayingAudio: Boolean,
    audioProgress: Float,
    audioPlaybackSpeed: Float = 1.0f,
    onCycleAudioSpeed: () -> Unit = {},
    subThreadCount: Int = 0,
    viewedOnceIds: Set<String> = emptySet(),
    onMarkViewedOnce: (String) -> Unit = {},
    onToggleLike: () -> Unit = {},
    onOpenSubThread: () -> Unit = {},
    onTogglePlayAudio: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onContactCardClick: (String, String) -> Unit,
    onUnlockMood: () -> Unit = {},
    onChooseEnding: (Int) -> Unit = {},
    onAdvanceSequence: () -> Unit = {},
    onVerifyKeyUnlock: (String) -> Unit = {},
    onLongClick: () -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    val isSticker = message.messageType == "sticker" && !message.deleted
    val bubbleColor = if (isSticker) {
        Color.Transparent
    } else if (isMine) {
        watsColors.outgoingBubble.copy(alpha = 0.88f)
    } else {
        watsColors.incomingBubble.copy(alpha = 0.86f)
    }
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    }
    val isReadByOthers = message.readBy.any { it != currentUserId } || memberCount <= 1
    val isStarred = currentUserId in message.starredBy

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            border = if (isSticker) {
                null
            } else {
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(watsColors.glassHighlight, watsColors.glassBorder)
                    )
                )
            },
            shadowElevation = if (isSticker) 0.dp else 4.dp,
            modifier = Modifier
                .widthIn(max = 316.dp)
                .combinedClickable(
                    onClick = {},
                    onDoubleClick = if (!message.deleted) onToggleLike else null,
                    onLongClick = onLongClick
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = if (isSticker) 4.dp else 12.dp,
                    vertical = if (isSticker) 2.dp else 8.dp
                )
            ) {
                if (!isMine && isGroupOrChannel && !isSticker) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (!message.replyToText.isNullOrBlank() && !message.deleted) {
                    Surface(
                        color = watsColors.onBubble.copy(alpha = 0.07f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = message.replyToSenderName ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = watsColors.bubbleTimestamp
                                )
                            }
                        }
                    }
                }

                RichMessageBody(
                    message = message,
                    currentUserId = currentUserId,
                    isPlayingAudio = isPlayingAudio,
                    audioProgress = audioProgress,
                    audioPlaybackSpeed = audioPlaybackSpeed,
                    onCycleAudioSpeed = onCycleAudioSpeed,
                    viewedOnceIds = viewedOnceIds,
                    onMarkViewedOnce = onMarkViewedOnce,
                    onTogglePlayAudio = onTogglePlayAudio,
                    onVotePoll = onVotePoll,
                    onContactCardClick = onContactCardClick,
                    onUnlockMood = onUnlockMood,
                    onChooseEnding = onChooseEnding,
                    onAdvanceSequence = onAdvanceSequence,
                    onVerifyKeyUnlock = onVerifyKeyUnlock
                )

                if (subThreadCount > 0 && !message.deleted) {
                    SubChatThreadPill(
                        replyCount = subThreadCount,
                        onClick = onOpenSubThread,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .testTag("subchat_pill_${message.id}")
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.expiresAtMillis != null && !message.deleted) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "رسالة ذاتية الاختفاء",
                            tint = watsColors.bubbleTimestamp,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    if (message.edited && !message.deleted) {
                        Text(
                            text = "معدّلة",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = watsColors.bubbleTimestamp
                        )
                    }
                    if (isStarred) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "مميزة بنجمة",
                            tint = StarGold,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = watsColors.bubbleTimestamp
                    )
                    if (isMine && !message.deleted) {
                        MessageStatusTicks(
                            isRead = isReadByOthers,
                            isDelivered = !message.isPendingWrite,
                            isPending = message.isPendingWrite,
                            tintDefault = watsColors.bubbleTimestamp
                        )
                    }
                }
            }
        }

        if (!message.deleted) {
            val likeCount = message.reactions.values.count { it == "❤️" }
            val isLiked = message.reactions[currentUserId] == "❤️"
            val otherReactions = message.reactions.values.filter { it != "❤️" }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
            ) {
                LiquidGlassLikeAndCommentBar(
                    isLiked = isLiked,
                    likeCount = likeCount,
                    commentCount = subThreadCount,
                    onToggleLike = onToggleLike,
                    onOpenComments = onOpenSubThread,
                    likeTestTag = "msg_like_btn_${message.id}",
                    commentTestTag = "msg_comment_btn_${message.id}"
                )
                if (otherReactions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = watsColors.glassSurface,
                        border = BorderStroke(1.dp, watsColors.glassBorder),
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = otherReactions.distinct().joinToString(" ") +
                                if (otherReactions.size > 1) " ${otherReactions.size}" else "",
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDividerChip(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(16.dp),
            elevation = 3.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
            )
        }
    }
}

private fun resolveDocumentMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment ?: "ملف_مرفق"
    var size = 0L
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
    } catch (_: Exception) {
    }
    return name to size
}

@SuppressLint("MissingPermission")
private fun resolveBestEffortLocation(
    context: Context,
    onResolved: (label: String, lat: Double, lng: Double) -> Unit,
    onUnavailable: () -> Unit
) {
    try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        if (loc != null) {
            onResolved("موقعي الحالي", loc.latitude, loc.longitude)
        } else {
            onUnavailable()
        }
    } catch (_: Exception) {
        onUnavailable()
    }
}
