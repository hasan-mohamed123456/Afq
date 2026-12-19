package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.CallSignal
import com.example.data.model.TurnServerConfig
import com.example.data.network.WebRtcCallManager
import com.example.data.network.WebRtcCallState
import com.example.data.network.WebRtcMediaStatus
import kotlinx.coroutines.flow.Flow
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.Contact
import com.example.data.model.UiState
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatTimestamp
import com.example.ui.components.formatDuration
import com.example.ui.theme.CallDeclineRed
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.delay
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    currentUserId: String,
    callsState: UiState<List<CallRecord>>,
    contacts: List<Contact> = emptyList(),
    showNewCallPickerExternal: Boolean = false,
    onDismissNewCallPickerExternal: () -> Unit = {},
    onCopiedCallLink: () -> Unit = {},
    onRedial: (receiverUid: String, receiverName: String, callType: String) -> Unit,
    onDeleteCall: (String) -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    val clipboard = LocalClipboardManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.calls_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = watsColors.topBarContainer)
        )
        HorizontalDivider(color = watsColors.divider, thickness = 0.7.dp)

        // Create Call Link Card (WhatsApp + Telegram)
        ListItem(
            headlineContent = {
                Text(
                    text = "إنشاء رابط مكالمة",
                    fontWeight = FontWeight.SemiBold
                )
            },
            supportingContent = { Text("شارك رابط مكالمة صوتية أو مرئية مشفّرة مع أصدقائك") },
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = Color.White)
                }
            },
            modifier = Modifier
                .clickable {
                    val token = UUID.randomUUID().toString().take(8)
                    clipboard.setText(AnnotatedString("https://ofuq.app/call/$token"))
                    onCopiedCallLink()
                }
                .testTag("create_call_link_item")
        )
        HorizontalDivider(color = watsColors.divider)

        when (callsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = callsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val calls = callsState.data
                if (calls.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.no_calls_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.no_calls_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        items(calls, key = { it.id }) { call ->
                            val isOutgoing = call.callerId == currentUserId
                            val peerUid = if (isOutgoing) call.receiverId else call.callerId
                            val peerName = if (isOutgoing) call.receiverName else call.callerName

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onRedial(peerUid, peerName, call.callType) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = peerName, size = 50.dp)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peerName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (isOutgoing) Icons.AutoMirrored.Filled.CallMade else Icons.AutoMirrored.Filled.CallReceived,
                                            contentDescription = null,
                                            tint = if (call.status == "missed") CallDeclineRed else MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${formatChatTimestamp(call.createdAt)} • ${formatDuration(call.durationSeconds)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRedial(peerUid, peerName, call.callType) }
                                ) {
                                    Icon(
                                        imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = "إعادة الاتصال",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteCall(call.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "حذف السجل",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCallPickerExternal) {
        AlertDialog(
            onDismissRequest = onDismissNewCallPickerExternal,
            title = { Text("بدء مكالمة جديدة") },
            text = {
                if (contacts.isEmpty()) {
                    Text("أضف جهات اتصال أولاً لإجراء مكالمات صوتية أو مرئية.")
                } else {
                    LazyColumn(modifier = Modifier.height(250.dp)) {
                        items(contacts, key = { it.id }) { contact ->
                            ListItem(
                                headlineContent = { Text(contact.displayName) },
                                supportingContent = { Text("@${contact.handle}") },
                                leadingContent = {
                                    UserAvatar(
                                        name = contact.displayName,
                                        photoUrl = contact.photoUrl,
                                        photoBase64 = contact.photoBase64,
                                        size = 40.dp
                                    )
                                },
                                trailingContent = {
                                    Row {
                                        IconButton(onClick = {
                                            onDismissNewCallPickerExternal()
                                            onRedial(contact.contactUid, contact.displayName, "voice")
                                        }) {
                                            Icon(Icons.Filled.Call, contentDescription = "مكالمة صوتية", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = {
                                            onDismissNewCallPickerExternal()
                                            onRedial(contact.contactUid, contact.displayName, "video")
                                        }) {
                                            Icon(Icons.Filled.Videocam, contentDescription = "مكالمة فيديو", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissNewCallPickerExternal) { Text("إغلاق") }
            }
        )
    }
}

@Composable
fun ActiveCallDialog(
    call: CallRecord,
    currentUserId: String,
    isCloudBacked: Boolean = true,
    isWebSocketConnected: Boolean = false,
    protectCallIp: Boolean = true,
    turnServerConfig: TurnServerConfig = TurnServerConfig(),
    observeCallSignals: ((String) -> Flow<List<CallSignal>>)? = null,
    sendCallSignal: (suspend (String, CallSignal) -> Result<Unit>)? = null,
    onEndCall: (durationSeconds: Long) -> Unit
) {
    val context = LocalContext.current
    val peerName = if (call.callerId == currentUserId) call.receiverName else call.callerName
    val isCaller = call.callerId == currentUserId
    val usesRemoteSignaling = (isCloudBacked || isWebSocketConnected) && call.callerId != call.receiverId
    val usesWebRtc = usesRemoteSignaling && observeCallSignals != null && sendCallSignal != null

    var permissionsChecked by remember(call.id) { mutableStateOf(!usesWebRtc) }
    var hasAudioPermission by remember(call.id) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember(call.id) {
        mutableStateOf(
            call.callType != "video" ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = call.callType != "video" ||
            result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        permissionsChecked = true
    }

    LaunchedEffect(call.id, usesWebRtc) {
        if (usesWebRtc) {
            val needed = buildList {
                if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
                if (call.callType == "video" && !hasCameraPermission) add(Manifest.permission.CAMERA)
            }
            if (needed.isEmpty()) {
                permissionsChecked = true
            } else {
                permissionLauncher.launch(needed.toTypedArray())
            }
        }
    }

    val rtcManager = remember(call.id, usesWebRtc) {
        if (usesWebRtc && observeCallSignals != null && sendCallSignal != null) {
            runCatching {
                WebRtcCallManager(
                    context = context,
                    callId = call.id,
                    currentUserId = currentUserId,
                    isCaller = isCaller,
                    isVideoCall = call.callType == "video",
                    turnServerConfig = turnServerConfig,
                    observeSignals = observeCallSignals,
                    sendSignal = sendCallSignal
                )
            }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(rtcManager, permissionsChecked) {
        if (rtcManager != null && permissionsChecked) {
            rtcManager.start(
                hasAudioPermission = hasAudioPermission,
                hasCameraPermission = hasCameraPermission
            )
        }
        onDispose {
            // Only dispose when leaving the call dialog
        }
    }

    DisposableEffect(rtcManager) {
        onDispose {
            rtcManager?.close()
        }
    }

    val rtcState by (rtcManager?.state ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow(WebRtcCallState())
    }).collectAsState()

    var localConnected by remember(call.id) { mutableStateOf(call.status == "connected") }
    val isConnected = if (usesRemoteSignaling) {
        call.status == "connected" || rtcState.status == WebRtcMediaStatus.CONNECTED
    } else {
        localConnected
    }
    var elapsedSeconds by remember(call.id) { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(call.callType == "video") }
    var cameraEnabled by remember { mutableStateOf(call.callType == "video") }
    var frontCamera by remember { mutableStateOf(true) }
    var screenSharing by remember { mutableStateOf(false) }
    var noiseSuppression by remember { mutableStateOf(true) }

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val waveScale by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_scale"
    )

    LaunchedEffect(call.id, usesRemoteSignaling) {
        if (!usesRemoteSignaling && !localConnected) {
            delay(1200L)
            localConnected = true
        }
    }

    LaunchedEffect(call.id, isConnected) {
        if (isConnected) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    Dialog(
        onDismissRequest = { onEndCall(elapsedSeconds) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (call.callType == "video") {
                            listOf(Color(0xFF0A2E2A), Color(0xFF091217))
                        } else {
                            listOf(Color(0xFF075E54), Color(0xFF0B141A))
                        }
                    )
                )
        ) {
            val remoteTrack = rtcState.remoteVideoTrack
            if (call.callType == "video" && remoteTrack != null && rtcManager != null) {
                WebRtcVideoSurfaceView(
                    track = remoteTrack,
                    eglBaseContext = rtcManager.eglBase.eglBaseContext,
                    mirror = false,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.52f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.62f)
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (call.callType == "video") "مكالمة فيديو أفق • مشفرة تماماً" else "مكالمة صوتية أفق • مشفرة تماماً",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    if (protectCallIp || screenSharing || noiseSuppression) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val statusTag = buildString {
                            if (protectCallIp) append("🛡️ IP محمي")
                            if (noiseSuppression) {
                                if (isNotEmpty()) append(" • ")
                                append("عزل الضوضاء")
                            }
                            if (screenSharing) {
                                if (isNotEmpty()) append(" • ")
                                append("مشاركة الشاشة نشطة")
                            }
                        }
                        Text(
                            text = statusTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD)
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    UserAvatar(name = peerName, size = 112.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            !isConnected && usesRemoteSignaling -> "جارٍ الرنين لدى الطرف الآخر..."
                            !isConnected -> "جارٍ الاتصال..."
                            rtcState.status == WebRtcMediaStatus.CONNECTED -> "${rtcState.statusMessage} • ${formatDuration(elapsedSeconds)}"
                            usesRemoteSignaling -> "إشارة متصلة سحابياً • ${formatDuration(elapsedSeconds)}"
                            else -> "متصل محلياً • ${formatDuration(elapsedSeconds)}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.testTag("active_call_status_text")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            rtcManager != null && rtcState.status == WebRtcMediaStatus.FAILED -> rtcState.statusMessage
                            rtcManager != null -> rtcState.serversSummary
                            usesRemoteSignaling -> "خوادم مجانية: Google + Cloudflare STUN • بث مباشر WebRTC"
                            else -> "وضع محلي • سجّل الدخول بحساب Google لإجراء مكالمات حقيقية مجاناً"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rtcState.status == WebRtcMediaStatus.FAILED) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    if (call.callType != "video" && !muted) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(28.dp)
                        ) {
                            listOf(10, 18, 26, 20, 14, 24, 12).forEachIndexed { idx, base ->
                                val h = (base * if (idx % 2 == 0) waveScale else (1.35f - waveScale)).coerceIn(6f, 28f)
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(h.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF38BDF8).copy(alpha = 0.85f))
                                )
                            }
                        }
                    }
                }

                // Local Camera PiP Card during Video Calls
                if (call.callType == "video") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Surface(
                            color = if (cameraEnabled) Color(0xFF1A3A3A) else Color(0xFF1F2C34),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .size(width = 104.dp, height = 140.dp)
                                .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        ) {
                            val localTrack = rtcState.localVideoTrack
                            if (cameraEnabled && localTrack != null && rtcManager != null) {
                                WebRtcVideoSurfaceView(
                                    track = localTrack,
                                    eglBaseContext = rtcManager.eglBase.eglBaseContext,
                                    mirror = frontCamera,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (cameraEnabled) Icons.Filled.Person else Icons.Filled.VideocamOff,
                                        contentDescription = "معاينة الكاميرا",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (!cameraEnabled) "الكاميرا متوقفة"
                                        else if (frontCamera) "كاميرا أمامية"
                                        else "كاميرا خلفية",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = Color(0xFF1F2C34),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                speakerOn = !speakerOn
                                rtcManager?.setSpeakerOn(speakerOn)
                            },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (speakerOn) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "مكبر الصوت",
                                tint = Color.White
                            )
                        }

                        if (call.callType == "video") {
                            IconButton(
                                onClick = {
                                    cameraEnabled = !cameraEnabled
                                    rtcManager?.setCameraEnabled(cameraEnabled)
                                },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(if (!cameraEnabled) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = if (cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    contentDescription = "تشغيل أو إيقاف الكاميرا",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    frontCamera = !frontCamera
                                    rtcManager?.switchCamera()
                                },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cameraswitch,
                                    contentDescription = "تبديل الكاميرا",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = { screenSharing = !screenSharing },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (screenSharing) Color(0xFF38BDF8).copy(alpha = 0.28f) else Color.Transparent)
                                .testTag("call_screen_share_toggle")
                        ) {
                            Icon(
                                imageVector = if (screenSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                                contentDescription = if (screenSharing) "إيقاف مشاركة الشاشة" else "مشاركة الشاشة والصوت",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { noiseSuppression = !noiseSuppression },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (noiseSuppression) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                                .testTag("call_noise_suppression_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "تبديل عزل الضوضاء",
                                tint = if (noiseSuppression) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.6f)
                            )
                        }

                        IconButton(
                            onClick = {
                                muted = !muted
                                rtcManager?.setMuted(muted)
                            },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (muted) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                        ) {
                            Icon(
                                imageVector = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "كتم الميكروفون",
                                tint = Color.White
                            )
                        }

                        Surface(
                            onClick = { onEndCall(elapsedSeconds) },
                            shape = CircleShape,
                            color = CallDeclineRed,
                            modifier = Modifier
                                .size(58.dp)
                                .testTag("end_call_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = "إنهاء المكالمة",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingCallDialog(
    call: CallRecord,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_alpha"
    )

    Dialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (call.callType == "video") {
                            listOf(Color(0xFF0A2E2A), Color(0xFF091217))
                        } else {
                            listOf(Color(0xFF075E54), Color(0xFF0B141A))
                        }
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 48.dp)
                ) {
                    Text(
                        text = if (call.callType == "video") "مكالمة فيديو واردة" else "مكالمة صوتية واردة",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF38BDF8).copy(alpha = ringAlpha),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    UserAvatar(name = call.callerName.ifBlank { "مستخدم" }, size = 120.dp)
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = call.callerName.ifBlank { "مستخدم أفق" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "جارٍ الرنين عبر المزامنة السحابية...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 36.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = onDecline,
                            shape = CircleShape,
                            color = CallDeclineRed,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("incoming_call_decline_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = "رفض المكالمة",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "رفض",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = onAccept,
                            shape = CircleShape,
                            color = Color(0xFF22C55E),
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("incoming_call_accept_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                    contentDescription = "قبول المكالمة",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "رد",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoSurfaceView(
    track: VideoTrack,
    eglBaseContext: org.webrtc.EglBase.Context,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(eglBaseContext) {
        SurfaceViewRenderer(context).apply {
            init(eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
        }
    }

    DisposableEffect(renderer, track) {
        track.addSink(renderer)
        onDispose {
            runCatching { track.removeSink(renderer) }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    AndroidView(
        factory = { renderer },
        update = { view ->
            view.setMirror(mirror)
        },
        modifier = modifier
    )
}
