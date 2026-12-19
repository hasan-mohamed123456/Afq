package com.example.data.local

import android.content.Context
import com.example.data.firebase.ChatDataSource
import com.example.data.firebase.MAX_MESSAGES_PER_CHAT
import com.example.data.firebase.MessageContentDraft
import com.example.data.firebase.retainLatestMessages
import com.example.data.model.CallRecord
import com.example.data.model.CallSignal
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.Contact
import com.example.data.model.SocialComment
import com.example.data.model.SocialFollow
import com.example.data.model.SocialGroup
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StatusUpdate
import com.example.data.model.UserProfile
import com.example.data.network.WebSocketCallStateEvent
import com.example.data.network.WebSocketFeedEvent
import com.example.data.network.WebSocketIncomingCallRing
import com.example.data.network.WebSocketIncomingMessage
import com.example.data.network.WebSocketMessageMutation
import com.example.data.network.WebSocketPresenceEvent
import com.example.data.preferences.ThemePreferences
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Device-local store used when the user registers directly with Name + Phone (+ Photo)
 * and communicates via direct WebSocket chat or local notes without requiring Google Play Services.
 */
class LocalChatDataSource(
    context: Context,
    private val themePreferences: ThemePreferences,
    initialProfile: UserProfile,
    private val persistSessionToPrefs: Boolean = true,
    prefsNameOverride: String? = null
) : ChatDataSource {

    override val isCloudBacked: Boolean = false

    private val prefs = context.applicationContext.getSharedPreferences(
        prefsNameOverride ?: "watschat_local_${initialProfile.uid}",
        Context.MODE_PRIVATE
    )

    private val profileFlow = MutableStateFlow(initialProfile)
    private val contactsFlow = MutableStateFlow(loadContacts())
    private val chatsFlow = MutableStateFlow(loadChats())
    private val messagesFlow = MutableStateFlow(loadMessages())
    private val statusesFlow = MutableStateFlow(loadStatuses())
    private val callsFlow = MutableStateFlow(loadCalls())
    private val socialPostsFlow = MutableStateFlow(loadSocialPosts())
    private val socialCommentsFlow = MutableStateFlow(loadSocialComments())
    private val socialStoriesFlow = MutableStateFlow(loadSocialStories())
    private val socialGroupsFlow = MutableStateFlow(loadSocialGroups())
    private val socialFollowsFlow = MutableStateFlow(loadSocialFollows())

    private val _outgoingFeedEvents = MutableSharedFlow<WebSocketFeedEvent>(extraBufferCapacity = 64)
    val outgoingFeedEvents: SharedFlow<WebSocketFeedEvent> = _outgoingFeedEvents.asSharedFlow()

    init {
        ensureDefaultRoomExists(initialProfile)
    }

    fun syncActiveUser(profile: UserProfile) {
        profileFlow.value = profile
    }

    fun currentUserProfile(): UserProfile = profileFlow.value

    fun hasChat(chatId: String): Boolean = chatsFlow.value.any { it.id == chatId }

    fun publishFeedEvent(event: WebSocketFeedEvent) {
        _outgoingFeedEvents.tryEmit(event)
    }

    private fun ensureDefaultRoomExists(profile: UserProfile) {
        if (chatsFlow.value.isNotEmpty()) return
        val now = Timestamp.now()
        val selfChat = ChatThread(
            id = "self_${profile.uid}",
            chatType = "self",
            title = "الرسائل المحفوظة (ملاحظاتي)",
            description = "ملاحظاتك ورسائلك المتزامنة أونلاين مع العامة",
            memberUids = listOf(profile.uid),
            memberNames = mapOf(profile.uid to profile.displayName.ifBlank { "أنا" }),
            createdBy = profile.uid,
            lastMessageText = "احفظ رسائلك وملاحظاتك المهمة هنا",
            lastMessageSenderId = profile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = mapOf(profile.uid to 0L),
            createdAt = now,
            updatedAt = now
        )
        val wsRoom = ChatThread(
            id = "ws_room_general",
            chatType = "group",
            title = "غرفة WebSocket المباشرة",
            description = "غرفة دردشة فورية تدعم الصوت والصور والاستطلاعات والملفات",
            memberUids = listOf(profile.uid),
            memberNames = mapOf(profile.uid to profile.displayName.ifBlank { "أنا" }),
            createdBy = profile.uid,
            lastMessageText = "اتصل بخادم WebSocket أو جرّب جميع ميزات أفق الذكية هنا",
            lastMessageSenderId = profile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = mapOf(profile.uid to 0L),
            createdAt = now,
            updatedAt = now
        )
        val defaultChannel = ChatThread(
            id = "ch_watsgram_updates",
            chatType = "channel",
            title = "قناة إعلانات أفق",
            description = "قناة بث رسمية للأخبار والملصقات والاستطلاعات",
            memberUids = listOf(profile.uid),
            memberNames = mapOf(profile.uid to profile.displayName.ifBlank { "أنا" }),
            createdBy = profile.uid,
            lastMessageText = "مرحباً بك في قناتك الجديدة! يمكنك نشر الرسائل والاستطلاعات هنا",
            lastMessageSenderId = profile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = mapOf(profile.uid to 0L),
            createdAt = now,
            updatedAt = now
        )
        chatsFlow.value = listOf(wsRoom, selfChat, defaultChannel)
        persistChats()
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override fun observeContacts(userId: String): Flow<List<Contact>> =
        contactsFlow.map { list -> list.sortedBy { it.displayName.lowercase() } }

    override fun observeChats(userId: String): Flow<List<ChatThread>> =
        chatsFlow.map { list ->
            list.sortedWith(
                compareByDescending<ChatThread> { userId in it.pinnedBy }
                    .thenByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
            )
        }

    override fun observeChat(userId: String, chatId: String): Flow<ChatThread?> =
        chatsFlow.map { list -> list.firstOrNull { it.id == chatId } }

    override fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> =
        messagesFlow.map { map ->
            val nowMs = System.currentTimeMillis()
            map[chatId].orEmpty()
                .filter { it.expiresAtMillis == null || it.expiresAtMillis > nowMs }
                .sortedWith(
                    compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }.thenBy { it.id }
                )
        }

    override fun observeStatuses(userId: String): Flow<List<StatusUpdate>> =
        statusesFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override fun observeCalls(userId: String): Flow<List<CallRecord>> =
        callsFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override suspend fun ensureUserInitialized(): Result<UserProfile> {
        val current = profileFlow.value.copy(online = true)
        profileFlow.value = current
        if (persistSessionToPrefs) {
            themePreferences.saveLocalSession(current)
        }
        return Result.success(current)
    }

    override suspend fun updatePresence(online: Boolean): Result<Unit> {
        val updated = profileFlow.value.copy(online = online)
        profileFlow.value = updated
        if (persistSessionToPrefs) {
            themePreferences.saveLocalSession(updated)
        }
        return Result.success(Unit)
    }

    override suspend fun updateProfile(
        currentProfile: UserProfile,
        displayName: String,
        about: String,
        requestedHandle: String,
        photoBase64: String?
    ): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        val cleanAbout = about.trim().take(160)
        val cleanHandle = requestedHandle.trim().lowercase().removePrefix("@")
        if (!HANDLE_REGEX.matches(cleanHandle)) {
            return Result.failure(
                IllegalArgumentException("المعرّف يجب أن يكون من 3 إلى 30 حرفاً إنجليزياً صغيراً أو أرقام أو _")
            )
        }
        val normalizedPhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 65_000 }
        val updated = currentProfile.copy(
            displayName = cleanName,
            about = cleanAbout,
            handle = cleanHandle,
            photoBase64 = normalizedPhoto
        )
        profileFlow.value = updated
        if (persistSessionToPrefs) {
            themePreferences.saveLocalSession(updated)
        }
        return Result.success(Unit)
    }

    override suspend fun addContactByHandle(rawHandle: String): Result<Contact> {
        val clean = rawHandle.trim().lowercase().removePrefix("@")
        if (!HANDLE_REGEX.matches(clean)) {
            return Result.failure(
                IllegalArgumentException("أدخل معرّفاً صحيحاً (3 إلى 30 حرفاً إنجليزياً أو رقماً أو _)")
            )
        }
        val uid = "ws_peer_$clean"
        val displayName = clean.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }
        val contact = Contact(
            id = uid,
            contactUid = uid,
            handle = clean,
            displayName = displayName,
            about = "متاح للتراسل والمكالمات عبر WebSocket المجاني",
            blocked = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        contactsFlow.value = contactsFlow.value.filter { it.id != uid } + contact
        persistContacts()
        return Result.success(contact)
    }

    override suspend fun toggleBlockContact(contactId: String, blocked: Boolean): Result<Unit> {
        contactsFlow.value = contactsFlow.value.map {
            if (it.id == contactId) it.copy(blocked = blocked, updatedAt = Timestamp.now()) else it
        }
        persistContacts()
        return Result.success(Unit)
    }

    override suspend fun deleteContact(contactId: String): Result<Unit> {
        contactsFlow.value = contactsFlow.value.filterNot { it.id == contactId }
        persistContacts()
        return Result.success(Unit)
    }

    override suspend fun getOrCreateSelfChat(userProfile: UserProfile): Result<String> {
        val chatId = "self_${userProfile.uid}"
        if (chatsFlow.value.none { it.id == chatId }) {
            val now = Timestamp.now()
            val chat = ChatThread(
                id = chatId,
                chatType = "self",
                title = "الرسائل المحفوظة (ملاحظاتي)",
                description = "مساحتك الخاصة لحفظ الملاحظات والملفات والروابط",
                memberUids = listOf(userProfile.uid),
                memberNames = mapOf(userProfile.uid to userProfile.displayName.ifBlank { "أنا" }),
                createdBy = userProfile.uid,
                lastMessageText = "مساحتك الخاصة لحفظ الملاحظات والصور والروابط",
                lastMessageSenderId = userProfile.uid,
                lastMessageType = "system",
                lastMessageAt = now,
                unreadCounts = mapOf(userProfile.uid to 0L),
                createdAt = now,
                updatedAt = now
            )
            chatsFlow.value = chatsFlow.value + chat
            persistChats()
        }
        return Result.success(chatId)
    }

    override suspend fun getOrCreateDirectChat(
        userProfile: UserProfile,
        contact: Contact
    ): Result<String> {
        val myHandle = userProfile.handle.trim().lowercase().removePrefix("@")
        val peerHandle = contact.handle.trim().lowercase().removePrefix("@")
        val legacyPair = listOf(userProfile.uid, contact.contactUid).sorted()
        val legacyChatId = "dm_${legacyPair[0]}_${legacyPair[1]}"
        val canonicalChatId = if (myHandle.isNotBlank() && peerHandle.isNotBlank()) {
            val hPair = listOf(myHandle, peerHandle).sorted()
            "dm_h_${hPair[0]}_${hPair[1]}"
        } else {
            legacyChatId
        }
        val existing = chatsFlow.value.firstOrNull { it.id == canonicalChatId || it.id == legacyChatId }
        if (existing != null) {
            return Result.success(existing.id)
        }
        val now = Timestamp.now()
        val chat = ChatThread(
            id = canonicalChatId,
            chatType = "direct",
            memberUids = listOf(userProfile.uid, contact.contactUid),
            memberNames = mapOf(
                userProfile.uid to userProfile.displayName.ifBlank { "أنا" },
                contact.contactUid to contact.displayName
            ),
            createdBy = userProfile.uid,
            lastMessageText = "بدأت المحادثة",
            lastMessageSenderId = userProfile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = mapOf(userProfile.uid to 0L, contact.contactUid to 0L),
            createdAt = now,
            updatedAt = now
        )
        chatsFlow.value = chatsFlow.value + chat
        persistChats()
        return Result.success(canonicalChatId)
    }

    override suspend fun createSecretChat(
        userProfile: UserProfile,
        contact: Contact,
        disappearingSeconds: Long
    ): Result<String> {
        val now = Timestamp.now()
        val chatId = "sec_${UUID.randomUUID().toString().take(12)}"
        val safeTimer = disappearingSeconds.coerceIn(10L, 604800L)
        val chat = ChatThread(
            id = chatId,
            chatType = "secret",
            title = contact.displayName,
            description = "محادثة سرية ذاتية الاختفاء",
            memberUids = listOf(userProfile.uid, contact.contactUid),
            memberNames = mapOf(
                userProfile.uid to userProfile.displayName.ifBlank { "أنا" },
                contact.contactUid to contact.displayName
            ),
            createdBy = userProfile.uid,
            lastMessageText = "🔒 بدأت المحادثة السرية (اختفاء تلقائي)",
            lastMessageSenderId = userProfile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = mapOf(userProfile.uid to 0L, contact.contactUid to 0L),
            disappearingSeconds = safeTimer,
            createdAt = now,
            updatedAt = now
        )
        chatsFlow.value = listOf(chat) + chatsFlow.value
        persistChats()
        return Result.success(chatId)
    }

    override suspend fun createGroupChat(
        userProfile: UserProfile,
        title: String,
        selectedContacts: List<Contact>,
        description: String
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("أدخل اسم المجموعة"))
        val now = Timestamp.now()
        val chatId = "grp_${UUID.randomUUID().toString().take(12)}"
        val memberUids = (listOf(userProfile.uid) + selectedContacts.map { it.contactUid }).distinct()
        val memberNames = buildMap {
            put(userProfile.uid, userProfile.displayName.ifBlank { "أنا" })
            selectedContacts.forEach { put(it.contactUid, it.displayName) }
        }
        val chat = ChatThread(
            id = chatId,
            chatType = "group",
            title = cleanTitle,
            description = description.trim().take(300),
            memberUids = memberUids,
            memberNames = memberNames,
            createdBy = userProfile.uid,
            lastMessageText = "أنشأ ${userProfile.displayName} المجموعة",
            lastMessageSenderId = userProfile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = memberUids.associateWith { 0L },
            createdAt = now,
            updatedAt = now
        )
        chatsFlow.value = listOf(chat) + chatsFlow.value
        persistChats()
        return Result.success(chatId)
    }

    override suspend fun createChannelChat(
        userProfile: UserProfile,
        title: String,
        description: String,
        subscribers: List<Contact>
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("أدخل اسم القناة"))
        val now = Timestamp.now()
        val chatId = "ch_${UUID.randomUUID().toString().take(12)}"
        val memberUids = (listOf(userProfile.uid) + subscribers.map { it.contactUid }).distinct()
        val memberNames = buildMap {
            put(userProfile.uid, userProfile.displayName.ifBlank { "أنا" })
            subscribers.forEach { put(it.contactUid, it.displayName) }
        }
        val chat = ChatThread(
            id = chatId,
            chatType = "channel",
            title = cleanTitle,
            description = description.trim().take(300),
            memberUids = memberUids,
            memberNames = memberNames,
            createdBy = userProfile.uid,
            lastMessageText = "تم إنشاء قناة \"$cleanTitle\"",
            lastMessageSenderId = userProfile.uid,
            lastMessageType = "system",
            lastMessageAt = now,
            unreadCounts = memberUids.associateWith { 0L },
            createdAt = now,
            updatedAt = now
        )
        chatsFlow.value = listOf(chat) + chatsFlow.value
        persistChats()
        return Result.success(chatId)
    }

    override suspend fun addMembersToChat(chat: ChatThread, newContacts: List<Contact>): Result<Unit> {
        if (newContacts.isEmpty()) return Result.success(Unit)
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else {
                val updatedUids = (item.memberUids + newContacts.map { it.contactUid }).distinct().take(25)
                val updatedNames = item.memberNames.toMutableMap().apply {
                    newContacts.forEach { put(it.contactUid, it.displayName) }
                }
                item.copy(
                    memberUids = updatedUids,
                    memberNames = updatedNames,
                    updatedAt = Timestamp.now()
                )
            }
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun updateChatMetadata(
        chat: ChatThread,
        title: String,
        description: String,
        disappearingSeconds: Long
    ): Result<Unit> {
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else item.copy(
                title = title.trim().take(80),
                description = description.trim().take(300),
                disappearingSeconds = disappearingSeconds.coerceIn(0L, 604800L),
                updatedAt = Timestamp.now()
            )
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun setChatDisappearingTimer(chat: ChatThread, seconds: Long): Result<Unit> {
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else item.copy(
                disappearingSeconds = seconds.coerceIn(0L, 604800L),
                updatedAt = Timestamp.now()
            )
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun pinChatMessage(chat: ChatThread, message: ChatMessage?): Result<Unit> {
        val snippet = message?.let {
            when {
                it.text.isNotBlank() -> it.text.take(180)
                !it.pollQuestion.isNullOrBlank() -> "📊 ${it.pollQuestion}"
                !it.audioBase64.isNullOrBlank() -> "🎤 رسالة صوتية"
                !it.fileName.isNullOrBlank() -> "📎 ${it.fileName}"
                it.messageType == "sticker" -> "✨ ملصق"
                !it.imageBase64.isNullOrBlank() -> "📷 صورة"
                else -> "رسالة مثبّتة"
            }
        }
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else item.copy(
                pinnedMessageId = message?.id,
                pinnedMessageText = snippet,
                updatedAt = Timestamp.now()
            )
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun clearChatMessages(chat: ChatThread): Result<Unit> {
        val map = messagesFlow.value.toMutableMap()
        map[chat.id] = emptyList()
        messagesFlow.value = map
        persistMessages()

        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else item.copy(
                lastMessageText = "تم مسح سجل الدردشة",
                lastMessageType = "system",
                pinnedMessageId = null,
                pinnedMessageText = null,
                updatedAt = Timestamp.now()
            )
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun toggleChatFlag(chat: ChatThread, field: String, enabled: Boolean): Result<Unit> {
        val uid = profileFlow.value.uid
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id != chat.id) item else {
                val updateList: (List<String>) -> List<String> = { list ->
                    if (enabled) (list + uid).distinct() else list.filterNot { it == uid }
                }
                when (field) {
                    "pinnedBy" -> item.copy(pinnedBy = updateList(item.pinnedBy))
                    "mutedBy" -> item.copy(mutedBy = updateList(item.mutedBy))
                    "archivedBy" -> item.copy(archivedBy = updateList(item.archivedBy))
                    else -> item
                }
            }
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun markChatRead(
        chat: ChatThread,
        messages: List<ChatMessage>,
        updateReadReceipts: Boolean
    ): Result<Unit> {
        val uid = profileFlow.value.uid
        chatsFlow.value = chatsFlow.value.map { item ->
            if (item.id == chat.id) {
                val counts = item.unreadCounts.toMutableMap().apply { put(uid, 0L) }
                item.copy(unreadCounts = counts)
            } else item
        }
        persistChats()
        return Result.success(Unit)
    }

    override suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        imageBase64: String?,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> {
        return sendRichMessage(
            chat = chat,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = if (!imageBase64.isNullOrBlank()) "image" else "text",
                text = text,
                imageBase64 = imageBase64
            ),
            replyTo = replyTo,
            customMessageId = customMessageId
        )
    }

    override suspend fun sendRichMessage(
        chat: ChatThread,
        senderName: String,
        draft: MessageContentDraft,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> {
        val uid = profileFlow.value.uid
        val cleanText = draft.text.trim().take(4000)
        val cleanImage = draft.imageBase64?.takeIf { it.isNotBlank() && it.length <= 120_000 }
        val cleanAudio = draft.audioBase64?.takeIf { it.isNotBlank() && it.length <= 180_000 }
        val cleanFile = draft.fileName?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
        val cleanPollQ = draft.pollQuestion?.trim()?.take(250)?.takeIf { it.isNotEmpty() }
        val cleanPollOpts = draft.pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10)
        val cleanLocLabel = draft.locationLabel?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
        val cleanContactName = draft.sharedContactName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
        val cleanContactHandle = draft.sharedContactHandle?.trim()?.take(35)?.takeIf { it.isNotEmpty() }

        val cleanMood = draft.moodCondition?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val cleanEndOpts = draft.endingOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(5)
        val cleanEndOutcomes = draft.endingOutcomes.map { it.trim().take(400) }.take(cleanEndOpts.size)
        val cleanSeqSteps = draft.sequenceSteps.map { it.trim().take(500) }.filter { it.isNotEmpty() }.take(10)
        val cleanLockHint = draft.lockHint?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
        val cleanLockSalt = draft.lockKeySalt?.trim()?.take(64)?.takeIf { it.isNotEmpty() }
        val cleanLockHash = draft.lockKeyHash?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
        val cleanParentThreadId = draft.parentThreadId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }

        val msgType = when {
            draft.messageType == "mood_delayed" && cleanMood != null && cleanText.isNotEmpty() -> "mood_delayed"
            draft.messageType == "multi_ending" && cleanEndOpts.size >= 2 && cleanText.isNotEmpty() -> "multi_ending"
            draft.messageType == "sequence" && cleanSeqSteps.size >= 2 -> "sequence"
            draft.messageType == "key_locked" && cleanLockSalt != null && cleanLockHash != null && cleanText.isNotEmpty() -> "key_locked"
            draft.messageType == "sticker" && cleanImage != null -> "sticker"
            cleanPollQ != null && cleanPollOpts.size >= 2 -> "poll"
            cleanAudio != null -> "audio"
            cleanFile != null -> "file"
            cleanLocLabel != null -> "location"
            cleanContactName != null -> "contact"
            cleanImage != null -> "image"
            else -> "text"
        }

        if (msgType == "text" && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
        }

        val msgId = customMessageId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val now = Timestamp.now()
        val expiresAt = if (chat.disappearingSeconds > 0L) {
            System.currentTimeMillis() + chat.disappearingSeconds * 1000L
        } else null

        val previewText = when (msgType) {
            "mood_delayed" -> "💌 رسالة مؤجلة شعورياً: $cleanMood"
            "multi_ending" -> "🎭 رسالة متعددة النهايات"
            "sequence" -> "🔗 رسالة متسلسلة (${cleanSeqSteps.size} خطوات)"
            "key_locked" -> "🔑 رسالة مقفلة بمفتاح"
            "sticker" -> if (cleanText.isNotEmpty()) "✨ ملصق: $cleanText" else "✨ ملصق"
            "poll" -> "📊 استطلاع: $cleanPollQ"
            "audio" -> "🎤 رسالة صوتية (${draft.audioDurationSec} ث)"
            "file" -> "📎 ملف: $cleanFile"
            "location" -> "📍 موقع: $cleanLocLabel"
            "contact" -> "👤 جهة اتصال: $cleanContactName"
            "image" -> if (cleanText.isNotEmpty()) "📷 $cleanText" else "📷 صورة"
            else -> if (draft.initialVaultHidden) "🔐 رسالة في صندوق المخفية" else cleanText
        }.take(500)

        val msg = ChatMessage(
            id = msgId,
            chatId = chat.id,
            senderId = uid,
            senderName = senderName.trim().take(80).ifEmpty { "أنا" },
            memberUids = chat.memberUids,
            messageType = msgType,
            text = if (msgType == "sequence" && cleanText.isEmpty()) cleanSeqSteps.firstOrNull().orEmpty() else cleanText,
            imageBase64 = cleanImage,
            audioBase64 = cleanAudio,
            audioDurationSec = draft.audioDurationSec.coerceIn(0L, 300L),
            fileName = cleanFile,
            fileSizeBytes = draft.fileSizeBytes.coerceAtLeast(0L),
            pollQuestion = cleanPollQ,
            pollOptions = cleanPollOpts,
            locationLabel = cleanLocLabel,
            locationLat = draft.locationLat,
            locationLng = draft.locationLng,
            sharedContactName = cleanContactName,
            sharedContactHandle = cleanContactHandle,
            forwardedFromName = draft.forwardedFromName?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            expiresAtMillis = expiresAt,
            replyToMessageId = replyTo?.id,
            replyToSenderName = replyTo?.senderName,
            replyToText = replyTo?.let {
                when {
                    it.deleted -> "تم حذف هذه الرسالة"
                    it.text.isNotBlank() -> it.text.take(300)
                    !it.pollQuestion.isNullOrBlank() -> "📊 ${it.pollQuestion}"
                    !it.audioBase64.isNullOrBlank() -> "🎤 رسالة صوتية"
                    !it.fileName.isNullOrBlank() -> "📎 ${it.fileName}"
                    else -> "📷 صورة"
                }
            },
            readBy = listOf(uid),
            moodCondition = cleanMood,
            releaseAtMillis = draft.releaseAtMillis?.takeIf { it > 0L },
            unlockedBy = if (msgType == "mood_delayed" || msgType == "key_locked") listOf(uid) else emptyList(),
            vaultHiddenBy = if (draft.initialVaultHidden) chat.memberUids else emptyList(),
            endingOptions = cleanEndOpts,
            endingOutcomes = cleanEndOutcomes,
            parentThreadId = cleanParentThreadId,
            sequenceSteps = cleanSeqSteps,
            sequenceUnlockedCount = 1L,
            lockHint = cleanLockHint,
            lockKeySalt = cleanLockSalt,
            lockKeyHash = cleanLockHash,
            isUrgentKey = draft.isUrgentKey,
            createdAt = now,
            updatedAt = now,
            isPendingWrite = false
        )

        val currentMap = messagesFlow.value.toMutableMap()
        val existingList = currentMap[chat.id].orEmpty()
        if (existingList.none { it.id == msgId }) {
            val ordered = (existingList + msg).sortedWith(
                compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }.thenBy { it.id }
            )
            currentMap[chat.id] = retainLatestMessages(ordered, MAX_MESSAGES_PER_CHAT)
            messagesFlow.value = currentMap
            persistMessages()
        }

        if (cleanParentThreadId == null) {
            chatsFlow.value = chatsFlow.value.map { item ->
                if (item.id == chat.id) {
                    item.copy(
                        lastMessageText = previewText,
                        lastMessageSenderId = uid,
                        lastMessageType = msgType,
                        lastMessageAt = now,
                        updatedAt = now
                    )
                } else item
            }
            persistChats()
        }
        return Result.success(Unit)
    }

    fun recordIncomingWebSocketPresence(presence: WebSocketPresenceEvent) {
        val cleanHandle = presence.senderHandle.trim().lowercase().removePrefix("@")
        if (cleanHandle.isBlank()) return
        val myHandle = profileFlow.value.handle.trim().lowercase().removePrefix("@")
        if (cleanHandle == myHandle || presence.senderId == profileFlow.value.uid) return
        val peerUid = "ws_peer_$cleanHandle"
        val existing = contactsFlow.value.firstOrNull { it.contactUid == peerUid || it.handle == cleanHandle }
        val now = Timestamp.now()
        if (existing == null) {
            val newContact = Contact(
                id = peerUid,
                contactUid = peerUid,
                handle = cleanHandle,
                displayName = presence.senderName.ifBlank { cleanHandle },
                about = presence.about.ifBlank { "متصل الآن عبر WebSocket المجاني" },
                blocked = false,
                createdAt = now,
                updatedAt = now
            )
            contactsFlow.value = contactsFlow.value + newContact
            persistContacts()
        } else if (presence.senderName.isNotBlank() && existing.displayName != presence.senderName) {
            contactsFlow.value = contactsFlow.value.map {
                if (it.id == existing.id) {
                    it.copy(
                        displayName = presence.senderName,
                        about = presence.about.ifBlank { it.about },
                        updatedAt = now
                    )
                } else it
            }
            persistContacts()
        }
    }

    fun recordIncomingWebSocketMessage(incoming: WebSocketIncomingMessage) {
        val currentMap = messagesFlow.value.toMutableMap()
        val existing = currentMap[incoming.chatId].orEmpty()
        if (existing.any { it.id == incoming.id }) return

        val myProfile = profileFlow.value
        val cleanSenderHandle = incoming.senderHandle.trim().lowercase().removePrefix("@")
        val peerUid = if (cleanSenderHandle.isNotBlank()) "ws_peer_$cleanSenderHandle" else incoming.senderId

        if (cleanSenderHandle.isNotBlank() && contactsFlow.value.none { it.contactUid == peerUid || it.handle == cleanSenderHandle }) {
            val newContact = Contact(
                id = peerUid,
                contactUid = peerUid,
                handle = cleanSenderHandle,
                displayName = incoming.senderName.ifBlank { cleanSenderHandle },
                about = "متاح للتراسل والمكالمات عبر WebSocket المجاني",
                blocked = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            contactsFlow.value = contactsFlow.value + newContact
            persistContacts()
        }

        val ts = Timestamp(Date(incoming.timestampMillis))
        val preview = when (incoming.messageType) {
            "poll" -> "📊 استطلاع: ${incoming.pollQuestion.orEmpty()}"
            "file" -> "📎 ملف: ${incoming.fileName.orEmpty()}"
            "location" -> "📍 موقع: ${incoming.locationLabel.orEmpty()}"
            "contact" -> "👤 جهة اتصال: ${incoming.sharedContactName.orEmpty()}"
            "audio" -> "🎤 رسالة صوتية (${incoming.audioDurationSec} ث)"
            "image" -> if (incoming.text.isNotBlank()) "📷 ${incoming.text}" else "📷 صورة (أرسلت أونلاين)"
            "sticker" -> if (incoming.text.isNotBlank()) "✨ ملصق: ${incoming.text}" else "✨ ملصق"
            "mood_delayed" -> "💌 رسالة مؤجلة شعورياً: ${incoming.moodCondition.orEmpty()}"
            "multi_ending" -> "🎭 رسالة متعددة النهايات"
            "sequence" -> "🔗 رسالة متسلسلة (${incoming.sequenceSteps.size} خطوات)"
            "key_locked" -> "🔑 رسالة مقفلة بمفتاح"
            else -> incoming.text
        }.take(500)

        val msg = ChatMessage(
            id = incoming.id,
            chatId = incoming.chatId,
            senderId = peerUid,
            senderName = incoming.senderName,
            memberUids = listOf(myProfile.uid, peerUid).distinct(),
            messageType = incoming.messageType,
            text = incoming.text,
            audioDurationSec = incoming.audioDurationSec,
            fileName = incoming.fileName,
            fileSizeBytes = incoming.fileSizeBytes,
            pollQuestion = incoming.pollQuestion,
            pollOptions = incoming.pollOptions,
            locationLabel = incoming.locationLabel,
            locationLat = incoming.locationLat,
            locationLng = incoming.locationLng,
            sharedContactName = incoming.sharedContactName,
            sharedContactHandle = incoming.sharedContactHandle,
            forwardedFromName = incoming.forwardedFromName,
            replyToMessageId = incoming.replyToMessageId,
            replyToSenderName = incoming.replyToSenderName,
            replyToText = incoming.replyToText,
            moodCondition = incoming.moodCondition,
            releaseAtMillis = incoming.releaseAtMillis,
            endingOptions = incoming.endingOptions,
            endingOutcomes = incoming.endingOutcomes,
            sequenceSteps = incoming.sequenceSteps,
            sequenceUnlockedCount = 1L,
            lockHint = incoming.lockHint,
            lockKeySalt = incoming.lockKeySalt,
            lockKeyHash = incoming.lockKeyHash,
            isUrgentKey = incoming.isUrgentKey,
            parentThreadId = incoming.parentThreadId,
            readBy = listOf(peerUid),
            createdAt = ts,
            updatedAt = ts
        )
        val ordered = (existing + msg).sortedWith(
            compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }.thenBy { it.id }
        )
        currentMap[incoming.chatId] = retainLatestMessages(ordered, MAX_MESSAGES_PER_CHAT)
        messagesFlow.value = currentMap
        persistMessages()

        if (incoming.parentThreadId == null) {
            val hasChat = chatsFlow.value.any { it.id == incoming.chatId }
            if (!hasChat) {
                val resolvedType = when {
                    incoming.chatId == "ws_room_general" || incoming.chatId.startsWith("self_") -> "group"
                    incoming.chatId.startsWith("ch_") -> "channel"
                    incoming.chatType in listOf("group", "channel", "direct", "secret") -> incoming.chatType
                    else -> "direct"
                }
                val newChat = ChatThread(
                    id = incoming.chatId,
                    chatType = resolvedType,
                    title = incoming.chatTitle.ifBlank {
                        when {
                            incoming.chatId.startsWith("self_") -> "منشورات ${incoming.senderName.ifBlank { cleanSenderHandle.ifBlank { "عضو أفق" } }}"
                            resolvedType == "group" -> "مجموعة أونلاين"
                            resolvedType == "channel" -> "قناة أونلاين"
                            else -> ""
                        }
                    },
                    memberUids = listOf(myProfile.uid, peerUid).distinct(),
                    memberNames = mapOf(
                        myProfile.uid to myProfile.displayName.ifBlank { "أنا" },
                        peerUid to incoming.senderName.ifBlank { cleanSenderHandle.ifBlank { "مستخدم" } }
                    ),
                    createdBy = peerUid,
                    lastMessageText = preview,
                    lastMessageSenderId = peerUid,
                    lastMessageType = incoming.messageType,
                    lastMessageAt = ts,
                    unreadCounts = mapOf(myProfile.uid to 1L),
                    createdAt = ts,
                    updatedAt = ts
                )
                chatsFlow.value = listOf(newChat) + chatsFlow.value
            } else {
                chatsFlow.value = chatsFlow.value.map { item ->
                    if (item.id == incoming.chatId) {
                        val updatedUnread = item.unreadCounts.toMutableMap().apply {
                            put(myProfile.uid, (this[myProfile.uid] ?: 0L) + 1L)
                        }
                        val isNewer = (item.lastMessageAt?.toDate()?.time ?: 0L) <= incoming.timestampMillis
                        if (isNewer) {
                            item.copy(
                                lastMessageText = preview,
                                lastMessageSenderId = peerUid,
                                lastMessageType = incoming.messageType,
                                lastMessageAt = ts,
                                unreadCounts = updatedUnread,
                                updatedAt = ts
                            )
                        } else {
                            item.copy(unreadCounts = updatedUnread)
                        }
                    } else item
                }
            }
            persistChats()
        }
    }

    fun recordIncomingWebSocketMutation(mutation: WebSocketMessageMutation) {
        val currentMap = messagesFlow.value.toMutableMap()
        val list = currentMap[mutation.chatId].orEmpty()
        if (list.none { it.id == mutation.messageId }) return
        val cleanHandle = mutation.senderHandle.trim().lowercase().removePrefix("@")
        val peerUid = if (cleanHandle.isNotBlank()) "ws_peer_$cleanHandle" else mutation.senderId
        val ts = Timestamp(Date(mutation.timestampMillis))
        var changed = false
        currentMap[mutation.chatId] = list.map { msg ->
            if (msg.id != mutation.messageId) msg else {
                changed = true
                when (mutation.mutationType) {
                    "edit" -> if (mutation.text.isNotBlank()) {
                        msg.copy(text = mutation.text.take(4000), edited = true, updatedAt = ts)
                    } else msg
                    "delete" -> msg.copy(text = "تم حذف هذه الرسالة", deleted = true, updatedAt = ts)
                    "reaction" -> {
                        val updated = msg.reactions.toMutableMap()
                        if (mutation.emoji.isBlank() || updated[peerUid] == mutation.emoji) {
                            updated.remove(peerUid)
                        } else {
                            updated[peerUid] = mutation.emoji
                        }
                        msg.copy(reactions = updated)
                    }
                    "poll_vote" -> {
                        if (mutation.optionIndex in msg.pollOptions.indices) {
                            val updated = msg.pollVotes.toMutableMap().apply {
                                put(peerUid, mutation.optionIndex.toLong())
                            }
                            msg.copy(pollVotes = updated, updatedAt = ts)
                        } else msg
                    }
                    else -> msg
                }
            }
        }
        if (changed) {
            messagesFlow.value = currentMap
            persistMessages()
        }
    }

    fun recordIncomingWebSocketFeedEvent(event: WebSocketFeedEvent) {
        val myProfile = profileFlow.value
        val cleanHandle = event.senderHandle.trim().lowercase().removePrefix("@")
        val peerUid = if (cleanHandle.isNotBlank()) "ws_peer_$cleanHandle" else event.senderId
        if (cleanHandle.isNotBlank()) {
            recordIncomingWebSocketPresence(
                WebSocketPresenceEvent(
                    senderId = peerUid,
                    senderHandle = cleanHandle,
                    senderName = event.senderName,
                    timestampMillis = event.timestampMillis
                )
            )
        }
        val ts = Timestamp(Date(event.timestampMillis))
        when (event.eventType) {
            "status_post" -> {
                val id = event.targetId.ifBlank { event.id }
                if (id.isBlank() || statusesFlow.value.any { it.id == id }) return
                val status = StatusUpdate(
                    id = id,
                    userId = peerUid,
                    authorName = event.senderName.ifBlank { cleanHandle.ifBlank { "عضو أفق" } },
                    mediaType = event.mediaType,
                    videoUri = event.videoUri,
                    text = event.text.ifBlank { "حالة جديدة" },
                    backgroundColorHex = event.backgroundHex.ifBlank { "#0B2559" },
                    viewerUids = listOf(myProfile.uid, peerUid).distinct(),
                    seenBy = listOf(peerUid),
                    createdAt = ts,
                    updatedAt = ts
                )
                statusesFlow.value = (listOf(status) + statusesFlow.value).take(100)
                persistStatuses()
            }
            "status_delete" -> {
                if (event.targetId.isBlank()) return
                val next = statusesFlow.value.filterNot { it.id == event.targetId }
                if (next.size != statusesFlow.value.size) {
                    statusesFlow.value = next
                    persistStatuses()
                }
            }
            "social_post" -> {
                val id = event.targetId.ifBlank { event.id }
                if (id.isBlank() || socialPostsFlow.value.any { it.id == id }) return
                val post = SocialPost(
                    id = id,
                    authorId = peerUid,
                    authorName = event.senderName.ifBlank { cleanHandle.ifBlank { "عضو أفق" } },
                    authorHandle = cleanHandle,
                    sectionType = event.sectionType,
                    caption = event.text,
                    videoUri = event.videoUri,
                    reelAudioTitle = event.reelAudioTitle,
                    groupId = event.groupId,
                    groupName = event.groupName,
                    categoryTag = event.categoryTag.ifBlank { "عام" },
                    sharedFromTitle = event.sharedFromTitle,
                    createdAt = ts,
                    updatedAt = ts
                )
                socialPostsFlow.value = (listOf(post) + socialPostsFlow.value).take(150)
                persistSocialPosts()
            }
            "social_post_delete" -> {
                if (event.targetId.isBlank()) return
                val next = socialPostsFlow.value.filterNot { it.id == event.targetId }
                if (next.size != socialPostsFlow.value.size) {
                    socialPostsFlow.value = next
                    persistSocialPosts()
                }
            }
            "social_comment" -> {
                val postId = event.postId
                val cmtId = event.targetId.ifBlank { event.id }
                if (postId.isBlank() || cmtId.isBlank() || event.text.isBlank()) return
                val currentMap = socialCommentsFlow.value.toMutableMap()
                val existingList = currentMap[postId].orEmpty()
                if (existingList.any { it.id == cmtId }) return
                val comment = SocialComment(
                    id = cmtId,
                    postId = postId,
                    authorId = peerUid,
                    authorName = event.senderName.ifBlank { cleanHandle.ifBlank { "عضو أفق" } },
                    authorHandle = cleanHandle,
                    text = event.text,
                    createdAt = ts,
                    updatedAt = ts
                )
                currentMap[postId] = existingList + comment
                socialCommentsFlow.value = currentMap
                persistSocialComments()
                socialPostsFlow.value = socialPostsFlow.value.map {
                    if (it.id == postId) it.copy(commentCount = it.commentCount + 1L, updatedAt = ts) else it
                }
                persistSocialPosts()
            }
            "social_reaction" -> {
                val postId = event.postId
                if (postId.isBlank()) return
                val key = event.reactionKey.ifBlank { "❤️" }
                socialPostsFlow.value = socialPostsFlow.value.map { current ->
                    if (current.id != postId) current else {
                        val hasPeer = peerUid in current.likedBy
                        val nextLiked = if (event.active) (current.likedBy + peerUid).distinct() else current.likedBy.filter { it != peerUid }
                        val nextCounts = current.reactionCounts.toMutableMap()
                        val cur = nextCounts[key] ?: 0L
                        if (event.active && !hasPeer) {
                            nextCounts[key] = cur + 1L
                        } else if (!event.active && hasPeer) {
                            if (cur <= 1L) nextCounts.remove(key) else nextCounts[key] = cur - 1L
                        }
                        current.copy(likedBy = nextLiked, reactionCounts = nextCounts, updatedAt = ts)
                    }
                }
                persistSocialPosts()
            }
            "social_story" -> {
                val id = event.targetId.ifBlank { event.id }
                if (id.isBlank() || socialStoriesFlow.value.any { it.id == id }) return
                val story = SocialStory(
                    id = id,
                    authorId = peerUid,
                    authorName = event.senderName.ifBlank { cleanHandle.ifBlank { "عضو أفق" } },
                    mediaType = event.mediaType,
                    videoUri = event.videoUri,
                    text = event.text.ifBlank { "✨ قصة جديدة" },
                    backgroundHex = event.backgroundHex.ifBlank { "#0B2559" },
                    seenBy = listOf(peerUid),
                    createdAt = ts,
                    updatedAt = ts
                )
                socialStoriesFlow.value = (listOf(story) + socialStoriesFlow.value).take(80)
                persistSocialStories()
            }
            "social_story_delete" -> {
                if (event.targetId.isBlank()) return
                val next = socialStoriesFlow.value.filterNot { it.id == event.targetId }
                if (next.size != socialStoriesFlow.value.size) {
                    socialStoriesFlow.value = next
                    persistSocialStories()
                }
            }
            "social_group" -> {
                val id = event.targetId.ifBlank { event.id }
                if (id.isBlank() || event.title.isBlank() || socialGroupsFlow.value.any { it.id == id }) return
                val group = SocialGroup(
                    id = id,
                    name = event.title,
                    description = event.description,
                    category = event.categoryTag.ifBlank { "عام" },
                    coverHex = event.backgroundHex.ifBlank { "#1D4ED8" },
                    creatorId = peerUid,
                    memberUids = listOf(peerUid),
                    memberCount = 1L,
                    createdAt = ts,
                    updatedAt = ts
                )
                socialGroupsFlow.value = listOf(group) + socialGroupsFlow.value
                persistSocialGroups()
            }
            "social_group_join" -> {
                val grpId = event.targetId
                if (grpId.isBlank()) return
                socialGroupsFlow.value = socialGroupsFlow.value.map { current ->
                    if (current.id != grpId) current else {
                        val nextMembers = if (event.active) {
                            (current.memberUids + peerUid).distinct()
                        } else {
                            if (current.memberUids.size <= 1) current.memberUids else current.memberUids.filter { it != peerUid }
                        }
                        current.copy(memberUids = nextMembers, memberCount = nextMembers.size.toLong())
                    }
                }
                persistSocialGroups()
            }
        }
    }

    override suspend fun editMessage(chatId: String, message: ChatMessage, newText: String): Result<Unit> {
        val clean = newText.trim().take(4000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("أدخل نصاً صالحاً"))
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else msg.copy(text = clean, edited = true, updatedAt = Timestamp.now())
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val uid = profileFlow.value.uid
        if (optionIndex !in message.pollOptions.indices) return Result.success(Unit)
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                val updated = msg.pollVotes.toMutableMap().apply {
                    put(uid, optionIndex.toLong())
                }
                msg.copy(pollVotes = updated, updatedAt = Timestamp.now())
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val uid = profileFlow.value.uid
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                val updated = msg.reactions.toMutableMap()
                if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
                msg.copy(reactions = updated)
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = profileFlow.value.uid
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                val updated = if (uid in msg.starredBy) msg.starredBy - uid else (msg.starredBy + uid).distinct()
                msg.copy(starredBy = updated)
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun unlockSmartMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = profileFlow.value.uid
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                msg.copy(
                    unlockedBy = (msg.unlockedBy + uid).distinct(),
                    updatedAt = Timestamp.now()
                )
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun toggleVaultHidden(chatId: String, message: ChatMessage, hide: Boolean): Result<Unit> {
        val uid = profileFlow.value.uid
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                val updated = if (hide) (msg.vaultHiddenBy + uid).distinct() else msg.vaultHiddenBy - uid
                msg.copy(vaultHiddenBy = updated, updatedAt = Timestamp.now())
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun chooseMessageEnding(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val uid = profileFlow.value.uid
        if (optionIndex !in message.endingOptions.indices || message.chosenEndingIndex != null) {
            return Result.success(Unit)
        }
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                msg.copy(
                    chosenEndingIndex = optionIndex.toLong(),
                    chosenEndingBy = uid,
                    updatedAt = Timestamp.now()
                )
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun advanceMessageSequence(chatId: String, message: ChatMessage): Result<Unit> {
        val maxSteps = message.sequenceSteps.size.coerceAtLeast(1).toLong()
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else {
                msg.copy(
                    sequenceUnlockedCount = (msg.sequenceUnlockedCount + 1L).coerceIn(1L, maxSteps),
                    updatedAt = Timestamp.now()
                )
            }
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun deleteMessageForEveryone(chatId: String, message: ChatMessage): Result<Unit> {
        val currentMap = messagesFlow.value.toMutableMap()
        currentMap[chatId] = currentMap[chatId].orEmpty().map { msg ->
            if (msg.id != message.id) msg else msg.copy(text = "تم حذف هذه الرسالة", deleted = true)
        }
        messagesFlow.value = currentMap
        persistMessages()
        return Result.success(Unit)
    }

    override suspend fun postStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>
    ): Result<Unit> = postRichStatus(
        userProfile = userProfile,
        text = text,
        backgroundColorHex = backgroundColorHex,
        contacts = contacts,
        mediaType = "text",
        mediaBase64 = null,
        videoUri = null
    )

    override suspend fun postRichStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>,
        mediaType: String,
        mediaBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val cleanMediaType = when (mediaType) {
            "image", "video" -> mediaType
            else -> "text"
        }
        val cleanMedia = mediaBase64?.takeIf { it.isNotBlank() && it.length <= 120_000 }
        val cleanVideo = videoUri?.takeIf { it.isNotBlank() }?.take(600)
        val fallbackText = when (cleanMediaType) {
            "video" -> "🎥 حالة فيديو"
            "image" -> "📷 حالة صورة"
            else -> ""
        }
        val cleanText = text.trim().take(500).ifEmpty { fallbackText }
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("أدخل نص الحالة أو اختر وسائط"))
        val status = StatusUpdate(
            id = "st_${UUID.randomUUID().toString().take(10)}",
            userId = userProfile.uid,
            authorName = userProfile.displayName.ifBlank { "أنا" },
            authorPhotoUrl = userProfile.photoUrl,
            mediaType = cleanMediaType,
            mediaBase64 = cleanMedia,
            videoUri = cleanVideo,
            text = cleanText,
            backgroundColorHex = backgroundColorHex,
            viewerUids = listOf(userProfile.uid),
            seenBy = listOf(userProfile.uid),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        statusesFlow.value = listOf(status) + statusesFlow.value
        persistStatuses()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_${status.id}",
                eventType = "status_post",
                senderId = userProfile.uid,
                senderName = userProfile.displayName.ifBlank { "عضو أفق" },
                senderHandle = userProfile.handle,
                targetId = status.id,
                mediaType = if (cleanMediaType == "video" && cleanVideo?.startsWith("http") == true) "video" else "text",
                videoUri = cleanVideo?.takeIf { it.startsWith("http", ignoreCase = true) },
                text = cleanText,
                backgroundHex = backgroundColorHex,
                timestampMillis = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun markStatusSeen(status: StatusUpdate): Result<Unit> {
        val uid = profileFlow.value.uid
        statusesFlow.value = statusesFlow.value.map {
            if (it.id == status.id && uid !in it.seenBy) it.copy(seenBy = it.seenBy + uid) else it
        }
        persistStatuses()
        return Result.success(Unit)
    }

    override suspend fun deleteStatus(statusId: String): Result<Unit> {
        val me = profileFlow.value
        statusesFlow.value = statusesFlow.value.filterNot { it.id == statusId }
        persistStatuses()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_del_$statusId",
                eventType = "status_delete",
                senderId = me.uid,
                senderHandle = me.handle,
                targetId = statusId
            )
        )
        return Result.success(Unit)
    }

    override suspend fun startCall(
        callerProfile: UserProfile,
        receiverUid: String,
        receiverName: String,
        callType: String
    ): Result<CallRecord> {
        val isSelf = receiverUid == callerProfile.uid
        val call = CallRecord(
            id = "call_${UUID.randomUUID().toString().take(10)}",
            callerId = callerProfile.uid,
            callerName = callerProfile.displayName.ifBlank { "أنا" },
            receiverId = receiverUid,
            receiverName = receiverName.ifBlank { "مستخدم" },
            memberUids = listOf(callerProfile.uid, receiverUid).distinct(),
            callType = if (callType == "video") "video" else "voice",
            status = if (isSelf) "connected" else "ringing",
            durationSeconds = 0L,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        callsFlow.value = listOf(call) + callsFlow.value
        persistCalls()
        return Result.success(call)
    }

    override suspend fun answerCall(callId: String): Result<Unit> {
        callsFlow.value = callsFlow.value.map {
            if (it.id == callId) it.copy(status = "connected", updatedAt = Timestamp.now()) else it
        }
        persistCalls()
        return Result.success(Unit)
    }

    override suspend fun rejectCall(callId: String): Result<Unit> {
        callsFlow.value = callsFlow.value.map {
            if (it.id == callId) it.copy(status = "missed", updatedAt = Timestamp.now()) else it
        }
        persistCalls()
        return Result.success(Unit)
    }

    override suspend fun endCall(callId: String, durationSeconds: Long): Result<Unit> {
        callsFlow.value = callsFlow.value.map {
            if (it.id == callId) it.copy(status = "ended", durationSeconds = durationSeconds) else it
        }
        persistCalls()
        return Result.success(Unit)
    }

    private val callSignalsFlow = MutableStateFlow<Map<String, List<CallSignal>>>(emptyMap())

    fun recordIncomingWebSocketCallRing(ring: WebSocketIncomingCallRing) {
        if (callsFlow.value.any { it.id == ring.callId }) return
        val myProfile = profileFlow.value
        val cleanHandle = ring.callerHandle.trim().lowercase().removePrefix("@")
        val peerUid = if (cleanHandle.isNotBlank()) "ws_peer_$cleanHandle" else ring.callerId

        if (cleanHandle.isNotBlank() && contactsFlow.value.none { it.contactUid == peerUid || it.handle == cleanHandle }) {
            val newContact = Contact(
                id = peerUid,
                contactUid = peerUid,
                handle = cleanHandle,
                displayName = ring.callerName.ifBlank { cleanHandle },
                about = "متاح للتراسل والمكالمات عبر WebSocket المجاني",
                blocked = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            contactsFlow.value = contactsFlow.value + newContact
            persistContacts()
        }

        val call = CallRecord(
            id = ring.callId,
            callerId = peerUid,
            callerName = ring.callerName,
            receiverId = myProfile.uid,
            receiverName = myProfile.displayName.ifBlank { "أنا" },
            memberUids = listOf(peerUid, myProfile.uid).distinct(),
            callType = if (ring.callType == "video") "video" else "voice",
            status = "ringing",
            durationSeconds = 0L,
            createdAt = Timestamp(Date(ring.timestampMillis)),
            updatedAt = Timestamp.now()
        )
        callsFlow.value = listOf(call) + callsFlow.value
        persistCalls()
    }

    fun recordIncomingWebSocketCallState(evt: WebSocketCallStateEvent) {
        if (callsFlow.value.none { it.id == evt.callId }) return
        callsFlow.value = callsFlow.value.map { item ->
            if (item.id != evt.callId) item else {
                item.copy(
                    status = evt.status,
                    durationSeconds = if (evt.durationSeconds > 0L) evt.durationSeconds else item.durationSeconds,
                    updatedAt = Timestamp.now()
                )
            }
        }
        persistCalls()
    }

    fun recordIncomingWebSocketCallSignal(callId: String, signal: CallSignal) {
        val map = callSignalsFlow.value.toMutableMap()
        val existing = map[callId].orEmpty()
        if (existing.any { it.id == signal.id }) return
        map[callId] = existing + signal
        callSignalsFlow.value = map
    }

    override suspend fun deleteCall(callId: String): Result<Unit> {
        callsFlow.value = callsFlow.value.filterNot { it.id == callId }
        callSignalsFlow.value = callSignalsFlow.value - callId
        persistCalls()
        return Result.success(Unit)
    }

    override fun observeCallSignals(callId: String): Flow<List<CallSignal>> =
        callSignalsFlow.map { it[callId].orEmpty() }

    override suspend fun sendCallSignal(callId: String, signal: CallSignal): Result<Unit> {
        val id = signal.id.ifBlank { "sig_${UUID.randomUUID().toString().take(8)}" }
        val stored = signal.copy(id = id, senderId = profileFlow.value.uid, createdAt = Timestamp.now())
        val map = callSignalsFlow.value.toMutableMap()
        map[callId] = (map[callId].orEmpty() + stored)
        callSignalsFlow.value = map
        return Result.success(Unit)
    }

    override suspend fun clearCallSignals(callId: String): Result<Unit> {
        callSignalsFlow.value = callSignalsFlow.value - callId
        return Result.success(Unit)
    }

    // --- JSON PERSISTENCE ---

    private fun loadContacts(): List<Contact> {
        val raw = prefs.getString("contacts", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Contact(
                    id = o.optString("id"),
                    contactUid = o.optString("contactUid"),
                    handle = o.optString("handle"),
                    displayName = o.optString("displayName"),
                    about = o.optString("about"),
                    photoBase64 = o.optString("photoBase64").takeIf { it.isNotBlank() },
                    blocked = o.optBoolean("blocked", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistContacts() {
        val arr = JSONArray()
        contactsFlow.value.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("contactUid", c.contactUid)
                put("handle", c.handle)
                put("displayName", c.displayName)
                put("about", c.about)
                put("photoBase64", c.photoBase64.orEmpty())
                put("blocked", c.blocked)
            })
        }
        prefs.edit().putString("contacts", arr.toString()).apply()
    }

    private fun loadChats(): List<ChatThread> {
        val raw = prefs.getString("chats", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val memberUids = jsonArrayToList(o.optJSONArray("memberUids"))
                val memberNamesObj = o.optJSONObject("memberNames")
                val memberNames = buildMap {
                    memberNamesObj?.keys()?.forEach { k -> put(k, memberNamesObj.optString(k)) }
                }
                val ts = o.optLong("lastMessageAt", System.currentTimeMillis())
                ChatThread(
                    id = o.optString("id"),
                    chatType = o.optString("chatType", "direct"),
                    title = o.optString("title"),
                    description = o.optString("description"),
                    memberUids = memberUids,
                    memberNames = memberNames,
                    createdBy = o.optString("createdBy"),
                    lastMessageText = o.optString("lastMessageText"),
                    lastMessageSenderId = o.optString("lastMessageSenderId"),
                    lastMessageType = o.optString("lastMessageType", "text"),
                    lastMessageAt = Timestamp(Date(ts)),
                    pinnedBy = jsonArrayToList(o.optJSONArray("pinnedBy")),
                    mutedBy = jsonArrayToList(o.optJSONArray("mutedBy")),
                    archivedBy = jsonArrayToList(o.optJSONArray("archivedBy")),
                    pinnedMessageId = o.optString("pinnedMessageId").takeIf { it.isNotBlank() },
                    pinnedMessageText = o.optString("pinnedMessageText").takeIf { it.isNotBlank() },
                    disappearingSeconds = o.optLong("disappearingSeconds", 0L),
                    createdAt = Timestamp(Date(o.optLong("createdAt", ts)))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistChats() {
        val arr = JSONArray()
        chatsFlow.value.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("chatType", c.chatType)
                put("title", c.title)
                put("description", c.description)
                put("memberUids", JSONArray(c.memberUids))
                put("memberNames", JSONObject(c.memberNames))
                put("createdBy", c.createdBy)
                put("lastMessageText", c.lastMessageText)
                put("lastMessageSenderId", c.lastMessageSenderId)
                put("lastMessageType", c.lastMessageType)
                put("lastMessageAt", c.lastMessageAt?.toDate()?.time ?: System.currentTimeMillis())
                put("pinnedBy", JSONArray(c.pinnedBy))
                put("mutedBy", JSONArray(c.mutedBy))
                put("archivedBy", JSONArray(c.archivedBy))
                put("pinnedMessageId", c.pinnedMessageId.orEmpty())
                put("pinnedMessageText", c.pinnedMessageText.orEmpty())
                put("disappearingSeconds", c.disappearingSeconds)
                put("createdAt", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("chats", arr.toString()).apply()
    }

    private fun loadMessages(): Map<String, List<ChatMessage>> {
        val raw = prefs.getString("messages", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { chatId ->
                    val arr = root.getJSONArray(chatId)
                    val parsed = List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                        val pollVotesObj = o.optJSONObject("pollVotes")
                        val pollVotes = buildMap {
                            pollVotesObj?.keys()?.forEach { k -> put(k, pollVotesObj.optLong(k, 0L)) }
                        }
                        val reactionsObj = o.optJSONObject("reactions")
                        val reactions = buildMap {
                            reactionsObj?.keys()?.forEach { k -> put(k, reactionsObj.optString(k)) }
                        }
                        ChatMessage(
                            id = o.optString("id"),
                            chatId = chatId,
                            senderId = o.optString("senderId"),
                            senderName = o.optString("senderName"),
                            memberUids = jsonArrayToList(o.optJSONArray("memberUids")),
                            messageType = o.optString("messageType", "text"),
                            text = o.optString("text"),
                            imageBase64 = o.optString("imageBase64").takeIf { it.isNotBlank() },
                            audioBase64 = o.optString("audioBase64").takeIf { it.isNotBlank() },
                            audioDurationSec = o.optLong("audioDurationSec", 0L),
                            fileName = o.optString("fileName").takeIf { it.isNotBlank() },
                            fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                            pollQuestion = o.optString("pollQuestion").takeIf { it.isNotBlank() },
                            pollOptions = jsonArrayToList(o.optJSONArray("pollOptions")),
                            pollVotes = pollVotes,
                            locationLabel = o.optString("locationLabel").takeIf { it.isNotBlank() },
                            locationLat = if (o.has("locationLat")) o.optDouble("locationLat") else null,
                            locationLng = if (o.has("locationLng")) o.optDouble("locationLng") else null,
                            sharedContactName = o.optString("sharedContactName").takeIf { it.isNotBlank() },
                            sharedContactHandle = o.optString("sharedContactHandle").takeIf { it.isNotBlank() },
                            forwardedFromName = o.optString("forwardedFromName").takeIf { it.isNotBlank() },
                            edited = o.optBoolean("edited", false),
                            expiresAtMillis = o.optLong("expiresAtMillis", -1L).takeIf { it > 0L },
                            replyToMessageId = o.optString("replyToMessageId").takeIf { it.isNotBlank() },
                            replyToSenderName = o.optString("replyToSenderName").takeIf { it.isNotBlank() },
                            replyToText = o.optString("replyToText").takeIf { it.isNotBlank() },
                            reactions = reactions,
                            readBy = jsonArrayToList(o.optJSONArray("readBy")),
                            starredBy = jsonArrayToList(o.optJSONArray("starredBy")),
                            deleted = o.optBoolean("deleted", false),
                            moodCondition = o.optString("moodCondition").takeIf { it.isNotBlank() },
                            releaseAtMillis = o.optLong("releaseAtMillis", -1L).takeIf { it > 0L },
                            unlockedBy = jsonArrayToList(o.optJSONArray("unlockedBy")),
                            vaultHiddenBy = jsonArrayToList(o.optJSONArray("vaultHiddenBy")),
                            endingOptions = jsonArrayToList(o.optJSONArray("endingOptions")),
                            endingOutcomes = jsonArrayToList(o.optJSONArray("endingOutcomes")),
                            chosenEndingIndex = if (o.has("chosenEndingIndex")) o.optLong("chosenEndingIndex") else null,
                            chosenEndingBy = o.optString("chosenEndingBy").takeIf { it.isNotBlank() },
                            parentThreadId = o.optString("parentThreadId").takeIf { it.isNotBlank() },
                            sequenceSteps = jsonArrayToList(o.optJSONArray("sequenceSteps")),
                            sequenceUnlockedCount = o.optLong("sequenceUnlockedCount", 1L).coerceAtLeast(1L),
                            lockHint = o.optString("lockHint").takeIf { it.isNotBlank() },
                            lockKeySalt = o.optString("lockKeySalt").takeIf { it.isNotBlank() },
                            lockKeyHash = o.optString("lockKeyHash").takeIf { it.isNotBlank() },
                            isUrgentKey = o.optBoolean("isUrgentKey", false),
                            createdAt = ts,
                            updatedAt = ts
                        )
                    }.sortedWith(
                        compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }.thenBy { it.id }
                    )
                    put(chatId, retainLatestMessages(parsed, MAX_MESSAGES_PER_CHAT))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistMessages() {
        val root = JSONObject()
        messagesFlow.value.forEach { (chatId, list) ->
            val arr = JSONArray()
            retainLatestMessages(list, MAX_MESSAGES_PER_CHAT).forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("senderId", m.senderId)
                    put("senderName", m.senderName)
                    put("memberUids", JSONArray(m.memberUids))
                    put("messageType", m.messageType)
                    put("text", m.text)
                    put("imageBase64", m.imageBase64.orEmpty())
                    put("audioBase64", m.audioBase64.orEmpty())
                    put("audioDurationSec", m.audioDurationSec)
                    put("fileName", m.fileName.orEmpty())
                    put("fileSizeBytes", m.fileSizeBytes)
                    put("pollQuestion", m.pollQuestion.orEmpty())
                    put("pollOptions", JSONArray(m.pollOptions))
                    put("pollVotes", JSONObject(m.pollVotes))
                    put("locationLabel", m.locationLabel.orEmpty())
                    m.locationLat?.let { put("locationLat", it) }
                    m.locationLng?.let { put("locationLng", it) }
                    put("sharedContactName", m.sharedContactName.orEmpty())
                    put("sharedContactHandle", m.sharedContactHandle.orEmpty())
                    put("forwardedFromName", m.forwardedFromName.orEmpty())
                    put("edited", m.edited)
                    m.expiresAtMillis?.let { put("expiresAtMillis", it) }
                    put("replyToMessageId", m.replyToMessageId.orEmpty())
                    put("replyToSenderName", m.replyToSenderName.orEmpty())
                    put("replyToText", m.replyToText.orEmpty())
                    put("reactions", JSONObject(m.reactions))
                    put("readBy", JSONArray(m.readBy))
                    put("starredBy", JSONArray(m.starredBy))
                    put("deleted", m.deleted)
                    put("moodCondition", m.moodCondition.orEmpty())
                    m.releaseAtMillis?.let { put("releaseAtMillis", it) }
                    put("unlockedBy", JSONArray(m.unlockedBy))
                    put("vaultHiddenBy", JSONArray(m.vaultHiddenBy))
                    put("endingOptions", JSONArray(m.endingOptions))
                    put("endingOutcomes", JSONArray(m.endingOutcomes))
                    m.chosenEndingIndex?.let { put("chosenEndingIndex", it) }
                    put("chosenEndingBy", m.chosenEndingBy.orEmpty())
                    put("parentThreadId", m.parentThreadId.orEmpty())
                    put("sequenceSteps", JSONArray(m.sequenceSteps))
                    put("sequenceUnlockedCount", m.sequenceUnlockedCount)
                    put("lockHint", m.lockHint.orEmpty())
                    put("lockKeySalt", m.lockKeySalt.orEmpty())
                    put("lockKeyHash", m.lockKeyHash.orEmpty())
                    put("isUrgentKey", m.isUrgentKey)
                    put("createdAt", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }
            root.put(chatId, arr)
        }
        prefs.edit().putString("messages", root.toString()).apply()
    }

    private fun loadStatuses(): List<StatusUpdate> {
        val raw = prefs.getString("statuses", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                StatusUpdate(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    authorName = o.optString("authorName"),
                    mediaType = o.optString("mediaType", "text"),
                    mediaBase64 = o.optString("mediaBase64").takeIf { it.isNotBlank() },
                    videoUri = o.optString("videoUri").takeIf { it.isNotBlank() },
                    text = o.optString("text"),
                    backgroundColorHex = o.optString("backgroundColorHex", "#075E54"),
                    viewerUids = jsonArrayToList(o.optJSONArray("viewerUids")),
                    seenBy = jsonArrayToList(o.optJSONArray("seenBy")),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistStatuses() {
        val arr = JSONArray()
        statusesFlow.value.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("userId", s.userId)
                put("authorName", s.authorName)
                put("mediaType", s.mediaType)
                put("mediaBase64", s.mediaBase64.orEmpty())
                put("videoUri", s.videoUri.orEmpty())
                put("text", s.text)
                put("backgroundColorHex", s.backgroundColorHex)
                put("viewerUids", JSONArray(s.viewerUids))
                put("seenBy", JSONArray(s.seenBy))
                put("createdAt", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("statuses", arr.toString()).apply()
    }

    private fun loadCalls(): List<CallRecord> {
        val raw = prefs.getString("calls", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val createdAtMs = o.optLong("createdAt", System.currentTimeMillis())
                val ts = Timestamp(Date(createdAtMs))
                val rawStatus = o.optString("status", "ended")
                val safeStatus = if (rawStatus == "ringing" && System.currentTimeMillis() - createdAtMs > 60_000L) {
                    "missed"
                } else {
                    rawStatus
                }
                CallRecord(
                    id = o.optString("id"),
                    callerId = o.optString("callerId"),
                    callerName = o.optString("callerName"),
                    receiverId = o.optString("receiverId"),
                    receiverName = o.optString("receiverName"),
                    memberUids = jsonArrayToList(o.optJSONArray("memberUids")),
                    callType = o.optString("callType", "voice"),
                    status = safeStatus,
                    durationSeconds = o.optLong("durationSeconds", 0L),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCalls() {
        val arr = JSONArray()
        callsFlow.value.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("callerId", c.callerId)
                put("callerName", c.callerName)
                put("receiverId", c.receiverId)
                put("receiverName", c.receiverName)
                put("memberUids", JSONArray(c.memberUids))
                put("callType", c.callType)
                put("status", c.status)
                put("durationSeconds", c.durationSeconds)
                put("createdAt", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("calls", arr.toString()).apply()
    }

    // --- UNIFIED SOCIAL PLATFORM (Sections 2-6) ---

    override fun observeSocialPosts(): Flow<List<SocialPost>> =
        socialPostsFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override fun observePostComments(postId: String): Flow<List<SocialComment>> =
        socialCommentsFlow.map { map ->
            map[postId].orEmpty().sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeSocialStories(): Flow<List<SocialStory>> =
        socialStoriesFlow.map { list ->
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            list.filter { (it.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= cutoff }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeSocialGroups(): Flow<List<SocialGroup>> =
        socialGroupsFlow.map { list -> list.sortedByDescending { it.memberCount } }

    override fun observeSocialFollows(): Flow<List<SocialFollow>> = socialFollowsFlow

    override suspend fun createSocialPost(
        author: UserProfile,
        sectionType: String,
        caption: String,
        mediaImagesBase64: List<String>,
        videoUri: String?,
        reelAudioTitle: String?,
        groupId: String?,
        groupName: String?,
        categoryTag: String,
        sharedFromTitle: String?
    ): Result<SocialPost> {
        val cleanSection = when (sectionType) {
            "media", "reel" -> sectionType
            else -> "community"
        }
        val cleanCaption = caption.trim().take(2000)
        val cleanImages = mediaImagesBase64
            .mapNotNull { it.trim().takeIf { b -> b.isNotBlank() && b.length <= 120_000 } }
            .take(4)
        val cleanVideo = videoUri?.trim()?.takeIf { it.isNotBlank() }?.take(600)
        if (cleanCaption.isEmpty() && cleanImages.isEmpty() && cleanVideo == null) {
            return Result.failure(IllegalArgumentException("أضف نصاً أو صورة أو فيديو للنشر"))
        }
        val now = Timestamp.now()
        val post = SocialPost(
            id = "post_${UUID.randomUUID().toString().take(12)}",
            authorId = author.uid,
            authorName = author.displayName.ifBlank { "أنا" },
            authorHandle = author.handle,
            authorPhotoUrl = author.photoUrl,
            authorPhotoBase64 = author.photoBase64,
            sectionType = cleanSection,
            caption = cleanCaption,
            mediaImagesBase64 = cleanImages,
            videoUri = cleanVideo,
            reelAudioTitle = reelAudioTitle?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            groupId = groupId,
            groupName = groupName,
            categoryTag = categoryTag.trim().take(40).ifEmpty { "عام" },
            sharedFromTitle = sharedFromTitle?.trim()?.take(140)?.takeIf { it.isNotBlank() },
            createdAt = now,
            updatedAt = now
        )
        socialPostsFlow.value = listOf(post) + socialPostsFlow.value
        persistSocialPosts()
        val relayCaption = when {
            cleanCaption.isNotBlank() -> cleanCaption
            cleanImages.isNotEmpty() -> "📷 منشور صورة جديدة"
            cleanVideo != null -> "🎥 فيديو جديد"
            else -> ""
        }
        if (relayCaption.isNotBlank()) {
            _outgoingFeedEvents.tryEmit(
                WebSocketFeedEvent(
                    id = "fe_${post.id}",
                    eventType = "social_post",
                    senderId = author.uid,
                    senderName = author.displayName.ifBlank { "عضو أفق" },
                    senderHandle = author.handle,
                    targetId = post.id,
                    sectionType = cleanSection,
                    text = relayCaption.take(1200),
                    videoUri = cleanVideo?.takeIf { it.startsWith("http", ignoreCase = true) },
                    reelAudioTitle = post.reelAudioTitle,
                    groupId = groupId,
                    groupName = groupName,
                    categoryTag = post.categoryTag,
                    sharedFromTitle = post.sharedFromTitle,
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
        return Result.success(post)
    }

    override suspend fun togglePostReaction(post: SocialPost, reactionKey: String): Result<Unit> {
        val me = profileFlow.value
        val uid = me.uid
        val cleanKey = reactionKey.trim().ifEmpty { "❤️" }.take(8)
        var nowActive = true
        socialPostsFlow.value = socialPostsFlow.value.map { current ->
            if (current.id != post.id) current
            else {
                val alreadyLiked = uid in current.likedBy
                nowActive = !alreadyLiked
                val nextLiked = if (alreadyLiked) current.likedBy.filter { it != uid } else (current.likedBy + uid).distinct()
                val nextCounts = current.reactionCounts.toMutableMap()
                val cur = nextCounts[cleanKey] ?: 0L
                if (alreadyLiked) {
                    if (cur <= 1L) nextCounts.remove(cleanKey) else nextCounts[cleanKey] = cur - 1L
                } else {
                    nextCounts[cleanKey] = cur + 1L
                }
                current.copy(likedBy = nextLiked, reactionCounts = nextCounts, updatedAt = Timestamp.now())
            }
        }
        persistSocialPosts()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_react_${post.id}_${System.nanoTime()}",
                eventType = "social_reaction",
                senderId = uid,
                senderName = me.displayName,
                senderHandle = me.handle,
                postId = post.id,
                reactionKey = cleanKey,
                active = nowActive
            )
        )
        return Result.success(Unit)
    }

    override suspend fun toggleSavePost(post: SocialPost): Result<Unit> {
        val uid = profileFlow.value.uid
        socialPostsFlow.value = socialPostsFlow.value.map { current ->
            if (current.id != post.id) current
            else {
                val nextSaved = if (uid in current.savedBy) current.savedBy.filter { it != uid } else (current.savedBy + uid).distinct()
                current.copy(savedBy = nextSaved, updatedAt = Timestamp.now())
            }
        }
        persistSocialPosts()
        return Result.success(Unit)
    }

    override suspend fun addSocialComment(post: SocialPost, author: UserProfile, text: String): Result<Unit> {
        val clean = text.trim().take(1000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("أدخل نص التعليق"))
        val now = Timestamp.now()
        val comment = SocialComment(
            id = "cmt_${UUID.randomUUID().toString().take(10)}",
            postId = post.id,
            authorId = author.uid,
            authorName = author.displayName.ifBlank { "أنا" },
            authorHandle = author.handle,
            authorPhotoBase64 = author.photoBase64,
            text = clean,
            createdAt = now,
            updatedAt = now
        )
        val currentMap = socialCommentsFlow.value.toMutableMap()
        currentMap[post.id] = currentMap[post.id].orEmpty() + comment
        socialCommentsFlow.value = currentMap
        persistSocialComments()

        socialPostsFlow.value = socialPostsFlow.value.map {
            if (it.id == post.id) it.copy(commentCount = it.commentCount + 1L, updatedAt = now) else it
        }
        persistSocialPosts()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_${comment.id}",
                eventType = "social_comment",
                senderId = author.uid,
                senderName = author.displayName.ifBlank { "عضو أفق" },
                senderHandle = author.handle,
                targetId = comment.id,
                postId = post.id,
                text = clean,
                timestampMillis = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun sharePostToChat(
        post: SocialPost,
        chat: ChatThread,
        senderName: String
    ): Result<Unit> {
        val sectionName = when (post.sectionType) {
            "media" -> "قسم الصور والألبومات"
            "reel" -> "قسم الريلز"
            else -> "قسم المجتمع"
        }
        val snippet = buildString {
            append("🔗 مشاركة من $sectionName (@${post.authorHandle.ifBlank { post.authorName }})")
            if (post.caption.isNotBlank()) {
                append("\n")
                append(post.caption.take(300))
            }
        }
        val res = sendRichMessage(
            chat = chat,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = if (post.mediaImagesBase64.isNotEmpty()) "image" else "text",
                text = snippet,
                imageBase64 = post.mediaImagesBase64.firstOrNull(),
                forwardedFromName = post.authorName
            )
        )
        if (res.isSuccess) {
            socialPostsFlow.value = socialPostsFlow.value.map {
                if (it.id == post.id) it.copy(shareCount = it.shareCount + 1L) else it
            }
            persistSocialPosts()
        }
        return res
    }

    override suspend fun crossPostToSection(
        post: SocialPost,
        targetSection: String,
        author: UserProfile
    ): Result<SocialPost> {
        val originLabel = when (post.sectionType) {
            "media" -> "قسم الصور"
            "reel" -> "قسم الريلز"
            else -> "قسم المجتمع"
        }
        val res = createSocialPost(
            author = author,
            sectionType = targetSection,
            caption = post.caption,
            mediaImagesBase64 = post.mediaImagesBase64,
            videoUri = post.videoUri,
            reelAudioTitle = post.reelAudioTitle,
            categoryTag = post.categoryTag,
            sharedFromTitle = "مُعاد نشره من $originLabel • ${post.authorName}"
        )
        if (res.isSuccess) {
            socialPostsFlow.value = socialPostsFlow.value.map {
                if (it.id == post.id) it.copy(shareCount = it.shareCount + 1L) else it
            }
            persistSocialPosts()
        }
        return res
    }

    override suspend fun deleteSocialPost(postId: String): Result<Unit> {
        val me = profileFlow.value
        socialPostsFlow.value = socialPostsFlow.value.filterNot { it.id == postId }
        persistSocialPosts()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_delp_$postId",
                eventType = "social_post_delete",
                senderId = me.uid,
                senderHandle = me.handle,
                targetId = postId
            )
        )
        return Result.success(Unit)
    }

    override suspend fun createSocialStory(
        author: UserProfile,
        mediaType: String,
        text: String,
        backgroundHex: String,
        imageBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val cleanType = when (mediaType) {
            "image", "video" -> mediaType
            else -> "text"
        }
        val cleanText = text.trim().take(400).ifEmpty {
            when (cleanType) {
                "video" -> "🎥 قصة فيديو"
                "image" -> "📷 قصة صورة"
                else -> "✨ لحظة جديدة"
            }
        }
        val now = Timestamp.now()
        val story = SocialStory(
            id = "story_${UUID.randomUUID().toString().take(10)}",
            authorId = author.uid,
            authorName = author.displayName.ifBlank { "أنا" },
            authorPhotoBase64 = author.photoBase64,
            mediaType = cleanType,
            imageBase64 = imageBase64,
            videoUri = videoUri,
            text = cleanText,
            backgroundHex = backgroundHex,
            seenBy = listOf(author.uid),
            createdAt = now,
            updatedAt = now
        )
        socialStoriesFlow.value = listOf(story) + socialStoriesFlow.value
        persistSocialStories()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_${story.id}",
                eventType = "social_story",
                senderId = author.uid,
                senderName = author.displayName.ifBlank { "عضو أفق" },
                senderHandle = author.handle,
                targetId = story.id,
                mediaType = if (cleanType == "video" && videoUri?.startsWith("http") == true) "video" else "text",
                videoUri = videoUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                text = cleanText,
                backgroundHex = backgroundHex,
                timestampMillis = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun markSocialStorySeen(story: SocialStory): Result<Unit> {
        val uid = profileFlow.value.uid
        socialStoriesFlow.value = socialStoriesFlow.value.map {
            if (it.id == story.id && uid !in it.seenBy) it.copy(seenBy = it.seenBy + uid) else it
        }
        persistSocialStories()
        return Result.success(Unit)
    }

    override suspend fun deleteSocialStory(storyId: String): Result<Unit> {
        val me = profileFlow.value
        socialStoriesFlow.value = socialStoriesFlow.value.filterNot { it.id == storyId }
        persistSocialStories()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_dels_$storyId",
                eventType = "social_story_delete",
                senderId = me.uid,
                senderHandle = me.handle,
                targetId = storyId
            )
        )
        return Result.success(Unit)
    }

    override suspend fun createSocialGroup(
        creator: UserProfile,
        name: String,
        description: String,
        category: String,
        coverHex: String
    ): Result<SocialGroup> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("أدخل اسم المجموعة"))
        val now = Timestamp.now()
        val group = SocialGroup(
            id = "grp_${UUID.randomUUID().toString().take(10)}",
            name = cleanName,
            description = description.trim().take(400),
            category = category.trim().take(40).ifEmpty { "عام" },
            coverHex = coverHex,
            creatorId = creator.uid,
            memberUids = listOf(creator.uid),
            memberCount = 1L,
            createdAt = now,
            updatedAt = now
        )
        socialGroupsFlow.value = listOf(group) + socialGroupsFlow.value
        persistSocialGroups()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_${group.id}",
                eventType = "social_group",
                senderId = creator.uid,
                senderName = creator.displayName.ifBlank { "عضو أفق" },
                senderHandle = creator.handle,
                targetId = group.id,
                title = group.name,
                description = group.description,
                categoryTag = group.category,
                backgroundHex = group.coverHex,
                timestampMillis = System.currentTimeMillis()
            )
        )
        return Result.success(group)
    }

    override suspend fun toggleJoinSocialGroup(group: SocialGroup): Result<Unit> {
        val me = profileFlow.value
        val uid = me.uid
        var joining = true
        socialGroupsFlow.value = socialGroupsFlow.value.map { current ->
            if (current.id != group.id) current
            else {
                joining = uid !in current.memberUids
                val nextMembers = if (uid in current.memberUids) {
                    if (current.memberUids.size <= 1) current.memberUids else current.memberUids.filter { it != uid }
                } else {
                    (current.memberUids + uid).distinct()
                }
                current.copy(memberUids = nextMembers, memberCount = nextMembers.size.toLong())
            }
        }
        persistSocialGroups()
        _outgoingFeedEvents.tryEmit(
            WebSocketFeedEvent(
                id = "fe_grpjoin_${group.id}_${System.nanoTime()}",
                eventType = "social_group_join",
                senderId = uid,
                senderName = me.displayName,
                senderHandle = me.handle,
                targetId = group.id,
                active = joining
            )
        )
        return Result.success(Unit)
    }

    override suspend fun toggleFollowUser(
        follower: UserProfile,
        targetUid: String,
        targetName: String,
        targetHandle: String
    ): Result<Boolean> {
        if (targetUid.isBlank() || targetUid == follower.uid) {
            return Result.failure(IllegalArgumentException("معرّف المستخدم غير صالح"))
        }
        val edgeId = "${follower.uid}_${targetUid}"
        val exists = socialFollowsFlow.value.any { it.id == edgeId }
        if (exists) {
            socialFollowsFlow.value = socialFollowsFlow.value.filterNot { it.id == edgeId }
        } else {
            val now = Timestamp.now()
            val edge = SocialFollow(
                id = edgeId,
                followerUid = follower.uid,
                targetUid = targetUid,
                followerName = follower.displayName.ifBlank { "أنا" },
                targetName = targetName.ifBlank { "مستخدم" },
                targetHandle = targetHandle,
                createdAt = now,
                updatedAt = now
            )
            socialFollowsFlow.value = listOf(edge) + socialFollowsFlow.value
        }
        persistSocialFollows()
        return Result.success(!exists)
    }

    private fun loadSocialPosts(): List<SocialPost> {
        val raw = prefs.getString("social_posts", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                val reactObj = o.optJSONObject("reactionCounts")
                val reactionCounts = buildMap {
                    reactObj?.keys()?.forEach { k -> put(k, reactObj.optLong(k, 0L)) }
                }
                SocialPost(
                    id = o.optString("id"),
                    authorId = o.optString("authorId"),
                    authorName = o.optString("authorName"),
                    authorHandle = o.optString("authorHandle"),
                    authorPhotoBase64 = o.optString("authorPhotoBase64").takeIf { it.isNotBlank() },
                    sectionType = o.optString("sectionType", "community"),
                    caption = o.optString("caption"),
                    mediaImagesBase64 = jsonArrayToList(o.optJSONArray("mediaImagesBase64")),
                    videoUri = o.optString("videoUri").takeIf { it.isNotBlank() },
                    reelAudioTitle = o.optString("reelAudioTitle").takeIf { it.isNotBlank() },
                    groupId = o.optString("groupId").takeIf { it.isNotBlank() },
                    groupName = o.optString("groupName").takeIf { it.isNotBlank() },
                    categoryTag = o.optString("categoryTag", "عام"),
                    sharedFromTitle = o.optString("sharedFromTitle").takeIf { it.isNotBlank() },
                    likedBy = jsonArrayToList(o.optJSONArray("likedBy")),
                    reactionCounts = reactionCounts,
                    savedBy = jsonArrayToList(o.optJSONArray("savedBy")),
                    commentCount = o.optLong("commentCount", 0L),
                    shareCount = o.optLong("shareCount", 0L),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSocialPosts() {
        val arr = JSONArray()
        socialPostsFlow.value.take(150).forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("authorId", p.authorId)
                put("authorName", p.authorName)
                put("authorHandle", p.authorHandle)
                put("authorPhotoBase64", p.authorPhotoBase64.orEmpty())
                put("sectionType", p.sectionType)
                put("caption", p.caption)
                put("mediaImagesBase64", JSONArray(p.mediaImagesBase64))
                put("videoUri", p.videoUri.orEmpty())
                put("reelAudioTitle", p.reelAudioTitle.orEmpty())
                put("groupId", p.groupId.orEmpty())
                put("groupName", p.groupName.orEmpty())
                put("categoryTag", p.categoryTag)
                put("sharedFromTitle", p.sharedFromTitle.orEmpty())
                put("likedBy", JSONArray(p.likedBy))
                put("reactionCounts", JSONObject(p.reactionCounts))
                put("savedBy", JSONArray(p.savedBy))
                put("commentCount", p.commentCount)
                put("shareCount", p.shareCount)
                put("createdAt", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("social_posts", arr.toString()).apply()
    }

    private fun loadSocialComments(): Map<String, List<SocialComment>> {
        val raw = prefs.getString("social_comments", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { postId ->
                    val arr = root.getJSONArray(postId)
                    put(postId, List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                        SocialComment(
                            id = o.optString("id"),
                            postId = postId,
                            authorId = o.optString("authorId"),
                            authorName = o.optString("authorName"),
                            authorHandle = o.optString("authorHandle"),
                            authorPhotoBase64 = o.optString("authorPhotoBase64").takeIf { it.isNotBlank() },
                            text = o.optString("text"),
                            createdAt = ts,
                            updatedAt = ts
                        )
                    })
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistSocialComments() {
        val root = JSONObject()
        socialCommentsFlow.value.forEach { (postId, list) ->
            val arr = JSONArray()
            list.forEach { c ->
                arr.put(JSONObject().apply {
                    put("id", c.id)
                    put("authorId", c.authorId)
                    put("authorName", c.authorName)
                    put("authorHandle", c.authorHandle)
                    put("authorPhotoBase64", c.authorPhotoBase64.orEmpty())
                    put("text", c.text)
                    put("createdAt", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }
            root.put(postId, arr)
        }
        prefs.edit().putString("social_comments", root.toString()).apply()
    }

    private fun loadSocialStories(): List<SocialStory> {
        val raw = prefs.getString("social_stories", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                SocialStory(
                    id = o.optString("id"),
                    authorId = o.optString("authorId"),
                    authorName = o.optString("authorName"),
                    authorPhotoBase64 = o.optString("authorPhotoBase64").takeIf { it.isNotBlank() },
                    mediaType = o.optString("mediaType", "text"),
                    imageBase64 = o.optString("imageBase64").takeIf { it.isNotBlank() },
                    videoUri = o.optString("videoUri").takeIf { it.isNotBlank() },
                    text = o.optString("text"),
                    backgroundHex = o.optString("backgroundHex", "#0B2559"),
                    seenBy = jsonArrayToList(o.optJSONArray("seenBy")),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSocialStories() {
        val arr = JSONArray()
        socialStoriesFlow.value.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("authorId", s.authorId)
                put("authorName", s.authorName)
                put("authorPhotoBase64", s.authorPhotoBase64.orEmpty())
                put("mediaType", s.mediaType)
                put("imageBase64", s.imageBase64.orEmpty())
                put("videoUri", s.videoUri.orEmpty())
                put("text", s.text)
                put("backgroundHex", s.backgroundHex)
                put("seenBy", JSONArray(s.seenBy))
                put("createdAt", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("social_stories", arr.toString()).apply()
    }

    private fun loadSocialGroups(): List<SocialGroup> {
        val raw = prefs.getString("social_groups", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                SocialGroup(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    description = o.optString("description"),
                    category = o.optString("category", "عام"),
                    coverHex = o.optString("coverHex", "#1D4ED8"),
                    creatorId = o.optString("creatorId"),
                    memberUids = jsonArrayToList(o.optJSONArray("memberUids")),
                    memberCount = o.optLong("memberCount", 1L),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSocialGroups() {
        val arr = JSONArray()
        socialGroupsFlow.value.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("description", g.description)
                put("category", g.category)
                put("coverHex", g.coverHex)
                put("creatorId", g.creatorId)
                put("memberUids", JSONArray(g.memberUids))
                put("memberCount", g.memberCount)
                put("createdAt", g.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("social_groups", arr.toString()).apply()
    }

    private fun loadSocialFollows(): List<SocialFollow> {
        val raw = prefs.getString("social_follows", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("createdAt", System.currentTimeMillis())))
                SocialFollow(
                    id = o.optString("id"),
                    followerUid = o.optString("followerUid"),
                    targetUid = o.optString("targetUid"),
                    followerName = o.optString("followerName"),
                    targetName = o.optString("targetName"),
                    targetHandle = o.optString("targetHandle"),
                    createdAt = ts,
                    updatedAt = ts
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSocialFollows() {
        val arr = JSONArray()
        socialFollowsFlow.value.forEach { f ->
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("followerUid", f.followerUid)
                put("targetUid", f.targetUid)
                put("followerName", f.followerName)
                put("targetName", f.targetName)
                put("targetHandle", f.targetHandle)
                put("createdAt", f.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit().putString("social_follows", arr.toString()).apply()
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i) }
    }

    private companion object {
        val HANDLE_REGEX = Regex("^[a-z0-9_]{3,30}$")
    }
}
