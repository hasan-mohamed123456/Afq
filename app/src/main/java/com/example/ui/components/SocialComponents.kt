package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatThread
import com.example.data.model.SocialComment
import com.example.data.model.SocialGroup
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

val SocialCategories = listOf("عام", "تقنية", "تصوير", "فيديو", "يوميات", "إبداع")

private val StoryColorPalette = listOf(
    "#0B2559",
    "#1D4ED8",
    "#0284C7",
    "#1E3A8A",
    "#0F172A"
)

@Composable
fun SocialStoriesStrip(
    currentUserId: String,
    userProfile: UserProfile?,
    stories: List<SocialStory>,
    onCreateStory: () -> Unit,
    onOpenStory: (SocialStory) -> Unit,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "add_story_card") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onCreateStory)
                    .padding(vertical = 4.dp)
                    .testTag("add_social_story_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "إضافة قصة",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "قصتي",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(stories, key = { it.id }) { story ->
            val unseen = currentUserId !in story.seenBy
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenStory(story) }
                    .padding(vertical = 4.dp)
                    .testTag("social_story_${story.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.5.dp,
                            brush = if (unseen) {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            } else {
                                Brush.linearGradient(listOf(watsColors.divider, watsColors.divider))
                            },
                            shape = CircleShape
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(
                        name = story.authorName,
                        photoBase64 = story.authorPhotoBase64 ?: userProfile?.takeIf { it.uid == story.authorId }?.photoBase64,
                        size = 52.dp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = story.authorName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SocialPostCard(
    post: SocialPost,
    currentUserId: String,
    onToggleReaction: (SocialPost, String) -> Unit,
    onOpenComments: (SocialPost) -> Unit,
    onOpenShare: (SocialPost) -> Unit,
    onToggleSave: (SocialPost) -> Unit,
    onDeletePost: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    val liked = currentUserId in post.likedBy
    val saved = currentUserId in post.savedBy
    val totalLikes = post.reactionCounts.values.sum().coerceAtLeast(post.likedBy.size.toLong())
    var showReactionBar by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("social_post_card_${post.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, watsColors.divider)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!post.sharedFromTitle.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "🔁 ${post.sharedFromTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(
                    name = post.authorName,
                    photoUrl = post.authorPhotoUrl,
                    photoBase64 = post.authorPhotoBase64,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = when (post.sectionType) {
                                    "media" -> "ألبوم"
                                    "reel" -> "ريل"
                                    else -> "منشور"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val subtitle = buildString {
                        if (post.authorHandle.isNotBlank()) append("@${post.authorHandle}")
                        if (!post.groupName.isNullOrBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("👥 ${post.groupName}")
                        }
                        val formatted = formatChatTimestamp(post.createdAt)
                        if (formatted.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(formatted)
                        }
                    }
                    Text(
                        text = subtitle.ifBlank { post.categoryTag },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (post.authorId == currentUserId && onDeletePost != null) {
                    IconButton(onClick = { onDeletePost(post.id) }) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف المنشور",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (post.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (post.mediaImagesBase64.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                val pagerState = rememberPagerState(pageCount = { post.mediaImagesBase64.size })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.2f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val bmp = remember(post.mediaImagesBase64[page]) {
                            decodeBase64ToBitmap(post.mediaImagesBase64[page])
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "صورة المنشور ${page + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (post.mediaImagesBase64.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${post.mediaImagesBase64.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!post.videoUri.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = "فيديو مرفق",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = post.reelAudioTitle ?: "مقطع فيديو مرفق",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "#${post.categoryTag}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (post.reactionCounts.isNotEmpty() || post.commentCount > 0 || post.shareCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val badges = post.reactionCounts.entries.joinToString("  ") { "${it.key} ${it.value}" }
                    Text(
                        text = if (badges.isNotBlank()) badges else "#${post.categoryTag}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${post.commentCount} تعليق • ${post.shareCount} مشاركة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showReactionBar) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        listOf("❤️", "👍", "🔥", "😮", "👏").forEach { emoji ->
                            TextButton(onClick = {
                                showReactionBar = false
                                onToggleReaction(post, emoji)
                            }) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = watsColors.divider)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onToggleReaction(post, "❤️") },
                    modifier = Modifier.testTag("post_like_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "إعجاب",
                        tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (totalLikes > 0) "$totalLikes" else "أعجبني")
                }

                TextButton(
                    onClick = { showReactionBar = !showReactionBar }
                ) {
                    Text("تفاعل")
                }

                TextButton(
                    onClick = { onOpenComments(post) },
                    modifier = Modifier.testTag("post_comment_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = "التعليقات",
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${post.commentCount}")
                }

                TextButton(
                    onClick = { onOpenShare(post) },
                    modifier = Modifier.testTag("post_share_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "مشاركة",
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("مشاركة")
                }

                IconButton(
                    onClick = { onToggleSave(post) },
                    modifier = Modifier.testTag("post_save_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "حفظ المنشور",
                        tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialCommentsSheet(
    post: SocialPost,
    commentsFlow: Flow<List<SocialComment>>,
    currentUserProfile: UserProfile?,
    onAddComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var commentText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "التعليقات (${comments.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            text = "كن أول من يعلّق على هذا المنشور",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            UserAvatar(
                                name = comment.authorName,
                                photoBase64 = comment.authorPhotoBase64,
                                size = 36.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = comment.authorName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    placeholder = { Text("اكتب تعليقك…") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("social_comment_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (commentText.isNotBlank() && currentUserProfile != null) {
                            onAddComment(commentText)
                            commentText = ""
                        }
                    },
                    modifier = Modifier.testTag("send_social_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "إرسال التعليق",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossSectionShareSheet(
    post: SocialPost,
    currentUserId: String,
    chats: List<ChatThread>,
    onShareToSection: (String) -> Unit,
    onShareAsStory: () -> Unit,
    onShareToChat: (ChatThread) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "مشاركة المنشور عبر أقسام أفق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AssistChip(
                    onClick = { onShareToSection("community") },
                    label = { Text("قسم المجتمع") },
                    leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                    modifier = Modifier.testTag("share_to_community_chip")
                )
                AssistChip(
                    onClick = { onShareToSection("media") },
                    label = { Text("قسم الصور") },
                    leadingIcon = { Icon(Icons.Filled.Collections, contentDescription = null) },
                    modifier = Modifier.testTag("share_to_media_chip")
                )
                AssistChip(
                    onClick = { onShareToSection("reel") },
                    label = { Text("قسم الريلز") },
                    leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                    modifier = Modifier.testTag("share_to_reels_chip")
                )
                AssistChip(
                    onClick = onShareAsStory,
                    label = { Text("إلى قصتي") },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    modifier = Modifier.testTag("share_to_story_chip")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "أو أرسل إلى محادثة في قسم الدردشة:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (chats.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد دردشات متاحة حالياً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(chats, key = { it.id }) { chat ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onShareToChat(chat) }
                                .testTag("share_to_chat_${chat.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = chat.resolveTitle(currentUserId),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "إرسال",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateSocialPostDialog(
    sectionType: String,
    groups: List<SocialGroup>,
    defaultGroup: SocialGroup? = null,
    onDismiss: () -> Unit,
    onPublish: (
        caption: String,
        imagesBase64: List<String>,
        videoUri: String?,
        audioTitle: String?,
        group: SocialGroup?,
        category: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    val selectedImages = remember { mutableStateListOf<String>() }
    var selectedVideoUri by remember { mutableStateOf<String?>(null) }
    var audioTitle by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(defaultGroup) }
    var selectedCategory by remember { mutableStateOf("عام") }
    var selectedMood by remember { mutableStateOf<String?>(null) }
    var locationTag by remember { mutableStateOf("") }
    var showDoodleDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    val encoded = compressUriToBase64(context, uri)
                    if (encoded != null && selectedImages.size < 4) {
                        selectedImages.add(encoded)
                    }
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoUri = uri.toString()
        }
    }

    val title = when (sectionType) {
        "media" -> "نشر ألبوم صور أو فيديو"
        "reel" -> "إنشاء فيديو ريل قصير"
        else -> "منشور جديد في المجتمع"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text(if (sectionType == "reel") "وصف الريل" else "ماذا تود مشاركته؟") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_post_caption_input")
                )

                if (sectionType == "reel") {
                    OutlinedTextField(
                        value = audioTitle,
                        onValueChange = { audioTitle = it },
                        label = { Text("اسم الصوت أو المقطع الموسيقي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = locationTag,
                    onValueChange = { if (it.length <= 60) locationTag = it },
                    label = { Text("📍 الموقع الجغرافي (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("سعيد ✨", "متحمس 🔥", "ممتن 💙", "إبداعي 🎨").forEach { mood ->
                        FilterChip(
                            selected = selectedMood == mood,
                            onClick = { selectedMood = if (selectedMood == mood) null else mood },
                            label = { Text(mood) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sectionType != "reel") {
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("صور (${selectedImages.size}/4)")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (selectedVideoUri != null) "فيديو ✓" else "فيديو")
                    }
                }

                if (sectionType != "reel") {
                    OutlinedButton(
                        onClick = { showDoodleDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_open_doodle_button")
                    ) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ارسم لوحة وإرفاقها (${selectedImages.size}/4)")
                    }
                }

                Text("التصنيف:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SocialCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                if (sectionType == "community" && groups.isNotEmpty()) {
                    Text("النشر داخل مجموعة (اختياري):", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null },
                            label = { Text("الخلاصة العامة") }
                        )
                        groups.forEach { g ->
                            FilterChip(
                                selected = selectedGroup?.id == g.id,
                                onClick = { selectedGroup = g },
                                label = { Text(g.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val enrichedCaption = buildString {
                        val meta = listOfNotNull(
                            selectedMood?.let { "يشعر بـ $it" },
                            locationTag.trim().takeIf { it.isNotEmpty() }?.let { "📍 $it" }
                        )
                        if (meta.isNotEmpty()) {
                            append(meta.joinToString(" • "))
                            if (caption.isNotBlank()) append("\n")
                        }
                        append(caption)
                    }
                    onPublish(
                        enrichedCaption,
                        selectedImages.toList(),
                        selectedVideoUri,
                        audioTitle.takeIf { it.isNotBlank() },
                        selectedGroup,
                        selectedCategory
                    )
                },
                modifier = Modifier.testTag("publish_social_post_button")
            ) {
                Text("نشر الآن")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    if (showDoodleDialog) {
        DoodleCanvasDialog(
            confirmLabel = "إرفاق اللوحة بالمنشور",
            onDismiss = { showDoodleDialog = false },
            onExportImageBase64 = { encoded ->
                if (selectedImages.size < 4) {
                    selectedImages.add(encoded)
                }
                showDoodleDialog = false
            }
        )
    }
}

@Composable
fun CreateSocialStoryDialog(
    onDismiss: () -> Unit,
    onCreateStory: (mediaType: String, text: String, bgHex: String, imageBase64: String?, videoUri: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var bgHex by remember { mutableStateOf(StoryColorPalette.first()) }
    var imageBase64 by remember { mutableStateOf<String?>(null) }
    var videoUri by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                imageBase64 = compressUriToBase64(context, uri)
                videoUri = null
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            videoUri = uri.toString()
            imageBase64 = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قصة جديدة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("نص القصة أو الوصف") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_text_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (imageBase64 != null) "صورة جاهزة ✓" else "اختيار صورة")
                    }
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (videoUri != null) "فيديو جاهز ✓" else "اختيار فيديو")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoryColorPalette.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (bgHex == hex) 3.dp else 1.dp,
                                    color = if (bgHex == hex) MaterialTheme.colorScheme.secondary else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { bgHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val type = when {
                        videoUri != null -> "video"
                        imageBase64 != null -> "image"
                        else -> "text"
                    }
                    onCreateStory(type, text, bgHex, imageBase64, videoUri)
                },
                modifier = Modifier.testTag("publish_story_button")
            ) {
                Text("نشر القصة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun SocialStoryViewerDialog(
    story: SocialStory,
    currentUserId: String,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val bgColor = remember(story.backgroundHex) {
        try {
            Color(android.graphics.Color.parseColor(story.backgroundHex))
        } catch (_: Exception) {
            Color(0xFF0B2559)
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = bgColor,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 560.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    UserAvatar(
                        name = story.authorName,
                        photoBase64 = story.authorPhotoBase64,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.authorName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${story.seenBy.size} مشاهدة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    if (story.authorId == currentUserId) {
                        IconButton(onClick = {
                            onDelete(story.id)
                            onDismiss()
                        }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف القصة", tint = Color.White)
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(top = 56.dp, bottom = 48.dp)
                ) {
                    val bmp = remember(story.imageBase64) {
                        story.imageBase64?.let { decodeBase64ToBitmap(it) }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "صورة القصة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    } else if (!story.videoUri.isNullOrBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(story.videoUri))
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    start()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Text(
                        text = story.text,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Text("إغلاق", color = Color.White)
                }
            }
        }
    }
}
