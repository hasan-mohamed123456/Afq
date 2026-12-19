package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatDataSource
import com.example.data.firebase.MessageContentDraft
import com.example.data.model.CallRecord
import com.example.data.model.CallSignal
import com.example.data.model.ChatThread
import com.example.data.model.TurnServerConfig
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.ConnectedDeviceSession
import com.example.data.model.Contact
import com.example.data.model.CustomSticker
import com.example.data.model.MarketplaceItem
import com.example.data.model.MoodAura
import com.example.data.model.ProfileExtendedInfo
import com.example.data.model.QuickNoteEntry
import com.example.data.model.SmartDndMode
import com.example.data.model.SocialComment
import com.example.data.model.SocialEventItem
import com.example.data.model.SocialFollow
import com.example.data.model.SocialGroup
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StatusUpdate
import com.example.data.model.ThemeMode
import com.example.data.model.TimeCapsuleEntry
import com.example.data.model.UiState
import com.example.data.model.UnifiedPrivacyConfig
import com.example.data.model.UserProfile
import com.example.data.preferences.ThemePreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChatFilter(val labelAr: String) {
    ALL("الكل"),
    UNREAD("غير مقروءة"),
    PERSONAL("شخصية"),
    GROUPS("المجموعات"),
    CHANNELS("القنوات"),
    ARCHIVED("المؤرشفة")
}

class MainViewModel(
    private val repository: ChatDataSource,
    private val themePreferences: ThemePreferences,
    val currentUserId: String
) : ViewModel() {

    val isCloudBacked: Boolean
        get() = repository.isCloudBacked

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _activeCall = MutableStateFlow<CallRecord?>(null)
    val activeCall: StateFlow<CallRecord?> = _activeCall.asStateFlow()

    private val _incomingCall = MutableStateFlow<CallRecord?>(null)
    val incomingCall: StateFlow<CallRecord?> = _incomingCall.asStateFlow()

    private val dismissedIncomingCallIds = mutableSetOf<String>()

    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ThemeMode.SYSTEM)

    val chatWallpaper: StateFlow<ChatWallpaperPreset> = themePreferences.chatWallpaper
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ChatWallpaperPreset.CLASSIC)

    val chatWallpaperPhotos: StateFlow<Map<String, String>> = themePreferences.chatWallpaperPhotos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val readReceiptsEnabled: StateFlow<Boolean> = themePreferences.readReceiptsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val enterToSend: StateFlow<Boolean> = themePreferences.enterToSend
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val lastSeenVisible: StateFlow<Boolean> = themePreferences.lastSeenVisible
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val hidePreviewWhenLocked: StateFlow<Boolean> = themePreferences.hidePreviewWhenLocked
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val appLockPin: StateFlow<String?> = themePreferences.appLockPin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val customStickers: StateFlow<List<CustomSticker>> = themePreferences.customStickers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val webSocketUrl: StateFlow<String> = themePreferences.webSocketUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val webSocketEnabled: StateFlow<Boolean> = themePreferences.webSocketEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val turnServerConfig: StateFlow<TurnServerConfig> = themePreferences.turnServerConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TurnServerConfig())

    val smartDndMode: StateFlow<SmartDndMode> = themePreferences.smartDndMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SmartDndMode.OFF)

    val smartDndAutoReply: StateFlow<String> = themePreferences.smartDndAutoReply
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            "في وضع التركيز الذكي حالياً؛ سأرد عليك فور تفرغي ✨"
        )

    val vaultPasscode: StateFlow<String?> = themePreferences.vaultPasscode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val moodAura: StateFlow<MoodAura> = themePreferences.moodAura
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MoodAura.CLASSIC)

    val moodNote: StateFlow<String> = themePreferences.moodNote
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val timeCapsules: StateFlow<List<TimeCapsuleEntry>> = themePreferences.timeCapsules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val chatDrafts: StateFlow<Map<String, String>> = themePreferences.chatDrafts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val viewedOnceMessageIds: StateFlow<Set<String>> = themePreferences.viewedOnceMessageIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val quickNotes: StateFlow<List<QuickNoteEntry>> = themePreferences.quickNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val unifiedPrivacyConfig: StateFlow<UnifiedPrivacyConfig> = themePreferences.unifiedPrivacyConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UnifiedPrivacyConfig())

    val profileExtendedInfo: StateFlow<ProfileExtendedInfo> = themePreferences.profileExtendedInfo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProfileExtendedInfo())

    val connectedDevices: StateFlow<List<ConnectedDeviceSession>> = themePreferences.connectedDevices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val socialEvents: StateFlow<List<SocialEventItem>> = themePreferences.socialEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val marketplaceItems: StateFlow<List<MarketplaceItem>> = themePreferences.marketplaceItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiState("تعذر تحميل الملف الشخصي")

    val contacts: StateFlow<UiState<List<Contact>>> = repository.observeContacts(currentUserId)
        .toUiState("تعذر تحميل جهات الاتصال")

    val chats: StateFlow<UiState<List<ChatThread>>> = repository.observeChats(currentUserId)
        .toUiState("تعذر تحميل الدردشات")

    val statuses: StateFlow<UiState<List<StatusUpdate>>> = repository.observeStatuses(currentUserId)
        .toUiState("تعذر تحميل الحالات")

    val calls: StateFlow<UiState<List<CallRecord>>> = repository.observeCalls(currentUserId)
        .onEach { list -> syncCallSignaling(list) }
        .toUiState("تعذر تحميل سجل المكالمات")

    val socialPosts: StateFlow<UiState<List<SocialPost>>> = repository.observeSocialPosts()
        .toUiState("تعذر تحميل المنشورات")

    val socialStories: StateFlow<UiState<List<SocialStory>>> = repository.observeSocialStories()
        .toUiState("تعذر تحميل القصص")

    val socialGroups: StateFlow<UiState<List<SocialGroup>>> = repository.observeSocialGroups()
        .toUiState("تعذر تحميل المجموعات")

    val socialFollows: StateFlow<UiState<List<SocialFollow>>> = repository.observeSocialFollows()
        .toUiState("تعذر تحميل المتابعين")

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized()
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "تعذر تهيئة الحساب")
                }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackMsg: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error: $fallbackMsg", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themePreferences.setThemeMode(mode) }
    }

    fun setChatWallpaper(preset: ChatWallpaperPreset) {
        viewModelScope.launch {
            themePreferences.setChatWallpaper(preset)
            _events.tryEmit("تم تغيير خلفية الدردشة إلى ${preset.labelAr}")
        }
    }

    fun setChatWallpaperPhoto(chatId: String?, uri: android.net.Uri) {
        val targetKey = chatId?.takeIf { it.isNotBlank() } ?: "global"
        viewModelScope.launch {
            themePreferences.saveWallpaperPhotoFromUri(targetKey, uri)
                .onSuccess {
                    val scopeLabel = if (targetKey == "global") "لكل المحادثات" else "لهذه المحادثة"
                    _events.tryEmit("تم تعيين خلفية من الصورة $scopeLabel")
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "تعذر حفظ صورة الخلفية")
                }
        }
    }

    fun clearChatWallpaperPhoto(chatId: String?) {
        val targetKey = chatId?.takeIf { it.isNotBlank() } ?: "global"
        viewModelScope.launch {
            themePreferences.clearWallpaperPhoto(targetKey)
            _events.tryEmit("تمت إزالة صورة الخلفية")
        }
    }

    fun setReadReceipts(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setReadReceiptsEnabled(enabled) }
    }

    fun setEnterToSend(enabled: Boolean) {
        viewModelScope.launch { themePreferences.setEnterToSend(enabled) }
    }

    fun setLastSeenVisible(visible: Boolean) {
        viewModelScope.launch { themePreferences.setLastSeenVisible(visible) }
    }

    fun setHidePreviewWhenLocked(hide: Boolean) {
        viewModelScope.launch { themePreferences.setHidePreviewWhenLocked(hide) }
    }

    fun setAppLockPin(pin: String?) {
        viewModelScope.launch {
            themePreferences.setAppLockPin(pin)
            _events.tryEmit(if (pin.isNullOrBlank()) "تم إلغاء قفل التطبيق" else "تم تفعيل رمز قفل التطبيق (PIN)")
        }
    }

    fun addCustomSticker(base64: String, label: String, onSaved: (CustomSticker) -> Unit = {}) {
        viewModelScope.launch {
            val saved = themePreferences.addCustomSticker(base64, label)
            _events.tryEmit("تم حفظ الملصق في حزمتك")
            onSaved(saved)
        }
    }

    fun deleteCustomSticker(stickerId: String) {
        viewModelScope.launch {
            themePreferences.deleteCustomSticker(stickerId)
            _events.tryEmit("تم حذف الملصق")
        }
    }

    fun setWebSocketConfig(url: String, enabled: Boolean) {
        viewModelScope.launch { themePreferences.setWebSocketConfig(url, enabled) }
    }

    fun setTurnServerConfig(config: TurnServerConfig) {
        viewModelScope.launch {
            themePreferences.setTurnServerConfig(config)
            _events.tryEmit(
                if (config.isConfigured) {
                    "تم حفظ خادم TURN المخصّص بجانب خوادم STUN المجانية"
                } else {
                    "سيتم استخدام خوادم Google وCloudflare STUN المجانية تلقائياً"
                }
            )
        }
    }

    fun setSmartDndConfig(mode: SmartDndMode, autoReply: String) {
        viewModelScope.launch {
            themePreferences.setSmartDndConfig(mode, autoReply)
            _events.tryEmit("تم تحديث وضع عدم المقاطعة: ${mode.labelAr}")
        }
    }

    fun setVaultPasscode(pin: String?) {
        viewModelScope.launch {
            themePreferences.setVaultPasscode(pin)
            _events.tryEmit(if (pin.isNullOrBlank()) "تم إلغاء قفل صندوق المخفية" else "تم تعيين رمز صندوق الرسائل المخفية")
        }
    }

    fun setMoodAura(aura: MoodAura, note: String) {
        viewModelScope.launch {
            themePreferences.setMoodAuraConfig(aura, note)
            _events.tryEmit("تم تحديث هالة المزاج: ${aura.emoji} ${aura.labelAr}")
        }
    }

    fun createTimeCapsule(title: String, secretText: String, durationMillis: Long, sealedLabel: String) {
        viewModelScope.launch {
            themePreferences.addTimeCapsule(title, secretText, durationMillis, sealedLabel)
            _events.tryEmit("تم إغلاق كبسولة المستقبل بنجاح ⏳")
        }
    }

    fun deleteTimeCapsule(capsuleId: String) {
        viewModelScope.launch {
            themePreferences.deleteTimeCapsule(capsuleId)
            _events.tryEmit("تمت إزالة الكبسولة")
        }
    }

    fun saveChatDraft(chatId: String, text: String) {
        viewModelScope.launch { themePreferences.saveChatDraft(chatId, text) }
    }

    fun markMessageViewedOnce(messageId: String) {
        viewModelScope.launch { themePreferences.markMessageViewedOnce(messageId) }
    }

    fun addQuickNote(authorName: String, noteText: String, musicTag: String, audience: String) {
        viewModelScope.launch {
            themePreferences.addQuickNote(currentUserId, authorName, noteText, musicTag, audience)
            _events.tryEmit("تم نشر ملاحظتك السريعة لمدة 24 ساعة ✨")
        }
    }

    fun deleteQuickNote(noteId: String) {
        viewModelScope.launch {
            themePreferences.deleteQuickNote(noteId)
            _events.tryEmit("تمت إزالة الملاحظة")
        }
    }

    fun updateUnifiedPrivacyConfig(config: UnifiedPrivacyConfig) {
        viewModelScope.launch {
            themePreferences.updateUnifiedPrivacyConfig(config)
            _events.tryEmit("تم حفظ إعدادات الخصوصية والأمان")
        }
    }

    fun updateProfileExtendedInfo(info: ProfileExtendedInfo) {
        viewModelScope.launch {
            themePreferences.updateProfileExtendedInfo(info)
            _events.tryEmit("تم تحديث المعلومات الموسعة للملف الشخصي")
        }
    }

    fun terminateOtherSessions() {
        viewModelScope.launch {
            themePreferences.terminateOtherSessions()
            _events.tryEmit("تم إنهاء جميع الجلسات الأخرى بنجاح")
        }
    }

    fun linkDeviceSession(deviceName: String, platform: String) {
        viewModelScope.launch {
            themePreferences.addLinkedDeviceSession(deviceName, platform)
            _events.tryEmit("تم ربط الجهاز الجديد بحسابك")
        }
    }

    fun addSocialEvent(
        title: String,
        dateLabel: String,
        location: String,
        organizerName: String,
        onCreated: (SocialEventItem) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = themePreferences.addSocialEvent(title, dateLabel, location, organizerName)
            if (created != null) {
                onCreated(created)
                _events.tryEmit("تم نشر الفعالية للعامة بنجاح 📅")
            }
        }
    }

    fun toggleEventRsvp(eventId: String, status: String) {
        viewModelScope.launch {
            themePreferences.toggleEventRsvp(eventId, status)
        }
    }

    fun addMarketplaceItem(
        title: String,
        priceLabel: String,
        city: String,
        sellerName: String,
        category: String,
        onCreated: (MarketplaceItem) -> Unit = {}
    ) {
        viewModelScope.launch {
            val created = themePreferences.addMarketplaceItem(title, priceLabel, city, sellerName, category)
            if (created != null) {
                onCreated(created)
                _events.tryEmit("تم نشر الإعلان للعامة في السوق بنجاح 🛍️")
            }
        }
    }

    fun toggleMarketplaceSaved(itemId: String) {
        viewModelScope.launch {
            themePreferences.toggleMarketplaceSaved(itemId)
        }
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }

    suspend fun prepareSignOutCleanup() {
        repository.updatePresence(online = false)
    }

    fun updateProfile(
        currentProfile: UserProfile,
        displayName: String,
        about: String,
        handle: String,
        photoBase64: String? = currentProfile.photoBase64,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.updateProfile(currentProfile, displayName, about, handle, photoBase64)
                .onSuccess {
                    _events.tryEmit("تم تحديث الملف الشخصي")
                    onSuccess()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "تعذر تحديث الملف الشخصي")
                }
            _isActionBusy.value = false
        }
    }

    fun retryInitialization() {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.ensureUserInitialized()
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "تعذر تهيئة الحساب")
                }
            _isActionBusy.value = false
        }
    }

    fun toggleBlockContact(contact: Contact) {
        val targetBlocked = !contact.blocked
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.toggleBlockContact(contact.id, targetBlocked)
                .onSuccess {
                    _events.tryEmit(
                        if (targetBlocked) "تم حظر ${contact.displayName}"
                        else "تم إلغاء حظر ${contact.displayName}"
                    )
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "تعذر تحديث حالة الحظر")
                }
            _isActionBusy.value = false
        }
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.deleteContact(contact.id)
                .onSuccess {
                    _events.tryEmit("تم حذف ${contact.displayName} من جهات الاتصال")
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "تعذر حذف جهة الاتصال")
                }
            _isActionBusy.value = false
        }
    }

    fun addContactByHandle(handle: String, onAdded: (Contact) -> Unit = {}) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.addContactByHandle(handle)
                .onSuccess { contact ->
                    _events.tryEmit("تمت إضافة ${contact.displayName}")
                    onAdded(contact)
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "تعذر إضافة جهة الاتصال")
                }
            _isActionBusy.value = false
        }
    }

    fun openSelfChat(profile: UserProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.getOrCreateSelfChat(profile)
                .onSuccess { chatId -> onOpened(chatId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر فتح المحادثة") }
            _isActionBusy.value = false
        }
    }

    fun openDirectChat(profile: UserProfile, contact: Contact, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.getOrCreateDirectChat(profile, contact)
                .onSuccess { chatId -> onOpened(chatId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر فتح المحادثة") }
            _isActionBusy.value = false
        }
    }

    fun createSecretChat(
        profile: UserProfile,
        contact: Contact,
        disappearingSeconds: Long = 60L,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createSecretChat(profile, contact, disappearingSeconds)
                .onSuccess { chatId ->
                    _events.tryEmit("🔒 تم بدء محادثة سرية مع ${contact.displayName}")
                    onCreated(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إنشاء المحادثة السرية") }
            _isActionBusy.value = false
        }
    }

    fun createGroupChat(
        profile: UserProfile,
        title: String,
        members: List<Contact>,
        description: String = "",
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createGroupChat(profile, title, members, description)
                .onSuccess { chatId ->
                    _events.tryEmit("تم إنشاء مجموعة \"$title\"")
                    onCreated(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إنشاء المجموعة") }
            _isActionBusy.value = false
        }
    }

    fun createChannelChat(
        profile: UserProfile,
        title: String,
        description: String,
        subscribers: List<Contact>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createChannelChat(profile, title, description, subscribers)
                .onSuccess { chatId ->
                    _events.tryEmit("تم إنشاء قناة \"$title\"")
                    onCreated(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إنشاء القناة") }
            _isActionBusy.value = false
        }
    }

    fun toggleChatPin(chat: ChatThread) {
        val pinned = currentUserId in chat.pinnedBy
        viewModelScope.launch {
            repository.toggleChatFlag(chat, "pinnedBy", !pinned)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث التثبيت") }
        }
    }

    fun toggleChatMute(chat: ChatThread) {
        val muted = currentUserId in chat.mutedBy
        viewModelScope.launch {
            repository.toggleChatFlag(chat, "mutedBy", !muted)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث الكتم") }
        }
    }

    fun toggleChatArchive(chat: ChatThread) {
        val archived = currentUserId in chat.archivedBy
        viewModelScope.launch {
            repository.toggleChatFlag(chat, "archivedBy", !archived)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث الأرشفة") }
        }
    }

    fun postStatus(
        profile: UserProfile,
        text: String,
        colorHex: String,
        contactList: List<Contact>,
        onPosted: () -> Unit = {}
    ) = postRichStatus(profile, text, colorHex, contactList, "text", null, null, onPosted)

    fun postRichStatus(
        profile: UserProfile,
        text: String,
        colorHex: String,
        contactList: List<Contact>,
        mediaType: String,
        mediaBase64: String?,
        videoUri: String?,
        onPosted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.postRichStatus(profile, text, colorHex, contactList, mediaType, mediaBase64, videoUri)
                .onSuccess {
                    _events.tryEmit("تم نشر الحالة بنجاح")
                    onPosted()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر نشر الحالة") }
            _isActionBusy.value = false
        }
    }

    fun replyToStatus(
        myProfile: UserProfile,
        status: StatusUpdate,
        replyText: String,
        onReplied: (chatId: String) -> Unit = {}
    ) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val contact = Contact(
                id = status.userId,
                contactUid = status.userId,
                handle = status.authorName.lowercase().replace(" ", "_"),
                displayName = status.authorName
            )
            repository.getOrCreateDirectChat(myProfile, contact)
                .onSuccess { chatId ->
                    val existingChat = runCatching {
                        repository.observeChat(myProfile.uid, chatId).firstOrNull()
                    }.getOrNull()
                    val chat = existingChat ?: ChatThread(
                        id = chatId,
                        chatType = "direct",
                        memberUids = listOf(myProfile.uid, status.userId).distinct()
                    )
                    repository.sendRichMessage(
                        chat = chat,
                        senderName = myProfile.displayName,
                        draft = MessageContentDraft(
                            messageType = "text",
                            text = "رد على حالتك (${status.text.take(40)}): $clean"
                        )
                    )
                        .onSuccess {
                            _events.tryEmit("تم إرسال الرد على الحالة")
                            onReplied(chatId)
                        }
                        .onFailure {
                            _events.tryEmit(it.localizedMessage ?: "تعذر إرسال الرد")
                        }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إرسال الرد") }
        }
    }

    fun markStatusSeen(status: StatusUpdate) {
        viewModelScope.launch {
            repository.markStatusSeen(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess { _events.tryEmit("تم حذف الحالة") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حذف الحالة") }
        }
    }

    private fun syncCallSignaling(list: List<CallRecord>) {
        val currentActive = _activeCall.value
        if (currentActive != null) {
            val remote = list.firstOrNull { it.id == currentActive.id }
            if (remote != null) {
                when (remote.status) {
                    "ended" -> {
                        _activeCall.value = null
                        _events.tryEmit("تم إنهاء المكالمة")
                    }
                    "missed" -> {
                        _activeCall.value = null
                        _events.tryEmit("لم يتم الرد على المكالمة")
                    }
                    else -> {
                        if (remote.status != currentActive.status ||
                            remote.durationSeconds != currentActive.durationSeconds
                        ) {
                            _activeCall.value = remote
                        }
                    }
                }
            }
        }

        val ringing = list.firstOrNull {
            it.receiverId == currentUserId &&
                it.callerId != currentUserId &&
                it.status == "ringing" &&
                it.id !in dismissedIncomingCallIds
        }
        _incomingCall.value = if (_activeCall.value == null) ringing else null
    }

    fun startCall(
        profile: UserProfile,
        receiverUid: String,
        receiverName: String,
        callType: String,
        onStarted: (CallRecord) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.startCall(profile, receiverUid, receiverName, callType)
                .onSuccess { call ->
                    dismissedIncomingCallIds.add(call.id)
                    _incomingCall.value = null
                    _activeCall.value = call
                    onStarted(call)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر بدء المكالمة") }
        }
    }

    fun acceptIncomingCall(call: CallRecord) {
        dismissedIncomingCallIds.add(call.id)
        _incomingCall.value = null
        _activeCall.value = call.copy(status = "connected")
        viewModelScope.launch {
            repository.answerCall(call.id)
                .onFailure {
                    _activeCall.value = null
                    _events.tryEmit(it.localizedMessage ?: "تعذر قبول المكالمة")
                }
        }
    }

    fun declineIncomingCall(call: CallRecord) {
        dismissedIncomingCallIds.add(call.id)
        _incomingCall.value = null
        viewModelScope.launch {
            repository.rejectCall(call.id)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر رفض المكالمة") }
        }
    }

    fun observeCallSignals(callId: String): Flow<List<CallSignal>> =
        repository.observeCallSignals(callId).catch { emit(emptyList()) }

    suspend fun sendCallSignal(callId: String, signal: CallSignal): Result<Unit> =
        repository.sendCallSignal(callId, signal)

    fun endActiveCall(durationSeconds: Long) {
        val call = _activeCall.value ?: return
        dismissedIncomingCallIds.add(call.id)
        _activeCall.value = null
        viewModelScope.launch {
            repository.endCall(call.id, durationSeconds)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حفظ سجل المكالمة") }
            runCatching { repository.clearCallSignals(call.id) }
        }
    }

    fun deleteCall(callId: String) {
        viewModelScope.launch {
            repository.deleteCall(callId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حذف سجل المكالمة") }
        }
    }

    // --- UNIFIED SOCIAL PLATFORM ACTIONS ---

    fun observePostComments(postId: String): Flow<List<SocialComment>> =
        repository.observePostComments(postId)
            .catch { emit(emptyList()) }

    fun createSocialPost(
        author: UserProfile,
        sectionType: String,
        caption: String,
        mediaImagesBase64: List<String> = emptyList(),
        videoUri: String? = null,
        reelAudioTitle: String? = null,
        groupId: String? = null,
        groupName: String? = null,
        categoryTag: String = "عام",
        onPosted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createSocialPost(
                author = author,
                sectionType = sectionType,
                caption = caption,
                mediaImagesBase64 = mediaImagesBase64,
                videoUri = videoUri,
                reelAudioTitle = reelAudioTitle,
                groupId = groupId,
                groupName = groupName,
                categoryTag = categoryTag
            ).onSuccess {
                _events.tryEmit("تم النشر بنجاح ✨")
                onPosted()
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "تعذر إتمام النشر")
            }
            _isActionBusy.value = false
        }
    }

    fun togglePostReaction(post: SocialPost, reactionKey: String = "❤️") {
        viewModelScope.launch {
            repository.togglePostReaction(post, reactionKey)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث التفاعل") }
        }
    }

    fun toggleSavePost(post: SocialPost) {
        viewModelScope.launch {
            val saving = currentUserId !in post.savedBy
            repository.toggleSavePost(post)
                .onSuccess {
                    _events.tryEmit(if (saving) "تم الحفظ في ملفك الشخصي" else "تمت الإزالة من المحفوظات")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حفظ المنشور") }
        }
    }

    fun addSocialComment(post: SocialPost, author: UserProfile, text: String, onAdded: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addSocialComment(post, author, text)
                .onSuccess { onAdded() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إرسال التعليق") }
        }
    }

    fun sharePostToChat(post: SocialPost, chat: ChatThread, senderName: String, onShared: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.sharePostToChat(post, chat, senderName)
                .onSuccess {
                    _events.tryEmit("تمت المشاركة في الدردشة")
                    onShared(chat.id)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر المشاركة في الدردشة") }
        }
    }

    fun crossPostToSection(post: SocialPost, targetSection: String, author: UserProfile, onShared: () -> Unit = {}) {
        viewModelScope.launch {
            repository.crossPostToSection(post, targetSection, author)
                .onSuccess {
                    val label = when (targetSection) {
                        "media" -> "قسم الصور"
                        "reel" -> "قسم الريلز"
                        else -> "قسم المجتمع"
                    }
                    _events.tryEmit("تمت مشاركة المنشور إلى $label")
                    onShared()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر مشاركة المنشور") }
        }
    }

    fun deleteSocialPost(postId: String) {
        viewModelScope.launch {
            repository.deleteSocialPost(postId)
                .onSuccess { _events.tryEmit("تم حذف المنشور") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حذف المنشور") }
        }
    }

    fun createSocialStory(
        author: UserProfile,
        mediaType: String,
        text: String,
        backgroundHex: String = "#0B2559",
        imageBase64: String? = null,
        videoUri: String? = null,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createSocialStory(author, mediaType, text, backgroundHex, imageBase64, videoUri)
                .onSuccess {
                    _events.tryEmit("تم نشر القصة بنجاح")
                    onCreated()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر نشر القصة") }
            _isActionBusy.value = false
        }
    }

    fun markSocialStorySeen(story: SocialStory) {
        viewModelScope.launch { repository.markSocialStorySeen(story) }
    }

    fun deleteSocialStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteSocialStory(storyId)
                .onSuccess { _events.tryEmit("تم حذف القصة") }
        }
    }

    fun createSocialGroup(
        creator: UserProfile,
        name: String,
        description: String,
        category: String = "عام",
        coverHex: String = "#1D4ED8",
        onCreated: (SocialGroup) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.createSocialGroup(creator, name, description, category, coverHex)
                .onSuccess { grp ->
                    _events.tryEmit("تم إنشاء مجموعة \"${grp.name}\"")
                    onCreated(grp)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إنشاء المجموعة") }
            _isActionBusy.value = false
        }
    }

    fun toggleJoinSocialGroup(group: SocialGroup) {
        viewModelScope.launch {
            val joining = currentUserId !in group.memberUids
            repository.toggleJoinSocialGroup(group)
                .onSuccess {
                    _events.tryEmit(if (joining) "انضممت إلى ${group.name}" else "غادرت ${group.name}")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث العضوية") }
        }
    }

    fun toggleFollowUser(follower: UserProfile, targetUid: String, targetName: String, targetHandle: String) {
        viewModelScope.launch {
            repository.toggleFollowUser(follower, targetUid, targetName, targetHandle)
                .onSuccess { nowFollowing ->
                    _events.tryEmit(if (nowFollowing) "تمت متابعة $targetName" else "تم إلغاء متابعة $targetName")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث المتابعة") }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
