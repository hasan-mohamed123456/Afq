package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.MoodAura
import com.example.data.model.TimeCapsuleEntry
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalWatsChatColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

// 1. LIVE MOOD AURA BADGE + SELECTOR
@Composable
fun MoodAuraBadge(
    aura: MoodAura,
    moodNote: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(aura.accentHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("mood_aura_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(text = aura.emoji, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = aura.labelAr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (moodNote.isNotBlank()) {
                    Text(
                        text = moodNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "تغيير",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MoodAuraSelectorDialog(
    currentAura: MoodAura,
    currentNote: String,
    onDismiss: () -> Unit,
    onSave: (MoodAura, String) -> Unit
) {
    var selectedAura by remember { mutableStateOf(currentAura) }
    var noteInput by remember { mutableStateOf(currentNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("هالة المزاج الحي", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر الهالة التي تعكس طاقتك الآن وتظهر حول ملفك في أفق:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoodAura.entries.forEach { aura ->
                    val accent = Color(aura.accentHex)
                    val isSelected = selectedAura == aura
                    Surface(
                        onClick = { selectedAura = aura },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) accent else Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mood_aura_option_${aura.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(aura.emoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(aura.labelAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = aura.hintAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { if (it.length <= 80) noteInput = it },
                    label = { Text("عبارة الحالة القصيرة (اختياري)") },
                    placeholder = { Text("مثال: أعمل على فكرة جديدة…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mood_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedAura, noteInput) },
                modifier = Modifier.testTag("save_mood_aura_button")
            ) {
                Text("تفعيل الهالة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

// 2. TIME CAPSULE FUTURE VAULT
private data class CapsuleDurationOption(val labelAr: String, val millis: Long)

private val CapsuleDurations = listOf(
    CapsuleDurationOption("دقيقة (معاينة)", 60_000L),
    CapsuleDurationOption("ساعة", 3_600_000L),
    CapsuleDurationOption("٢٤ ساعة", 86_400_000L),
    CapsuleDurationOption("٧ أيام", 604_800_000L)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeCapsuleSheet(
    capsules: List<TimeCapsuleEntry>,
    onCreateCapsule: (title: String, secretText: String, durationMillis: Long, sealedLabel: String) -> Unit,
    onDeleteCapsule: (String) -> Unit,
    onShareUnlockedToCommunity: (TimeCapsuleEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var showCreateForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var secretText by remember { mutableStateOf("") }
    var selectedDurationIdx by remember { mutableIntStateOf(0) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .testTag("time_capsule_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كبسولات الزمن",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "اختم أهدافك وذكرياتك لتُفتح في المستقبل",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateForm = !showCreateForm },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("toggle_create_capsule_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showCreateForm) "القائمة" else "كبسولة جديدة")
                }
            }

            if (showCreateForm) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 80) title = it },
                            label = { Text("عنوان الكبسولة") },
                            placeholder = { Text("رسالة إلى نفسي بعد فترة…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("capsule_title_input")
                        )
                        OutlinedTextField(
                            value = secretText,
                            onValueChange = { if (it.length <= 600) secretText = it },
                            label = { Text("المحتوى المختوم") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("capsule_secret_input")
                        )
                        Text("موعد الفتح:", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CapsuleDurations.forEachIndexed { idx, opt ->
                                FilterChip(
                                    selected = selectedDurationIdx == idx,
                                    onClick = { selectedDurationIdx = idx },
                                    label = { Text(opt.labelAr) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val opt = CapsuleDurations[selectedDurationIdx]
                                onCreateCapsule(title, secretText, opt.millis, opt.labelAr)
                                title = ""
                                secretText = ""
                                showCreateForm = false
                            },
                            enabled = title.isNotBlank() && secretText.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_create_capsule_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إغلاق وختم الكبسولة")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (capsules.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("لا توجد كبسولات زمنية بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "احفظ لحظة أو هدفاً الآن ليُفتح لك في الموعد الذي تختاره.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(capsules, key = { it.id }) { capsule ->
                            val unlocked = capsule.isUnlocked(nowMillis)
                            val remainingSec = ((capsule.unlockAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (unlocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, if (unlocked) MaterialTheme.colorScheme.primary else watsColors.divider),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("capsule_card_${capsule.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (unlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                            contentDescription = if (unlocked) "مفتوحة" else "مقفلة",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(capsule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = if (unlocked) "مفتوحة الآن ✨ (${capsule.sealedLabel})"
                                                else "تُفتح خلال ${formatDuration(remainingSec)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteCapsule(capsule.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الكبسولة")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (unlocked) {
                                        Text(
                                            text = capsule.secretText,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { onShareUnlockedToCommunity(capsule) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("share_capsule_${capsule.id}")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("مشاركة الذكرى في المجتمع")
                                        }
                                    } else {
                                        Text(
                                            text = "🔒 المحتوى مختوم رقمياً حتى انتهاء العد التنازلي.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 3. LIVE AUDIO LOUNGE STAGE
private val LoungeTopics = listOf(
    "مقهى التقنية والبرمجة",
    "نقاش إبداعي مفتوح",
    "مساحة هدوء وسمر ليلي"
)

@Composable
fun LiveAudioLoungeDialog(
    userProfile: UserProfile?,
    participantNames: List<String>,
    onPublishInvitePost: (topic: String) -> Unit,
    onDismiss: () -> Unit
) {
    var topic by remember { mutableStateOf(LoungeTopics.first()) }
    var micOn by remember { mutableStateOf(true) }
    var handRaised by remember { mutableStateOf(false) }
    var videoBroadcastMode by remember { mutableStateOf(false) }
    var liveCommentInput by remember { mutableStateOf("") }
    val liveComments = remember { mutableStateListOf("أهلاً بالجميع في البث المباشر ✨") }
    val reactionCounts = remember { mutableStateMapOf("👏" to 4, "🔥" to 2, "💙" to 6, "✨" to 3) }

    val transition = rememberInfiniteTransition(label = "loungeWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "wavePhase"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF060D1E),
            border = BorderStroke(1.5.dp, Color(0xFF1D4ED8)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_audio_lounge_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 740.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = if (videoBroadcastMode) Color(0xFFDC2626) else Color(0xFF1D4ED8)) {
                                Icon(
                                    imageVector = if (videoBroadcastMode) Icons.Filled.Videocam else Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(8.dp).size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (videoBroadcastMode) "البث المرئي المباشر" else "المسرح الصوتي المباشر",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text("مباشر الآن • ${participantNames.size + 1} مستمع", color = Color(0xFF93C5FD), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "مغادرة المسرح", tint = Color.White)
                        }
                    }
                }

                // Audio Room vs Live Video Toggle
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = !videoBroadcastMode,
                            onClick = { videoBroadcastMode = false },
                            label = { Text("🎙️ غرفة صوتية") }
                        )
                        FilterChip(
                            selected = videoBroadcastMode,
                            onClick = { videoBroadcastMode = true },
                            label = { Text("📹 بث مرئي") }
                        )
                    }
                }

                // Topic Switcher
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LoungeTopics.forEach { preset ->
                            FilterChip(
                                selected = topic == preset,
                                onClick = { topic = preset },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                }

                // Animated Waveform Visualizer
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0B162C), Color(0xFF14357A))
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barCount = 22
                            val step = size.width / barCount
                            val barWidth = (step * 0.55f).coerceAtLeast(4f)
                            for (i in 0 until barCount) {
                                val amp = if (micOn) {
                                    0.25f + 0.7f * abs(sin(phase + i * 0.45f))
                                } else {
                                    0.14f
                                }
                                val barH = size.height * amp
                                val left = i * step + (step - barWidth) / 2f
                                drawRoundRect(
                                    color = if (micOn) Color(0xFF38BDF8) else Color(0xFF475569),
                                    topLeft = Offset(left, (size.height - barH) / 2f),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                    }
                }

                // Speakers Row
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        LoungeParticipantBadge(
                            name = userProfile?.displayName ?: "أنت",
                            role = if (micOn) "متحدث" else if (handRaised) "يد مرفوعة ✋" else "مستمع",
                            active = micOn
                        )
                        participantNames.take(4).forEach { friend ->
                            LoungeParticipantBadge(name = friend, role = "على المسرح", active = false)
                        }
                    }
                }

                // Soundboard Reaction Bursts
                item {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("👏", "🔥", "💙", "✨").forEach { emoji ->
                            val count = reactionCounts[emoji] ?: 0
                            Surface(
                                onClick = { reactionCounts[emoji] = count + 1 },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF112142),
                                border = BorderStroke(1.dp, Color(0xFF1E3A8A)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("lounge_react_$emoji")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(emoji)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("$count", color = Color(0xFFBFDBFE), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Controls
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { micOn = !micOn },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (micOn) Color(0xFF1D4ED8) else Color(0xFF334155),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lounge_mic_toggle_button")
                        ) {
                            Icon(if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (micOn) "الميكروفون مفتوح" else "مكتوم")
                        }
                        OutlinedButton(
                            onClick = { handRaised = !handRaised },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (handRaised) Color(0xFF38BDF8) else Color(0xFF475569)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lounge_raise_hand_button")
                        ) {
                            Icon(Icons.Filled.PanTool, contentDescription = null, tint = if (handRaised) Color(0xFF38BDF8) else Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (handRaised) "اليد مرفوعة" else "رفع اليد", color = Color.White)
                        }
                    }
                }

                // Live viewer comment ticker + button
                item {
                    var showCommentInput by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { showCommentInput = true },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0B162C),
                        border = BorderStroke(1.dp, Color(0xFF1E3A8A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "💬 ${liveComments.lastOrNull().orEmpty()}",
                                color = Color(0xFFDBEAFE),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تعليق (${liveComments.size})",
                                color = Color(0xFF38BDF8),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (showCommentInput) {
                        AlertDialog(
                            onDismissRequest = { showCommentInput = false },
                            title = { Text("تعليق في البث المباشر") },
                            text = {
                                OutlinedTextField(
                                    value = liveCommentInput,
                                    onValueChange = { if (it.length <= 140) liveCommentInput = it },
                                    label = { Text("اكتب تعليقك") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                Button(onClick = {
                                    val clean = liveCommentInput.trim()
                                    if (clean.isNotEmpty()) {
                                        val sender = userProfile?.displayName?.ifBlank { "أنت" } ?: "أنت"
                                        liveComments.add("$sender: $clean")
                                        liveCommentInput = ""
                                    }
                                    showCommentInput = false
                                }) { Text("إرسال") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCommentInput = false }) { Text("إلغاء") }
                            }
                        )
                    }
                }

                item {
                    Button(
                        onClick = { onPublishInvitePost(topic) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF060D1E)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lounge_invite_community_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("دعوة الأصدقاء للمسرح في المجتمع", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoungeParticipantBadge(name: String, role: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF112142),
        border = BorderStroke(1.dp, if (active) Color(0xFF38BDF8) else Color(0xFF1E3A8A))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            UserAvatar(name = name, size = 38.dp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(name, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(role, color = if (active) Color(0xFF38BDF8) else Color(0xFF93C5FD), style = MaterialTheme.typography.labelSmall)
        }
    }
}

// 4. MADAR DIGITAL SOCIAL PASS
@Composable
fun MadarDigitalPassDialog(
    userProfile: UserProfile?,
    moodAura: MoodAura,
    postsCount: Int,
    followersCount: Int,
    onCopyHandle: (String) -> Unit,
    onShareCardToCommunity: (rankLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val handle = userProfile?.handle?.ifBlank { "ofuq_member" } ?: "ofuq_member"
    val rankLabel = when {
        postsCount >= 5 || followersCount >= 5 -> "نجم أفق الماسي"
        postsCount >= 1 || followersCount >= 1 -> "صانع محتوى نشط"
        else -> "عضو أفق المؤسس"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF060D1E),
            border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("madar_digital_pass_dialog")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF08142E), Color(0xFF14357A), Color(0xFF060D1E))
                        )
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF38BDF8))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بطاقة أفق الرقمية", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }

                UserAvatar(
                    name = userProfile?.displayName ?: "عضو أفق",
                    photoUrl = userProfile?.photoUrl,
                    photoBase64 = userProfile?.photoBase64,
                    size = 76.dp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = userProfile?.displayName ?: "عضو أفق",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Filled.Verified, contentDescription = "عضو موثق", tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                }

                Text(
                    text = "@$handle • ${moodAura.emoji} ${moodAura.labelAr}",
                    color = Color(0xFF93C5FD),
                    style = MaterialTheme.typography.labelLarge
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "🏅 الرتبة: $rankLabel",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                // Deterministic 9x9 Digital Identity Matrix derived from @handle
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    modifier = Modifier.size(136.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val grid = 9
                        val cell = size.width / grid
                        val seed = handle.hashCode()
                        for (r in 0 until grid) {
                            for (c in 0 until grid) {
                                val cornerMarker = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                                val bit = ((seed ushr ((r * grid + c) % 24)) xor (r * 7 + c * 13)) and 1 == 1
                                if (cornerMarker || bit) {
                                    drawRoundRect(
                                        color = Color(0xFF060D1E),
                                        topLeft = Offset(c * cell + 1f, r * cell + 1f),
                                        size = Size(cell - 2f, cell - 2f),
                                        cornerRadius = CornerRadius(3f, 3f)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString("@$handle"))
                            onCopyHandle(handle)
                        },
                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_pass_handle_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نسخ المعرّف", color = Color.White)
                    }
                    Button(
                        onClick = { onShareCardToCommunity(rankLabel) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF060D1E)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("share_pass_community_button")
                    ) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة بطاقتي", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
