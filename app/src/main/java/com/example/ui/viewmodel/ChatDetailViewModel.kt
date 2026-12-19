package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatDataSource
import com.example.data.firebase.MessageContentDraft
import com.example.data.firebase.UnifiedChatDataSource
import com.example.data.local.LocalChatDataSource
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.Contact
import com.example.data.model.UiState
import com.example.data.network.WebSocketChatClient
import com.example.data.network.WebSocketIncomingMessage
import com.example.data.network.WebSocketStatusInfo
import com.example.data.preferences.SmartMessageCrypto
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

class ChatDetailViewModel(
    private val repository: ChatDataSource,
    val currentUserId: String,
    val chatId: String,
    private val webSocketClient: WebSocketChatClient? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _liveSocketMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _reactionOverrides = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())
    private val _typingIndicator = MutableStateFlow<String?>(null)
    val typingIndicator: StateFlow<String?> = _typingIndicator.asStateFlow()

    val webSocketStatus: StateFlow<WebSocketStatusInfo> =
        webSocketClient?.status ?: MutableStateFlow(WebSocketStatusInfo())

    private var typingClearJob: Job? = null
    private var lastTypingSentMillis: Long = 0L
    private var lastKnownSenderHandle: String = ""
    private var lastKnownSenderName: String = "أنا"
    private var lastKnownContacts: List<Contact> = emptyList()

    init {
        if (webSocketClient != null) {
            viewModelScope.launch {
                webSocketClient.incomingMessages.collect { incoming ->
                    if (incoming.chatId == chatId) {
                        val relayStore = when (repository) {
                            is LocalChatDataSource -> repository
                            is UnifiedChatDataSource -> repository.publicStore
                            else -> null
                        }
                        if (relayStore != null) {
                            relayStore.recordIncomingWebSocketMessage(incoming)
                        } else {
                            val ts = Timestamp(Date(incoming.timestampMillis))
                            val socketMsg = ChatMessage(
                                id = incoming.id,
                                chatId = incoming.chatId,
                                senderId = incoming.senderId,
                                senderName = incoming.senderName,
                                memberUids = listOf(currentUserId, incoming.senderId).distinct(),
                                messageType = incoming.messageType,
                                text = incoming.text,
                                fileName = incoming.fileName,
                                fileSizeBytes = incoming.fileSizeBytes,
                                pollQuestion = incoming.pollQuestion,
                                pollOptions = incoming.pollOptions,
                                locationLabel = incoming.locationLabel,
                                locationLat = incoming.locationLat,
                                locationLng = incoming.locationLng,
                                sharedContactName = incoming.sharedContactName,
                                sharedContactHandle = incoming.sharedContactHandle,
                                replyToMessageId = incoming.replyToMessageId,
                                replyToSenderName = incoming.replyToSenderName,
                                replyToText = incoming.replyToText,
                                forwardedFromName = incoming.forwardedFromName,
                                audioDurationSec = incoming.audioDurationSec,
                                parentThreadId = incoming.parentThreadId,
                                readBy = listOf(incoming.senderId),
                                createdAt = ts,
                                updatedAt = ts,
                                isPendingWrite = false
                            )
                            val existing = _liveSocketMessages.value
                            if (existing.none { it.id == socketMsg.id }) {
                                _liveSocketMessages.value = existing + socketMsg
                            }
                        }
                    }
                }
            }
            viewModelScope.launch {
                webSocketClient.incomingMessageMutations.collect { mut ->
                    if (mut.chatId == chatId) {
                        val relayStore = when (repository) {
                            is LocalChatDataSource -> repository
                            is UnifiedChatDataSource -> repository.publicStore
                            else -> null
                        }
                        if (relayStore != null) {
                            relayStore.recordIncomingWebSocketMutation(mut)
                        } else {
                            _liveSocketMessages.value = _liveSocketMessages.value.map { msg ->
                                if (msg.id != mut.messageId) msg else when (mut.mutationType) {
                                    "edit" -> if (mut.text.isNotBlank()) msg.copy(text = mut.text, edited = true) else msg
                                    "delete" -> msg.copy(text = "تم حذف هذه الرسالة", deleted = true)
                                    "reaction" -> {
                                        val next = msg.reactions.toMutableMap()
                                        if (mut.emoji.isBlank() || next[mut.senderId] == mut.emoji) next.remove(mut.senderId) else next[mut.senderId] = mut.emoji
                                        msg.copy(reactions = next)
                                    }
                                    "poll_vote" -> {
                                        if (mut.optionIndex in msg.pollOptions.indices) {
                                            msg.copy(pollVotes = msg.pollVotes + (mut.senderId to mut.optionIndex.toLong()))
                                        } else msg
                                    }
                                    else -> msg
                                }
                            }
                        }
                    }
                }
            }
            viewModelScope.launch {
                webSocketClient.typingEvents.collect { evt ->
                    if (evt.chatId == chatId && evt.senderId != currentUserId) {
                        typingClearJob?.cancel()
                        if (evt.isTyping) {
                            _typingIndicator.value = "${evt.senderName} يكتب الآن..."
                            typingClearJob = viewModelScope.launch {
                                delay(3500L)
                                _typingIndicator.value = null
                            }
                        } else {
                            _typingIndicator.value = null
                        }
                    }
                }
            }
        }
    }

    fun syncSocketContext(senderName: String, senderHandle: String, contacts: List<Contact>) {
        if (senderName.isNotBlank()) lastKnownSenderName = senderName
        if (senderHandle.isNotBlank()) lastKnownSenderHandle = senderHandle
        if (contacts.isNotEmpty() || lastKnownContacts.isEmpty()) lastKnownContacts = contacts
    }

    val chat: StateFlow<UiState<ChatThread?>> = repository.observeChat(currentUserId, chatId)
        .map<ChatThread?, UiState<ChatThread?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing chat", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل المحادثة"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val messages: StateFlow<UiState<List<ChatMessage>>> = combine(
        repository.observeMessages(currentUserId, chatId),
        _liveSocketMessages,
        _reactionOverrides
    ) { persisted, liveSocket, reactionOverrides ->
        val seenIds = persisted.map { it.id }.toHashSet()
        val merged = (persisted + liveSocket.filter { it.id !in seenIds }).map { msg ->
            val override = reactionOverrides[msg.id]
            if (override != null) msg.copy(reactions = override) else msg
        }
        merged.sortedWith(
            compareBy<ChatMessage> {
                it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000L, 0)
            }.thenBy { it.id }
        )
    }
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing messages", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل الرسائل"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun joinSocketChat(displayName: String) {
        webSocketClient?.setActiveChat(chatId, currentUserId, displayName)
    }

    fun leaveSocketChat(displayName: String) {
        webSocketClient?.setActiveChat(null, currentUserId, displayName)
    }

    private fun resolveTargetHandles(chatThread: ChatThread?, contacts: List<Contact>): List<String> {
        val chatObj = chatThread ?: (chat.value as? UiState.Success)?.data ?: return emptyList()
        return chatObj.memberUids
            .filter { it != currentUserId }
            .mapNotNull { uid ->
                contacts.firstOrNull { it.contactUid == uid }?.handle?.takeIf { it.isNotBlank() }
                    ?: uid.takeIf { it.startsWith("ws_peer_") }?.removePrefix("ws_peer_")
            }
            .map { WebSocketChatClient.normalizeHandle(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun onComposerTextChanged(
        senderName: String,
        text: String,
        senderHandle: String = "",
        contacts: List<Contact> = emptyList()
    ) {
        val client = webSocketClient ?: return
        syncSocketContext(senderName, senderHandle, contacts)
        val currentChat = (chat.value as? UiState.Success)?.data
        val targets = resolveTargetHandles(currentChat, if (contacts.isNotEmpty()) contacts else lastKnownContacts)
        val effectiveChatType = currentChat?.chatType ?: if (chatId == "ws_room_general" || chatId.startsWith("self_")) "group" else "direct"
        val now = System.currentTimeMillis()
        if (text.isNotBlank() && now - lastTypingSentMillis > 1200L) {
            lastTypingSentMillis = now
            client.sendTyping(
                chatId = chatId,
                senderId = currentUserId,
                senderName = senderName,
                isTyping = true,
                senderHandle = senderHandle.ifBlank { lastKnownSenderHandle },
                targetHandles = targets,
                chatType = effectiveChatType
            )
        } else if (text.isBlank() && lastTypingSentMillis != 0L) {
            lastTypingSentMillis = 0L
            client.sendTyping(
                chatId = chatId,
                senderId = currentUserId,
                senderName = senderName,
                isTyping = false,
                senderHandle = senderHandle.ifBlank { lastKnownSenderHandle },
                targetHandles = targets,
                chatType = effectiveChatType
            )
        }
    }

    fun setReplyTarget(message: ChatMessage?) {
        _replyingTo.value = message
    }

    fun markRead(chatThread: ChatThread, currentMessages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            repository.markChatRead(
                chat = chatThread,
                messages = currentMessages,
                updateReadReceipts = readReceiptsEnabled
            )
        }
    }

    fun sendText(
        chatThread: ChatThread,
        senderName: String,
        text: String,
        senderHandle: String = "",
        contacts: List<Contact> = emptyList()
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        syncSocketContext(senderName, senderHandle, contacts)
        val reply = _replyingTo.value
        _replyingTo.value = null
        val msgId = UUID.randomUUID().toString()
        lastTypingSentMillis = 0L
        val targets = resolveTargetHandles(chatThread, if (contacts.isNotEmpty()) contacts else lastKnownContacts)
        val effHandle = senderHandle.ifBlank { lastKnownSenderHandle }
        webSocketClient?.sendTyping(
            chatId = chatThread.id,
            senderId = currentUserId,
            senderName = senderName,
            isTyping = false,
            senderHandle = effHandle,
            targetHandles = targets,
            chatType = chatThread.chatType
        )
        webSocketClient?.sendTextMessage(
            chatId = chatThread.id,
            messageId = msgId,
            senderId = currentUserId,
            senderName = senderName,
            text = trimmed,
            senderHandle = effHandle,
            targetHandles = targets,
            chatType = chatThread.chatType,
            chatTitle = chatThread.title,
            replyToMessageId = reply?.id,
            replyToSenderName = reply?.senderName,
            replyToText = reply?.text?.take(160)
        )
        viewModelScope.launch {
            repository.sendMessage(
                chat = chatThread,
                senderName = senderName,
                text = trimmed,
                replyTo = reply,
                customMessageId = msgId
            ).onFailure {
                _events.tryEmit(it.localizedMessage ?: "تعذر إرسال الرسالة")
            }
        }
    }

    fun sendImage(chatThread: ChatThread, senderName: String, caption: String, imageBase64: String) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "image",
                text = caption.trim(),
                imageBase64 = imageBase64
            )
        )
    }

    fun sendSticker(chatThread: ChatThread, senderName: String, stickerBase64: String, label: String = "") {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "sticker",
                text = label.trim(),
                imageBase64 = stickerBase64
            )
        )
    }

    fun sendAudio(chatThread: ChatThread, senderName: String, audioBase64: String, durationSec: Long) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "audio",
                audioBase64 = audioBase64,
                audioDurationSec = durationSec
            )
        )
    }

    fun sendPoll(chatThread: ChatThread, senderName: String, question: String, options: List<String>) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "poll",
                pollQuestion = question,
                pollOptions = options
            )
        )
    }

    fun sendFile(chatThread: ChatThread, senderName: String, fileName: String, sizeBytes: Long) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "file",
                fileName = fileName,
                fileSizeBytes = sizeBytes
            )
        )
    }

    fun sendLocation(chatThread: ChatThread, senderName: String, label: String, lat: Double?, lng: Double?) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "location",
                locationLabel = label,
                locationLat = lat,
                locationLng = lng
            )
        )
    }

    fun sendContactCard(chatThread: ChatThread, senderName: String, contactName: String, contactHandle: String) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "contact",
                sharedContactName = contactName,
                sharedContactHandle = contactHandle
            )
        )
    }

    fun sendMoodDelayedMessage(
        chatThread: ChatThread,
        senderName: String,
        text: String,
        moodCondition: String,
        delayMinutes: Int = 0,
        hideInVault: Boolean = false
    ) {
        val releaseAt = if (delayMinutes > 0) System.currentTimeMillis() + delayMinutes * 60_000L else null
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "mood_delayed",
                text = text,
                moodCondition = moodCondition,
                releaseAtMillis = releaseAt,
                initialVaultHidden = hideInVault
            )
        )
    }

    fun sendMultiEndingMessage(
        chatThread: ChatThread,
        senderName: String,
        introText: String,
        options: List<String>,
        outcomes: List<String>
    ) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "multi_ending",
                text = introText,
                endingOptions = options,
                endingOutcomes = outcomes
            )
        )
    }

    fun sendSequenceMessage(
        chatThread: ChatThread,
        senderName: String,
        title: String,
        steps: List<String>
    ) {
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "sequence",
                text = title.ifBlank { steps.firstOrNull().orEmpty() },
                sequenceSteps = steps
            )
        )
    }

    fun sendKeyLockedMessage(
        chatThread: ChatThread,
        senderName: String,
        secretText: String,
        hint: String,
        secretKey: String,
        isUrgent: Boolean = false,
        hideInVault: Boolean = false
    ) {
        val salt = SmartMessageCrypto.generateSaltHex()
        val hash = SmartMessageCrypto.hashSecretKey(salt, secretKey)
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "key_locked",
                text = secretText,
                lockHint = hint,
                lockKeySalt = salt,
                lockKeyHash = hash,
                isUrgentKey = isUrgent,
                initialVaultHidden = hideInVault
            )
        )
    }

    fun sendSubThreadMessage(
        chatThread: ChatThread,
        senderName: String,
        parentMessageId: String,
        text: String
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "text",
                text = clean,
                parentThreadId = parentMessageId
            )
        )
    }

    fun sendSpecialFlaggedText(
        chatThread: ChatThread,
        senderName: String,
        text: String,
        hideInVault: Boolean,
        isUrgent: Boolean
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        sendRichDraft(
            chatThread = chatThread,
            senderName = senderName,
            draft = MessageContentDraft(
                messageType = "text",
                text = clean,
                initialVaultHidden = hideInVault,
                isUrgentKey = isUrgent
            )
        )
    }

    private fun broadcastRichDraftOverSocket(
        chatThread: ChatThread,
        senderName: String,
        msgId: String,
        draft: MessageContentDraft,
        reply: ChatMessage?
    ) {
        val client = webSocketClient ?: return
        val targets = resolveTargetHandles(chatThread, lastKnownContacts)
        val effType = when {
            draft.messageType in listOf("mood_delayed", "multi_ending", "sequence", "key_locked", "sticker", "poll", "audio", "file", "location", "contact", "image") -> draft.messageType
            !draft.pollQuestion.isNullOrBlank() -> "poll"
            !draft.fileName.isNullOrBlank() -> "file"
            !draft.locationLabel.isNullOrBlank() -> "location"
            !draft.sharedContactName.isNullOrBlank() -> "contact"
            else -> "text"
        }
        val relayText = draft.text.trim().ifBlank {
            when (effType) {
                "image" -> "📷 صورة"
                "sticker" -> "✨ ملصق"
                "audio" -> "🎤 رسالة صوتية (${draft.audioDurationSec} ث)"
                else -> ""
            }
        }
        client.sendRichMessage(
            message = WebSocketIncomingMessage(
                id = msgId,
                chatId = chatThread.id,
                senderId = currentUserId,
                senderName = senderName,
                senderHandle = lastKnownSenderHandle,
                chatType = chatThread.chatType,
                chatTitle = chatThread.title,
                messageType = effType,
                text = relayText,
                timestampMillis = System.currentTimeMillis(),
                fileName = draft.fileName,
                fileSizeBytes = draft.fileSizeBytes,
                pollQuestion = draft.pollQuestion,
                pollOptions = draft.pollOptions,
                locationLabel = draft.locationLabel,
                locationLat = draft.locationLat,
                locationLng = draft.locationLng,
                sharedContactName = draft.sharedContactName,
                sharedContactHandle = draft.sharedContactHandle,
                replyToMessageId = reply?.id,
                replyToSenderName = reply?.senderName,
                replyToText = reply?.text?.take(160),
                forwardedFromName = draft.forwardedFromName,
                audioDurationSec = draft.audioDurationSec,
                moodCondition = draft.moodCondition,
                releaseAtMillis = draft.releaseAtMillis,
                endingOptions = draft.endingOptions,
                endingOutcomes = draft.endingOutcomes,
                sequenceSteps = draft.sequenceSteps,
                lockHint = draft.lockHint,
                lockKeySalt = draft.lockKeySalt,
                lockKeyHash = draft.lockKeyHash,
                isUrgentKey = draft.isUrgentKey,
                parentThreadId = draft.parentThreadId
            ),
            targetHandles = targets
        )
    }

    private fun broadcastMutationOverSocket(
        messageId: String,
        mutationType: String,
        text: String = "",
        emoji: String = "",
        optionIndex: Int = -1
    ) {
        val client = webSocketClient ?: return
        val currentChat = (chat.value as? UiState.Success)?.data
        val targets = resolveTargetHandles(currentChat, lastKnownContacts)
        client.sendMessageMutation(
            chatId = chatId,
            messageId = messageId,
            mutationType = mutationType,
            senderId = currentUserId,
            senderHandle = lastKnownSenderHandle,
            text = text,
            emoji = emoji,
            optionIndex = optionIndex,
            targetHandles = targets,
            chatType = currentChat?.chatType ?: if (chatId == "ws_room_general" || chatId.startsWith("self_")) "group" else "direct"
        )
    }

    private fun sendRichDraft(chatThread: ChatThread, senderName: String, draft: MessageContentDraft) {
        if (_isSending.value) return
        val reply = _replyingTo.value
        val msgId = UUID.randomUUID().toString()
        broadcastRichDraftOverSocket(chatThread, senderName, msgId, draft, reply)
        viewModelScope.launch {
            _isSending.value = true
            repository.sendRichMessage(
                chat = chatThread,
                senderName = senderName,
                draft = draft,
                replyTo = reply,
                customMessageId = msgId
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "تعذر إرسال المحتوى")
            }
            _isSending.value = false
        }
    }

    fun forwardMessage(targetChat: ChatThread, senderName: String, source: ChatMessage) {
        val msgId = UUID.randomUUID().toString()
        val draft = MessageContentDraft(
            messageType = source.messageType,
            text = source.text,
            imageBase64 = source.imageBase64,
            audioBase64 = source.audioBase64,
            audioDurationSec = source.audioDurationSec,
            fileName = source.fileName,
            fileSizeBytes = source.fileSizeBytes,
            pollQuestion = source.pollQuestion,
            pollOptions = source.pollOptions,
            locationLabel = source.locationLabel,
            locationLat = source.locationLat,
            locationLng = source.locationLng,
            sharedContactName = source.sharedContactName,
            sharedContactHandle = source.sharedContactHandle,
            forwardedFromName = source.senderName
        )
        broadcastRichDraftOverSocket(targetChat, senderName, msgId, draft, null)
        viewModelScope.launch {
            repository.sendRichMessage(targetChat, senderName, draft, customMessageId = msgId)
                .onSuccess { _events.tryEmit("تمت إعادة التوجيه بنجاح") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إعادة التوجيه") }
        }
    }

    fun editMessage(message: ChatMessage, newText: String) {
        viewModelScope.launch {
            repository.editMessage(chatId, message, newText)
                .onSuccess {
                    broadcastMutationOverSocket(message.id, "edit", text = newText.trim())
                    _events.tryEmit("تم تعديل الرسالة")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تعديل الرسالة") }
        }
    }

    fun votePoll(message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(chatId, message, optionIndex)
                .onSuccess {
                    broadcastMutationOverSocket(message.id, "poll_vote", optionIndex = optionIndex)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تسجيل التصويت") }
        }
    }

    fun pinMessage(chatThread: ChatThread, message: ChatMessage?) {
        viewModelScope.launch {
            repository.pinChatMessage(chatThread, message)
                .onSuccess {
                    _events.tryEmit(if (message != null) "تم تثبيت الرسالة في المحادثة" else "تم إلغاء تثبيت الرسالة")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر التثبيت") }
        }
    }

    fun setDisappearingTimer(chatThread: ChatThread, seconds: Long) {
        viewModelScope.launch {
            repository.setChatDisappearingTimer(chatThread, seconds)
                .onSuccess { _events.tryEmit("تم تحديث مؤقت الاختفاء التلقائي") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث المؤقت") }
        }
    }

    fun addMembers(chatThread: ChatThread, contacts: List<Contact>) {
        viewModelScope.launch {
            repository.addMembersToChat(chatThread, contacts)
                .onSuccess { _events.tryEmit("تمت إضافة الأعضاء بنجاح") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر إضافة الأعضاء") }
        }
    }

    fun clearChat(chatThread: ChatThread) {
        viewModelScope.launch {
            repository.clearChatMessages(chatThread)
                .onSuccess { _events.tryEmit("تم مسح سجل المحادثة") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر مسح المحادثة") }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        val currentMap = _reactionOverrides.value[message.id] ?: message.reactions
        val removing = currentMap[currentUserId] == emoji
        val optimisticMap = currentMap.toMutableMap().apply {
            if (removing) remove(currentUserId) else this[currentUserId] = emoji
        }
        val effectiveMessage = message.copy(reactions = currentMap)
        _reactionOverrides.value = _reactionOverrides.value + (message.id to optimisticMap)

        viewModelScope.launch {
            repository.toggleReaction(chatId, effectiveMessage, emoji)
                .onSuccess {
                    broadcastMutationOverSocket(
                        messageId = message.id,
                        mutationType = "reaction",
                        emoji = if (removing) "" else emoji
                    )
                    delay(450L)
                    if (_reactionOverrides.value[message.id] == optimisticMap) {
                        _reactionOverrides.value = _reactionOverrides.value - message.id
                    }
                }
                .onFailure {
                    _reactionOverrides.value = _reactionOverrides.value - message.id
                    _events.tryEmit(it.localizedMessage ?: "تعذر حفظ التفاعل")
                }
        }
    }

    fun toggleStar(message: ChatMessage) {
        viewModelScope.launch {
            repository.toggleStarMessage(chatId, message)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تمييز الرسالة") }
        }
    }

    fun unlockMoodMessage(message: ChatMessage) {
        val releaseAt = message.releaseAtMillis
        if (releaseAt != null && System.currentTimeMillis() < releaseAt) {
            val minsLeft = ((releaseAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
            _events.tryEmit("الرسالة مؤجلة حتى يكتمل الشرط الزمني (متبقٍ ~ $minsLeft دقيقة)")
            return
        }
        viewModelScope.launch {
            repository.unlockSmartMessage(chatId, message)
                .onSuccess { _events.tryEmit("تم فتح الرسالة الشعورية 💌") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر فتح الرسالة") }
        }
    }

    fun verifyAndUnlockKeyMessage(message: ChatMessage, enteredKey: String, onResult: (Boolean) -> Unit = {}) {
        val salt = message.lockKeySalt.orEmpty()
        val expectedHash = message.lockKeyHash.orEmpty()
        if (salt.isBlank() || expectedHash.isBlank() || !SmartMessageCrypto.verifySecretKey(salt, enteredKey, expectedHash)) {
            onResult(false)
            _events.tryEmit("المفتاح غير صحيح، راجع التلميح")
            return
        }
        viewModelScope.launch {
            repository.unlockSmartMessage(chatId, message)
                .onSuccess {
                    onResult(true)
                    _events.tryEmit("تم فتح الرسالة بالمفتاح 🔑")
                }
                .onFailure {
                    onResult(false)
                    _events.tryEmit(it.localizedMessage ?: "تعذر فتح الرسالة")
                }
        }
    }

    fun toggleVaultHidden(message: ChatMessage, hide: Boolean) {
        viewModelScope.launch {
            repository.toggleVaultHidden(chatId, message, hide)
                .onSuccess {
                    _events.tryEmit(if (hide) "تم نقل الرسالة إلى صندوق المخفية 🔐" else "تمت إعادة الرسالة للمحادثة")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر تحديث صندوق المخفية") }
        }
    }

    fun chooseMessageEnding(message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            repository.chooseMessageEnding(chatId, message, optionIndex)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر اختيار النهاية") }
        }
    }

    fun advanceMessageSequence(message: ChatMessage) {
        viewModelScope.launch {
            repository.advanceMessageSequence(chatId, message)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر عرض الخطوة التالية") }
        }
    }

    fun deleteForEveryone(message: ChatMessage) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(chatId, message)
                .onSuccess {
                    broadcastMutationOverSocket(message.id, "delete")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "تعذر حذف الرسالة") }
        }
    }

    private companion object {
        const val TAG = "ChatDetailVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
