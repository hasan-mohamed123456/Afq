package com.example.data.network

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.data.model.CallSignal
import com.example.data.model.TurnServerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class WebRtcMediaStatus {
    IDLE,
    NEGOTIATING,
    CONNECTED,
    RECONNECTING,
    FAILED
}

data class WebRtcCallState(
    val status: WebRtcMediaStatus = WebRtcMediaStatus.IDLE,
    val statusMessage: String = "جارٍ تجهيز اتصال WebRTC...",
    val serversSummary: String = "خوادم مجانية: Google + Cloudflare STUN",
    val localVideoTrack: VideoTrack? = null,
    val remoteVideoTrack: VideoTrack? = null,
    val hasRemoteVideo: Boolean = false,
    val isFrontCamera: Boolean = true,
    val cameraAvailable: Boolean = true
)

/**
 * Peer-to-peer WebRTC voice/video call engine using free public STUN servers
 * (Google + Cloudflare), optional custom TURN relay, and Firestore SDP/ICE signaling.
 */
class WebRtcCallManager(
    context: Context,
    private val callId: String,
    private val currentUserId: String,
    private val isCaller: Boolean,
    private val isVideoCall: Boolean,
    private val turnServerConfig: TurnServerConfig,
    private val observeSignals: (callId: String) -> Flow<List<CallSignal>>,
    private val sendSignal: suspend (callId: String, signal: CallSignal) -> Result<Unit>,
    private val onRemoteConnected: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val eglBase: EglBase = EglBase.create()

    private val _state = MutableStateFlow(
        WebRtcCallState(
            serversSummary = if (turnServerConfig.isConfigured) {
                "خوادم STUN مجانية + TURN مخصّص"
            } else {
                "خوادم مجانية: Google + Cloudflare STUN"
            }
        )
    )
    val state: StateFlow<WebRtcCallState> = _state.asStateFlow()

    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var signalJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val processedSignalIds = ConcurrentHashMap.newKeySet<String>()
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    @Volatile
    private var remoteDescriptionSet = false
    @Volatile
    private var offerOrAnswerCreated = false
    @Volatile
    private var closed = false

    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerOn: Boolean = false

    fun start(hasAudioPermission: Boolean, hasCameraPermission: Boolean) {
        if (closed || peerConnection != null) return
        _state.value = _state.value.copy(
            status = WebRtcMediaStatus.NEGOTIATING,
            statusMessage = "جارٍ التفاوض على الاتصال المباشر..."
        )
        configureAudioForCall(speakerOn = isVideoCall)
        try {
            initializeFactory()
            buildPeerConnection()
            if (hasAudioPermission) {
                attachLocalAudio()
            } else {
                _state.value = _state.value.copy(
                    statusMessage = "تم بدء المكالمة بدون إذن الميكروفون"
                )
            }
            if (isVideoCall && hasCameraPermission) {
                attachLocalVideo()
            }
            listenForRemoteSignals()
            if (isCaller) {
                createAndSendOffer()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start WebRTC call", t)
            _state.value = _state.value.copy(
                status = WebRtcMediaStatus.FAILED,
                statusMessage = "تعذر تشغيل محرك المكالمات: ${t.localizedMessage ?: "خطأ غير معروف"}"
            )
        }
    }

    private fun initializeFactory() {
        ensureWebRtcInitialized(appContext)
        val audioDeviceModule = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        val encoderFactory = DefaultVideoEncoderFactory(
            eglBase.eglBaseContext,
            true,
            true
        )
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(audioDeviceModule)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
        audioDeviceModule.release()
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> = buildList {
        FREE_STUN_SERVERS.forEach { stunUrl ->
            add(PeerConnection.IceServer.builder(stunUrl).createIceServer())
        }
        if (turnServerConfig.isConfigured) {
            val builder = PeerConnection.IceServer.builder(turnServerConfig.url.trim())
            if (turnServerConfig.username.isNotBlank()) {
                builder.setUsername(turnServerConfig.username.trim())
            }
            if (turnServerConfig.password.isNotBlank()) {
                builder.setPassword(turnServerConfig.password)
            }
            add(builder.createIceServer())
        }
    }

    private fun buildPeerConnection() {
        val factory = peerConnectionFactory ?: return
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceTransportsType = PeerConnection.IceTransportsType.ALL
        }

        peerConnection = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "ICE state: $newState")
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _state.value = _state.value.copy(
                            status = WebRtcMediaStatus.CONNECTED,
                            statusMessage = if (isVideoCall) "متصل فيديو وصوت مباشر" else "متصل صوت مباشر"
                        )
                        scope.launch { onRemoteConnected() }
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _state.value = _state.value.copy(
                            status = WebRtcMediaStatus.RECONNECTING,
                            statusMessage = "جارٍ إعادة ربط المكالمة..."
                        )
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _state.value = _state.value.copy(
                            status = WebRtcMediaStatus.FAILED,
                            statusMessage = if (turnServerConfig.isConfigured) {
                                "فشل الاتصال عبر STUN/TURN — تحقق من الشبكة"
                            } else {
                                "فشل الاتصال المباشر خلف الشبكة — أضف خادم TURN مجاني في الإعدادات"
                            }
                        )
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                if (closed) return
                scope.launch {
                    sendSignal(
                        callId,
                        CallSignal(
                            id = "ice_${UUID.randomUUID().toString().take(12)}",
                            senderId = currentUserId,
                            type = "candidate",
                            sdp = candidate.sdp,
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex
                        )
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dataChannel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track() ?: return
                handleRemoteTrack(track)
            }
        })
    }

    private fun handleRemoteTrack(track: MediaStreamTrack) {
        if (track is VideoTrack) {
            track.setEnabled(true)
            _state.value = _state.value.copy(
                remoteVideoTrack = track,
                hasRemoteVideo = true
            )
        } else if (track is AudioTrack) {
            track.setEnabled(true)
        }
    }

    private fun attachLocalAudio() {
        val factory = peerConnectionFactory ?: return
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        audioSource = factory.createAudioSource(constraints)
        localAudioTrack = factory.createAudioTrack("audio_$currentUserId", audioSource).apply {
            setEnabled(true)
        }
        localAudioTrack?.let { pc.addTrack(it, listOf("stream_$currentUserId")) }
    }

    private fun attachLocalVideo() {
        val factory = peerConnectionFactory ?: return
        val pc = peerConnection ?: return
        val capturer = createCameraCapturer()
        if (capturer == null) {
            _state.value = _state.value.copy(cameraAvailable = false)
            return
        }
        videoCapturer = capturer
        surfaceTextureHelper = SurfaceTextureHelper.create("OfuqCaptureThread", eglBase.eglBaseContext)
        videoSource = factory.createVideoSource(capturer.isScreencast)
        try {
            capturer.initialize(surfaceTextureHelper, appContext, videoSource!!.capturerObserver)
            capturer.startCapture(640, 480, 24)
            localVideoTrack = factory.createVideoTrack("video_$currentUserId", videoSource).apply {
                setEnabled(true)
            }
            localVideoTrack?.let { pc.addTrack(it, listOf("stream_$currentUserId")) }
            _state.value = _state.value.copy(
                localVideoTrack = localVideoTrack,
                cameraAvailable = true
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Camera capture unavailable", t)
            _state.value = _state.value.copy(cameraAvailable = false)
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(true)
        }
        val names = enumerator.deviceNames
        val front = names.firstOrNull { enumerator.isFrontFacing(it) }
        val back = names.firstOrNull { enumerator.isBackFacing(it) }
        val preferred = front ?: back ?: names.firstOrNull() ?: return null
        return enumerator.createCapturer(preferred, null)
    }

    private fun createAndSendOffer() {
        val pc = peerConnection ?: return
        if (offerOrAnswerCreated) return
        offerOrAnswerCreated = true
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideoCall.toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        scope.launch {
                            sendSignal(
                                callId,
                                CallSignal(
                                    id = "offer_$currentUserId",
                                    senderId = currentUserId,
                                    type = "offer",
                                    sdp = desc.description
                                )
                            )
                        }
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setLocalDescription(offer) failed: $error")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                Log.w(TAG, "createOffer failed: $error")
                _state.value = _state.value.copy(
                    status = WebRtcMediaStatus.FAILED,
                    statusMessage = "تعذر إنشاء عرض الاتصال"
                )
            }
        }, constraints)
    }

    private fun createAndSendAnswer() {
        val pc = peerConnection ?: return
        if (offerOrAnswerCreated) return
        offerOrAnswerCreated = true
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideoCall.toString()))
        }
        pc.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        scope.launch {
                            sendSignal(
                                callId,
                                CallSignal(
                                    id = "answer_$currentUserId",
                                    senderId = currentUserId,
                                    type = "answer",
                                    sdp = desc.description
                                )
                            )
                        }
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setLocalDescription(answer) failed: $error")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                Log.w(TAG, "createAnswer failed: $error")
                _state.value = _state.value.copy(
                    status = WebRtcMediaStatus.FAILED,
                    statusMessage = "تعذر قبول عرض الاتصال"
                )
            }
        }, constraints)
    }

    private fun listenForRemoteSignals() {
        signalJob?.cancel()
        signalJob = scope.launch {
            observeSignals(callId)
                .catch { e ->
                    Log.w(TAG, "Signal stream error", e)
                }
                .collect { signals ->
                    if (closed) return@collect
                    signals.forEach { sig ->
                        if (sig.senderId == currentUserId) return@forEach
                        val key = sig.id.ifBlank { "${sig.type}_${sig.sdp.hashCode()}" }
                        if (!processedSignalIds.add(key)) return@forEach
                        handleIncomingSignal(sig)
                    }
                }
        }
    }

    private fun handleIncomingSignal(signal: CallSignal) {
        val pc = peerConnection ?: return
        when (signal.type.lowercase()) {
            "offer" -> if (!isCaller) {
                val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, signal.sdp)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushPendingCandidates()
                        createAndSendAnswer()
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setRemoteDescription(offer) failed: $error")
                    }
                }, remoteDesc)
            }
            "answer" -> if (isCaller) {
                val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, signal.sdp)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushPendingCandidates()
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setRemoteDescription(answer) failed: $error")
                    }
                }, remoteDesc)
            }
            "candidate" -> {
                val candidate = IceCandidate(
                    signal.sdpMid ?: "0",
                    signal.sdpMLineIndex ?: 0,
                    signal.sdp
                )
                if (remoteDescriptionSet) {
                    pc.addIceCandidate(candidate)
                } else {
                    synchronized(pendingRemoteCandidates) {
                        pendingRemoteCandidates.add(candidate)
                    }
                }
            }
        }
    }

    private fun flushPendingCandidates() {
        val pc = peerConnection ?: return
        val toAdd: List<IceCandidate>
        synchronized(pendingRemoteCandidates) {
            toAdd = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
        }
        toAdd.forEach { pc.addIceCandidate(it) }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                _state.value = _state.value.copy(isFrontCamera = isFrontCamera)
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(TAG, "switchCamera error: $errorDescription")
            }
        })
    }

    fun setSpeakerOn(enabled: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speaker = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) audioManager.setCommunicationDevice(speaker)
                } else {
                    val earpiece = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    if (earpiece != null) {
                        audioManager.setCommunicationDevice(earpiece)
                    } else {
                        audioManager.clearCommunicationDevice()
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = enabled
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to toggle speakerphone", t)
        }
    }

    private fun configureAudioForCall(speakerOn: Boolean) {
        try {
            previousAudioMode = audioManager.mode
            @Suppress("DEPRECATION")
            previousSpeakerOn = audioManager.isSpeakerphoneOn
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioFocusRequest = request
                audioManager.requestAudioFocus(request)
            }
            setSpeakerOn(speakerOn)
        } catch (t: Throwable) {
            Log.w(TAG, "Audio focus setup warning", t)
        }
    }

    private fun restoreAudio() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerOn
            }
            audioManager.mode = previousAudioMode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Audio restore warning", t)
        }
    }

    fun close() {
        if (closed) return
        closed = true
        signalJob?.cancel()
        scope.cancel()
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { eglBase.release() }
        restoreAudio()
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }

    companion object {
        private const val TAG = "WebRtcCallManager"
        val FREE_STUN_SERVERS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302",
            "stun:stun2.l.google.com:19302",
            "stun:stun3.l.google.com:19302",
            "stun:stun.cloudflare.com:3478"
        )

        @Volatile
        private var factoryInitialized = false

        private fun ensureWebRtcInitialized(context: Context) {
            if (factoryInitialized) return
            synchronized(this) {
                if (factoryInitialized) return
                val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
                factoryInitialized = true
            }
        }
    }
}
