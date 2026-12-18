package com.example.data.network

import android.util.Log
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
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.Collections
import java.util.concurrent.TimeUnit

enum class WebSocketStatus(val labelAr: String) {
    DISCONNECTED("غير متصل"),
    CONNECTING("جارٍ الاتصال..."),
    CONNECTED("متصل مباشرة (WebSocket)"),
    RECONNECTING("إعادة الاتصال..."),
    ERROR("تعذر الاتصال")
}

data class WebSocketStatusInfo(
    val status: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    val serverUrl: String = "",
    val errorMessage: String? = null
)

data class WebSocketIncomingMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long
)

data class WebSocketTypingEvent(
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val isTyping: Boolean
)

class WebSocketChatClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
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

    private val lock = Any()
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var shouldMaintainConnection = false
    private var reconnectAttempts = 0

    private var currentUrl: String = ""
    private var currentUserId: String = ""
    private var currentDisplayName: String = ""
    private var activeChatId: String? = null

    private val recentSentIds = Collections.synchronizedSet(LinkedHashSet<String>())

    fun connect(rawUrl: String, userId: String, displayName: String) {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isEmpty()) {
            disconnect()
            return
        }
        if (!cleanUrl.startsWith("ws://", ignoreCase = true) &&
            !cleanUrl.startsWith("wss://", ignoreCase = true)
        ) {
            _status.value = WebSocketStatusInfo(
                status = WebSocketStatus.ERROR,
                serverUrl = cleanUrl,
                errorMessage = "يجب أن يبدأ رابط WebSocket بـ wss:// أو ws://"
            )
            return
        }

        synchronized(lock) {
            if (shouldMaintainConnection &&
                currentUrl == cleanUrl &&
                currentUserId == userId &&
                (_status.value.status == WebSocketStatus.CONNECTED || _status.value.status == WebSocketStatus.CONNECTING)
            ) {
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
        }

        openSocket(isReconnect = false)
    }

    private fun openSocket(isReconnect: Boolean) {
        val url = synchronized(lock) { currentUrl }
        if (url.isBlank()) return

        _status.value = WebSocketStatusInfo(
            status = if (isReconnect) WebSocketStatus.RECONNECTING else WebSocketStatus.CONNECTING,
            serverUrl = url,
            errorMessage = null
        )

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: Exception) {
            _status.value = WebSocketStatusInfo(
                status = WebSocketStatus.ERROR,
                serverUrl = url,
                errorMessage = e.localizedMessage ?: "رابط WebSocket غير صالح"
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
                    errorMessage = null
                )
                sendJoinFrame(webSocket)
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
                        serverUrl = url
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
                        errorMessage = errMsg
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
                errorMessage = reason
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
        val socket = synchronized(lock) {
            activeChatId = chatId
            currentUserId = userId
            currentDisplayName = displayName
            webSocket
        }
        if (socket != null && !chatId.isNullOrBlank()) {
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
        text: String
    ): Boolean {
        val socket = synchronized(lock) { webSocket } ?: return false
        if (_status.value.status != WebSocketStatus.CONNECTED) return false
        rememberSentId(messageId)
        val payload = JSONObject().apply {
            put("type", "message")
            put("id", messageId)
            put("chatId", chatId)
            put("senderId", senderId)
            put("senderName", senderName)
            put("text", text)
            put("timestamp", System.currentTimeMillis())
        }.toString()
        return socket.send(payload)
    }

    fun sendTyping(chatId: String, senderId: String, senderName: String, isTyping: Boolean) {
        val socket = synchronized(lock) { webSocket } ?: return
        if (_status.value.status != WebSocketStatus.CONNECTED) return
        val payload = JSONObject().apply {
            put("type", "typing")
            put("chatId", chatId)
            put("senderId", senderId)
            put("senderName", senderName)
            put("isTyping", isTyping)
        }.toString()
        socket.send(payload)
    }

    private fun rememberSentId(id: String) {
        synchronized(recentSentIds) {
            if (recentSentIds.size > 150) {
                val first = recentSentIds.firstOrNull()
                if (first != null) recentSentIds.remove(first)
            }
            recentSentIds.add(id)
        }
    }

    internal fun handleIncomingFrame(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        val fallbackChatId = synchronized(lock) { activeChatId }
        val localUid = synchronized(lock) { currentUserId }

        try {
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                when (json.optString("type")) {
                    "typing" -> {
                        val senderId = json.optString("senderId")
                        val chatId = json.optString("chatId").ifBlank { fallbackChatId.orEmpty() }
                        if (chatId.isNotBlank() && senderId.isNotBlank() && senderId != localUid) {
                            _typingEvents.tryEmit(
                                WebSocketTypingEvent(
                                    chatId = chatId,
                                    senderId = senderId,
                                    senderName = json.optString("senderName").ifBlank { "المستخدم" },
                                    isTyping = json.optBoolean("isTyping", true)
                                )
                            )
                        }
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
                        val senderId = json.optString("senderId").ifBlank { "ws_peer" }
                        if (senderId == localUid) return
                        _incomingMessages.tryEmit(
                            WebSocketIncomingMessage(
                                id = id,
                                chatId = chatId,
                                senderId = senderId,
                                senderName = json.optString("senderName").ifBlank { "مرسل WebSocket" },
                                text = text,
                                timestampMillis = json.optLong("timestamp", System.currentTimeMillis())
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
        val socket = synchronized(lock) {
            shouldMaintainConnection = false
            reconnectJob?.cancel()
            reconnectJob = null
            val current = webSocket
            webSocket = null
            current
        }
        socket?.close(1000, "Disconnected")
        _status.value = WebSocketStatusInfo(
            status = WebSocketStatus.DISCONNECTED,
            serverUrl = currentUrl
        )
    }

    fun close() {
        disconnect()
        scope.cancel()
    }

    private companion object {
        const val TAG = "WebSocketChatClient"
    }
}
