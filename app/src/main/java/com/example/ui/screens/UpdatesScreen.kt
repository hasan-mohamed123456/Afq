package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.ChatThread
import com.example.data.model.Contact
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.example.ui.components.LiquidGlassLikeAndCommentBar
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.UserAvatar
import com.example.ui.components.compressUriToBase64
import com.example.ui.components.decodeBase64ToBitmap
import com.example.ui.components.extractVideoThumbnailBase64
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val StatusColorPalette = listOf(
    "#1D4ED8",
    "#0284C7",
    "#7C3AED",
    "#BE185D",
    "#B45309",
    "#0B162C"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    contacts: List<Contact>,
    statusesState: UiState<List<StatusUpdate>>,
    channels: List<ChatThread> = emptyList(),
    isBusy: Boolean,
    showComposerExternal: Boolean,
    onDismissComposerExternal: () -> Unit,
    onOpenComposer: () -> Unit,
    onPostStatus: (UserProfile, String, String, List<Contact>, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onPostRichStatus: (
        profile: UserProfile,
        text: String,
        colorHex: String,
        contacts: List<Contact>,
        mediaType: String,
        mediaBase64: String?,
        videoUri: String?,
        onPosted: () -> Unit
    ) -> Unit = { profile, text, hex, list, _, _, _, done ->
        onPostStatus(profile, text, hex, list, done)
    },
    onReplyToStatus: (UserProfile, StatusUpdate, String) -> Unit = { _, _, _ -> },
    onOpenChannel: (String) -> Unit = {},
    onOpenCreateChannel: () -> Unit = {},
    onMarkSeen: (StatusUpdate) -> Unit,
    onDeleteStatus: (String) -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }
    var likedStatusIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusCommentsMap by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var commentingStatus by remember { mutableStateOf<StatusUpdate?>(null) }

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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.tab_updates),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = watsColors.onTopBar
                )
                IconButton(
                    onClick = onOpenComposer,
                    modifier = Modifier.testTag("updates_add_status_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "إضافة لحظة")
                }
            }
        }

        when (statusesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = statusesState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allStatuses = statusesState.data
                val myStatuses = allStatuses.filter { it.userId == currentUserId }
                val othersStatuses = allStatuses.filter { it.userId != currentUserId }
                val unseenStatuses = othersStatuses.filter { currentUserId !in it.seenBy }
                val seenStatuses = othersStatuses.filter { currentUserId in it.seenBy }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.status_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    // My Status Card
                    item {
                        val latestMine = myStatuses.firstOrNull()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (latestMine != null) {
                                        viewingStatus = latestMine
                                    } else {
                                        onOpenComposer()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("my_status_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                UserAvatar(
                                    name = userProfile?.displayName ?: "حالتي",
                                    photoUrl = userProfile?.photoUrl,
                                    photoBase64 = userProfile?.photoBase64,
                                    hasUnseenStatus = latestMine != null,
                                    size = 54.dp
                                )
                                if (latestMine == null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary)
                                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "أضف حالة",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.my_status),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (latestMine != null) {
                                        val mediaTag = when (latestMine.mediaType) {
                                            "video" -> "🎬 فيديو"
                                            "image" -> "📷 صورة"
                                            else -> "نص"
                                        }
                                        "${myStatuses.size} حالة ($mediaTag) • ${formatChatTimestamp(latestMine.createdAt)}"
                                    } else {
                                        stringResource(R.string.add_status_hint)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onOpenComposer) {
                                Icon(Icons.Filled.Add, contentDescription = "حالة جديدة")
                            }
                        }
                    }

                    if (myStatuses.size > 1) {
                        items(myStatuses, key = { "mine_${it.id}" }) { status ->
                            val isLiked = status.id in likedStatusIds
                            val comments = statusCommentsMap[status.id].orEmpty()
                            StatusRowItem(
                                status = status,
                                isUnseen = false,
                                isLiked = isLiked,
                                likeCount = if (isLiked) 1 else 0,
                                commentCount = comments.size,
                                onToggleLike = {
                                    likedStatusIds = if (isLiked) likedStatusIds - status.id else likedStatusIds + status.id
                                },
                                onOpenComment = { commentingStatus = status },
                                onClick = { viewingStatus = status }
                            )
                        }
                    }

                    if (unseenStatuses.isNotEmpty()) {
                        item {
                            Text(
                                text = "التحديثات الأخيرة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(unseenStatuses, key = { it.id }) { status ->
                            val isLiked = status.id in likedStatusIds
                            val comments = statusCommentsMap[status.id].orEmpty()
                            StatusRowItem(
                                status = status,
                                isUnseen = true,
                                isLiked = isLiked,
                                likeCount = if (isLiked) 1 else 0,
                                commentCount = comments.size,
                                onToggleLike = {
                                    likedStatusIds = if (isLiked) likedStatusIds - status.id else likedStatusIds + status.id
                                },
                                onOpenComment = { commentingStatus = status },
                                onClick = {
                                    onMarkSeen(status)
                                    viewingStatus = status
                                }
                            )
                        }
                    }

                    if (seenStatuses.isNotEmpty()) {
                        item {
                            Text(
                                text = "التحديثات التي تمت مشاهدتها",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(seenStatuses, key = { it.id }) { status ->
                            val isLiked = status.id in likedStatusIds
                            val comments = statusCommentsMap[status.id].orEmpty()
                            StatusRowItem(
                                status = status,
                                isUnseen = false,
                                isLiked = isLiked,
                                likeCount = if (isLiked) 1 else 0,
                                commentCount = comments.size,
                                onToggleLike = {
                                    likedStatusIds = if (isLiked) likedStatusIds - status.id else likedStatusIds + status.id
                                },
                                onOpenComment = { commentingStatus = status },
                                onClick = { viewingStatus = status }
                            )
                        }
                    }

                    if (othersStatuses.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = "ستظهر هنا حالات أصدقائك (صور، فيديو، أو نصوص) خلال آخر 24 ساعة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    // Channels Section (Telegram + WhatsApp Updates blend)
                    item {
                        HorizontalDivider(color = watsColors.divider, modifier = Modifier.padding(top = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "القنوات والاشتراكات",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = onOpenCreateChannel,
                                modifier = Modifier.testTag("updates_create_channel_button")
                            ) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إنشاء قناة")
                            }
                        }
                    }

                    if (channels.isEmpty()) {
                        item {
                            Text(
                                text = "أنشئ قناة لنشر أخبارك ومنشوراتك لجمهورك مباشرة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    } else {
                        items(channels, key = { "ch_${it.id}" }) { ch ->
                            ListItem(
                                headlineContent = { Text(ch.title.ifBlank { "قناة" }) },
                                supportingContent = {
                                    Text(
                                        ch.lastMessageText.ifBlank { ch.description.ifBlank { "${ch.memberUids.size} مشترك" } },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingContent = {
                                    UserAvatar(name = ch.title, isChannel = true, size = 46.dp)
                                },
                                trailingContent = {
                                    Text(
                                        text = "${ch.memberUids.size} مشترك",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                modifier = Modifier.clickable { onOpenChannel(ch.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposerExternal && userProfile != null) {
        StatusComposerSheet(
            isBusy = isBusy,
            onDismiss = onDismissComposerExternal,
            onPublish = { text, hex, mediaType, mediaBase64, videoUri ->
                onPostRichStatus(userProfile, text, hex, contacts, mediaType, mediaBase64, videoUri) {
                    onDismissComposerExternal()
                }
            }
        )
    }

    viewingStatus?.let { status ->
        val isLiked = status.id in likedStatusIds
        StatusViewerDialog(
            status = status,
            isMine = status.userId == currentUserId,
            isLiked = isLiked,
            onToggleLike = {
                likedStatusIds = if (isLiked) likedStatusIds - status.id else likedStatusIds + status.id
            },
            onDismiss = { viewingStatus = null },
            onDelete = {
                onDeleteStatus(status.id)
                viewingStatus = null
            },
            onSendReply = { replyText ->
                statusCommentsMap = statusCommentsMap + (
                    status.id to (statusCommentsMap[status.id].orEmpty() + replyText)
                )
                val p = userProfile
                if (p != null) {
                    onReplyToStatus(p, status, replyText)
                }
                viewingStatus = null
            }
        )
    }

    commentingStatus?.let { target ->
        var commentDraft by remember(target.id) { mutableStateOf("") }
        val comments = statusCommentsMap[target.id].orEmpty()
        ModalBottomSheet(onDismissRequest = { commentingStatus = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "التعليقات على لحظة ${target.authorName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (comments.isEmpty()) {
                    Text(
                        text = "لا توجد تعليقات بعد. كن أول من يعلق!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    comments.forEach { comment ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = comment,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("اكتب تعليقك...") },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moment_comment_input")
                    )
                    Surface(
                        onClick = {
                            val trimmed = commentDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                statusCommentsMap = statusCommentsMap + (
                                    target.id to (statusCommentsMap[target.id].orEmpty() + trimmed)
                                )
                                val p = userProfile
                                if (p != null && target.userId != currentUserId) {
                                    onReplyToStatus(p, target, trimmed)
                                }
                                commentDraft = ""
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("moment_comment_send")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال التعليق", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRowItem(
    status: StatusUpdate,
    isUnseen: Boolean,
    isLiked: Boolean = false,
    likeCount: Int = 0,
    commentCount: Int = 0,
    onToggleLike: () -> Unit = {},
    onOpenComment: () -> Unit = {},
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        selected = isUnseen,
        elevation = if (isUnseen) 6.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = status.authorName,
                    photoUrl = status.authorPhotoUrl,
                    hasUnseenStatus = isUnseen,
                    size = 50.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = status.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val prefix = when (status.mediaType) {
                        "video" -> "🎬 فيديو • "
                        "image" -> "📷 صورة • "
                        else -> ""
                    }
                    Text(
                        text = "${formatChatTimestamp(status.createdAt)} • $prefix${status.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LiquidGlassLikeAndCommentBar(
                isLiked = isLiked,
                likeCount = likeCount,
                commentCount = commentCount,
                onToggleLike = onToggleLike,
                onOpenComments = onOpenComment,
                likeTestTag = "moment_like_btn_${status.id}",
                commentTestTag = "moment_comment_btn_${status.id}"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusComposerSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (text: String, hex: String, mediaType: String, mediaBase64: String?, videoUri: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusMode by remember { mutableStateOf("text") }
    var statusText by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf(StatusColorPalette.first()) }
    var mediaBase64 by remember { mutableStateOf<String?>(null) }
    var pickedVideoUri by remember { mutableStateOf<String?>(null) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val b64 = compressUriToBase64(context, uri)
                if (b64 != null) {
                    statusMode = "image"
                    mediaBase64 = b64
                    pickedVideoUri = null
                    mediaError = null
                } else {
                    mediaError = "تعذر معالجة الصورة المختارة"
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val thumb = extractVideoThumbnailBase64(context, uri)
                statusMode = "video"
                mediaBase64 = thumb
                pickedVideoUri = uri.toString()
                mediaError = null
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "إنشاء حالة جديدة (نص / صورة / فيديو)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Media Type Mode Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusMode == "text",
                    onClick = {
                        statusMode = "text"
                        mediaBase64 = null
                        pickedVideoUri = null
                    },
                    label = { Text("نص") },
                    leadingIcon = { Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("status_mode_text")
                )
                FilterChip(
                    selected = statusMode == "image",
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    label = { Text("صورة") },
                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("status_mode_image")
                )
                FilterChip(
                    selected = statusMode == "video",
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    label = { Text("فيديو") },
                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("status_mode_video")
                )
            }

            if (mediaError != null) {
                Text(
                    text = mediaError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Preview Card
            Surface(
                color = parseHexColor(selectedHex),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val bmp = remember(mediaBase64) { mediaBase64?.let { decodeBase64ToBitmap(it) } }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "معاينة الوسائط",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                        )
                    }
                    if (statusMode == "video") {
                        Icon(
                            imageVector = Icons.Filled.PlayCircleFilled,
                            contentDescription = "فيديو الحالة",
                            tint = Color.White,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                    if (statusMode == "text" || statusText.isNotBlank()) {
                        Text(
                            text = statusText.ifBlank { "اكتب ما يدور في ذهنك..." },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(if (statusMode == "text") Alignment.Center else Alignment.BottomCenter)
                                .padding(16.dp)
                        )
                    }
                }
            }

            if (statusMode == "text") {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatusColorPalette.forEach { hex ->
                        val selected = selectedHex == hex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedHex = hex }
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val type = if (statusMode == "video") {
                                ActivityResultContracts.PickVisualMedia.VideoOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            }
                            if (statusMode == "video") {
                                videoPicker.launch(PickVisualMediaRequest(type))
                            } else {
                                imagePicker.launch(PickVisualMediaRequest(type))
                            }
                        }
                    ) {
                        Text(if (statusMode == "video") "اختيار فيديو آخر" else "اختيار صورة أخرى")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = statusText,
                onValueChange = { if (it.length <= 500) statusText = it },
                label = { Text(if (statusMode == "text") "نص الحالة" else "تعليق على الحالة (اختياري)") },
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_text_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            val canPublish = when (statusMode) {
                "text" -> statusText.isNotBlank()
                "image" -> !mediaBase64.isNullOrBlank()
                "video" -> !pickedVideoUri.isNullOrBlank() || !mediaBase64.isNullOrBlank()
                else -> false
            }

            Button(
                onClick = {
                    val caption = statusText.ifBlank {
                        if (statusMode == "video") "حالة فيديو" else "حالة مصورة"
                    }
                    onPublish(caption, selectedHex, statusMode, mediaBase64, pickedVideoUri)
                },
                enabled = !isBusy && canPublish,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("publish_status_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("نشر الحالة")
                }
            }
        }
    }
}

@Composable
private fun StatusViewerDialog(
    status: StatusUpdate,
    isMine: Boolean,
    isLiked: Boolean = false,
    onToggleLike: () -> Unit = {},
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSendReply: (String) -> Unit
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }

    LaunchedEffect(status.id) {
        val totalMs = if (status.mediaType == "video") 12000L else 6000L
        val steps = 100
        val stepDelay = totalMs / steps
        for (i in 1..steps) {
            delay(stepDelay)
            if (replyText.isNotEmpty()) continue
            progress = i / steps.toFloat()
        }
        if (replyText.isEmpty()) {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(parseHexColor(status.backgroundColorHex))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = status.authorName,
                        photoUrl = status.authorPhotoUrl,
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = status.authorName,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = formatChatTimestamp(status.createdAt),
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "حذف الحالة",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "إغلاق",
                            tint = Color.White
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when (status.mediaType) {
                        "video" -> {
                            val thumbBmp = remember(status.mediaBase64) {
                                status.mediaBase64?.let { decodeBase64ToBitmap(it) }
                            }
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = "معاينة الفيديو",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }
                            if (!status.videoUri.isNullOrBlank()) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            try {
                                                val ctrl = MediaController(ctx)
                                                ctrl.setAnchorView(this)
                                                setMediaController(ctrl)
                                                setVideoURI(Uri.parse(status.videoUri))
                                                setOnPreparedListener { mp ->
                                                    mp.isLooping = true
                                                    start()
                                                }
                                                setOnErrorListener { _, _, _ -> true }
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }
                            if (status.text.isNotBlank()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = status.text,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        "image" -> {
                            val bmp = remember(status.mediaBase64) {
                                status.mediaBase64?.let { decodeBase64ToBitmap(it) }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = status.text,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                    )
                                }
                                if (status.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = status.text,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = status.text,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (!isMine) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("رد على الحالة...", color = Color.White.copy(alpha = 0.7f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("status_reply_input")
                        )
                        Surface(
                            onClick = onToggleLike,
                            shape = CircleShape,
                            color = if (isLiked) Color(0xFFFF3B6B) else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("status_viewer_like_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "إعجاب باللحظة",
                                    tint = Color.White
                                )
                            }
                        }
                        Surface(
                            onClick = { if (replyText.isNotBlank()) onSendReply(replyText) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_status_reply_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال التعليق",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${status.seenBy.size} مشاهدة",
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

private fun parseHexColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF1D4ED8)
    }
}
