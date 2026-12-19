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
    val senderHandle: String = ""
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

    private val _incomingMessages = MutableSharedFlow<WebSocketIncomingMessage>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<WebSocketIncomingMessage> = _incomingMessages.asSharedFlow()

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
    private var activeChatId: String? = null

    private val recentSentIds = Collections.synchronizedSet(LinkedHashSet<String>())

    fun connect(
        rawUrl: String,
        userId: String,
        displayName: String,
        userHandle: String = ""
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
        }

        openSocket(isReconnect = false)
    }

    private fun openSocket(isReconnect: Boolean) {
        val (url, handle) = synchronized(lock) { currentUrl to currentUserHandle }
        if (url.isBlank()) return
        val builtin = isBuiltinFreeUrl(url)
        val socketEndpoint = if (builtin) {
            val topics = if (handle.isNotBlank()) {
                "${topicForHandle(handle)},$BUILTIN_LOBBY_TOPIC"
            } else {
                BUILTIN_LOBBY_TOPIC
            }
            "$NTFY_WSS_BASE/$topics/ws?since=30s"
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
                if (!builtin) {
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
        targetHandles: List<String> = emptyList()
    ): Boolean {
        val effectiveHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val payload = JSONObject().apply {
            put("type", "message")
            put("id", messageId)
            put("chatId", chatId)
            put("senderId", senderId)
            put("senderName", senderName)
            if (effectiveHandle.isNotBlank()) put("senderHandle", effectiveHandle)
            put("text", text)
            put("timestamp", System.currentTimeMillis())
        }.toString()
        rememberSentId(messageId)
        return dispatchEnvelope(payload, targetHandles, allowLobbyFallback = true)
    }

    fun sendTyping(
        chatId: String,
        senderId: String,
        senderName: String,
        isTyping: Boolean,
        senderHandle: String = "",
        targetHandles: List<String> = emptyList()
    ) {
        val effectiveHandle = normalizeHandle(senderHandle).ifBlank {
            synchronized(lock) { currentUserHandle }
        }
        val payload = JSONObject().apply {
            put("type", "typing")
            put("chatId", chatId)
            put("senderId", senderId)
            put("senderName", senderName)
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
            put("senderName", callerName)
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
        val (socket, url) = synchronized(lock) { webSocket to currentUrl }
        if (_status.value.status != WebSocketStatus.CONNECTED) return false
        return if (isBuiltinFreeUrl(url)) {
            val topics = targetHandles
                .map { normalizeHandle(it) }
                .filter { it.isNotBlank() }
                .map { topicForHandle(it) }
                .distinct()
                .ifEmpty {
                    if (allowLobbyFallback) listOf(BUILTIN_LOBBY_TOPIC) else emptyList()
                }
            if (topics.isEmpty()) return false
            publishBuiltinTopics(topics, payload)
            true
        } else {
            socket?.send(payload) ?: false
        }
    }

    private fun publishBuiltinTopics(topics: List<String>, payload: String) {
        scope.launch {
            topics.forEach { topic ->
                try {
                    val req = Request.Builder()
                        .url("$NTFY_HTTPS_BASE/$topic")
                        .post(payload.toRequestBody(MEDIA_TEXT_UTF8))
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

    private fun rememberSentId(id: String) {
        synchronized(recentSentIds) {
            if (recentSentIds.size > 250) {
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
                        val text = json.optString("text")
                        if (text.isBlank()) return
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
                                senderHandle = senderHandle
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
        private const val NTFY_WSS_BASE = "wss://ntfy.sh"
        private const val NTFY_HTTPS_BASE = "https://ntfy.sh"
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
