package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.ConnectedDeviceSession
import com.example.data.model.ThemeMode
import com.example.data.model.UnifiedPrivacyConfig
import com.example.data.model.UserProfile
import com.example.data.model.TurnServerConfig
import com.example.data.network.WebSocketStatus
import com.example.data.network.WebSocketStatusInfo
import com.example.ui.components.ComprehensivePrivacyDialog
import com.example.ui.components.DevicesStorageAndExportDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.compressAvatarToBase64
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndProfileScreen(
    userProfile: UserProfile?,
    themeMode: ThemeMode,
    chatWallpaper: ChatWallpaperPreset = ChatWallpaperPreset.CLASSIC,
    readReceiptsEnabled: Boolean,
    enterToSend: Boolean,
    lastSeenVisible: Boolean = true,
    hidePreviewWhenLocked: Boolean = false,
    hasAppLockPin: Boolean = false,
    customStickersCount: Int = 0,
    webSocketUrl: String = "",
    webSocketEnabled: Boolean = false,
    webSocketStatus: WebSocketStatusInfo = WebSocketStatusInfo(),
    turnServerConfig: TurnServerConfig = TurnServerConfig(),
    isCloudBacked: Boolean = true,
    isBusy: Boolean,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeChatWallpaper: (ChatWallpaperPreset) -> Unit = {},
    hasGlobalWallpaperPhoto: Boolean = false,
    onPickGlobalWallpaperPhoto: (android.net.Uri) -> Unit = {},
    onClearGlobalWallpaperPhoto: () -> Unit = {},
    onToggleReadReceipts: (Boolean) -> Unit,
    onToggleEnterToSend: (Boolean) -> Unit,
    onToggleLastSeen: (Boolean) -> Unit = {},
    onToggleHidePreview: (Boolean) -> Unit = {},
    onSetAppLockPin: (String?) -> Unit = {},
    onOpenStickerStudio: () -> Unit = {},
    onSaveWebSocketConfig: (url: String, enabled: Boolean) -> Unit = { _, _ -> },
    onSaveTurnServerConfig: (TurnServerConfig) -> Unit = {},
    onUpdateProfile: (UserProfile, String, String, String, String?, () -> Unit) -> Unit,
    onCopyHandle: (String) -> Unit,
    onSignOutClick: () -> Unit,
    onBack: (() -> Unit)? = null,
    unifiedPrivacyConfig: UnifiedPrivacyConfig = UnifiedPrivacyConfig(),
    connectedDevices: List<ConnectedDeviceSession> = emptyList(),
    onUpdateUnifiedPrivacy: (UnifiedPrivacyConfig) -> Unit = {},
    onTerminateOtherSessions: () -> Unit = {},
    onLinkNewDevice: (String, String) -> Unit = { _, _ -> },
    onClearCache: () -> Unit = {},
    onExportDataCopied: () -> Unit = {},
    onOpenMiniApps: () -> Unit = {},
    onLinkGoogleCloudClick: (() -> Unit)? = null,
    onLinkGoogleWebOAuthClick: (() -> Unit)? = null
) {
    val watsColors = LocalWatsChatColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showWebSocketDialog by remember { mutableStateOf(false) }
    var showTurnServerDialog by remember { mutableStateOf(false) }
    var showComprehensivePrivacyDialog by remember { mutableStateOf(false) }
    var showDevicesStorageDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.tab_settings),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = watsColors.topBarContainer)
        )
        HorizontalDivider(color = watsColors.divider, thickness = 0.7.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            // Profile Header Card
            item {
                if (userProfile != null) {
                    Surface(
                        tonalElevation = 1.dp,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clickable { showEditProfileDialog = true }
                            .testTag("edit_profile_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = userProfile.displayName,
                                photoUrl = userProfile.photoUrl,
                                photoBase64 = userProfile.photoBase64,
                                isOnline = true,
                                size = 64.dp
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile.displayName,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = userProfile.about,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!userProfile.phoneNumber.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Phone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = userProfile.phoneNumber,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "@${userProfile.handle}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier.testTag("edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "تعديل الملف الشخصي",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Copy Handle Card
                    ListItem(
                        headlineContent = { Text("نسخ معرّف التواصل الخاص بك") },
                        supportingContent = { Text("@${userProfile.handle} — أرسله لأصدقائك لإضافتك") },
                        leadingContent = {
                            Icon(
                                Icons.Filled.AlternateEmail,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingContent = {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(userProfile.handle))
                                    onCopyHandle(userProfile.handle)
                                },
                                modifier = Modifier.testTag("copy_handle_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ")
                            }
                        },
                        modifier = Modifier.clickable {
                            clipboard.setText(AnnotatedString(userProfile.handle))
                            onCopyHandle(userProfile.handle)
                        }
                    )
                    HorizontalDivider(color = watsColors.divider)
                }
            }

            if (!isCloudBacked && onLinkGoogleCloudClick != null) {
                item {
                    ListItem(
                        headlineContent = { Text("ربط حساب Google للمراسلة الأونلاين") },
                        supportingContent = { Text("تفعيل المزامنة السحابية مع Firestore للتواصل مع الآخرين على أي هاتف") },
                        leadingContent = {
                            Icon(
                                Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier
                            .clickable(onClick = onLinkGoogleCloudClick)
                            .testTag("upgrade_google_sync_button")
                    )
                    if (onLinkGoogleWebOAuthClick != null) {
                        ListItem(
                            headlineContent = { Text("ربط Google عبر المتصفح (بديل موثوق)") },
                            supportingContent = { Text("استخدم هذا الخيار إذا لم تفتح نافذة Google السريعة على هاتفك") },
                            leadingContent = {
                                Icon(
                                    Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            modifier = Modifier
                                .clickable(onClick = onLinkGoogleWebOAuthClick)
                                .testTag("upgrade_google_web_oauth_button")
                        )
                    }
                    HorizontalDivider(color = watsColors.divider)
                }
            }

            item {
                // Sticker Maker Studio
                ListItem(
                    headlineContent = { Text("صانع الملصقات المدمج") },
                    supportingContent = {
                        Text(
                            if (customStickersCount > 0) "لديك $customStickersCount ملصق مخصص محفوظ في حزمتك"
                            else "صمّم ملصقاتك الخاصة من صورك أو مع نصوص وإيموجي"
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable(onClick = onOpenStickerStudio)
                        .testTag("settings_sticker_studio_item")
                )

                // App Lock PIN
                ListItem(
                    headlineContent = { Text("قفل التطبيق برمز PIN") },
                    supportingContent = {
                        Text(if (hasAppLockPin) "مفعّل (رمز من 4 أرقام) — اضغط للتغيير أو الإلغاء" else "غير مفعّل — احمِ محادثاتك برمز سري")
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showPinDialog = true }
                        .testTag("app_lock_pin_item")
                )

                // Comprehensive Privacy & Security Hub
                ListItem(
                    headlineContent = { Text("مركز الخصوصية والأمان المتقدم") },
                    supportingContent = {
                        Text("التحكم بالظهور، كتم المجهولين، حماية IP، 2FA، Passkeys وفلترة الكلمات")
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showComprehensivePrivacyDialog = true }
                        .testTag("comprehensive_privacy_item")
                )

                // Connected Devices, Storage & Export
                ListItem(
                    headlineContent = { Text("الأجهزة المتصلة والتخزين والبيانات") },
                    supportingContent = {
                        Text("${connectedDevices.size.coerceAtLeast(1)} جهاز متصل • إدارة الذاكرة المؤقتة وتصدير البيانات")
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showDevicesStorageDialog = true }
                        .testTag("devices_storage_item")
                )

                // Mini Apps & Bots Hub
                ListItem(
                    headlineContent = { Text("الروبوتات والتطبيقات المصغرة") },
                    supportingContent = { Text("الحاسبة، المترجم الفوري، بوت المهام، وبطاقة QR السريعة") },
                    leadingContent = {
                        Icon(
                            Icons.Filled.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable(onClick = onOpenMiniApps)
                        .testTag("settings_mini_apps_item")
                )

                // Chat Wallpaper Preset
                ListItem(
                    headlineContent = { Text("خلفية الدردشة") },
                    supportingContent = { Text(chatWallpaper.labelAr) },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showWallpaperDialog = true }
                        .testTag("wallpaper_settings_item")
                )

                // WebSocket Real-time Connection Setting
                ListItem(
                    headlineContent = { Text("خادم الدردشة المباشرة (WebSocket)") },
                    supportingContent = {
                        val stateText = if (webSocketEnabled && webSocketUrl.isNotBlank()) {
                            val labelUrl = if (com.example.data.network.WebSocketChatClient.isBuiltinFreeUrl(webSocketUrl)) {
                                "خادم أفق المجاني (ntfy.sh)"
                            } else {
                                webSocketUrl
                            }
                            "${webSocketStatus.status.labelAr} — $labelUrl"
                        } else if (!isCloudBacked && webSocketStatus.status == WebSocketStatus.CONNECTED) {
                            "${webSocketStatus.status.labelAr} — تلقائي"
                        } else {
                            "غير مفعّل — اضغط لاختيار الخادم المجاني أو رابط wss://"
                        }
                        Text(stateText)
                    },
                    leadingContent = {
                        val indicatorTint = when (webSocketStatus.status) {
                            WebSocketStatus.CONNECTED -> watsColors.unreadBadge
                            WebSocketStatus.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Icon(
                            Icons.Filled.Hub,
                            contentDescription = null,
                            tint = indicatorTint
                        )
                    },
                    modifier = Modifier
                        .clickable { showWebSocketDialog = true }
                        .testTag("websocket_settings_item")
                )

                ListItem(
                    headlineContent = { Text("خوادم المكالمات المجانية (STUN/TURN)") },
                    supportingContent = {
                        Text(
                            if (turnServerConfig.isConfigured) {
                                "خوادم Google + Cloudflare STUN المجانية + خادم TURN مخصّص"
                            } else {
                                "مفعّلة تلقائياً: Google + Cloudflare STUN المجانية (اضغط لإضافة TURN اختياري)"
                            }
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showTurnServerDialog = true }
                        .testTag("turn_server_settings_item")
                )

                ListItem(
                    headlineContent = { Text("مظهر التطبيق") },
                    supportingContent = { Text(themeMode.labelAr) },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable { showThemeDialog = true }
                        .testTag("theme_settings_item")
                )

                ListItem(
                    headlineContent = { Text("إظهار آخر ظهور والمتصل الآن") },
                    supportingContent = { Text("السماح للآخرين برؤية آخر ظهور وحالة اتصالك") },
                    leadingContent = {
                        Icon(
                            Icons.Filled.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = lastSeenVisible,
                            onCheckedChange = onToggleLastSeen,
                            modifier = Modifier.testTag("last_seen_switch")
                        )
                    }
                )

                ListItem(
                    headlineContent = { Text("إخفاء معاينة الرسائل في القائمة") },
                    supportingContent = { Text("تعتيم نص الرسالة الأخيرة لحماية خصوصيتك في الأماكن العامة") },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = hidePreviewWhenLocked,
                            onCheckedChange = onToggleHidePreview,
                            modifier = Modifier.testTag("hide_preview_switch")
                        )
                    }
                )

                ListItem(
                    headlineContent = { Text("مؤشرات قراءة الرسائل") },
                    supportingContent = { Text("عرض علامات الصح الزرقاء عند قراءة الرسائل") },
                    leadingContent = {
                        Icon(
                            Icons.Filled.DoneAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = readReceiptsEnabled,
                            onCheckedChange = onToggleReadReceipts,
                            modifier = Modifier.testTag("read_receipts_switch")
                        )
                    }
                )

                ListItem(
                    headlineContent = { Text("مفتاح الإدخال للإرسال") },
                    supportingContent = { Text("إرسال الرسالة مباشرة عند الضغط على زر الإدخال في لوحة المفاتيح") },
                    leadingContent = {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardReturn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = enterToSend,
                            onCheckedChange = onToggleEnterToSend,
                            modifier = Modifier.testTag("enter_to_send_switch")
                        )
                    }
                )

                HorizontalDivider(color = watsColors.divider)
                Spacer(modifier = Modifier.height(20.dp))

                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sign_out))
                }
            }
        }
    }

    if (showEditProfileDialog && userProfile != null) {
        var name by remember(userProfile) { mutableStateOf(userProfile.displayName) }
        var about by remember(userProfile) { mutableStateOf(userProfile.about) }
        var handle by remember(userProfile) { mutableStateOf(userProfile.handle) }
        var draftPhotoBase64 by remember(userProfile) { mutableStateOf(userProfile.photoBase64) }
        var photoError by remember { mutableStateOf<String?>(null) }

        val avatarPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val encoded = compressAvatarToBase64(context, uri)
                    if (encoded != null) {
                        draftPhotoBase64 = encoded
                        photoError = null
                    } else {
                        photoError = "تعذر معالجة الصورة المختارة"
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("تعديل الملف الشخصي") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier
                            .clickable {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("edit_profile_photo_picker")
                    ) {
                        UserAvatar(
                            name = name.ifBlank { userProfile.displayName },
                            photoUrl = if (draftPhotoBase64.isNullOrBlank()) userProfile.photoUrl else null,
                            photoBase64 = draftPhotoBase64,
                            size = 80.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "تغيير صورة الحساب",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("change_profile_photo_button")
                        ) {
                            Text("تغيير الصورة")
                        }
                        if (!draftPhotoBase64.isNullOrBlank()) {
                            TextButton(
                                onClick = { draftPhotoBase64 = "" },
                                modifier = Modifier.testTag("remove_profile_photo_button")
                            ) {
                                Text("إزالة الصورة", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    if (photoError != null) {
                        Text(
                            text = photoError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text("الاسم") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = about,
                        onValueChange = { if (it.length <= 160) about = it },
                        label = { Text("الحالة / نبذة") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_about_input")
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it.lowercase() },
                        label = { Text("المعرّف (إنجليزي وأرقام)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_handle_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(userProfile, name, about, handle, draftPhotoBase64) {
                            showEditProfileDialog = false
                        }
                    },
                    enabled = !isBusy && name.isNotBlank() && handle.isNotBlank(),
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("إلغاء")
                }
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

    if (showTurnServerDialog) {
        TurnServerConfigDialog(
            initialConfig = turnServerConfig,
            onDismiss = { showTurnServerDialog = false },
            onSave = { config ->
                onSaveTurnServerConfig(config)
                showTurnServerDialog = false
            }
        )
    }

    if (showWallpaperDialog) {
        val globalWallpaperPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                onPickGlobalWallpaperPhoto(uri)
                showWallpaperDialog = false
            }
        }
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("اختر خلفية الدردشة") },
            text = {
                Column {
                    Button(
                        onClick = {
                            globalWallpaperPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_global_wallpaper_photo_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (hasGlobalWallpaperPhoto) "تغيير صورة الخلفية" else "اختيار خلفية من الصور")
                    }
                    if (hasGlobalWallpaperPhoto) {
                        TextButton(
                            onClick = {
                                onClearGlobalWallpaperPhoto()
                                showWallpaperDialog = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_global_wallpaper_photo_button")
                        ) {
                            Text("إزالة صورة الخلفية والعودة للألوان", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    ChatWallpaperPreset.entries.forEach { preset ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onChangeChatWallpaper(preset)
                                    showWallpaperDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = !hasGlobalWallpaperPhoto && chatWallpaper == preset,
                                onClick = {
                                    onChangeChatWallpaper(preset)
                                    showWallpaperDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.lightColorHex))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(preset.labelAr)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("قفل التطبيق برمز PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("أدخل رمزاً سرياً مكوناً من 4 أرقام لقفل أفق عند الفتح:")
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { ch ->
                            val digits = ch.filter { it.isDigit() }
                            if (digits.length <= 4) pinInput = digits
                        },
                        label = { Text("رمز PIN (4 أرقام)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_app_lock_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAppLockPin(pinInput)
                        showPinDialog = false
                    },
                    enabled = pinInput.length == 4,
                    modifier = Modifier.testTag("save_app_lock_pin_button")
                ) {
                    Text("حفظ الرمز")
                }
            },
            dismissButton = {
                Row {
                    if (hasAppLockPin) {
                        TextButton(
                            onClick = {
                                onSetAppLockPin(null)
                                showPinDialog = false
                            }
                        ) {
                            Text("إلغاء القفل", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showPinDialog = false }) {
                        Text("إغلاق")
                    }
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("اختر المظهر") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onChangeThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = themeMode == mode,
                                onClick = {
                                    onChangeThemeMode(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.labelAr)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    if (showComprehensivePrivacyDialog) {
        ComprehensivePrivacyDialog(
            current = unifiedPrivacyConfig,
            onDismiss = { showComprehensivePrivacyDialog = false },
            onSave = onUpdateUnifiedPrivacy
        )
    }

    if (showDevicesStorageDialog) {
        DevicesStorageAndExportDialog(
            devices = connectedDevices,
            userProfile = userProfile,
            customStickersCount = customStickersCount,
            onTerminateOtherSessions = onTerminateOtherSessions,
            onLinkNewDevice = onLinkNewDevice,
            onClearCache = onClearCache,
            onExportDataCopied = onExportDataCopied,
            onDismiss = { showDevicesStorageDialog = false }
        )
    }
}

@Composable
fun WebSocketConfigDialog(
    initialUrl: String,
    initialEnabled: Boolean,
    statusInfo: WebSocketStatusInfo,
    onDismiss: () -> Unit,
    onSave: (url: String, enabled: Boolean) -> Unit
) {
    val builtinUrl = com.example.data.network.WebSocketChatClient.BUILTIN_FREE_WS_URL
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var enabledSwitch by remember(initialEnabled) { mutableStateOf(initialEnabled) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات خادم WebSocket") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "الحالة الحالية: ${statusInfo.status.labelAr}",
                    style = MaterialTheme.typography.labelLarge,
                    color = when (statusInfo.status) {
                        WebSocketStatus.CONNECTED -> MaterialTheme.colorScheme.primary
                        WebSocketStatus.ERROR -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (!statusInfo.errorMessage.isNullOrBlank()) {
                    Text(
                        text = statusInfo.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedButton(
                    onClick = {
                        urlInput = builtinUrl
                        enabledSwitch = true
                        validationError = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_builtin_free_ws_button")
                ) {
                    Text("استخدام الخادم المجاني المدمج (ntfy.sh أونلاين)")
                }
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        validationError = null
                    },
                    label = { Text("رابط الخادم (wss:// أو builtin://)") },
                    placeholder = { Text(builtinUrl) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("websocket_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "تفعيل الاتصال الفوري",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = enabledSwitch,
                        onCheckedChange = { enabledSwitch = it },
                        modifier = Modifier.testTag("websocket_enabled_switch")
                    )
                }
                Text(
                    text = "يعمل الخادم المجاني المدمج (ntfy.sh) تلقائياً لتوصيل الرسائل والمكالمات أونلاين بين أجهزة التسجيل العادي باستخدام معرّفك @handle (السجل يُحفظ على جهازك).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    val validUrl = com.example.data.network.WebSocketChatClient.isBuiltinFreeUrl(trimmed) ||
                        trimmed.startsWith("ws://", true) ||
                        trimmed.startsWith("wss://", true)
                    if (enabledSwitch && !validUrl) {
                        validationError = "أدخل رابطاً يبدأ بـ wss:// أو ws:// أو اختر الخادم المجاني المدمج"
                        return@Button
                    }
                    onSave(trimmed, enabledSwitch)
                },
                modifier = Modifier.testTag("save_websocket_button")
            ) {
                Text("حفظ واتصال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun TurnServerConfigDialog(
    initialConfig: TurnServerConfig,
    onDismiss: () -> Unit,
    onSave: (TurnServerConfig) -> Unit
) {
    var urlInput by remember(initialConfig) { mutableStateOf(initialConfig.url) }
    var userInput by remember(initialConfig) { mutableStateOf(initialConfig.username) }
    var passInput by remember(initialConfig) { mutableStateOf(initialConfig.password) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("خوادم المكالمات المجانية (STUN/TURN)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "الخوادم المجانية المفعّلة تلقائياً (لا تحتاج أي إعداد):\n• stun.l.google.com:19302 (و1–3)\n• stun.cloudflare.com:3478\n• إشارات WebRTC عبر Firebase Firestore (مجانية)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "اختياري: إذا تعذّرت المكالمات على شبكات الجوال المغلقة، أضف خادم TURN مجاني (مثل Metered OpenRelay أو coturn).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        validationError = null
                    },
                    label = { Text("رابط خادم TURN (اختياري)") },
                    placeholder = { Text("turn:global.relay.metered.ca:80") },
                    isError = validationError != null,
                    supportingText = validationError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("turn_url_input")
                )
                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    label = { Text("اسم المستخدم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("كلمة المرور") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("turn:", true) && !trimmed.startsWith("turns:", true)) {
                        validationError = "يجب أن يبدأ الرابط بـ turn: أو turns:"
                        return@Button
                    }
                    onSave(TurnServerConfig(url = trimmed, username = userInput.trim(), password = passInput))
                },
                modifier = Modifier.testTag("save_turn_server_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
