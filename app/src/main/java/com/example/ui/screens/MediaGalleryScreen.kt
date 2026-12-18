package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ChatThread
import com.example.data.model.SocialComment
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.CreateSocialPostDialog
import com.example.ui.components.CreateSocialStoryDialog
import com.example.ui.components.CrossSectionShareSheet
import com.example.ui.components.SocialCommentsSheet
import com.example.ui.components.SocialPostCard
import com.example.ui.components.SocialStoriesStrip
import com.example.ui.components.SocialStoryViewerDialog
import com.example.ui.components.decodeBase64ToBitmap
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.flow.Flow

@Composable
fun MediaGalleryScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    postsState: UiState<List<SocialPost>>,
    storiesState: UiState<List<SocialStory>>,
    availableChats: List<ChatThread>,
    observeComments: (String) -> Flow<List<SocialComment>>,
    onCreateMediaPost: (
        caption: String,
        imagesBase64: List<String>,
        videoUri: String?,
        category: String
    ) -> Unit,
    onToggleReaction: (SocialPost, String) -> Unit,
    onToggleSave: (SocialPost) -> Unit,
    onAddComment: (SocialPost, String) -> Unit,
    onShareToSection: (SocialPost, String) -> Unit,
    onShareToChat: (SocialPost, ChatThread) -> Unit,
    onDeletePost: (String) -> Unit,
    onCreateStory: (mediaType: String, text: String, bgHex: String, imageBase64: String?, videoUri: String?) -> Unit,
    onMarkStorySeen: (SocialStory) -> Unit,
    onDeleteStory: (String) -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var isGridView by remember { mutableStateOf(false) }
    var showCreateMedia by remember { mutableStateOf(false) }
    var showCreateStory by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<SocialStory?>(null) }
    var inspectingPost by remember { mutableStateOf<SocialPost?>(null) }
    var commentingPost by remember { mutableStateOf<SocialPost?>(null) }
    var sharingPost by remember { mutableStateOf<SocialPost?>(null) }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val mediaPosts = remember(allPosts) {
        allPosts.filter { it.sectionType == "media" || it.mediaImagesBase64.isNotEmpty() }
    }
    val stories = (storiesState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("media_gallery_screen")
    ) {
        Surface(color = watsColors.topBarContainer, tonalElevation = 0.dp) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "الصور والألبومات",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "معرض الصور، الألبومات المتعددة، والقصص المرئية",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreateMedia = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("media_create_album_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ألبوم")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isGridView,
                        onClick = { isGridView = false },
                        label = { Text("العرض التفاعلي") },
                        leadingIcon = { Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("media_mode_feed")
                    )
                    FilterChip(
                        selected = isGridView,
                        onClick = { isGridView = true },
                        label = { Text("شبكة المعرض") },
                        leadingIcon = { Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("media_mode_grid")
                    )
                }
            }
        }

        AnimatedContent(
            targetState = isGridView,
            transitionSpec = {
                (scaleIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialScale = 0.95f
                ) + fadeIn(tween(220))) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "mediaViewModeAnim"
        ) { gridActive ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
        if (gridActive) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(span = { GridItemSpan(3) }) {
                    SocialStoriesStrip(
                        currentUserId = currentUserId,
                        userProfile = userProfile,
                        stories = stories,
                        onCreateStory = { showCreateStory = true },
                        onOpenStory = { st ->
                            onMarkStorySeen(st)
                            viewingStory = st
                        }
                    )
                }
                items(mediaPosts, key = { it.id }) { post ->
                    val bmp = remember(post.mediaImagesBase64.firstOrNull()) {
                        post.mediaImagesBase64.firstOrNull()?.let { decodeBase64ToBitmap(it) }
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { inspectingPost = post }
                            .animateItem()
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = post.caption.ifBlank { "صورة ألبوم" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.secondaryContainer
                                            )
                                        )
                                    )
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = post.caption.ifBlank { "مقطع مرئي" },
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (post.mediaImagesBase64.size > 1) {
                            Icon(
                                imageVector = Icons.Filled.Collections,
                                contentDescription = "ألبوم متعدد الصور",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        } else if (!post.videoUri.isNullOrBlank()) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = "فيديو",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "media_stories") {
                    SocialStoriesStrip(
                        currentUserId = currentUserId,
                        userProfile = userProfile,
                        stories = stories,
                        onCreateStory = { showCreateStory = true },
                        onOpenStory = { st ->
                            onMarkStorySeen(st)
                            viewingStory = st
                        }
                    )
                }

                if (mediaPosts.isEmpty()) {
                    item(key = "empty_media") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, watsColors.divider)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(28.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "معرض الصور والألبومات فارغ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "شارك ألبوم صور متعدد اللقطات أو مقطع فيديو عالي الجودة مع أصدقائك.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(onClick = { showCreateMedia = true }) {
                                    Text("نشر أول ألبوم")
                                }
                            }
                        }
                    }
                } else {
                    items(mediaPosts, key = { it.id }) { post ->
                        SocialPostCard(
                            post = post,
                            currentUserId = currentUserId,
                            onToggleReaction = onToggleReaction,
                            onOpenComments = { commentingPost = it },
                            onOpenShare = { sharingPost = it },
                            onToggleSave = onToggleSave,
                            onDeletePost = onDeletePost,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .animateItem()
                        )
                    }
                }
            }
        }
            }
        }
    }

    if (showCreateMedia) {
        CreateSocialPostDialog(
            sectionType = "media",
            groups = emptyList(),
            onDismiss = { showCreateMedia = false },
            onPublish = { caption, images, videoUri, _, _, category ->
                onCreateMediaPost(caption, images, videoUri, category)
                showCreateMedia = false
            }
        )
    }

    if (showCreateStory) {
        CreateSocialStoryDialog(
            onDismiss = { showCreateStory = false },
            onCreateStory = { mediaType, text, bgHex, img, vid ->
                onCreateStory(mediaType, text, bgHex, img, vid)
                showCreateStory = false
            }
        )
    }

    viewingStory?.let { st ->
        SocialStoryViewerDialog(
            story = st,
            currentUserId = currentUserId,
            onDelete = onDeleteStory,
            onDismiss = { viewingStory = null }
        )
    }

    inspectingPost?.let { post ->
        Dialog(onDismissRequest = { inspectingPost = null }) {
            SocialPostCard(
                post = post,
                currentUserId = currentUserId,
                onToggleReaction = onToggleReaction,
                onOpenComments = {
                    inspectingPost = null
                    commentingPost = it
                },
                onOpenShare = {
                    inspectingPost = null
                    sharingPost = it
                },
                onToggleSave = onToggleSave,
                onDeletePost = {
                    onDeletePost(it)
                    inspectingPost = null
                }
            )
        }
    }

    commentingPost?.let { post ->
        SocialCommentsSheet(
            post = post,
            commentsFlow = observeComments(post.id),
            currentUserProfile = userProfile,
            onAddComment = { txt -> onAddComment(post, txt) },
            onDismiss = { commentingPost = null }
        )
    }

    sharingPost?.let { post ->
        CrossSectionShareSheet(
            post = post,
            currentUserId = currentUserId,
            chats = availableChats,
            onShareToSection = { targetSection ->
                onShareToSection(post, targetSection)
                sharingPost = null
            },
            onShareAsStory = {
                onCreateStory(
                    if (!post.videoUri.isNullOrBlank()) "video" else if (post.mediaImagesBase64.isNotEmpty()) "image" else "text",
                    post.caption.ifBlank { "مشاركة من ${post.authorName}" },
                    "#0B2559",
                    post.mediaImagesBase64.firstOrNull(),
                    post.videoUri
                )
                sharingPost = null
            },
            onShareToChat = { chat ->
                onShareToChat(post, chat)
                sharingPost = null
            },
            onDismiss = { sharingPost = null }
        )
    }
}
