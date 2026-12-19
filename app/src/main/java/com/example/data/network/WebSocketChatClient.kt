package com.example.data.network

import android.util.Log
import com.example.data.model.CallSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.TimeUnit

enum class WebSocketStatus(val labelAr: String) {
    DISCONNECTED("غير متصل"),
    CONNECTING("جارٍ الاتصال..."),
    CONNECTED("متصل أونلاين (WebSocket مجاني)"),
    RECONNECTING("إعادة الاتصال..."),
    ERROR("تعذر الاتصال")
}

data class WebSocketStatusInfo(
    val status: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    val serverUrl: String = "",
    val errorMessage: String? = null,
    val isBuiltinRelay: Boolean = false
)

data class WebSocketIncomingMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long,
    val senderHandle: String = "",
    val chatType: String = "direct",
    val chatTitle: String = "",
    val messageType: String = "text",
    val fileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val locationLabel: String? = null,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val sharedContactName: String? = null,
    val sharedContactHandle: String? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val forwardedFromName: String? = null,
    val audioDurationSec: Long = 0L,
    val moodCondition: String? = null,
    val releaseAtMillis: Long? = null,
    val endingOptions: List<String> = emptyList(),
    val endingOutcomes: List<String> = emptyList(),
    val sequenceSteps: List<String> = emptyList(),
    val lockHint: String? = null,
    val lockKeySalt: String? = null,
    val lockKeyHash: String? = null,
    val isUrgentKey: Boolean = false,
    val parentThreadId: String? = null
)

data class WebSocketMessageMutation(
    val id: String,
    val chatId: String,
    val messageId: String,
    val mutationType: String, // "edit", "delete", "reaction", "poll_vote"
    val senderId: String,
    val senderHandle: String = "",
    val text: String = "",
    val emoji: String = "",
    val optionIndex: Int = -1,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class WebSocketFeedEvent(
    val id: String,
    val eventType: String, // status_post, status_delete, social_post, social_post_delete, social_comment, social_reaction, social_story, social_story_delete, social_group, social_group_join
    val senderId: String,
    val senderName: String = "",
    val senderHandle: String = "",
    val targetId: String = "",
    val postId: String = "",
    val sectionType: String = "community",
    val text: String = "",
    val backgroundHex: String = "#0B2559",
    val categoryTag: String = "عام",
    val mediaType: String = "text",
    val videoUri: String? = null,
    val reelAudioTitle: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val sharedFromTitle: String? = null,
    val reactionKey: String = "❤️",
    val active: Boolean = true,
    val title: String = "",
    val description: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class WebSocketPresenceEvent(
    val senderId: String,
    val senderHandle: String,
    val senderName: String,
    val about: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class WebSocketTypingEvent(
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val isTyping: Boolean,
    val senderHandle: String = ""
)

data class WebSocketIncomingCallRing(
    val callId: String,
    val callerId: String,
    val callerHandle: String,
    val callerName: String,
    val callType: String,
    val timestampMillis: Long
)

data class WebSocketCallStateEvent(
    val callId: String,
    val senderId: String,
    val senderHandle: String,
    val status: String,
    val durationSeconds: Long = 0L
)

data class WebSocketCallSignalEvent(
    val callId: String,
    val signal: CallSignal,
    val senderHandle: String = ""
)

class WebSocketChatClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(WebSocketStatusInfo())
    val status: StateFlow<WebSocketStatusInfo> = _status.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<WebSocketIncomingMessage>(extraBufferCapacity = 128)
    val incomingMessages: SharedFlow<WebSocketIncomingMessage> = _incomingMessages.asSharedFlow()

    private val _incomingMessageMutations = MutableSharedFlow<WebSocketMessageMutation>(extraBufferCapacity = 64)
    val incomingMessageMutations: SharedFlow<WebSocketMessageMutation> = _incomingMessageMutations.asSharedFlow()

    private val _incomingFeedEvents = MutableSharedFlow<WebSocketFeedEvent>(extraBufferCapacity = 128)
    val incomingFeedEvents: SharedFlow<WebSocketFeedEvent> = _incomingFeedEvents.asSharedFlow()

    private val _incomingPresence = MutableSharedFlow<WebSocketPresenceEvent>(extraBufferCapacity = 64)
    val incomingPresence: SharedFlow<WebSocketPresenceEvent> = _incomingPresence.asSharedFlow()

    private val _typingEvents = MutableSharedFlow<WebSocketTypingEvent>(extraBufferCapacity = 32)
    val typingEvents: SharedFlow<WebSocketTypingEvent> = _typingEvents.asSharedFlow()

    private val _incomingCallRings = MutableSharedFlow<WebSocketIncomingCallRing>(extraBufferCapacity = 16)
    val incomingCallRings: SharedFlow<WebSocketIncomingCallRing> = _incomingCallRings.asSharedFlow()

    private val _incomingCallStates = MutableSharedFlow<WebSocketCallStateEvent>(extraBufferCapacity = 16)
    val incomingCallStates: SharedFlow<WebSocketCallStateEvent> = _incomingCallStates.asSharedFlow()

    private val _incomingCallSignals = MutableSharedFlow<WebSocketCallSignalEvent>(extraBufferCapacity = 128)
    val incomingCallSignals: SharedFlow<WebSocketCallSignalEvent> = _incomingCallSignals.asSharedFlow()

    private val lock = Any()
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var shouldMaintainConnection = false
    private var reconnectAttempts = 0

    private var currentUrl: String = ""
    private var currentUserId: String = ""
    private var currentDisplayName: String = ""
    private var currentUserHandle: String = ""
    private var currentAbout: String = ""
    private var activeChatId: String? = null

    private val recentSentIds = Collections.synchronizedSet(LinkedHashSet<String>())

    fun connect(
        rawUrl: String,
        userId: String,
        displayName: String,
        userHandle: String = "",
        about: String = ""
    ) {
        val cleanUrl = rawUrl.trim()
        val cleanHandle = normalizeHandle(userHandle)
        if (cleanUrl.isEmpty()) {
            disconnect()
            return
        }
        val builtin = isBuiltinFreeUrl(cleanUrl)
        if (!builtin &&
            !cleanUrl.startsWith("ws://", ignoreCase = true) &&
            !cleanUrl.startsWith("wss://", ignoreCase = true)
        ) {
            _status.value = WebSocketStatusInfo(
                status = WebSocketStatus.ERROR,
                serverUrl = cleanUrl,
                errorMessage = "يجب أن يبدأ رابط WebSocket بـ wss:// أو ws://",
                isBuiltinRelay = false
            )
            return
        }

        synchronized(lock) {
            if (shouldMaintainConnection &&
                currentUrl == cleanUrl &&
                currentUserId == userId &&
                currentUserHandle == cleanHandle &&
                (_status.value.status == WebSocketStatus.CONNECTED || _status.value.status == WebSocketStatus.CONNECTING)
            ) {
                currentDisplayName = displayName
                currentAbout = about
                return
            }
            reconnectJob?.cancel()
            webSocket?.close(1000, "Reconfiguring")
            webSocket = null
            shouldMaintainConnection = true
            reconnectAttempts = 0
            currentUrl = cleanUrl
            currentUserId = userId
            currentDisplayName = displayName
            currentUserHandle = cleanHandle
            currentAbout = about
        }

        openSocket(isReconnect = false)
    }

    internal fun buildBuiltinSocketEndpoint(handle: String): String {
        val cleanHandle = normalizeHandle(handle)
        val topics = buildList {
            if (cleanHandle.isNotBlank()) add(topicForHandle(cleanHandle))
            add(BUILTIN_LOBBY_TOPIC)
            add(BUILTIN_FEED_TOPIC)
        }.distinct().joinToString(",")
        return "$NTFY_WSS_BASE/$topics/ws?since=all"
    }

    private fun openSocket(isReconnect: Boolean) {
        val (url, handle) = synchronized(lock) { currentUrl to currentUserHandle }
        if (url.isBlank()) return
        val builtin = isBuiltinFreeUrl(url)
        val socketEndpoint = if (builtin) {
            buildBuiltinSocketEndpoint(handle)
        } else {
            url
        }

        _status.value = WebSocketStatusInfo(
            status = if (isReconnect) WebSocketStatus.RECONNECTING else WebSocketStatus.CONNECTING,
            serverUrl = url,
            errorMessage = null,
            isBuiltinRelay = builtin
        )

        val request = try {
            Request.Builder().url(socketEndpoint).build()
        } catch (e: Exception) {
            _status.value = WebSocketStatusInfo(
                status = WebSocketStatus.ERROR,
                serverUrl = url,
                errorMessage = e.localizedMessage ?: "رابط WebSocket غير صالح",
                isBuiltinRelay = builtin
            )
            return
        }

        val socket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(lock) {
                    if (this@WebSocketChatClient.webSocket !== webSocket) return
                    reconnectAttempts = 0
                }
                _status.value = WebSocketStatusInfo(
                    status = WebSocketStatus.CONNECTED,
                    serverUrl = url,
                    errorMessage = null,
                    isBuiltinRelay = builtin
                )
                if (builtin) {
                    sendPresence()
                } else {
                    sendJoinFrame(webSocket)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val retry = synchronized(lock) {
                    if (this@WebSocketChatClient.webSocket !== webSocket) return
                    this@WebSocketChatClient.webSocket = null
                    shouldMaintainConnection
                }
                if (retry) {
                    scheduleReconnect(reason.ifBlank { null })
                } else {
                    _status.value = WebSocketStatusInfo(
                        status = WebSocketStatus.DISCONNECTED,
                        serverUrl = url,
                        isBuiltinRelay = builtin
                    )
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "WebSocket failure: ${t.message}")
                val retry = synchronized(lock) {
                    if (this@WebSocketChatClient.webSocket !== webSocket) return
                    this@WebSocketChatClient.webSocket = null
                    shouldMaintainConnection
                }
                val errMsg = t.localizedMessage ?: "انقطع اتصال WebSocket"
                if (retry) {
                    scheduleReconnect(errMsg)
                } else {
                    _status.value = WebSocketStatusInfo(
                        status = WebSocketStatus.ERROR,
                        serverUrl = url,
                        errorMessage = errMsg,
                        isBuiltinRelay = builtin
                    )
                }
            }
        })

        synchronized(lock) {
            webSocket = socket
        }
    }

    private fun scheduleReconnect(reason: String?) {
        val url = synchronized(lock) { currentUrl }
        val builtin = isBuiltinFreeUrl(url)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val attempt = synchronized(lock) {
                reconnectAttempts++
                reconnectAttempts
            }
            val delayMillis = minOf(2000L * (1L shl (attempt - 1).coerceAtMost(3)), 20_000L)
            _status.value = WebSocketStatusInfo(
                status = WebSocketStatus.RECONNECTING,
                serverUrl = url,
                errorMessage = reason,
                isBuiltinRelay = builtin
            )
            delay(delayMillis)
            val stillNeeded = synchronized(lock) { shouldMaintainConnection }
            if (stillNeeded) {
                openSocket(isReconnect = true)
            }
        }
    }

    private fun sendJoinFrame(socket: WebSocket) {
        val (uid, name, chatId) = synchronized(lock) {
            Triple(currentUserId, currentDisplayName, activeChatId)
        }
        val payload = JSONObject().apply {
            put("type", "join")
            put("uid", uid)
            put("displayName", name)
            if (!chatId.isNullOrBlank()) put("chatId", chatId)
        }.toString()
        socket.send(payload)
    }

    fun sendPresence(
        senderId: String = "",
        senderName: String = "",
        senderHandle: String = "",
        about: String = ""
    ): Boolean {
        val (uid, name, handle, storedAbout) = synchronized(lock) {
            PresenceSnapshot(
                currentUserId,
                currentDisplayName,
                currentUserHandle,
                currentAbout
            )
        }
        val effUid = senderId.ifBlank { uid }
        val effName = senderName.ifBlank { name }.ifBlank { "عضو أفق" }
        val effHandle = normalizeHandle(senderHandle).ifBlank { handle }
        if (effUid.isBlank() || effHandle.isBlank()) return false
        val effAbout = about.ifBlank { storedAbout }.take(140)
        val eventId = "pres_${effHandle}_${System.currentTimeMillis() / 30_000L}"
        rememberSentId(eventId)
        val payload = JSONObject().apply {
            put("type", "presence")
            put("id", eventId)
            put("senderId", effUid)
            put("senderHandle", effHandle)
            put("senderName", effName.take(60))
            if (effAbout.isNotBlank()) put("about", effAbout)
            put("timestamp", System.currentTimeMillis())
        }.toString()
        return dispatchEnvelope(payload, emptyList(), allowLobbyFallback = true)
    }

    private data class PresenceSnapshot(
        val uid: String,
        val name: String,
        val handle: String,
        val about: String
    )

    fun setActiveChat(chatId: String?, userId: String, displayName: String) {
        val (socket, builtin) = synchronized(lock) {
            activeChatId = chatId
            currentUserId = userId
            currentDisplayName = displayName
            webSocket to isBuiltinFreeUrl(currentUrl)
        }
        if (!builtin && socket != null && !chatId.isNullOrBlank()) {
            val payload = JSONObject().apply {
                put("type", "join_chat")
                put("chatId", chatId)
                put("uid", userId)
                put("displayName", displayName)
            }.toString()
            socket.send(payload)
        }
    }

    fun sendTextMessage(
        chatId: String,
        messageId: String,
        senderId: String,
        senderName: String,
        text: String,
        senderHandle: String = "",
        targetHandles: List<String> = emptyList(),
        chatType: String = "group",
        chatTitle: String = "",
        replyToMessageId: String? = null,
        replyToSenderName: String? = null,
        replyToText: String? = null
    ): Boolean {
        val effectiveHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val payload = JSONObject().apply {
            put("type", "message")
            put("id", messageId)
            put("chatId", chatId)
            put("chatType", chatType)
            if (chatTitle.isNotBlank()) put("chatTitle", chatTitle.take(80))
            put("messageType", "text")
            put("senderId", senderId)
            put("senderName", senderName.take(60))
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            put("text", text.take(2400))
            replyToMessageId?.takeIf { it.isNotBlank() }?.let { put("replyToMessageId", it) }
            replyToSenderName?.takeIf { it.isNotBlank() }?.let { put("replyToSenderName", it.take(50)) }
            replyToText?.takeIf { it.isNotBlank() }?.let { put("replyToText", it.take(180)) }
            put("timestamp", System.currentTimeMillis())
        }.toString()
        rememberSentId(messageId)
        return dispatchEnvelope(payload, targetHandles, allowLobbyFallback = true)
    }

    fun sendRichMessage(
        message: WebSocketIncomingMessage,
        targetHandles: List<String> = emptyList()
    ): Boolean {
        val effectiveHandle = normalizeHandle(message.senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val safeText = message.text.trim().ifBlank {
            when (message.messageType) {
                "image" -> "📷 صورة"
                "sticker" -> "✨ ملصق"
                "audio" -> "🎤 رسالة صوتية (${message.audioDurationSec} ث)"
                else -> ""
            }
        }
        val payload = JSONObject().apply {
            put("type", "message")
            put("id", message.id)
            put("chatId", message.chatId)
            put("chatType", message.chatType)
            if (message.chatTitle.isNotBlank()) put("chatTitle", message.chatTitle.take(80))
            put("messageType", message.messageType)
            put("senderId", message.senderId)
            put("senderName", message.senderName.take(60))
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            put("text", safeText.take(1500))
            message.fileName?.takeIf { it.isNotBlank() }?.let { put("fileName", it.take(120)) }
            if (message.fileSizeBytes > 0L) put("fileSizeBytes", message.fileSizeBytes)
            message.pollQuestion?.takeIf { it.isNotBlank() }?.let { put("pollQuestion", it.take(200)) }
            if (message.pollOptions.isNotEmpty()) put("pollOptions", JSONArray(message.pollOptions.take(10).map { it.take(60) }))
            message.locationLabel?.takeIf { it.isNotBlank() }?.let { put("locationLabel", it.take(160)) }
            message.locationLat?.let { put("locationLat", it) }
            message.locationLng?.let { put("locationLng", it) }
            message.sharedContactName?.takeIf { it.isNotBlank() }?.let { put("sharedContactName", it.take(60)) }
            message.sharedContactHandle?.takeIf { it.isNotBlank() }?.let { put("sharedContactHandle", it.take(32)) }
            message.replyToMessageId?.takeIf { it.isNotBlank() }?.let { put("replyToMessageId", it) }
            message.replyToSenderName?.takeIf { it.isNotBlank() }?.let { put("replyToSenderName", it.take(50)) }
            message.replyToText?.takeIf { it.isNotBlank() }?.let { put("replyToText", it.take(160)) }
            message.forwardedFromName?.takeIf { it.isNotBlank() }?.let { put("forwardedFromName", it.take(60)) }
            if (message.audioDurationSec > 0L) put("audioDurationSec", message.audioDurationSec)
            message.moodCondition?.takeIf { it.isNotBlank() }?.let { put("moodCondition", it.take(80)) }
            message.releaseAtMillis?.let { put("releaseAtMillis", it) }
            if (message.endingOptions.isNotEmpty()) put("endingOptions", JSONArray(message.endingOptions.take(5).map { it.take(60) }))
            if (message.endingOutcomes.isNotEmpty()) put("endingOutcomes", JSONArray(message.endingOutcomes.take(5).map { it.take(180) }))
            if (message.sequenceSteps.isNotEmpty()) put("sequenceSteps", JSONArray(message.sequenceSteps.take(8).map { it.take(160) }))
            message.lockHint?.takeIf { it.isNotBlank() }?.let { put("lockHint", it.take(100)) }
            message.lockKeySalt?.takeIf { it.isNotBlank() }?.let { put("lockKeySalt", it.take(64)) }
            message.lockKeyHash?.takeIf { it.isNotBlank() }?.let { put("lockKeyHash", it.take(128)) }
            if (message.isUrgentKey) put("isUrgentKey", true)
            message.parentThreadId?.takeIf { it.isNotBlank() }?.let { put("parentThreadId", it) }
            put("timestamp", message.timestampMillis)
        }.toString()
        rememberSentId(message.id)
        return dispatchEnvelope(payload, targetHandles, allowLobbyFallback = true)
    }

    fun sendMessageMutation(
        chatId: String,
        messageId: String,
        mutationType: String,
        senderId: String,
        senderHandle: String = "",
        text: String = "",
        emoji: String = "",
        optionIndex: Int = -1,
        targetHandles: List<String> = emptyList(),
        chatType: String = "group"
    ): Boolean {
        val effectiveHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val eventId = "mut_${mutationType}_${messageId}_${System.nanoTime()}"
        rememberSentId(eventId)
        val payload = JSONObject().apply {
            put("type", "message_mutation")
            put("id", eventId)
            put("chatId", chatId)
            put("messageId", messageId)
            put("mutationType", mutationType)
            put("senderId", senderId)
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            if (text.isNotBlank()) put("text", text.take(1500))
            if (emoji.isNotBlank()) put("emoji", emoji.take(12))
            if (optionIndex >= 0) put("optionIndex", optionIndex)
            put("timestamp", System.currentTimeMillis())
        }.toString()
        return dispatchEnvelope(payload, targetHandles, allowLobbyFallback = true)
    }

    fun sendFeedEvent(event: WebSocketFeedEvent): Boolean {
        val effectiveHandle = normalizeHandle(event.senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val eventId = event.id.ifBlank { "fe_${event.eventType}_${System.nanoTime()}" }
        rememberSentId(eventId)
        val payload = JSONObject().apply {
            put("type", "feed_event")
            put("id", eventId)
            put("eventType", event.eventType)
            put("senderId", event.senderId)
            if (event.senderName.isNotBlank()) put("senderName", event.senderName.take(60))
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            if (event.targetId.isNotBlank()) put("targetId", event.targetId)
            if (event.postId.isNotBlank()) put("postId", event.postId)
            put("sectionType", event.sectionType)
            if (event.text.isNotBlank()) put("text", event.text.take(1400))
            if (event.backgroundHex.isNotBlank()) put("backgroundHex", event.backgroundHex.take(16))
            if (event.categoryTag.isNotBlank()) put("categoryTag", event.categoryTag.take(36))
            if (event.mediaType.isNotBlank()) put("mediaType", event.mediaType.take(16))
            event.videoUri?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { put("videoUri", it.take(320)) }
            event.reelAudioTitle?.takeIf { it.isNotBlank() }?.let { put("reelAudioTitle", it.take(64)) }
            event.groupId?.takeIf { it.isNotBlank() }?.let { put("groupId", it) }
            event.groupName?.takeIf { it.isNotBlank() }?.let { put("groupName", it.take(64)) }
            event.sharedFromTitle?.takeIf { it.isNotBlank() }?.let { put("sharedFromTitle", it.take(100)) }
            if (event.reactionKey.isNotBlank()) put("reactionKey", event.reactionKey.take(12))
            put("active", event.active)
            if (event.title.isNotBlank()) put("title", event.title.take(80))
            if (event.description.isNotBlank()) put("description", event.description.take(280))
            put("timestamp", event.timestampMillis)
        }.toString()
        val (socket, url, maintain) = synchronized(lock) { Triple(webSocket, currentUrl, shouldMaintainConnection) }
        if (isBuiltinFreeUrl(url)) {
            if (!maintain) return false
            publishBuiltinTopics(listOf(BUILTIN_FEED_TOPIC), payload)
            return true
        }
        return if (_status.value.status == WebSocketStatus.CONNECTED) {
            socket?.send(payload) ?: false
        } else {
            false
        }
    }

    fun sendTyping(
        chatId: String,
        senderId: String,
        senderName: String,
        isTyping: Boolean,
        senderHandle: String = "",
        targetHandles: List<String> = emptyList(),
        chatType: String = "group"
    ) {
        val effectiveHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val payload = JSONObject().apply {
            put("type", "typing")
            put("chatId", chatId)
            put("senderId", senderId)
            put("senderName", senderName.take(60))
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            put("isTyping", isTyping)
        }.toString()
        dispatchEnvelope(payload, targetHandles, allowLobbyFallback = true)
    }

    fun sendCallRing(
        callId: String,
        callerId: String,
        callerHandle: String,
        callerName: String,
        callType: String,
        targetHandle: String
    ): Boolean {
        val cleanTarget = normalizeHandle(targetHandle)
        if (cleanTarget.isBlank()) return false
        val cleanCallerHandle = normalizeHandle(callerHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val eventId = "ring_$callId"
        rememberSentId(eventId)
        val payload = JSONObject().apply {
            put("type", "call_ring")
            put("id", eventId)
            put("callId", callId)
            put("senderId", callerId)
            put("senderHandle", cleanCallerHandle)
            put("senderName", callerName.take(60))
            put("callType", callType)
            put("timestamp", System.currentTimeMillis())
        }.toString()
        return dispatchEnvelope(payload, listOf(cleanTarget), allowLobbyFallback = false)
    }

    fun sendCallState(
        callId: String,
        senderId: String,
        senderHandle: String,
        status: String,
        durationSeconds: Long = 0L,
        targetHandle: String
    ): Boolean {
        val cleanTarget = normalizeHandle(targetHandle)
        if (cleanTarget.isBlank()) return false
        val cleanHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val eventId = "cstate_${callId}_${status}_${System.nanoTime()}"
        rememberSentId(eventId)
        val payload = JSONObject().apply {
            put("type", "call_state")
            put("id", eventId)
            put("callId", callId)
            put("senderId", senderId)
            put("senderHandle", cleanHandle)
            put("status", status)
            put("durationSeconds", durationSeconds)
        }.toString()
        return dispatchEnvelope(payload, listOf(cleanTarget), allowLobbyFallback = false)
    }

    fun sendCallSignal(
        callId: String,
        signal: CallSignal,
        senderHandle: String,
        targetHandle: String
    ): Boolean {
        val cleanTarget = normalizeHandle(targetHandle)
        if (cleanTarget.isBlank()) return false
        val cleanHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val sigId = signal.id.ifBlank { "sig_${System.nanoTime()}" }
        rememberSentId(sigId)
        val payload = JSONObject().apply {
            put("type", "call_signal")
            put("id", sigId)
            put("callId", callId)
            put("senderId", signal.senderId)
            put("senderHandle", cleanHandle)
            put("signalType", signal.type)
            put("sdp", signal.sdp)
            signal.sdpMid?.let { put("sdpMid", it) }
            signal.sdpMLineIndex?.let { put("sdpMLineIndex", it) }
        }.toString()
        return dispatchEnvelope(payload, listOf(cleanTarget), allowLobbyFallback = false)
    }

    private fun dispatchEnvelope(
        payload: String,
        targetHandles: List<String>,
        allowLobbyFallback: Boolean
    ): Boolean {
        val (socket, url, maintain) = synchronized(lock) { Triple(webSocket, currentUrl, shouldMaintainConnection) }
        return if (isBuiltinFreeUrl(url)) {
            if (!maintain) return false
            val targetTopics = targetHandles
                .map { normalizeHandle(it) }
                .filter { it.isNotBlank() }
                .map { topicForHandle(it) }
            val topics = buildList {
                addAll(targetTopics)
                if (allowLobbyFallback) add(BUILTIN_LOBBY_TOPIC)
            }.distinct()
            if (topics.isEmpty()) return false
            publishBuiltinTopics(topics, payload)
            true
        } else {
            if (_status.value.status != WebSocketStatus.CONNECTED) return false
            socket?.send(payload) ?: false
        }
    }

    private fun publishBuiltinTopics(topics: List<String>, payload: String) {
        val safePayload = ensureValidNtfyJsonSize(payload)
        scope.launch {
            topics.forEach { topic ->
                try {
                    val req = Request.Builder()
                        .url("$NTFY_HTTPS_BASE/$topic")
                        .post(safePayload.toRequestBody(MEDIA_TEXT_UTF8))
                        .build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            Log.w(TAG, "Builtin WS relay publish failed ($topic): HTTP ${resp.code}")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Builtin WS relay publish error ($topic): ${e.message}")
                }
            }
        }
    }

    private fun ensureValidNtfyJsonSize(payload: String): String {
        if (payload.toByteArray(Charsets.UTF_8).size <= MAX_NTFY_INLINE_BYTES) return payload
        return try {
            val json = JSONObject(payload)
            if (json.has("text")) {
                var current = json.optString("text")
                while (current.isNotEmpty() && json.toString().toByteArray(Charsets.UTF_8).size > MAX_NTFY_INLINE_BYTES) {
                    val nextLen = (current.length * 0.7).toInt().coerceAtLeast(0)
                    current = if (nextLen == 0) "" else current.take(nextLen)
                    json.put("text", current)
                }
            }
            json.toString()
        } catch (_: Exception) {
            payload
        }
    }

    private fun rememberSentId(id: String) {
        synchronized(recentSentIds) {
            if (recentSentIds.size > 600) {
                val first = recentSentIds.firstOrNull()
                if (first != null) recentSentIds.remove(first)
            }
            recentSentIds.add(id)
        }
    }

    internal fun handleIncomingFrame(raw: String, allowNtfyUnwrap: Boolean = true) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        val (fallbackChatId, localUid, localHandle) = synchronized(lock) {
            Triple(activeChatId, currentUserId, currentUserHandle)
        }

        try {
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                if (allowNtfyUnwrap && json.has("event")) {
                    when (json.optString("event")) {
                        "open", "keepalive" -> return
                        "message" -> {
                            val inner = json.optString("message")
                            if (inner.isNotBlank()) {
                                handleIncomingFrame(inner, allowNtfyUnwrap = false)
                            }
                            return
                        }
                    }
                }
                val frameType = json.optString("type")
                val senderId = json.optString("senderId")
                val senderHandle = normalizeHandle(json.optString("senderHandle"))
                val isSelfSender = (localUid.isNotBlank() && senderId == localUid) ||
                    (localHandle.isNotBlank() && senderHandle.isNotBlank() && senderHandle == localHandle)

                when (frameType) {
                    "presence" -> {
                        val id = json.optString("id")
                        if (id.isNotBlank() && id in recentSentIds) return
                        if (isSelfSender || senderHandle.isBlank()) return
                        if (id.isNotBlank()) rememberSentId(id)
                        _incomingPresence.tryEmit(
                            WebSocketPresenceEvent(
                                senderId = senderId.ifBlank { "ws_peer_$senderHandle" },
                                senderHandle = senderHandle,
                                senderName = json.optString("senderName").ifBlank { senderHandle },
                                about = json.optString("about"),
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                        return
                    }
                    "typing" -> {
                        val chatId = json.optString("chatId").ifBlank { fallbackChatId.orEmpty() }
                        if (chatId.isNotBlank() && senderId.isNotBlank() && !isSelfSender) {
                            _typingEvents.tryEmit(
                                WebSocketTypingEvent(
                                    chatId = chatId,
                                    senderId = senderId,
                                    senderName = json.optString("senderName").ifBlank { "المستخدم" },
                                    isTyping = json.optBoolean("isTyping", true),
                                    senderHandle = senderHandle
                                )
                            )
                        }
                        return
                    }
                    "message_mutation" -> {
                        val id = json.optString("id")
                        if (id.isNotBlank() && id in recentSentIds) return
                        if (isSelfSender) return
                        val chatId = json.optString("chatId")
                        val messageId = json.optString("messageId")
                        val mutType = json.optString("mutationType")
                        if (chatId.isBlank() || messageId.isBlank() || mutType.isBlank()) return
                        if (id.isNotBlank()) rememberSentId(id)
                        _incomingMessageMutations.tryEmit(
                            WebSocketMessageMutation(
                                id = id.ifBlank { "mut_${System.nanoTime()}" },
                                chatId = chatId,
                                messageId = messageId,
                                mutationType = mutType,
                                senderId = senderId.ifBlank { "ws_peer_$senderHandle" },
                                senderHandle = senderHandle,
                                text = json.optString("text"),
                                emoji = json.optString("emoji"),
                                optionIndex = json.optInt("optionIndex", -1),
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                        return
                    }
                    "feed_event" -> {
                        val id = json.optString("id")
                        if (id.isNotBlank() && id in recentSentIds) return
                        if (isSelfSender) return
                        val eventType = json.optString("eventType")
                        if (eventType.isBlank()) return
                        if (id.isNotBlank()) rememberSentId(id)
                        _incomingFeedEvents.tryEmit(
                            WebSocketFeedEvent(
                                id = id.ifBlank { "fe_${System.nanoTime()}" },
                                eventType = eventType,
                                senderId = senderId.ifBlank { "ws_peer_$senderHandle" },
                                senderName = json.optString("senderName").ifBlank { senderHandle.ifBlank { "عضو أفق" } },
                                senderHandle = senderHandle,
                                targetId = json.optString("targetId"),
                                postId = json.optString("postId"),
                                sectionType = json.optString("sectionType", "community"),
                                text = json.optString("text"),
                                backgroundHex = json.optString("backgroundHex", "#0B2559"),
                                categoryTag = json.optString("categoryTag", "عام"),
                                mediaType = json.optString("mediaType", "text"),
                                videoUri = json.optString("videoUri").takeIf { it.isNotBlank() },
                                reelAudioTitle = json.optString("reelAudioTitle").takeIf { it.isNotBlank() },
                                groupId = json.optString("groupId").takeIf { it.isNotBlank() },
                                groupName = json.optString("groupName").takeIf { it.isNotBlank() },
                                sharedFromTitle = json.optString("sharedFromTitle").takeIf { it.isNotBlank() },
                                reactionKey = json.optString("reactionKey", "❤️"),
                                active = json.optBoolean("active", true),
                                title = json.optString("title"),
                                description = json.optString("description"),
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                        return
                    }
                    "call_ring" -> {
                        val id = json.optString("id")
                        if (id.isNotBlank() && id in recentSentIds) return
                        if (isSelfSender) return
                        val callId = json.optString("callId")
                        if (callId.isBlank()) return
                        if (id.isNotBlank()) rememberSentId(id)
                        _incomingCallRings.tryEmit(
                            WebSocketIncomingCallRing(
                                callId = callId,
                                callerId = senderId.ifBlank { "ws_peer_$senderHandle" },
                                callerHandle = senderHandle,
                                callerName = json.optString("senderName").ifBlank { senderHandle.ifBlank { "متصل" } },
                                callType = json.optString("callType", "voice"),
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                        return
                    }
                    "call_state" -> {
                        val id = json.optString("id")
                        if (id.isNotBlank() && id in recentSentIds) return
                        if (isSelfSender) return
                        val callId = json.optString("callId")
                        val statusStr = json.optString("status")
                        if (callId.isBlank() || statusStr.isBlank()) return
                        if (id.isNotBlank()) rememberSentId(id)
                        _incomingCallStates.tryEmit(
                            WebSocketCallStateEvent(
                                callId = callId,
                                senderId = senderId,
                                senderHandle = senderHandle,
                                status = statusStr,
                                durationSeconds = json.optLong("durationSeconds", 0L)
                            )
                        )
                        return
                    }
                    "call_signal" -> {
                        val id = json.optString("id").ifBlank { "sig_${System.nanoTime()}" }
                        if (id in recentSentIds) return
                        if (isSelfSender) return
                        val callId = json.optString("callId")
                        val sigType = json.optString("signalType")
                        val sdp = json.optString("sdp")
                        if (callId.isBlank() || sigType.isBlank()) return
                        rememberSentId(id)
                        _incomingCallSignals.tryEmit(
                            WebSocketCallSignalEvent(
                                callId = callId,
                                signal = CallSignal(
                                    id = id,
                                    senderId = senderId.ifBlank { "ws_peer_$senderHandle" },
                                    type = sigType,
                                    sdp = sdp,
                                    sdpMid = json.optString("sdpMid").takeIf { it.isNotBlank() },
                                    sdpMLineIndex = if (json.has("sdpMLineIndex")) json.optInt("sdpMLineIndex") else null
                                ),
                                senderHandle = senderHandle
                            )
                        )
                        return
                    }
                    "join", "join_chat", "ack", "pong" -> return
                    else -> {
                        val msgType = json.optString("messageType", "text")
                        val text = json.optString("text")
                        val pollQuestion = json.optString("pollQuestion").takeIf { it.isNotBlank() }
                        val fileName = json.optString("fileName").takeIf { it.isNotBlank() }
                        val locationLabel = json.optString("locationLabel").takeIf { it.isNotBlank() }
                        val sharedContactName = json.optString("sharedContactName").takeIf { it.isNotBlank() }
                        val seqSteps = jsonArrayToList(json.optJSONArray("sequenceSteps"))
                        val hasContent = text.isNotBlank() || pollQuestion != null || fileName != null ||
                            locationLabel != null || sharedContactName != null || seqSteps.isNotEmpty() ||
                            msgType in listOf("image", "sticker", "audio")
                        if (!hasContent) return
                        val id = json.optString("id").ifBlank { "ws_${System.nanoTime()}" }
                        if (id in recentSentIds) return
                        val chatId = json.optString("chatId").ifBlank { fallbackChatId.orEmpty() }
                        if (chatId.isBlank()) return
                        if (isSelfSender) return
                        rememberSentId(id)
                        _incomingMessages.tryEmit(
                            WebSocketIncomingMessage(
                                id = id,
                                chatId = chatId,
                                senderId = senderId.ifBlank { "ws_peer" },
                                senderName = json.optString("senderName").ifBlank { "مرسل WebSocket" },
                                text = text,
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis()),
                                senderHandle = senderHandle,
                                chatType = json.optString("chatType", if (chatId == "ws_room_general" || chatId.startsWith("self_")) "group" else if (chatId.startsWith("ch_")) "channel" else "direct"),
                                chatTitle = json.optString("chatTitle"),
                                messageType = msgType,
                                fileName = fileName,
                                fileSizeBytes = json.optLong("fileSizeBytes", 0L),
                                pollQuestion = pollQuestion,
                                pollOptions = jsonArrayToList(json.optJSONArray("pollOptions")),
                                locationLabel = locationLabel,
                                locationLat = if (json.has("locationLat")) json.optDouble("locationLat").takeIf { !it.isNaN() } else null,
                                locationLng = if (json.has("locationLng")) json.optDouble("locationLng").takeIf { !it.isNaN() } else null,
                                sharedContactName = sharedContactName,
                                sharedContactHandle = json.optString("sharedContactHandle").takeIf { it.isNotBlank() },
                                replyToMessageId = json.optString("replyToMessageId").takeIf { it.isNotBlank() },
                                replyToSenderName = json.optString("replyToSenderName").takeIf { it.isNotBlank() },
                                replyToText = json.optString("replyToText").takeIf { it.isNotBlank() },
                                forwardedFromName = json.optString("forwardedFromName").takeIf { it.isNotBlank() },
                                audioDurationSec = json.optLong("audioDurationSec", 0L),
                                moodCondition = json.optString("moodCondition").takeIf { it.isNotBlank() },
                                releaseAtMillis = if (json.has("releaseAtMillis")) json.optLong("releaseAtMillis").takeIf { it > 0L } else null,
                                endingOptions = jsonArrayToList(json.optJSONArray("endingOptions")),
                                endingOutcomes = jsonArrayToList(json.optJSONArray("endingOutcomes")),
                                sequenceSteps = seqSteps,
                                lockHint = json.optString("lockHint").takeIf { it.isNotBlank() },
                                lockKeySalt = json.optString("lockKeySalt").takeIf { it.isNotBlank() },
                                lockKeyHash = json.optString("lockKeyHash").takeIf { it.isNotBlank() },
                                isUrgentKey = json.optBoolean("isUrgentKey", false),
                                parentThreadId = json.optString("parentThreadId").takeIf { it.isNotBlank() }
                            )
                        )
                        return
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to plain-text WebSocket frame support
        }

        if (!fallbackChatId.isNullOrBlank()) {
            _incomingMessages.tryEmit(
                WebSocketIncomingMessage(
                    id = "ws_${System.nanoTime()}",
                    chatId = fallbackChatId,
                    senderId = "ws_peer",
                    senderName = "WebSocket",
                    text = trimmed,
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
    }

    fun disconnect() {
        val (socket, url) = synchronized(lock) {
            shouldMaintainConnection = false
            reconnectJob?.cancel()
            reconnectJob = null
            val current = webSocket
            webSocket = null
            current to currentUrl
        }
        socket?.close(1000, "Disconnected")
        _status.value = WebSocketStatusInfo(
            status = WebSocketStatus.DISCONNECTED,
            serverUrl = url,
            isBuiltinRelay = isBuiltinFreeUrl(url)
        )
    }

    fun close() {
        disconnect()
        scope.cancel()
    }

    companion object {
        private const val TAG = "WebSocketChatClient"
        const val BUILTIN_FREE_WS_URL = "builtin://ofuq-ntfy"
        const val BUILTIN_LOBBY_TOPIC = "ofuq-v1-lobby"
        const val BUILTIN_FEED_TOPIC = "ofuq-v1-feed"
        private const val NTFY_WSS_BASE = "wss://ntfy.sh"
        private const val NTFY_HTTPS_BASE = "https://ntfy.sh"
        private const val MAX_NTFY_INLINE_BYTES = 3900
        private val MEDIA_TEXT_UTF8 = "text/plain; charset=utf-8".toMediaType()

        fun isBuiltinFreeUrl(rawUrl: String): Boolean =
            rawUrl.trim().equals(BUILTIN_FREE_WS_URL, ignoreCase = true)

        fun normalizeHandle(raw: String): String =
            raw.trim().lowercase().removePrefix("@")

        fun topicForHandle(handle: String): String {
            val clean = normalizeHandle(handle)
            if (clean.isBlank()) return BUILTIN_LOBBY_TOPIC
            val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
            val hex = digest.take(8).joinToString("") { "%02x".format(it) }
            return "ofuq-v1-$hex"
        }
    }
}
