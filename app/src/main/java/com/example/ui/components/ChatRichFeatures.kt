package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.Contact
import com.example.ui.theme.LocalWatsChatColors
import java.util.Locale

@Composable
fun RichMessageBody(
    message: ChatMessage,
    currentUserId: String,
    isPlayingAudio: Boolean,
    audioProgress: Float,
    audioPlaybackSpeed: Float = 1.0f,
    onCycleAudioSpeed: () -> Unit = {},
    viewedOnceIds: Set<String> = emptySet(),
    onMarkViewedOnce: (String) -> Unit = {},
    onTogglePlayAudio: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onContactCardClick: (name: String, handle: String) -> Unit,
    onUnlockMood: () -> Unit = {},
    onChooseEnding: (Int) -> Unit = {},
    onAdvanceSequence: () -> Unit = {},
    onVerifyKeyUnlock: (String) -> Unit = {}
) {
    val watsColors = LocalWatsChatColors.current
    var spoilerRevealed by remember(message.id) { mutableStateOf(false) }
    var viewOnceActive by remember(message.id) { mutableStateOf(false) }

    if (!message.forwardedFromName.isNullOrBlank() && !message.deleted) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Forward,
                contentDescription = null,
                tint = watsColors.bubbleTimestamp,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "محوّلة من ${message.forwardedFromName}",
                style = MaterialTheme.typography.labelSmall,
                fontStyle = FontStyle.Italic,
                color = watsColors.bubbleTimestamp
            )
        }
    }

    if (message.deleted) {
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
            color = watsColors.bubbleTimestamp
        )
        return
    }

    if (message.messageType in setOf("mood_delayed", "multi_ending", "sequence", "key_locked")) {
        SmartMessageBubbleContent(
            message = message,
            currentUserId = currentUserId,
            onUnlockMood = onUnlockMood,
            onChooseEnding = onChooseEnding,
            onAdvanceSequence = onAdvanceSequence,
            onVerifyKeyUnlock = onVerifyKeyUnlock
        )
        return
    }

    if (message.isUrgentKey) {
        SmartMessageBubbleContent(
            message = message,
            currentUserId = currentUserId,
            onUnlockMood = onUnlockMood,
            onChooseEnding = onChooseEnding,
            onAdvanceSequence = onAdvanceSequence,
            onVerifyKeyUnlock = onVerifyKeyUnlock
        )
    }

    when (message.messageType) {
        "sticker" -> {
            val bmp = remember(message.imageBase64) {
                message.imageBase64?.let { decodeBase64ToBitmap(it) }
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = message.text.ifBlank { "ملصق" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(164.dp)
                        .padding(vertical = 2.dp)
                        .testTag("sticker_image_${message.id}")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .testTag("sticker_fallback_${message.id}")
                ) {
                    Text(
                        text = "✨ ${message.text.ifBlank { "ملصق" }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
        "audio" -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Surface(
                    onClick = onTogglePlayAudio,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("audio_play_button_${message.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlayingAudio) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlayingAudio) "إيقاف الصوت" else "تشغيل الرسالة الصوتية",
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(22.dp)
                    ) {
                        val bars = listOf(8, 16, 12, 20, 14, 18, 10, 22, 15, 11, 19, 13, 17, 9)
                        bars.forEachIndexed { idx, h ->
                            val frac = idx.toFloat() / bars.size.toFloat()
                            val active = isPlayingAudio && frac <= audioProgress
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(h.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else watsColors.onBubble.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "🎤 رسالة صوتية • ${formatDuration(message.audioDurationSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = watsColors.bubbleTimestamp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val speedLabel = when (audioPlaybackSpeed) {
                            1.5f -> "1.5x"
                            2.0f -> "2x"
                            else -> "1x"
                        }
                        Surface(
                            onClick = onCycleAudioSpeed,
                            shape = RoundedCornerShape(10.dp),
                            color = if (audioPlaybackSpeed > 1.0f) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                watsColors.onBubble.copy(alpha = 0.08f)
                            },
                            modifier = Modifier.testTag("audio_speed_button_${message.id}")
                        ) {
                            Text(
                                text = speedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (audioPlaybackSpeed > 1.0f) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    watsColors.onBubble.copy(alpha = 0.78f)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
        "poll" -> {
            val question = message.pollQuestion.orEmpty()
            val totalVotes = message.pollVotes.size
            val myVote = message.pollVotes[currentUserId]?.toInt()
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Poll,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = question,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = watsColors.onBubble
                    )
                }
                message.pollOptions.forEachIndexed { idx, opt ->
                    val optionVotes = message.pollVotes.values.count { it.toInt() == idx }
                    val ratio = if (totalVotes > 0) optionVotes.toFloat() / totalVotes.toFloat() else 0f
                    val selected = myVote == idx
                    Surface(
                        onClick = { onVotePoll(idx) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            watsColors.onBubble.copy(alpha = 0.05f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("poll_option_${message.id}_$idx")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = watsColors.onBubble,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(ratio * 100).toInt()}% ($optionVotes)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
                Text(
                    text = "إجمالي الأصوات: $totalVotes • اضغط للتصويت",
                    style = MaterialTheme.typography.labelSmall,
                    color = watsColors.bubbleTimestamp
                )
            }
        }
        "file" -> {
            Surface(
                color = watsColors.onBubble.copy(alpha = 0.06f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = "ملف",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.fileName ?: "مستند",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = watsColors.onBubble,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatFileSize(message.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = watsColors.bubbleTimestamp
                        )
                    }
                }
            }
        }
        "location" -> {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "موقع جغرافي",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.locationLabel ?: "موقع مشترك",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = watsColors.onBubble
                        )
                        if (message.locationLat != null && message.locationLng != null) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.4f, %.4f",
                                    message.locationLat,
                                    message.locationLng
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = watsColors.bubbleTimestamp
                            )
                        }
                    }
                }
            }
        }
        "contact" -> {
            val cName = message.sharedContactName ?: "جهة اتصال"
            val cHandle = message.sharedContactHandle.orEmpty()
            Surface(
                onClick = { onContactCardClick(cName, cHandle) },
                color = watsColors.onBubble.copy(alpha = 0.06f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(name = cName, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = watsColors.onBubble
                        )
                        if (cHandle.isNotBlank()) {
                            Text(
                                text = "@$cHandle • اضغط للمراسلة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (!message.imageBase64.isNullOrBlank() && message.messageType != "sticker") {
        val bitmap = remember(message.imageBase64) { decodeBase64ToBitmap(message.imageBase64) }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "صورة مرسلة",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .padding(bottom = if (message.text.isNotBlank()) 6.dp else 2.dp)
            )
        }
    }

    if (message.text.isNotBlank() && message.messageType != "sticker") {
        val isSilentMsg = message.text.startsWith("🔕 [صامت] ")
        val isViewOnceMsg = message.text.startsWith("👁️ [مرة واحدة] ")
        val displayBodyText = message.text
            .removePrefix("🔕 [صامت] ")
            .removePrefix("👁️ [مرة واحدة] ")

        if (isSilentMsg) {
            Text(
                text = "🔕 إرسال صامت (بلا صوت تنبيه)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        if (isViewOnceMsg && message.senderId != currentUserId) {
            val alreadyOpened = message.id in viewedOnceIds && !viewOnceActive
            if (!viewOnceActive && !alreadyOpened) {
                Surface(
                    onClick = {
                        viewOnceActive = true
                        onMarkViewedOnce(message.id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("view_once_reveal_${message.id}")
                ) {
                    Text(
                        text = "👁️ رسالة للعرض لمرة واحدة • اضغط للفتح",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                return
            } else if (alreadyOpened) {
                Text(
                    text = "✓ تم فتح الرسالة (انتهت صلاحية العرض)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = watsColors.bubbleTimestamp
                )
                return
            }
        }

        if (isViewOnceMsg) {
            Text(
                text = if (message.senderId == currentUserId) "👁️ مرسلة للعرض لمرة واحدة" else "👁️ عرض مؤقت — يُغلق بعد المغادرة",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        val hasSpoiler = remember(displayBodyText) { hasSpoilerMarkup(displayBodyText) }
        val richText = remember(displayBodyText, spoilerRevealed) {
            buildRichMessageText(
                raw = displayBodyText,
                spoilerBg = watsColors.onBubble.copy(alpha = 0.35f),
                revealed = spoilerRevealed
            )
        }
        Text(
            text = richText,
            style = MaterialTheme.typography.bodyLarge,
            color = watsColors.onBubble,
            modifier = if (hasSpoiler) {
                Modifier.clickable { spoilerRevealed = !spoilerRevealed }
            } else Modifier
        )
        if (hasSpoiler && !spoilerRevealed) {
            Text(
                text = "اضغط لإظهار النص المخفي",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentOptionsSheet(
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenDoodle: () -> Unit = {},
    onOpenStickerMaker: () -> Unit,
    onPickFile: () -> Unit,
    onOpenPollCreator: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenContactPicker: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "إرسال مرفق ومحتوى تفاعلي",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                AttachmentTile(Icons.Filled.PhotoLibrary, "صورة", Color(0xFF1D4ED8), "attach_photo_tile") {
                    onDismiss(); onPickPhoto()
                }
                AttachmentTile(Icons.Filled.Brush, "رسم لوحة", Color(0xFF0284C7), "attach_doodle_tile") {
                    onDismiss(); onOpenDoodle()
                }
                AttachmentTile(Icons.Filled.AutoAwesome, "صانع ملصق", Color(0xFF7C3AED), "attach_sticker_tile") {
                    onDismiss(); onOpenStickerMaker()
                }
                AttachmentTile(Icons.AutoMirrored.Filled.InsertDriveFile, "ملف", Color(0xFF2563EB), "attach_file_tile") {
                    onDismiss(); onPickFile()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                AttachmentTile(Icons.Filled.Poll, "استطلاع", Color(0xFF0D9488), "attach_poll_tile") {
                    onDismiss(); onOpenPollCreator()
                }
                AttachmentTile(Icons.Filled.LocationOn, "موقع", Color(0xFF059669), "attach_location_tile") {
                    onDismiss(); onOpenLocationPicker()
                }
                AttachmentTile(Icons.Filled.Contacts, "جهة اتصال", Color(0xFFD97706), "attach_contact_tile") {
                    onDismiss(); onOpenContactPicker()
                }
            }
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun PollCreatorDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء استطلاع رأي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 250) question = it },
                    label = { Text("السؤال") },
                    placeholder = { Text("مثال: ما وقت الاجتماع المناسب؟") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input")
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 80) options[idx] = it },
                        label = { Text("خيار ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("poll_option_input_$idx")
                    )
                }
                if (options.size < 6) {
                    TextButton(onClick = { options.add("") }) {
                        Text("+ إضافة خيار آخر")
                    }
                }
            }
        },
        confirmButton = {
            val validOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
            Button(
                onClick = { onCreatePoll(question.trim(), validOpts) },
                enabled = question.isNotBlank() && validOpts.size >= 2,
                modifier = Modifier.testTag("poll_submit_button")
            ) {
                Text("نشر الاستطلاع")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun LocationShareDialog(
    onDismiss: () -> Unit,
    onRequestGps: ((label: String, lat: Double, lng: Double) -> Unit) -> Unit,
    onShareLocation: (label: String, lat: Double?, lng: Double?) -> Unit
) {
    var placeLabel by remember { mutableStateOf("بغداد، العراق") }
    var lat by remember { mutableStateOf<Double?>(33.3152) }
    var lng by remember { mutableStateOf<Double?>(44.3661) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مشاركة الموقع") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onRequestGps { resolvedLabel, gpsLat, gpsLng ->
                            placeLabel = resolvedLabel
                            lat = gpsLat
                            lng = gpsLng
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحديد موقعي الحالي تلقائياً (GPS)")
                }
                OutlinedTextField(
                    value = placeLabel,
                    onValueChange = { placeLabel = it },
                    label = { Text("اسم المكان / العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onShareLocation(placeLabel.trim(), lat, lng) },
                enabled = placeLabel.isNotBlank()
            ) {
                Text("إرسال الموقع")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun ContactSharePickerDialog(
    contacts: List<Contact>,
    onDismiss: () -> Unit,
    onShareContact: (Contact) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إرسال بطاقة جهة اتصال") },
        text = {
            if (contacts.isEmpty()) {
                Text("لا توجد جهات اتصال محفوظة بعد.")
            } else {
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(contacts, key = { it.id }) { contact ->
                        ListItem(
                            headlineContent = { Text(contact.displayName) },
                            supportingContent = { Text("@${contact.handle}") },
                            leadingContent = {
                                UserAvatar(
                                    name = contact.displayName,
                                    photoUrl = contact.photoUrl,
                                    photoBase64 = contact.photoBase64,
                                    size = 38.dp
                                )
                            },
                            modifier = Modifier.clickable { onShareContact(contact) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
fun ForwardMessageDialog(
    chats: List<ChatThread>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onForwardToChat: (ChatThread) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعادة توجيه الرسالة إلى...") },
        text = {
            LazyColumn(modifier = Modifier.height(260.dp)) {
                items(chats, key = { it.id }) { target ->
                    val title = target.resolveTitle(currentUserId)
                    ListItem(
                        headlineContent = { Text(title) },
                        supportingContent = {
                            Text(
                                when (target.chatType) {
                                    "channel" -> "قناة"
                                    "group" -> "مجموعة"
                                    "secret" -> "محادثة سرية"
                                    "self" -> "الرسائل المحفوظة"
                                    else -> "محادثة خاصة"
                                }
                            )
                        },
                        leadingContent = {
                            UserAvatar(
                                name = title,
                                isGroup = target.chatType == "group",
                                isChannel = target.chatType == "channel",
                                isSelf = target.chatType == "self",
                                isSecret = target.chatType == "secret",
                                size = 38.dp
                            )
                        },
                        modifier = Modifier.clickable { onForwardToChat(target) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun EditMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirmEdit: (String) -> Unit
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الرسالة") },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 4000) draft = it },
                label = { Text("النص الجديد") },
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_message_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirmEdit(draft.trim()) },
                enabled = draft.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_edit_message_button")
            ) {
                Text("حفظ التعديل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun DisappearingTimerDialog(
    currentSeconds: Long,
    onDismiss: () -> Unit,
    onSelectTimer: (Long) -> Unit
) {
    val options = listOf(0L, 10L, 300L, 3600L, 86400L, 604800L)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مؤقت الرسائل ذاتية الاختفاء") },
        text = {
            Column {
                options.forEach { sec ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTimer(sec) }
                            .padding(vertical = 6.dp)
                    ) {
                        RadioButton(
                            selected = currentSeconds == sec,
                            onClick = { onSelectTimer(sec) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(formatTimerLabel(sec))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInfoBottomSheet(
    chat: ChatThread,
    messages: List<ChatMessage>,
    contacts: List<Contact>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onAddMembers: (List<Contact>) -> Unit,
    onSetDisappearingTimer: (Long) -> Unit,
    onClearChat: () -> Unit,
    onCopiedInviteLink: () -> Unit,
    hasCustomWallpaperPhoto: Boolean = false,
    onPickWallpaperPhoto: () -> Unit = {},
    onClearWallpaperPhoto: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showAddMemberPicker by remember { mutableStateOf(false) }
    val watsColors = LocalWatsChatColors.current
    val title = chat.resolveTitle(currentUserId)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    name = title,
                    photoUrl = chat.resolvePhotoUrl(currentUserId),
                    isGroup = chat.chatType == "group",
                    isChannel = chat.chatType == "channel",
                    isSelf = chat.chatType == "self",
                    isSecret = chat.chatType == "secret",
                    size = 58.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val typeLabel = when (chat.chatType) {
                        "channel" -> "قناة بث • ${chat.memberUids.size} مشترك"
                        "group" -> "مجموعة • ${chat.memberUids.size} عضو"
                        "secret" -> "محادثة سرية مشفّرة"
                        "self" -> "الرسائل المحفوظة"
                        else -> "محادثة خاصة"
                    }
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (chat.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = chat.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showTimerDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("الاختفاء: ${formatTimerLabel(chat.disappearingSeconds)}", maxLines = 1)
                }
                if (chat.chatType == "group" || chat.chatType == "channel") {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString("https://ofuq.app/join/${chat.id}"))
                            onCopiedInviteLink()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("رابط الدعوة", maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickWallpaperPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_info_wallpaper_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasCustomWallpaperPhoto) "تغيير خلفية الصورة" else "خلفية من صورة",
                        maxLines = 1
                    )
                }
                if (hasCustomWallpaperPhoto) {
                    OutlinedButton(
                        onClick = onClearWallpaperPhoto,
                        modifier = Modifier.testTag("chat_info_clear_wallpaper_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = "إزالة خلفية الصورة",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_retention_info_banner")
            ) {
                Text(
                    text = "الاحتفاظ التلقائي: يتم حفظ آخر ${com.example.data.firebase.MAX_MESSAGES_PER_CHAT} رسالة وحذف الرسائل الأقدم تلقائياً.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            if (chat.chatType == "channel") {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val activePosts = messages.count { !it.deleted }
                    val totalReactions = messages.sumOf { it.reactions.size }
                    Text(
                        text = "📊 إحصائيات القناة: ${chat.memberUids.size} مشترك • $activePosts منشور • $totalReactions تفاعل",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (chat.chatType == "group" || chat.chatType == "channel") {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showAddMemberPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (chat.chatType == "channel") "إضافة مشتركين للقناة" else "إضافة أعضاء للمجموعة")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الأعضاء") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الوسائط والملفات") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("المميزة") })
            }

            val mediaFiles = remember(messages) {
                messages.filter { !it.deleted && (it.imageBase64 != null || it.fileName != null || it.audioBase64 != null) }
            }
            val starredMsgs = remember(messages, currentUserId) {
                messages.filter { !it.deleted && currentUserId in it.starredBy }
            }

            LazyColumn(modifier = Modifier.height(200.dp)) {
                when (selectedTab) {
                    0 -> {
                        items(chat.memberUids) { uid ->
                            val name = chat.memberNames[uid] ?: "عضو"
                            ListItem(
                                headlineContent = { Text(if (uid == currentUserId) "$name (أنت)" else name) },
                                supportingContent = {
                                    Text(if (uid == chat.createdBy) "المسؤول / المنشئ" else "عضو")
                                },
                                leadingContent = { Icon(Icons.Filled.Person, contentDescription = null) }
                            )
                        }
                    }
                    1 -> {
                        if (mediaFiles.isEmpty()) {
                            item {
                                Text(
                                    text = "لا توجد وسائط أو ملفات بعد.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(mediaFiles, key = { it.id }) { m ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            when (m.messageType) {
                                                "file" -> "📎 ${m.fileName}"
                                                "audio" -> "🎤 رسالة صوتية (${m.audioDurationSec}ث)"
                                                "sticker" -> "✨ ملصق"
                                                else -> "📷 صورة"
                                            }
                                        )
                                    },
                                    supportingContent = { Text("${m.senderName} • ${formatMessageTime(m.createdAt)}") }
                                )
                            }
                        }
                    }
                    else -> {
                        if (starredMsgs.isEmpty()) {
                            item {
                                Text(
                                    text = "لا توجد رسائل مميزة بنجمة.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(starredMsgs, key = { it.id }) { m ->
                                ListItem(
                                    headlineContent = { Text(m.text.ifBlank { m.pollQuestion ?: "مرفق" }) },
                                    supportingContent = { Text(m.senderName) }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = watsColors.divider)
            TextButton(
                onClick = {
                    onClearChat()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(6.dp))
                Text("مسح سجل الدردشة", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showTimerDialog) {
        DisappearingTimerDialog(
            currentSeconds = chat.disappearingSeconds,
            onDismiss = { showTimerDialog = false },
            onSelectTimer = { sec ->
                onSetDisappearingTimer(sec)
                showTimerDialog = false
            }
        )
    }

    if (showAddMemberPicker) {
        val candidates = contacts.filter { it.contactUid !in chat.memberUids }
        val picked = remember { mutableStateListOf<Contact>() }
        AlertDialog(
            onDismissRequest = { showAddMemberPicker = false },
            title = { Text("إضافة أعضاء") },
            text = {
                if (candidates.isEmpty()) {
                    Text("جميع جهات اتصالك مضافون بالفعل.")
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(candidates, key = { it.id }) { c ->
                            val isSel = picked.any { it.contactUid == c.contactUid }
                            ListItem(
                                headlineContent = { Text(c.displayName) },
                                trailingContent = {
                                    Icon(
                                        if (isSel) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = null
                                    )
                                },
                                modifier = Modifier.clickable {
                                    if (isSel) picked.removeAll { it.contactUid == c.contactUid }
                                    else picked.add(c)
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMembers(picked.toList())
                        showAddMemberPicker = false
                    },
                    enabled = picked.isNotEmpty()
                ) {
                    Text("إضافة (${picked.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberPicker = false }) { Text("إلغاء") }
            }
        )
    }
}
