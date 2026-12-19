package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.model.ChatWallpaperPreset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalWatsChatColors
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val AvatarGradients = listOf(
    listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8)),
    listOf(Color(0xFF0F2B6B), Color(0xFF2563EB)),
    listOf(Color(0xFF0284C7), Color(0xFF1D4ED8)),
    listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6)),
    listOf(Color(0xFF0369A1), Color(0xFF0EA5E9)),
    listOf(Color(0xFF1E40AF), Color(0xFF60A5FA))
)

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String? = null,
    photoBase64: String? = null,
    isGroup: Boolean = false,
    isSelf: Boolean = false,
    isChannel: Boolean = false,
    isSecret: Boolean = false,
    isOnline: Boolean = false,
    hasUnseenStatus: Boolean = false,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    val gradient = AvatarGradients[abs(name.hashCode()) % AvatarGradients.size]
    val ringModifier = if (hasUnseenStatus) {
        Modifier
            .border(2.5.dp, MaterialTheme.colorScheme.secondary, CircleShape)
            .padding(3.dp)
    } else {
        Modifier
    }
    val avatarBitmap = androidx.compose.runtime.remember(photoBase64) {
        if (!photoBase64.isNullOrBlank()) decodeBase64ToBitmap(photoBase64) else null
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(ringModifier)
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            when {
                isSelf -> {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = name,
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.48f)
                    )
                }
                isChannel -> {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = name,
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.52f)
                    )
                }
                isGroup -> {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = name,
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.5f)
                    )
                }
                avatarBitmap != null -> {
                    androidx.compose.foundation.Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !photoUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "؟"
                    Text(
                        text = initial,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.38f).sp
                    )
                }
            }
        }

        if (isSecret) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "سرية",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        } else if (isOnline && !isGroup && !isSelf && !isChannel) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(watsColors.unreadBadge)
            )
        }
    }
}

@Composable
fun ChatWallpaperBackground(
    modifier: Modifier = Modifier,
    preset: ChatWallpaperPreset = ChatWallpaperPreset.CLASSIC,
    customPhotoPath: String? = null,
    content: @Composable () -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    val dark = isSystemInDarkTheme()
    val bgColor = if (preset == ChatWallpaperPreset.CLASSIC) {
        watsColors.chatWallpaper
    } else {
        Color(if (dark) preset.darkColorHex else preset.lightColorHex)
    }
    val customBitmap = remember(customPhotoPath) {
        customPhotoPath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching {
                val f = java.io.File(path)
                if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
        }
    }
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.22f else 0.10f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = if (dark) 0.18f else 0.08f)
    val glassStreak = if (dark) Color.White.copy(alpha = 0.035f) else Color(0xFF93C5FD).copy(alpha = 0.12f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (customBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = "خلفية المحادثة المخصصة",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (dark) Color.Black.copy(alpha = 0.36f)
                        else Color.White.copy(alpha = 0.18f)
                    )
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                        radius = size.maxDimension * 0.52f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.maxDimension * 0.52f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.78f),
                        radius = size.maxDimension * 0.48f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                    radius = size.maxDimension * 0.48f
                )
                drawLine(
                    color = glassStreak,
                    start = Offset(-size.width * 0.1f, size.height * 0.25f),
                    end = Offset(size.width * 1.1f, size.height * 0.05f),
                    strokeWidth = 64.dp.toPx()
                )
                drawLine(
                    color = glassStreak,
                    start = Offset(-size.width * 0.1f, size.height * 0.68f),
                    end = Offset(size.width * 1.1f, size.height * 0.46f),
                    strokeWidth = 42.dp.toPx()
                )
            }
        }
        content()
    }
}

@Composable
fun MessageStatusTicks(
    isRead: Boolean,
    isDelivered: Boolean,
    tintDefault: Color,
    modifier: Modifier = Modifier,
    isPending: Boolean = false
) {
    val watsColors = LocalWatsChatColors.current
    val icon = when {
        isPending -> Icons.Filled.Schedule
        isRead || isDelivered -> Icons.Filled.DoneAll
        else -> Icons.Filled.Check
    }
    val tint = if (isRead && !isPending) watsColors.readTick else tintDefault
    val desc = when {
        isPending -> "جارٍ الإرسال"
        isRead -> "تمت القراءة"
        else -> "تم الإرسال"
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(15.dp)
    )
}

@Composable
fun UnreadCountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val watsColors = LocalWatsChatColors.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(watsColors.unreadBadge)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "+99" else count.toString(),
            color = watsColors.onUnreadBadge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

fun formatChatTimestamp(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = date }
    val sameDay = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    if (sameDay) {
        return SimpleDateFormat("h:mm a", Locale.forLanguageTag("ar")).format(date)
    }
    now.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    if (yesterday) return "أمس"
    return SimpleDateFormat("d/M/yy", Locale.US).format(date)
}

fun formatMessageTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("h:mm a", Locale.forLanguageTag("ar")).format(date)
}

fun formatMessageDayKey(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
}

fun formatMessageDayLabel(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = date }
    val sameDay = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return "اليوم"
    now.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    if (yesterday) return "أمس"
    return SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ar")).format(date)
}

fun formatDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

suspend fun compressUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        val maxDim = 480
        val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
        val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
        val scaled = if (targetW != original.width || targetH != original.height) {
            Bitmap.createScaledBitmap(original, targetW, targetH, true)
        } else original

        var quality = 72
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > 95_000 && quality >= 24)

        if (scaled != original) scaled.recycle()
        original.recycle()
        if (encoded.length <= 115_000) encoded else null
    } catch (_: Exception) {
        null
    }
}

suspend fun compressAvatarToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        val maxDim = 256
        val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
        val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
        val scaled = if (targetW != original.width || targetH != original.height) {
            Bitmap.createScaledBitmap(original, targetW, targetH, true)
        } else original

        var quality = 80
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 10
        } while (encoded.length > 45_000 && quality >= 20)

        if (scaled != original) scaled.recycle()
        original.recycle()
        if (encoded.length <= 60_000) encoded else null
    } catch (_: Exception) {
        null
    }
}

fun decodeBase64ToBitmap(base64: String): Bitmap? {
    return try {
        val cleaned = base64
            .substringAfter("base64,", base64)
            .replace("\n", "")
            .replace("\r", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val bytes = Base64.decode(cleaned, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
