package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectedDeviceSession
import com.example.data.model.MarketplaceItem
import com.example.data.model.PrivacyAudience
import com.example.data.model.ProfileExtendedInfo
import com.example.data.model.SocialEventItem
import com.example.data.model.SocialFollow
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.UnifiedPrivacyConfig
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalWatsChatColors

// 1. EXTENDED PROFILE DIALOG (Facebook + Instagram bio/links/highlights/mode)
@Composable
fun EditExtendedProfileDialog(
    current: ProfileExtendedInfo,
    onDismiss: () -> Unit,
    onSave: (ProfileExtendedInfo) -> Unit
) {
    var work by remember(current) { mutableStateOf(current.work) }
    var education by remember(current) { mutableStateOf(current.education) }
    var city by remember(current) { mutableStateOf(current.city) }
    var website by remember(current) { mutableStateOf(current.websiteUrl) }
    var song by remember(current) { mutableStateOf(current.profileSong) }
    var highlightsText by remember(current) { mutableStateOf(current.highlights.joinToString("، ")) }
    var isPrivate by remember(current) { mutableStateOf(current.isPrivateAccount) }
    var isPro by remember(current) { mutableStateOf(current.isProfessionalAccount) }
    var proCategory by remember(current) { mutableStateOf(current.professionalCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل المعلومات والملف الموحد") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { OutlinedTextField(value = work, onValueChange = { work = it }, label = { Text("العمل / الوظيفة") }, leadingIcon = { Icon(Icons.Filled.Work, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = education, onValueChange = { education = it }, label = { Text("التعليم / الجامعة") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("المدينة / السكن") }, leadingIcon = { Icon(Icons.Filled.LocationCity, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("رابط الموقع أو الحساب الخارجي") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = song, onValueChange = { song = it }, label = { Text("أغنية أو صوت الملف الشخصي") }, leadingIcon = { Icon(Icons.Filled.MusicNote, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = highlightsText, onValueChange = { highlightsText = it }, label = { Text("أبرز القصص (مفصولة بفاصلة)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("حساب خاص (المتابعة بموافقة)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("حساب احترافي / منشئ محتوى", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isPro, onCheckedChange = { isPro = it })
                    }
                }
                if (isPro) {
                    item { OutlinedTextField(value = proCategory, onValueChange = { proCategory = it }, label = { Text("فئة الحساب الاحترافي") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val highlights = highlightsText.split("،", ",").map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                    onSave(
                        ProfileExtendedInfo(
                            work = work.trim(),
                            education = education.trim(),
                            city = city.trim(),
                            websiteUrl = website.trim(),
                            profileSong = song.trim(),
                            highlights = highlights,
                            isPrivateAccount = isPrivate,
                            isProfessionalAccount = isPro,
                            professionalCategory = proCategory.trim().ifBlank { "صانع محتوى" }
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_extended_profile_button")
            ) {
                Text("حفظ التغييرات")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

// 2. CREATOR & CHANNEL INSIGHTS DIALOG
@Composable
fun ProfessionalInsightsDialog(
    currentUserId: String,
    posts: List<SocialPost>,
    stories: List<SocialStory>,
    follows: List<SocialFollow>,
    onDismiss: () -> Unit
) {
    val myPosts = remember(posts, currentUserId) { posts.filter { it.authorId == currentUserId } }
    val myStories = remember(stories, currentUserId) { stories.filter { it.authorId == currentUserId } }
    val totalReactions = myPosts.sumOf { p -> p.reactionCounts.values.sum().coerceAtLeast(p.likedBy.size.toLong()) }
    val totalComments = myPosts.sumOf { it.commentCount }
    val totalShares = myPosts.sumOf { it.shareCount }
    val totalStoryViews = myStories.sumOf { it.seenBy.size }
    val followers = follows.count { it.targetUid == currentUserId }
    val estimatedReach = (myPosts.size * 42) + (totalReactions * 5) + (totalComments * 8) + totalStoryViews + (followers * 12)
    val bestSection = myPosts.groupBy { it.sectionType }.maxByOrNull { it.value.size }?.key?.let {
        when (it) {
            "media" -> "الألبومات والصور"
            "reel" -> "الريلز القصيرة"
            else -> "منشورات المجتمع"
        }
    } ?: "لم يحدد بعد"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("الإحصائيات والرؤى")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InsightMetricRow("الوصول التقديري", "$estimatedReach مشاهدة")
                InsightMetricRow("إجمالي التفاعلات", "${totalReactions + totalComments + totalShares} تفاعل")
                InsightMetricRow("مشاهدات القصص", "$totalStoryViews مشاهدة")
                InsightMetricRow("عدد المتابعين", "$followers متابع")
                InsightMetricRow("إجمالي المنشورات", "${myPosts.size} منشور")
                InsightMetricRow("القسم الأكثر نشاطاً", bestSection)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun InsightMetricRow(label: String, value: String) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// 3. FACEBOOK EVENTS & MARKETPLACE SHEET
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsAndMarketplaceSheet(
    userName: String,
    events: List<SocialEventItem>,
    marketplaceItems: List<MarketplaceItem>,
    onAddEvent: (title: String, date: String, location: String) -> Unit,
    onToggleRsvp: (eventId: String, status: String) -> Unit,
    onAddMarketplaceItem: (title: String, price: String, city: String, category: String) -> Unit,
    onToggleSavedItem: (String) -> Unit,
    onShareToCommunity: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("events_marketplace_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("الفعاليات والسوق الموحد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("events_marketplace_add_button")) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (activeTab == 0) "فعالية" else "إعلان")
                }
            }

            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, icon = { Icon(Icons.Filled.Event, null) }, text = { Text("الفعاليات (${events.size})") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, icon = { Icon(Icons.Filled.Storefront, null) }, text = { Text("السوق (${marketplaceItems.size})") })
            }

            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeTab == 0) {
                    if (events.isEmpty()) {
                        item { Text("لا توجد فعاليات حالياً. أنشئ أول فعالية ودعُ أصدقاءك!", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
                    } else {
                        items(events, key = { it.id }) { evt ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, watsColors.divider)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(evt.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("📅 ${evt.dateLabel} • 📍 ${evt.location} • ${evt.attendeeCount} مشارك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(selected = evt.rsvpStatus == "going", onClick = { onToggleRsvp(evt.id, if (evt.rsvpStatus == "going") "none" else "going") }, label = { Text("سأحضر ✓") })
                                        FilterChip(selected = evt.rsvpStatus == "interested", onClick = { onToggleRsvp(evt.id, if (evt.rsvpStatus == "interested") "none" else "interested") }, label = { Text("مهتم ★") })
                                        TextButton(onClick = { onShareToCommunity("📅 فعالية: ${evt.title}\nالموعد: ${evt.dateLabel}\nالمكان: ${evt.location}") }) { Text("مشاركة") }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (marketplaceItems.isEmpty()) {
                        item { Text("لا توجد إعلانات في السوق حالياً. أضف منتجاً للبيع!", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
                    } else {
                        items(marketplaceItems, key = { it.id }) { item ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, watsColors.divider)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("💰 ${item.priceLabel} • 📍 ${item.city} • ${item.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        Text("البائع: ${item.sellerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onShareToCommunity("🛍️ معروض في السوق: ${item.title}\nالسعر: ${item.priceLabel}\nالمدينة: ${item.city}") }) { Text("نشر") }
                                    IconButton(onClick = { onToggleSavedItem(item.id) }) {
                                        Icon(if (item.saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = "حفظ الإعلان")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var f1 by remember { mutableStateOf("") }
        var f2 by remember { mutableStateOf("") }
        var f3 by remember { mutableStateOf("") }
        var f4 by remember { mutableStateOf("إلكترونيات") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (activeTab == 0) "إنشاء فعالية جديدة" else "إضافة إعلان في السوق") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text(if (activeTab == 0) "عنوان الفعالية" else "اسم المنتج") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text(if (activeTab == 0) "التاريخ والوقت" else "السعر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text(if (activeTab == 0) "المكان أو الرابط" else "المدينة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (activeTab == 1) {
                        OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text("التصنيف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (activeTab == 0) onAddEvent(f1, f2, f3)
                        else onAddMarketplaceItem(f1, f2, f3, f4)
                        showCreateDialog = false
                    },
                    enabled = f1.isNotBlank()
                ) { Text("نشر") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") } }
        )
    }
}

// 4. COMPREHENSIVE PRIVACY & SECURITY HUB
@Composable
fun ComprehensivePrivacyDialog(
    current: UnifiedPrivacyConfig,
    onDismiss: () -> Unit,
    onSave: (UnifiedPrivacyConfig) -> Unit
) {
    var cfg by remember(current) { mutableStateOf(current) }
    var keywordsText by remember(current) { mutableStateOf(current.blockedKeywords.joinToString("، ")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("مركز الخصوصية والأمان")
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { AudienceSelectorRow("من يرى رقم الهاتف", cfg.phoneVisibility) { cfg = cfg.copy(phoneVisibility = it) } }
                item { AudienceSelectorRow("من يرى الصورة الشخصية", cfg.profilePhotoVisibility) { cfg = cfg.copy(profilePhotoVisibility = it) } }
                item { AudienceSelectorRow("من يستطيع الاتصال بك", cfg.callsAllowedFrom) { cfg = cfg.copy(callsAllowedFrom = it) } }
                item { AudienceSelectorRow("من يضيفك للمجموعات", cfg.groupsAddAllowedFrom) { cfg = cfg.copy(groupsAddAllowedFrom = it) } }
                item { AudienceSelectorRow("خصوصية القصص", cfg.storiesVisibility) { cfg = cfg.copy(storiesVisibility = it) } }

                item { HorizontalDivider() }
                item { PrivacySwitchRow("كتم المتصلين المجهولين", cfg.muteUnknownCallers) { cfg = cfg.copy(muteUnknownCallers = it) } }
                item { PrivacySwitchRow("حماية عنوان IP في المكالمات", cfg.protectCallIp) { cfg = cfg.copy(protectCallIp = it) } }
                item { PrivacySwitchRow("التحقق بخطوتين (2FA)", cfg.twoFactorEnabled) { cfg = cfg.copy(twoFactorEnabled = it) } }
                item { PrivacySwitchRow("مفاتيح المرور (Passkeys)", cfg.passkeyEnabled) { cfg = cfg.copy(passkeyEnabled = it) } }
                item { PrivacySwitchRow("إخفاء قائمة الأعضاء في المجموعات", cfg.hideMemberListInGroups) { cfg = cfg.copy(hideMemberListInGroups = it) } }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("الحذف التلقائي للحساب عند الخمول:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf(0 to "معطّل", 3 to "3 أشهر", 6 to "6 أشهر", 12 to "سنة").forEach { (m, label) ->
                                FilterChip(selected = cfg.autoDeleteInactiveMonths == m, onClick = { cfg = cfg.copy(autoDeleteInactiveMonths = m) }, label = { Text(label) })
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = keywordsText,
                        onValueChange = { keywordsText = it },
                        label = { Text("فلتر الكلمات المخفية (مفصولة بفاصلة)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val words = keywordsText.split("،", ",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(cfg.copy(blockedKeywords = words))
                    onDismiss()
                },
                modifier = Modifier.testTag("save_unified_privacy_button")
            ) { Text("حفظ الإعدادات") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun AudienceSelectorRow(label: String, selected: PrivacyAudience, onSelect: (PrivacyAudience) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            PrivacyAudience.entries.forEach { aud ->
                FilterChip(selected = selected == aud, onClick = { onSelect(aud) }, label = { Text(aud.labelAr) })
            }
        }
    }
}

@Composable
private fun PrivacySwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// 5. DEVICES, STORAGE & DATA EXPORT DIALOG
@Composable
fun DevicesStorageAndExportDialog(
    devices: List<ConnectedDeviceSession>,
    userProfile: UserProfile?,
    customStickersCount: Int,
    onTerminateOtherSessions: () -> Unit,
    onLinkNewDevice: (name: String, platform: String) -> Unit,
    onClearCache: () -> Unit,
    onExportDataCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var newDeviceName by remember { mutableStateOf("") }
    var cacheCleared by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الأجهزة والتخزين والبيانات") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { Text("الأجهزة والجلسات المتصلة (${devices.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
                items(devices, key = { it.id }) { dev ->
                    ListItem(
                        headlineContent = { Text(dev.deviceName) },
                        supportingContent = { Text("${dev.platform} • ${dev.lastActiveLabel}") },
                        leadingContent = {
                            Icon(if (dev.isCurrent) Icons.Filled.PhoneAndroid else Icons.Filled.Computer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                }
                if (devices.any { !it.isCurrent }) {
                    item {
                        OutlinedButton(onClick = onTerminateOtherSessions, modifier = Modifier.fillMaxWidth()) {
                            Text("إنهاء جميع الجلسات الأخرى", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newDeviceName, onValueChange = { newDeviceName = it }, label = { Text("ربط جهاز (مثال: حاسوب العمل)") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (newDeviceName.isNotBlank()) {
                                onLinkNewDevice(newDeviceName, "Desktop • أفق")
                                newDeviceName = ""
                            }
                        }, modifier = Modifier.height(48.dp)) { Text("ربط") }
                    }
                }

                item { HorizontalDivider() }
                item { Text("إدارة التخزين المؤقت:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
                item {
                    OutlinedButton(
                        onClick = {
                            cacheCleared = true
                            onClearCache()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (cacheCleared) "تم تفريغ الذاكرة المؤقتة (0 MB)" else "تنظيف الذاكرة المؤقتة والوسائط")
                    }
                }

                item {
                    Button(
                        onClick = {
                            val exportJson = """
                                {"app":"أفق","uid":"${userProfile?.uid.orEmpty()}","name":"${userProfile?.displayName.orEmpty()}","handle":"${userProfile?.handle.orEmpty()}","stickersCount":$customStickersCount,"connectedDevices":${devices.size}}
                            """.trimIndent()
                            clipboard.setText(AnnotatedString(exportJson))
                            onExportDataCopied()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نسخ وتصدير ملخص بيانات حسابي")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}
