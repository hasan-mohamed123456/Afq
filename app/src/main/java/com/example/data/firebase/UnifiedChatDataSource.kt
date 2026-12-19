package com.example.data.firebase

import com.example.data.local.LocalChatDataSource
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
import com.example.data.network.WebSocketFeedEvent
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import java.util.concurrent.ConcurrentHashMap

/**
 * Combines the cloud Firestore repository (`primary`) with the shared public WebSocket relay store
 * (`publicStore`) so every login method (Google Sign-In, account/password, sign-up, Quick Entry)
 * sees and publishes to the exact same public rooms, messages, statuses, and social feed.
 */
class UnifiedChatDataSource(
    private val primary: ChatDataSource,
    val publicStore: LocalChatDataSource
) : ChatDataSource {

    override val isCloudBacked: Boolean = primary.isCloudBacked

    private val cloudChatIds = ConcurrentHashMap.newKeySet<String>()
    private val cloudCallIds = ConcurrentHashMap.newKeySet<String>()
    private val publicCallIds = ConcurrentHashMap.newKeySet<String>()
    private val publicPostIds = ConcurrentHashMap.newKeySet<String>()
    private val publicStatusIds = ConcurrentHashMap.newKeySet<String>()
    private val publicStoryIds = ConcurrentHashMap.newKeySet<String>()
    private val publicGroupIds = ConcurrentHashMap.newKeySet<String>()
    private val cloudPostIds = ConcurrentHashMap.newKeySet<String>()
    private val cloudStatusIds = ConcurrentHashMap.newKeySet<String>()
    private val cloudStoryIds = ConcurrentHashMap.newKeySet<String>()
    private val cloudGroupIds = ConcurrentHashMap.newKeySet<String>()

    private fun isPublicOnlyChat(chatId: String): Boolean {
        if (chatId == PUBLIC_GENERAL_ROOM_ID || chatId == PUBLIC_UPDATES_CHANNEL_ID) return true
        if (chatId in cloudChatIds) return false
        return chatId.startsWith("ws_peer_") ||
            chatId.startsWith("dm_h_") ||
            publicStore.hasChat(chatId)
    }

    private fun isPublicOnlyCall(callId: String): Boolean {
        return callId !in cloudCallIds && callId in publicCallIds
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> =
        primary.observeUserProfile(userId).onEach { profile ->
            if (profile != null) {
                publicStore.syncActiveUser(profile)
            }
        }

    override fun observeContacts(userId: String): Flow<List<Contact>> =
        combine(
            primary.observeContacts(userId),
            publicStore.observeContacts(userId)
        ) { cloud, pub ->
            val seenUids = HashSet<String>()
            val seenHandles = HashSet<String>()
            val merged = ArrayList<Contact>(cloud.size + pub.size)
            cloud.forEach { c ->
                merged.add(c)
                seenUids.add(c.contactUid)
                val h = c.handle.trim().lowercase().removePrefix("@")
                if (h.isNotBlank()) seenHandles.add(h)
            }
            pub.forEach { c ->
                val h = c.handle.trim().lowercase().removePrefix("@")
                if (c.contactUid !in seenUids && (h.isBlank() || h !in seenHandles)) {
                    merged.add(c)
                    seenUids.add(c.contactUid)
                    if (h.isNotBlank()) seenHandles.add(h)
                }
            }
            merged.sortedBy { it.displayName.lowercase() }
        }

    override fun observeChats(userId: String): Flow<List<ChatThread>> =
        combine(
            primary.observeChats(userId).onEach { list ->
                cloudChatIds.clear()
                list.forEach { cloudChatIds.add(it.id) }
            },
            publicStore.observeChats(userId)
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, ChatThread>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { chat ->
                if (chat.id !in merged) {
                    merged[chat.id] = chat
                }
            }
            merged.values.sortedWith(
                compareByDescending<ChatThread> { userId in it.pinnedBy }
                    .thenByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
            )
        }

    override fun observeChat(userId: String, chatId: String): Flow<ChatThread?> =
        combine(
            primary.observeChat(userId, chatId).onEach { thread ->
                if (thread != null) cloudChatIds.add(thread.id)
            },
            publicStore.observeChat(userId, chatId)
        ) { cloud, pub ->
            cloud ?: pub
        }

    override fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> =
        combine(
            primary.observeMessages(userId, chatId),
            publicStore.observeMessages(userId, chatId)
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, ChatMessage>(cloud.size + pub.size)
            pub.forEach { merged[it.id] = it }
            cloud.forEach { merged[it.id] = it }
            retainLatestMessages(
                merged.values.sortedWith(
                    compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }.thenBy { it.id }
                ),
                MAX_MESSAGES_PER_CHAT
            )
        }

    override fun observeStatuses(userId: String): Flow<List<StatusUpdate>> =
        combine(
            primary.observeStatuses(userId).onEach { list ->
                cloudStatusIds.clear()
                list.forEach { cloudStatusIds.add(it.id) }
            },
            publicStore.observeStatuses(userId).onEach { list ->
                publicStatusIds.clear()
                list.forEach { publicStatusIds.add(it.id) }
            }
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, StatusUpdate>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeCalls(userId: String): Flow<List<CallRecord>> =
        combine(
            primary.observeCalls(userId).onEach { list ->
                cloudCallIds.clear()
                list.forEach { cloudCallIds.add(it.id) }
            },
            publicStore.observeCalls(userId).onEach { list ->
                publicCallIds.clear()
                list.forEach { publicCallIds.add(it.id) }
            }
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, CallRecord>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override suspend fun ensureUserInitialized(): Result<UserProfile> {
        val result = primary.ensureUserInitialized()
        result.getOrNull()?.let { publicStore.syncActiveUser(it) }
        return result
    }

    override suspend fun updatePresence(online: Boolean): Result<Unit> {
        publicStore.updatePresence(online)
        return primary.updatePresence(online)
    }

    override suspend fun updateProfile(
        currentProfile: UserProfile,
        displayName: String,
        about: String,
        requestedHandle: String,
        photoBase64: String?
    ): Result<Unit> {
        val res = primary.updateProfile(currentProfile, displayName, about, requestedHandle, photoBase64)
        if (res.isSuccess) {
            publicStore.updateProfile(currentProfile, displayName, about, requestedHandle, photoBase64)
        }
        return res
    }

    override suspend fun addContactByHandle(rawHandle: String): Result<Contact> {
        val cloudRes = primary.addContactByHandle(rawHandle)
        return if (cloudRes.isSuccess) {
            cloudRes
        } else {
            publicStore.addContactByHandle(rawHandle)
        }
    }

    override suspend fun toggleBlockContact(contactId: String, blocked: Boolean): Result<Unit> {
        return if (contactId.startsWith("ws_peer_")) {
            publicStore.toggleBlockContact(contactId, blocked)
        } else {
            primary.toggleBlockContact(contactId, blocked)
        }
    }

    override suspend fun deleteContact(contactId: String): Result<Unit> {
        return if (contactId.startsWith("ws_peer_")) {
            publicStore.deleteContact(contactId)
        } else {
            primary.deleteContact(contactId)
        }
    }

    override suspend fun getOrCreateSelfChat(userProfile: UserProfile): Result<String> =
        primary.getOrCreateSelfChat(userProfile)

    override suspend fun getOrCreateDirectChat(userProfile: UserProfile, contact: Contact): Result<String> {
        return if (contact.contactUid.startsWith("ws_peer_")) {
            publicStore.getOrCreateDirectChat(userProfile, contact)
        } else {
            primary.getOrCreateDirectChat(userProfile, contact)
        }
    }

    override suspend fun createSecretChat(
        userProfile: UserProfile,
        contact: Contact,
        disappearingSeconds: Long
    ): Result<String> {
        return if (contact.contactUid.startsWith("ws_peer_")) {
            publicStore.createSecretChat(userProfile, contact, disappearingSeconds)
        } else {
            primary.createSecretChat(userProfile, contact, disappearingSeconds)
        }
    }

    override suspend fun createGroupChat(
        userProfile: UserProfile,
        title: String,
        selectedContacts: List<Contact>,
        description: String
    ): Result<String> {
        return if (selectedContacts.any { it.contactUid.startsWith("ws_peer_") }) {
            publicStore.createGroupChat(userProfile, title, selectedContacts, description)
        } else {
            primary.createGroupChat(userProfile, title, selectedContacts, description)
        }
    }

    override suspend fun createChannelChat(
        userProfile: UserProfile,
        title: String,
        description: String,
        subscribers: List<Contact>
    ): Result<String> {
        return if (subscribers.any { it.contactUid.startsWith("ws_peer_") }) {
            publicStore.createChannelChat(userProfile, title, description, subscribers)
        } else {
            primary.createChannelChat(userProfile, title, description, subscribers)
        }
    }

    override suspend fun addMembersToChat(chat: ChatThread, newContacts: List<Contact>): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.addMembersToChat(chat, newContacts)
        else primary.addMembersToChat(chat, newContacts)

    override suspend fun updateChatMetadata(
        chat: ChatThread,
        title: String,
        description: String,
        disappearingSeconds: Long
    ): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.updateChatMetadata(chat, title, description, disappearingSeconds)
        else primary.updateChatMetadata(chat, title, description, disappearingSeconds)

    override suspend fun setChatDisappearingTimer(chat: ChatThread, seconds: Long): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.setChatDisappearingTimer(chat, seconds)
        else primary.setChatDisappearingTimer(chat, seconds)

    override suspend fun pinChatMessage(chat: ChatThread, message: ChatMessage?): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.pinChatMessage(chat, message)
        else primary.pinChatMessage(chat, message)

    override suspend fun clearChatMessages(chat: ChatThread): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.clearChatMessages(chat)
        else primary.clearChatMessages(chat)

    override suspend fun toggleChatFlag(chat: ChatThread, field: String, enabled: Boolean): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.toggleChatFlag(chat, field, enabled)
        else primary.toggleChatFlag(chat, field, enabled)

    override suspend fun markChatRead(
        chat: ChatThread,
        messages: List<ChatMessage>,
        updateReadReceipts: Boolean
    ): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.markChatRead(chat, messages, updateReadReceipts)
        else primary.markChatRead(chat, messages, updateReadReceipts)

    override suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        imageBase64: String?,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) {
            publicStore.sendMessage(chat, senderName, text, imageBase64, replyTo, customMessageId)
        } else {
            primary.sendMessage(chat, senderName, text, imageBase64, replyTo, customMessageId)
        }

    override suspend fun sendRichMessage(
        chat: ChatThread,
        senderName: String,
        draft: MessageContentDraft,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) {
            publicStore.sendRichMessage(chat, senderName, draft, replyTo, customMessageId)
        } else {
            primary.sendRichMessage(chat, senderName, draft, replyTo, customMessageId)
        }

    override suspend fun editMessage(chatId: String, message: ChatMessage, newText: String): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.editMessage(chatId, message, newText)
        else primary.editMessage(chatId, message, newText)

    override suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.votePoll(chatId, message, optionIndex)
        else primary.votePoll(chatId, message, optionIndex)

    override suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.toggleReaction(chatId, message, emoji)
        else primary.toggleReaction(chatId, message, emoji)

    override suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.toggleStarMessage(chatId, message)
        else primary.toggleStarMessage(chatId, message)

    override suspend fun unlockSmartMessage(chatId: String, message: ChatMessage): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.unlockSmartMessage(chatId, message)
        else primary.unlockSmartMessage(chatId, message)

    override suspend fun toggleVaultHidden(chatId: String, message: ChatMessage, hide: Boolean): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.toggleVaultHidden(chatId, message, hide)
        else primary.toggleVaultHidden(chatId, message, hide)

    override suspend fun chooseMessageEnding(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.chooseMessageEnding(chatId, message, optionIndex)
        else primary.chooseMessageEnding(chatId, message, optionIndex)

    override suspend fun advanceMessageSequence(chatId: String, message: ChatMessage): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.advanceMessageSequence(chatId, message)
        else primary.advanceMessageSequence(chatId, message)

    override suspend fun deleteMessageForEveryone(chatId: String, message: ChatMessage): Result<Unit> =
        if (isPublicOnlyChat(chatId)) publicStore.deleteMessageForEveryone(chatId, message)
        else primary.deleteMessageForEveryone(chatId, message)

    override suspend fun postStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>
    ): Result<Unit> = postRichStatus(userProfile, text, backgroundColorHex, contacts)

    override suspend fun postRichStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>,
        mediaType: String,
        mediaBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val cloudRes = primary.postRichStatus(
            userProfile,
            text,
            backgroundColorHex,
            contacts,
            mediaType,
            mediaBase64,
            videoUri
        )
        if (cloudRes.isSuccess) {
            val cleanText = text.trim().take(500).ifEmpty {
                when (mediaType) {
                    "video" -> "🎥 حالة فيديو"
                    "image" -> "📷 حالة صورة"
                    else -> "حالة جديدة"
                }
            }
            publicStore.publishFeedEvent(
                WebSocketFeedEvent(
                    id = "fe_st_${userProfile.uid}_${System.nanoTime()}",
                    eventType = "status_post",
                    senderId = userProfile.uid,
                    senderName = userProfile.displayName.ifBlank { "عضو أفق" },
                    senderHandle = userProfile.handle,
                    targetId = "st_${userProfile.uid}_${System.currentTimeMillis()}",
                    mediaType = if (mediaType == "video" && videoUri?.startsWith("http", ignoreCase = true) == true) "video" else "text",
                    videoUri = videoUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                    text = cleanText,
                    backgroundHex = backgroundColorHex,
                    timestampMillis = System.currentTimeMillis()
                )
            )
            return cloudRes
        }
        return publicStore.postRichStatus(userProfile, text, backgroundColorHex, contacts, mediaType, mediaBase64, videoUri)
    }

    override suspend fun markStatusSeen(status: StatusUpdate): Result<Unit> =
        if (status.id !in cloudStatusIds && status.id in publicStatusIds) {
            publicStore.markStatusSeen(status)
        } else {
            primary.markStatusSeen(status)
        }

    override suspend fun deleteStatus(statusId: String): Result<Unit> {
        val cloudRes = if (statusId in cloudStatusIds || statusId !in publicStatusIds) {
            primary.deleteStatus(statusId)
        } else {
            Result.success(Unit)
        }
        publicStore.deleteStatus(statusId)
        return cloudRes
    }

    override suspend fun startCall(
        callerProfile: UserProfile,
        receiverUid: String,
        receiverName: String,
        callType: String
    ): Result<CallRecord> {
        return if (receiverUid.startsWith("ws_peer_")) {
            publicStore.startCall(callerProfile, receiverUid, receiverName, callType)
        } else {
            primary.startCall(callerProfile, receiverUid, receiverName, callType)
        }
    }

    override suspend fun answerCall(callId: String): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.answerCall(callId) else primary.answerCall(callId)

    override suspend fun rejectCall(callId: String): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.rejectCall(callId) else primary.rejectCall(callId)

    override suspend fun endCall(callId: String, durationSeconds: Long): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.endCall(callId, durationSeconds) else primary.endCall(callId, durationSeconds)

    override suspend fun deleteCall(callId: String): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.deleteCall(callId) else primary.deleteCall(callId)

    override fun observeCallSignals(callId: String): Flow<List<CallSignal>> =
        combine(
            primary.observeCallSignals(callId),
            publicStore.observeCallSignals(callId)
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, CallSignal>(cloud.size + pub.size)
            pub.forEach { merged[it.id] = it }
            cloud.forEach { merged[it.id] = it }
            merged.values.toList()
        }

    override suspend fun sendCallSignal(callId: String, signal: CallSignal): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.sendCallSignal(callId, signal) else primary.sendCallSignal(callId, signal)

    override suspend fun clearCallSignals(callId: String): Result<Unit> =
        if (isPublicOnlyCall(callId)) publicStore.clearCallSignals(callId) else primary.clearCallSignals(callId)

    // --- UNIFIED SOCIAL PLATFORM ---

    override fun observeSocialPosts(): Flow<List<SocialPost>> =
        combine(
            primary.observeSocialPosts().onEach { list ->
                cloudPostIds.clear()
                list.forEach { cloudPostIds.add(it.id) }
            },
            publicStore.observeSocialPosts().onEach { list ->
                publicPostIds.clear()
                list.forEach { publicPostIds.add(it.id) }
            }
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, SocialPost>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observePostComments(postId: String): Flow<List<SocialComment>> =
        combine(
            primary.observePostComments(postId),
            publicStore.observePostComments(postId)
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, SocialComment>(cloud.size + pub.size)
            pub.forEach { merged[it.id] = it }
            cloud.forEach { merged[it.id] = it }
            merged.values.sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeSocialStories(): Flow<List<SocialStory>> =
        combine(
            primary.observeSocialStories().onEach { list ->
                cloudStoryIds.clear()
                list.forEach { cloudStoryIds.add(it.id) }
            },
            publicStore.observeSocialStories().onEach { list ->
                publicStoryIds.clear()
                list.forEach { publicStoryIds.add(it.id) }
            }
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, SocialStory>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeSocialGroups(): Flow<List<SocialGroup>> =
        combine(
            primary.observeSocialGroups().onEach { list ->
                cloudGroupIds.clear()
                list.forEach { cloudGroupIds.add(it.id) }
            },
            publicStore.observeSocialGroups().onEach { list ->
                publicGroupIds.clear()
                list.forEach { publicGroupIds.add(it.id) }
            }
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, SocialGroup>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.sortedByDescending { it.memberCount }
        }

    override fun observeSocialFollows(): Flow<List<SocialFollow>> =
        combine(
            primary.observeSocialFollows(),
            publicStore.observeSocialFollows()
        ) { cloud, pub ->
            val merged = LinkedHashMap<String, SocialFollow>(cloud.size + pub.size)
            cloud.forEach { merged[it.id] = it }
            pub.forEach { if (it.id !in merged) merged[it.id] = it }
            merged.values.toList()
        }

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
        val cloudRes = primary.createSocialPost(
            author,
            sectionType,
            caption,
            mediaImagesBase64,
            videoUri,
            reelAudioTitle,
            groupId,
            groupName,
            categoryTag,
            sharedFromTitle
        )
        val post = cloudRes.getOrNull()
        if (post != null) {
            val relayText = when {
                post.caption.isNotBlank() -> post.caption
                post.mediaImagesBase64.isNotEmpty() -> "📷 منشور صورة جديدة"
                !post.videoUri.isNullOrBlank() -> "🎥 فيديو جديد"
                else -> ""
            }
            if (relayText.isNotBlank()) {
                publicStore.publishFeedEvent(
                    WebSocketFeedEvent(
                        id = "fe_${post.id}",
                        eventType = "social_post",
                        senderId = author.uid,
                        senderName = author.displayName.ifBlank { "عضو أفق" },
                        senderHandle = author.handle,
                        targetId = post.id,
                        sectionType = post.sectionType,
                        text = relayText.take(1200),
                        videoUri = post.videoUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                        reelAudioTitle = post.reelAudioTitle,
                        groupId = post.groupId,
                        groupName = post.groupName,
                        categoryTag = post.categoryTag,
                        sharedFromTitle = post.sharedFromTitle,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }
            return cloudRes
        }
        return publicStore.createSocialPost(
            author,
            sectionType,
            caption,
            mediaImagesBase64,
            videoUri,
            reelAudioTitle,
            groupId,
            groupName,
            categoryTag,
            sharedFromTitle
        )
    }

    override suspend fun togglePostReaction(post: SocialPost, reactionKey: String): Result<Unit> {
        return if (post.id !in cloudPostIds && post.id in publicPostIds) {
            publicStore.togglePostReaction(post, reactionKey)
        } else {
            val res = primary.togglePostReaction(post, reactionKey)
            if (res.isSuccess) {
                val me = publicStore.currentUserProfile()
                val alreadyLiked = me.uid in post.likedBy
                publicStore.publishFeedEvent(
                    WebSocketFeedEvent(
                        id = "fe_react_${post.id}_${System.nanoTime()}",
                        eventType = "social_reaction",
                        senderId = me.uid,
                        senderName = me.displayName,
                        senderHandle = me.handle,
                        postId = post.id,
                        reactionKey = reactionKey.trim().ifEmpty { "❤️" }.take(8),
                        active = !alreadyLiked,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }
            res
        }
    }

    override suspend fun toggleSavePost(post: SocialPost): Result<Unit> =
        if (post.id !in cloudPostIds && post.id in publicPostIds) {
            publicStore.toggleSavePost(post)
        } else {
            primary.toggleSavePost(post)
        }

    override suspend fun addSocialComment(post: SocialPost, author: UserProfile, text: String): Result<Unit> {
        val clean = text.trim().take(1000)
        return if (post.id !in cloudPostIds && post.id in publicPostIds) {
            publicStore.addSocialComment(post, author, clean)
        } else {
            val res = primary.addSocialComment(post, author, clean)
            if (res.isSuccess && clean.isNotBlank()) {
                publicStore.publishFeedEvent(
                    WebSocketFeedEvent(
                        id = "fe_cmt_${post.id}_${System.nanoTime()}",
                        eventType = "social_comment",
                        senderId = author.uid,
                        senderName = author.displayName.ifBlank { "عضو أفق" },
                        senderHandle = author.handle,
                        postId = post.id,
                        targetId = "cmt_${author.uid}_${System.currentTimeMillis()}",
                        text = clean,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }
            res
        }
    }

    override suspend fun sharePostToChat(post: SocialPost, chat: ChatThread, senderName: String): Result<Unit> =
        if (isPublicOnlyChat(chat.id)) publicStore.sharePostToChat(post, chat, senderName)
        else primary.sharePostToChat(post, chat, senderName)

    override suspend fun crossPostToSection(post: SocialPost, targetSection: String, author: UserProfile): Result<SocialPost> {
        val res = primary.crossPostToSection(post, targetSection, author)
        val created = res.getOrNull()
        if (created != null) {
            publicStore.publishFeedEvent(
                WebSocketFeedEvent(
                    id = "fe_${created.id}",
                    eventType = "social_post",
                    senderId = author.uid,
                    senderName = author.displayName.ifBlank { "عضو أفق" },
                    senderHandle = author.handle,
                    targetId = created.id,
                    sectionType = created.sectionType,
                    text = created.caption.ifBlank { "منشور مشترك" }.take(1200),
                    videoUri = created.videoUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                    reelAudioTitle = created.reelAudioTitle,
                    groupId = created.groupId,
                    groupName = created.groupName,
                    categoryTag = created.categoryTag,
                    sharedFromTitle = created.sharedFromTitle,
                    timestampMillis = System.currentTimeMillis()
                )
            )
            return res
        }
        return publicStore.crossPostToSection(post, targetSection, author)
    }

    override suspend fun deleteSocialPost(postId: String): Result<Unit> {
        val cloudRes = if (postId in cloudPostIds || postId !in publicPostIds) {
            primary.deleteSocialPost(postId)
        } else {
            Result.success(Unit)
        }
        publicStore.deleteSocialPost(postId)
        return cloudRes
    }

    override suspend fun createSocialStory(
        author: UserProfile,
        mediaType: String,
        text: String,
        backgroundHex: String,
        imageBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val res = primary.createSocialStory(author, mediaType, text, backgroundHex, imageBase64, videoUri)
        if (res.isSuccess) {
            val cleanText = text.trim().take(400).ifEmpty {
                when (mediaType) {
                    "video" -> "🎥 قصة فيديو"
                    "image" -> "📷 قصة صورة"
                    else -> "✨ قصة جديدة"
                }
            }
            publicStore.publishFeedEvent(
                WebSocketFeedEvent(
                    id = "fe_sty_${author.uid}_${System.nanoTime()}",
                    eventType = "social_story",
                    senderId = author.uid,
                    senderName = author.displayName.ifBlank { "عضو أفق" },
                    senderHandle = author.handle,
                    targetId = "sty_${author.uid}_${System.currentTimeMillis()}",
                    mediaType = if (mediaType == "video" && videoUri?.startsWith("http", ignoreCase = true) == true) "video" else "text",
                    videoUri = videoUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                    text = cleanText,
                    backgroundHex = backgroundHex,
                    timestampMillis = System.currentTimeMillis()
                )
            )
            return res
        }
        return publicStore.createSocialStory(author, mediaType, text, backgroundHex, imageBase64, videoUri)
    }

    override suspend fun markSocialStorySeen(story: SocialStory): Result<Unit> =
        if (story.id !in cloudStoryIds && story.id in publicStoryIds) {
            publicStore.markSocialStorySeen(story)
        } else {
            primary.markSocialStorySeen(story)
        }

    override suspend fun deleteSocialStory(storyId: String): Result<Unit> {
        val cloudRes = if (storyId in cloudStoryIds || storyId !in publicStoryIds) {
            primary.deleteSocialStory(storyId)
        } else {
            Result.success(Unit)
        }
        publicStore.deleteSocialStory(storyId)
        return cloudRes
    }

    override suspend fun createSocialGroup(
        creator: UserProfile,
        name: String,
        description: String,
        category: String,
        coverHex: String
    ): Result<SocialGroup> {
        val res = primary.createSocialGroup(creator, name, description, category, coverHex)
        val group = res.getOrNull()
        if (group != null) {
            publicStore.publishFeedEvent(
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
            return res
        }
        return publicStore.createSocialGroup(creator, name, description, category, coverHex)
    }

    override suspend fun toggleJoinSocialGroup(group: SocialGroup): Result<Unit> =
        if (group.id !in cloudGroupIds && group.id in publicGroupIds) {
            publicStore.toggleJoinSocialGroup(group)
        } else {
            val res = primary.toggleJoinSocialGroup(group)
            if (res.isSuccess) {
                val me = publicStore.currentUserProfile()
                val joined = me.uid !in group.memberUids
                publicStore.publishFeedEvent(
                    WebSocketFeedEvent(
                        id = "fe_grpjoin_${group.id}_${System.nanoTime()}",
                        eventType = "social_group_join",
                        senderId = me.uid,
                        senderName = me.displayName,
                        senderHandle = me.handle,
                        targetId = group.id,
                        active = joined,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }
            res
        }

    override suspend fun toggleFollowUser(
        follower: UserProfile,
        targetUid: String,
        targetName: String,
        targetHandle: String
    ): Result<Boolean> =
        if (targetUid.startsWith("ws_peer_")) {
            publicStore.toggleFollowUser(follower, targetUid, targetName, targetHandle)
        } else {
            primary.toggleFollowUser(follower, targetUid, targetName, targetHandle)
        }

    companion object {
        const val PUBLIC_GENERAL_ROOM_ID = "ws_room_general"
        const val PUBLIC_UPDATES_CHANNEL_ID = "ch_watsgram_updates"
    }
}
