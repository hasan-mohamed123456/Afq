package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatThread
import com.example.data.model.MoodAura
import com.example.data.model.ProfileExtendedInfo
import com.example.data.model.SocialComment
import com.example.data.model.SocialFollow
import com.example.data.model.SocialGroup
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.TimeCapsuleEntry
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.CreateSocialPostDialog
import com.example.ui.components.CrossSectionShareSheet
import com.example.ui.components.EditExtendedProfileDialog
import com.example.ui.components.MadarDigitalPassDialog
import com.example.ui.components.MoodAuraBadge
import com.example.ui.components.MoodAuraSelectorDialog
import com.example.ui.components.ProfessionalInsightsDialog
import com.example.ui.components.SocialCommentsSheet
import com.example.ui.components.SocialPostCard
import com.example.ui.components.TimeCapsuleSheet
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.flow.Flow

@Composable
fun SocialProfileScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    postsState: UiState<List<SocialPost>>,
    groupsState: UiState<List<SocialGroup>>,
    followsState: UiState<List<SocialFollow>>,
    availableChats: List<ChatThread>,
    observeComments: (String) -> Flow<List<SocialComment>>,
    onCreatePost: (
        sectionType: String,
        caption: String,
        imagesBase64: List<String>,
        videoUri: String?,
        audioTitle: String?,
        group: SocialGroup?,
        category: String
    ) -> Unit,
    onToggleReaction: (SocialPost, String) -> Unit,
    onToggleSave: (SocialPost) -> Unit,
    onAddComment: (SocialPost, String) -> Unit,
    onShareToSection: (SocialPost, String) -> Unit,
    onShareAsStory: (SocialPost) -> Unit,
    onShareToChat: (SocialPost, ChatThread) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenSettings: () -> Unit,
    moodAura: MoodAura = MoodAura.CLASSIC,
    moodNote: String = "",
    timeCapsules: List<TimeCapsuleEntry> = emptyList(),
    onSaveMoodAura: (MoodAura, String) -> Unit = { _, _ -> },
    onCreateTimeCapsule: (String, String, Long, String) -> Unit = { _, _, _, _ -> },
    onDeleteTimeCapsule: (String) -> Unit = {},
    onCopyHandle: (String) -> Unit = {},
    storiesState: UiState<List<SocialStory>> = UiState.Success(emptyList()),
    extendedInfo: ProfileExtendedInfo = ProfileExtendedInfo(),
    onUpdateExtendedInfo: (ProfileExtendedInfo) -> Unit = {}
) {
    val watsColors = LocalWatsChatColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var composeSection by remember { mutableStateOf<String?>(null) }
    var commentingPost by remember { mutableStateOf<SocialPost?>(null) }
    var sharingPost by remember { mutableStateOf<SocialPost?>(null) }
    var showMoodDialog by remember { mutableStateOf(false) }
    var showCapsulesSheet by remember { mutableStateOf(false) }
    var showDigitalPass by remember { mutableStateOf(false) }
    var showEditExtendedDialog by remember { mutableStateOf(false) }
    var showInsightsDialog by remember { mutableStateOf(false) }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val follows = (followsState as? UiState.Success)?.data.orEmpty()

    val myPosts = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorId == currentUserId && it.sectionType == "community" }
    }
    val myMedia = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorId == currentUserId && it.sectionType == "media" }
    }
    val myReels = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorId == currentUserId && it.sectionType == "reel" }
    }
    val mySaved = remember(allPosts, currentUserId) {
        allPosts.filter { currentUserId in it.savedBy }
    }

    val followersCount = remember(follows, currentUserId) {
        follows.count { it.targetUid == currentUserId }
    }
    val followingCount = remember(follows, currentUserId) {
        follows.count { it.followerUid == currentUserId }
    }
    val totalMyPosts = remember(allPosts, currentUserId) {
        allPosts.count { it.authorId == currentUserId }
    }

    val displayedPosts = when (selectedTab) {
        0 -> myPosts
        1 -> myMedia
        2 -> myReels
        else -> mySaved
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("social_profile_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "profile_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF060D1E),
                                    Color(0xFF14357A),
                                    Color(0xFF1D4ED8)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ملفي الاجتماعي",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("profile_open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "الإعدادات وإدارة الحساب",
                                    tint = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(3.dp, Color(moodAura.accentHex), CircleShape)
                                    .padding(3.dp)
                            ) {
                                UserAvatar(
                                    name = userProfile?.displayName ?: "حسابي",
                                    photoUrl = userProfile?.photoUrl,
                                    photoBase64 = userProfile?.photoBase64,
                                    size = 68.dp
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile?.displayName?.ifBlank { "مستخدم أفق" } ?: "مستخدم أفق",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                userProfile?.handle?.takeIf { it.isNotBlank() }?.let { handleText ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.AlternateEmail,
                                            contentDescription = null,
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = handleText,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color(0xFF93C5FD)
                                        )
                                    }
                                }
                                userProfile?.about?.takeIf { it.isNotBlank() }?.let { aboutText ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = aboutText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (extendedInfo.isPrivateAccount || extendedInfo.isProfessionalAccount) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (extendedInfo.isPrivateAccount) {
                                            Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.16f)) {
                                                Text("🔒 حساب خاص", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                            }
                                        }
                                        if (extendedInfo.isProfessionalAccount) {
                                            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF38BDF8).copy(alpha = 0.25f)) {
                                                Text("⭐ ${extendedInfo.professionalCategory}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFBAE6FD), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                ProfileStatItem(count = totalMyPosts, label = "منشوراتي")
                                ProfileStatItem(count = followersCount, label = "المتابِعون")
                                ProfileStatItem(count = followingCount, label = "أُتابعهم")
                                ProfileStatItem(count = mySaved.size, label = "المحفوظات")
                            }
                        }
                    }
                }
            }

            item(key = "signature_profile_tools") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodAuraBadge(
                        aura = moodAura,
                        moodNote = moodNote,
                        onClick = { showMoodDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        AssistChip(
                            onClick = { showCapsulesSheet = true },
                            label = { Text("كبسولات الزمن (${timeCapsules.size})") },
                            leadingIcon = { Icon(Icons.Filled.HourglassBottom, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_time_capsules_button")
                        )
                        AssistChip(
                            onClick = { showDigitalPass = true },
                            label = { Text("بطاقتي الرقمية") },
                            leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_digital_pass_button")
                        )
                        AssistChip(
                            onClick = { showMoodDialog = true },
                            label = { Text("تحديث المزاج") },
                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_mood_aura_button")
                        )
                        AssistChip(
                            onClick = { showEditExtendedDialog = true },
                            label = { Text("تعديل المعلومات") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_extended_profile_button")
                        )
                        AssistChip(
                            onClick = { showInsightsDialog = true },
                            label = { Text("الإحصائيات والرؤى") },
                            leadingIcon = { Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_insights_dialog_button")
                        )
                    }

                    val bioParts = listOfNotNull(
                        extendedInfo.work.takeIf { it.isNotBlank() }?.let { "💼 $it" },
                        extendedInfo.education.takeIf { it.isNotBlank() }?.let { "🎓 $it" },
                        extendedInfo.city.takeIf { it.isNotBlank() }?.let { "📍 $it" },
                        extendedInfo.websiteUrl.takeIf { it.isNotBlank() }?.let { "🔗 $it" },
                        extendedInfo.profileSong.takeIf { it.isNotBlank() }?.let { "🎵 $it" }
                    )
                    if (bioParts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bioParts.joinToString("  •  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (extendedInfo.highlights.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            extendedInfo.highlights.forEach { hl ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                ) {
                                    Text(
                                        text = "✨ $hl",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "quick_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    AssistChip(
                        onClick = { composeSection = "community" },
                        label = { Text("منشور") },
                        leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    AssistChip(
                        onClick = { composeSection = "media" },
                        label = { Text("ألبوم") },
                        leadingIcon = { Icon(Icons.Filled.Collections, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    AssistChip(
                        onClick = { composeSection = "reel" },
                        label = { Text("ريل") },
                        leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "profile_tabs") {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("منشورات (${myPosts.size})") },
                        modifier = Modifier.testTag("profile_tab_posts")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("ألبومات (${myMedia.size})") },
                        modifier = Modifier.testTag("profile_tab_media")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("ريلز (${myReels.size})") },
                        modifier = Modifier.testTag("profile_tab_reels")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("محفوظة (${mySaved.size})") },
                        modifier = Modifier.testTag("profile_tab_saved")
                    )
                }
            }

            if (displayedPosts.isEmpty()) {
                item(key = "empty_profile_tab") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, watsColors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when (selectedTab) {
                                    1 -> "لم تنشر ألبومات صور بعد"
                                    2 -> "لم تنشر مقاطع ريلز بعد"
                                    3 -> "لا توجد منشورات محفوظة بعد"
                                    else -> "لم تنشر في المجتمع بعد"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "جميع منشوراتك عبر الأقسام مرتبطة بحسابك الموحد وتظهر هنا فوراً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayedPosts, key = { it.id }) { post ->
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

    composeSection?.let { sec ->
        CreateSocialPostDialog(
            sectionType = sec,
            groups = groups,
            onDismiss = { composeSection = null },
            onPublish = { caption, images, videoUri, audioTitle, group, category ->
                onCreatePost(sec, caption, images, videoUri, audioTitle, group, category)
                composeSection = null
            }
        )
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
                onShareAsStory(post)
                sharingPost = null
            },
            onShareToChat = { chat ->
                onShareToChat(post, chat)
                sharingPost = null
            },
            onDismiss = { sharingPost = null }
        )
    }

    if (showMoodDialog) {
        MoodAuraSelectorDialog(
            currentAura = moodAura,
            currentNote = moodNote,
            onDismiss = { showMoodDialog = false },
            onSave = { newAura, newNote ->
                onSaveMoodAura(newAura, newNote)
                showMoodDialog = false
            }
        )
    }

    if (showCapsulesSheet) {
        TimeCapsuleSheet(
            capsules = timeCapsules,
            onCreateCapsule = onCreateTimeCapsule,
            onDeleteCapsule = onDeleteTimeCapsule,
            onShareUnlockedToCommunity = { capsule ->
                onCreatePost(
                    "community",
                    "⏳ فُتحت كبسولة الزمن الخاصة بي: ${capsule.title}\n\n${capsule.secretText}",
                    emptyList(),
                    null,
                    null,
                    null,
                    "إبداع"
                )
                showCapsulesSheet = false
            },
            onDismiss = { showCapsulesSheet = false }
        )
    }

    if (showDigitalPass) {
        MadarDigitalPassDialog(
            userProfile = userProfile,
            moodAura = moodAura,
            postsCount = totalMyPosts,
            followersCount = followersCount,
            onCopyHandle = onCopyHandle,
            onShareCardToCommunity = { rankLabel ->
                val handle = userProfile?.handle?.ifBlank { "ofuq_member" } ?: "ofuq_member"
                onCreatePost(
                    "community",
                    "🪪 بطاقتي الرقمية في منصة أفق\nالرتبة: $rankLabel\nالحالة الآن: ${moodAura.emoji} ${moodAura.labelAr}\nتواصلوا معي عبر @$handle ✨",
                    emptyList(),
                    null,
                    null,
                    null,
                    "عام"
                )
                showDigitalPass = false
            },
            onDismiss = { showDigitalPass = false }
        )
    }

    if (showEditExtendedDialog) {
        EditExtendedProfileDialog(
            current = extendedInfo,
            onDismiss = { showEditExtendedDialog = false },
            onSave = onUpdateExtendedInfo
        )
    }

    if (showInsightsDialog) {
        ProfessionalInsightsDialog(
            currentUserId = currentUserId,
            posts = allPosts,
            stories = allStories,
            follows = follows,
            onDismiss = { showInsightsDialog = false }
        )
    }
}

@Composable
private fun ProfileStatItem(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFBFDBFE)
        )
    }
}
