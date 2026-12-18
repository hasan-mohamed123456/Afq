package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            release()
            val file = File(context.cacheDir, "voice_note_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(24000)
                setMaxDuration(45_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            startedAtMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    fun stopAndEncode(): Pair<String, Long>? {
        return try {
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceIn(1L, 300L)
            recorder?.apply {
                try {
                    stop()
                } catch (_: Exception) {
                }
                release()
            }
            recorder = null
            val file = outputFile ?: return null
            if (!file.exists()) return null
            val bytes = file.readBytes()
            file.delete()
            outputFile = null
            if (bytes.isEmpty()) return null
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (encoded.length <= 175_000) encoded to elapsedSec else null
        } catch (_: Exception) {
            release()
            null
        }
    }

    fun release() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}

class VoiceNotePlayer(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _playingId = MutableStateFlow<String?>(null)
    val playingId: StateFlow<String?> = _playingId.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun cyclePlaybackSpeed(): Float {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        mediaPlayer?.let { applySpeedToPlayer(it, next) }
        return next
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val params = player.playbackParams
                params.speed = speed
                player.playbackParams = params
            }
        } catch (_: Exception) {
        }
    }

    fun togglePlay(messageId: String, audioBase64: String) {
        if (_playingId.value == messageId) {
            stop()
            return
        }
        stop()
        try {
            val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "playback_${messageId.take(12)}.m4a")
            tempFile.writeBytes(bytes)
            val player = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    stop()
                }
                start()
            }
            applySpeedToPlayer(player, _playbackSpeed.value)
            mediaPlayer = player
            _playingId.value = messageId
            _progress.value = 0f
            progressJob = scope.launch {
                while (mediaPlayer != null && _playingId.value == messageId) {
                    val dur = player.duration.coerceAtLeast(1)
                    val pos = player.currentPosition.coerceIn(0, dur)
                    _progress.value = pos.toFloat() / dur.toFloat()
                    delay(120L)
                }
            }
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingId.value = null
        _progress.value = 0f
    }
}

suspend fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 360): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            val w = (original.width * ratio).toInt().coerceAtLeast(1)
            val h = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (w != original.width || h != original.height) {
                Bitmap.createScaledBitmap(original, w, h, true).also { original.recycle() }
            } else {
                original
            }
            scaled
        } catch (_: Exception) {
            null
        }
    }

suspend fun renderStickerToBase64(
    photoBitmap: Bitmap? = null,
    shapeIndex: Int = 0,
    bgColorHex: String = "#1D4ED8",
    emoji: String = "😂",
    caption: String = ""
): String? = withContext(Dispatchers.IO) {
    try {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.TRANSPARENT)
        val canvas = Canvas(bmp)
        val parsedBg = try {
            android.graphics.Color.parseColor(bgColorHex)
        } catch (_: Exception) {
            android.graphics.Color.parseColor("#1D4ED8")
        }

        val shapePath = Path().apply {
            val pad = 12f
            when (shapeIndex) {
                0 -> addCircle(size / 2f, size / 2f, (size / 2f) - pad, Path.Direction.CW)
                1 -> addRoundRect(
                    RectF(pad, pad, size - pad, size - pad),
                    44f,
                    44f,
                    Path.Direction.CW
                )
                2 -> {
                    val cx = size / 2f
                    val cy = size / 2f
                    val outerR = (size / 2f) - 8f
                    val innerR = outerR * 0.78f
                    val points = 12
                    for (i in 0 until points * 2) {
                        val r = if (i % 2 == 0) outerR else innerR
                        val angle = Math.toRadians((i * 180.0) / points)
                        val x = cx + (r * cos(angle)).toFloat()
                        val y = cy + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                else -> addRoundRect(
                    RectF(pad, pad, size - pad, size - pad),
                    24f,
                    24f,
                    Path.Direction.CW
                )
            }
        }

        if (shapeIndex != 3) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parsedBg
                style = Paint.Style.FILL
            }
            canvas.drawPath(shapePath, bgPaint)
        }

        val validPhoto = photoBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
        if (validPhoto != null) {
            canvas.save()
            canvas.clipPath(shapePath)
            val srcSize = minOf(validPhoto.width, validPhoto.height)
            val left = (validPhoto.width - srcSize) / 2
            val top = (validPhoto.height - srcSize) / 2
            val srcRect = Rect(left, top, left + srcSize, top + srcSize)
            val dstRect = RectF(12f, 12f, size - 12f, size - 12f)
            canvas.drawBitmap(validPhoto, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        if (shapeIndex != 3) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 7f
            }
            canvas.drawPath(shapePath, borderPaint)
        }

        val cleanEmoji = emoji.trim()
        val cleanCaption = caption.trim().take(28)

        if (cleanEmoji.isNotEmpty()) {
            val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = when {
                    validPhoto != null -> 58f
                    cleanCaption.isNotEmpty() -> 84f
                    else -> 126f
                }
                if (shapeIndex == 3) {
                    setShadowLayer(8f, 0f, 3f, android.graphics.Color.argb(95, 0, 0, 0))
                }
            }
            val ex = if (validPhoto != null) size - 58f else size / 2f
            val ey = when {
                validPhoto != null -> 78f
                cleanCaption.isNotEmpty() -> 124f
                else -> size / 2f + 44f
            }
            canvas.drawText(cleanEmoji, ex, ey, emojiPaint)
        }

        if (cleanCaption.isNotEmpty()) {
            val pillLeft = 22f
            val pillRight = size - 22f
            val pillTop = size - 68f
            val pillBottom = size - 18f
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(238, 255, 255, 255)
            }
            val pillRect = RectF(pillLeft, pillTop, pillRight, pillBottom)
            canvas.drawRoundRect(pillRect, 24f, 24f, pillPaint)

            if (shapeIndex == 3) {
                val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(60, 15, 23, 42)
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                canvas.drawRoundRect(pillRect, 24f, 24f, pillBorder)
            }

            val maxTextWidth = (pillRight - pillLeft) - 24f
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#0F172A")
                textAlign = Paint.Align.CENTER
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            while (textPaint.textSize > 14f && textPaint.measureText(cleanCaption) > maxTextWidth) {
                textPaint.textSize -= 1.5f
            }
            val textY = ((pillTop + pillBottom) / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(cleanCaption, size / 2f, textY, textPaint)
        }

        // Preserve full alpha transparency using PNG first; scale down gently if needed to fit Firestore 120KB limit
        val maxBase64Len = 112_000
        var encoded: String
        val outPng = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, outPng)
        encoded = Base64.encodeToString(outPng.toByteArray(), Base64.NO_WRAP)

        if (encoded.length > maxBase64Len) {
            val scaleDims = listOf(220, 184, 152, 128)
            for (dim in scaleDims) {
                val scaled = Bitmap.createScaledBitmap(bmp, dim, dim, true)
                val scaledOut = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, scaledOut)
                encoded = Base64.encodeToString(scaledOut.toByteArray(), Base64.NO_WRAP)
                if (scaled !== bmp) scaled.recycle()
                if (encoded.length <= maxBase64Len) break
            }
        }

        // Last-resort JPEG fallback only if an extremely complex photo sticker still exceeds the Firestore limit
        if (encoded.length > maxBase64Len) {
            val opaqueBmp = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            val opaqueCanvas = Canvas(opaqueBmp)
            opaqueCanvas.drawColor(android.graphics.Color.WHITE)
            opaqueCanvas.drawBitmap(bmp, 0f, 0f, null)
            var quality = 78
            do {
                val outJpg = ByteArrayOutputStream()
                opaqueBmp.compress(Bitmap.CompressFormat.JPEG, quality, outJpg)
                encoded = Base64.encodeToString(outJpg.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > maxBase64Len && quality >= 30)
            opaqueBmp.recycle()
        }

        bmp.recycle()
        if (encoded.length <= 118_000) encoded else null
    } catch (_: Exception) {
        null
    }
}

suspend fun extractVideoThumbnailBase64(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val ratio = minOf(420f / frame.width, 420f / frame.height, 1f)
            val target = Bitmap.createScaledBitmap(
                frame,
                (frame.width * ratio).toInt().coerceAtLeast(1),
                (frame.height * ratio).toInt().coerceAtLeast(1),
                true
            )
            var quality = 74
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                target.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > 95_000 && quality >= 24)
            target.recycle()
            frame.recycle()
            if (encoded.length <= 115_000) encoded else null
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

fun hasSpoilerMarkup(text: String): Boolean = text.contains("||")

fun buildRichMessageText(
    raw: String,
    spoilerBg: Color,
    revealed: Boolean
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        when {
            raw.startsWith("||", i) -> {
                val end = raw.indexOf("||", i + 2)
                if (end > i + 2) {
                    val inner = raw.substring(i + 2, end)
                    val startIdx = length
                    if (revealed) {
                        append(inner)
                        addStyle(SpanStyle(background = spoilerBg.copy(alpha = 0.2f)), startIdx, length)
                    } else {
                        append("▓".repeat(inner.length.coerceIn(3, 18)))
                        addStyle(
                            SpanStyle(background = spoilerBg, color = spoilerBg),
                            startIdx,
                            length
                        )
                    }
                    i = end + 2
                } else {
                    append(raw[i])
                    i++
                }
            }
            raw[i] == '*' -> {
                val end = raw.indexOf('*', i + 1)
                if (end > i + 1) {
                    val inner = raw.substring(i + 1, end)
                    val startIdx = length
                    append(inner)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), startIdx, length)
                    i = end + 1
                } else {
                    append(raw[i])
                    i++
                }
            }
            raw[i] == '_' -> {
                val end = raw.indexOf('_', i + 1)
                if (end > i + 1) {
                    val inner = raw.substring(i + 1, end)
                    val startIdx = length
                    append(inner)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), startIdx, length)
                    i = end + 1
                } else {
                    append(raw[i])
                    i++
                }
            }
            raw[i] == '~' -> {
                val end = raw.indexOf('~', i + 1)
                if (end > i + 1) {
                    val inner = raw.substring(i + 1, end)
                    val startIdx = length
                    append(inner)
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), startIdx, length)
                    i = end + 1
                } else {
                    append(raw[i])
                    i++
                }
            }
            raw[i] == '`' -> {
                val end = raw.indexOf('`', i + 1)
                if (end > i + 1) {
                    val inner = raw.substring(i + 1, end)
                    val startIdx = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = spoilerBg.copy(alpha = 0.14f)
                        ),
                        startIdx,
                        length
                    )
                    i = end + 1
                } else {
                    append(raw[i])
                    i++
                }
            }
            else -> {
                append(raw[i])
                i++
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    }
}

fun formatTimerLabel(seconds: Long): String {
    return when (seconds) {
        0L -> "إيقاف"
        10L -> "10 ثوانٍ"
        300L -> "5 دقائق"
        3600L -> "ساعة واحدة"
        86400L -> "24 ساعة"
        604800L -> "7 أيام"
        else -> "$seconds ث"
    }
}
