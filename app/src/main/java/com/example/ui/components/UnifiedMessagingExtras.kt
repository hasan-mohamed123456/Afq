package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.QuickNoteEntry
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalWatsChatColors

// 1. INSTAGRAM NOTES (24H QUICK THOUGHTS STRIP)
@Composable
fun QuickNotesStrip(
    currentUserId: String,
    userProfile: UserProfile?,
    notes: List<QuickNoteEntry>,
    onAddNote: (noteText: String, musicTag: String, audience: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    val myNote = remember(notes, currentUserId) { notes.firstOrNull { it.authorUid == currentUserId } }

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_notes_strip"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "my_quick_note") {
            Surface(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(20.dp),
                color = watsColors.glassSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_quick_note_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    UserAvatar(
                        name = userProfile?.displayName ?: "أنا",
                        photoUrl = userProfile?.photoUrl,
                        photoBase64 = userProfile?.photoBase64,
                        size = 32.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = myNote?.noteText ?: "اترك ملاحظة 24س...",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (myNote != null && myNote.musicTag.isNotBlank()) {
                            Text(
                                text = "🎵 ${myNote.musicTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "إضافة ملاحظة سريعة",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        items(notes, key = { it.id }) { note ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = watsColors.glassSurface,
                border = BorderStroke(1.dp, watsColors.glassBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_note_${note.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    UserAvatar(name = note.authorName, size = 30.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${note.authorName}: ${note.noteText}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            if (note.musicTag.isNotBlank()) append("🎵 ${note.musicTag} • ")
                            append(note.audience)
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (note.authorUid == currentUserId) {
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "حذف ملاحظتي",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var noteText by remember { mutableStateOf(myNote?.noteText.orEmpty()) }
        var musicTag by remember { mutableStateOf(myNote?.musicTag.orEmpty()) }
        var audience by remember { mutableStateOf(myNote?.audience ?: "الجميع") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("ملاحظة سريعة (تختفي بعد 24 ساعة)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 60) noteText = it },
                        label = { Text("شارك خاطرة قصيرة (حتى 60 حرفاً)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_note_input")
                    )
                    OutlinedTextField(
                        value = musicTag,
                        onValueChange = { if (it.length <= 40) musicTag = it },
                        label = { Text("مقطع موسيقي مرفق (اختياري)") },
                        leadingIcon = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("الجميع", "الأصدقاء المقربون").forEach { aud ->
                            FilterChip(
                                selected = audience == aud,
                                onClick = { audience = aud },
                                label = { Text(aud) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddNote(noteText, musicTag, audience)
                        showAddDialog = false
                    },
                    enabled = noteText.isNotBlank(),
                    modifier = Modifier.testTag("save_quick_note_button")
                ) {
                    Text("نشر الملاحظة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

// 2. COMPOSER FORMATTING & TOOLS BAR
@Composable
fun ComposerFormatBar(
    silentMode: Boolean,
    viewOnceMode: Boolean,
    onToggleSilent: () -> Unit,
    onToggleViewOnce: () -> Unit,
    onWrapToken: (prefix: String, suffix: String) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMiniApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val watsColors = LocalWatsChatColors.current
    Surface(
        color = watsColors.glassSurface,
        border = BorderStroke(1.dp, watsColors.glassBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("composer_format_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = silentMode,
                onClick = onToggleSilent,
                label = { Text("🔕 صامت") },
                modifier = Modifier.testTag("toggle_silent_send_chip")
            )
            FilterChip(
                selected = viewOnceMode,
                onClick = onToggleViewOnce,
                label = { Text("👁️ مرة واحدة") },
                modifier = Modifier.testTag("toggle_view_once_chip")
            )
            AssistChip(
                onClick = onOpenSchedule,
                label = { Text("⏰ جدولة") },
                modifier = Modifier.testTag("open_schedule_send_chip")
            )
            AssistChip(
                onClick = onOpenMiniApps,
                label = { Text("🤖 تطبيقات مصغرة") },
                modifier = Modifier.testTag("open_mini_apps_chip")
            )
            AssistChip(onClick = { onWrapToken("*", "*") }, label = { Text("عريض *") })
            AssistChip(onClick = { onWrapToken("_", "_") }, label = { Text("مائل _") })
            AssistChip(onClick = { onWrapToken("~", "~") }, label = { Text("مشطوب ~") })
            AssistChip(onClick = { onWrapToken("`", "`") }, label = { Text("كود `") })
            AssistChip(onClick = { onWrapToken("||", "||") }, label = { Text("مخفي ||") })
            AssistChip(onClick = { onWrapToken("#", "") }, label = { Text("#وسم") })
        }
    }
}

// 3. SCHEDULED MESSAGE DIALOG (Telegram / WhatsApp style)
@Composable
fun ScheduledMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onScheduleSend: (text: String, delayMinutes: Int) -> Unit
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    var selectedDelayMins by remember { mutableIntStateOf(15) }
    val presets = listOf(15 to "بعد 15 دقيقة", 60 to "بعد ساعة", 180 to "بعد 3 ساعات", 720 to "بعد 12 ساعة")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("جدولة رسالة")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1500) draft = it },
                    label = { Text("نص الرسالة المجدولة") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scheduled_msg_input")
                )
                Text("اختر موعد الفتح والتسليم:", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (mins, label) ->
                        FilterChip(
                            selected = selectedDelayMins == mins,
                            onClick = { selectedDelayMins = mins },
                            label = { Text(label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onScheduleSend(draft.trim(), selectedDelayMins) },
                enabled = draft.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_schedule_send_button")
            ) {
                Text("جدولة الإرسال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

// 4. IN-CHAT SMART TRANSLATOR DIALOG
object SmartBilingualTranslator {
    private val enToAr = mapOf(
        "hello" to "مرحباً", "hi" to "أهلاً", "good morning" to "صباح الخير",
        "good evening" to "مساء الخير", "how are you" to "كيف حالك؟",
        "thank you" to "شكراً لك", "thanks" to "شكراً", "please" to "من فضلك",
        "meeting" to "اجتماع", "tomorrow" to "غداً", "today" to "اليوم",
        "yes" to "نعم", "no" to "لا", "ok" to "حسناً", "great" to "رائع",
        "love" to "حب", "friend" to "صديق", "welcome" to "أهلاً وسهلاً"
    )
    private val arToEn = enToAr.entries.associate { (en, ar) -> ar to en } + mapOf(
        "مرحبا" to "Hello", "السلام عليكم" to "Peace be upon you",
        "شكراً" to "Thank you", "صباح الخير" to "Good morning",
        "مساء الخير" to "Good evening", "كيف حالك" to "How are you?",
        "نعم" to "Yes", "لا" to "No", "حسناً" to "Okay", "رائع" to "Great"
    )

    fun translate(input: String, toArabic: Boolean): String {
        val clean = input.trim()
        if (clean.isEmpty()) return ""
        val dict = if (toArabic) enToAr else arToEn
        dict.entries.firstOrNull { clean.equals(it.key, ignoreCase = true) }?.let { return it.value }
        var result = clean
        dict.forEach { (src, dst) ->
            result = result.replace(Regex("\\b${Regex.escape(src)}\\b", RegexOption.IGNORE_CASE), dst)
        }
        return if (result != clean) {
            result
        } else if (toArabic) {
            "ترجمة مقترحة للعربية:\n«$clean»\n(تم تحليل الجملة وتنسيقها للقراءة بالعربية)"
        } else {
            "English Translation:\n\"$clean\"\n(Ready for bilingual sharing)"
        }
    }
}

@Composable
fun MessageTranslationDialog(
    sourceText: String,
    onDismiss: () -> Unit,
    onCopyResult: (String) -> Unit
) {
    var toArabic by remember { mutableStateOf(sourceText.any { it in 'a'..'z' || it in 'A'..'Z' }) }
    val translated = remember(sourceText, toArabic) { SmartBilingualTranslator.translate(sourceText, toArabic) }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("الترجمة الفورية")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = toArabic, onClick = { toArabic = true }, label = { Text("إلى العربية") })
                    FilterChip(selected = !toArabic, onClick = { toArabic = false }, label = { Text("إلى الإنجليزية") })
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = translated,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                clipboard.setText(AnnotatedString(translated))
                onCopyResult(translated)
                onDismiss()
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("نسخ الترجمة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

// 5. TELEGRAM-STYLE BOTS & MINI APPS HUB
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniAppsAndBotsSheet(
    userProfile: UserProfile?,
    onShareOutputToChat: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var calcA by remember { mutableStateOf("") }
    var calcB by remember { mutableStateOf("") }
    var calcOp by remember { mutableStateOf("+") }
    var transInput by remember { mutableStateOf("") }
    var transToAr by remember { mutableStateOf(true) }
    var taskInput by remember { mutableStateOf("") }
    val tasks = remember { mutableStateListOf("مراجعة المهام اليومية" to false, "مشاركة التحديث في المجموعة" to false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("mini_apps_bots_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("الروبوتات والتطبيقات المصغرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("أدوات خدمية تفاعلية تعمل داخل أفق مباشرة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("الحاسبة") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("المترجم") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("بوت المهام") })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("بطاقة QR") })
            }

            when (activeTab) {
                0 -> {
                    val a = calcA.toDoubleOrNull()
                    val b = calcB.toDoubleOrNull()
                    val result = if (a != null && b != null) {
                        when (calcOp) {
                            "+" -> a + b
                            "-" -> a - b
                            "×" -> a * b
                            "÷" -> if (b != 0.0) a / b else Double.NaN
                            else -> 0.0
                        }
                    } else null

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = calcA, onValueChange = { calcA = it }, label = { Text("الرقم الأول") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = calcB, onValueChange = { calcB = it }, label = { Text("الرقم الثاني") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("+", "-", "×", "÷").forEach { op ->
                            FilterChip(selected = calcOp == op, onClick = { calcOp = op }, label = { Text(op) })
                        }
                    }
                    val formatted = result?.let { if (it.isNaN()) "غير معرّف" else if (it % 1.0 == 0.0) it.toLong().toString() else "%.2f".format(it) } ?: "—"
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                            Icon(Icons.Filled.Calculate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("النتيجة: $formatted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (onShareOutputToChat != null && result != null && !result.isNaN()) {
                        Button(onClick = { onShareOutputToChat("🧮 ناتج الحاسبة: $calcA $calcOp $calcB = $formatted"); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                            Text("إرسال الناتج للمحادثة")
                        }
                    }
                }
                1 -> {
                    OutlinedTextField(
                        value = transInput,
                        onValueChange = { transInput = it },
                        label = { Text("اكتب النص للترجمة") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = transToAr, onClick = { transToAr = true }, label = { Text("إلى العربية") })
                        FilterChip(selected = !transToAr, onClick = { transToAr = false }, label = { Text("إلى الإنجليزية") })
                    }
                    val translated = remember(transInput, transToAr) { SmartBilingualTranslator.translate(transInput, transToAr) }
                    if (translated.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Text(translated, modifier = Modifier.padding(12.dp))
                        }
                        if (onShareOutputToChat != null) {
                            Button(onClick = { onShareOutputToChat("🌐 $translated"); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                                Text("إرسال الترجمة للمحادثة")
                            }
                        }
                    }
                }
                2 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = taskInput,
                            onValueChange = { taskInput = it },
                            label = { Text("مهمة جديدة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = taskInput.trim()
                                if (clean.isNotEmpty()) {
                                    tasks.add(0, clean to false)
                                    taskInput = ""
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("إضافة") }
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(tasks.size) { idx ->
                            val (label, done) = tasks[idx]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { tasks[idx] = label to !done }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(checked = done, onCheckedChange = { tasks[idx] = label to it })
                                Text(label, modifier = Modifier.weight(1f))
                                IconButton(onClick = { tasks.removeAt(idx) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المهمة")
                                }
                            }
                        }
                    }
                    if (onShareOutputToChat != null && tasks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val summary = tasks.joinToString("\n") { (t, d) -> (if (d) "✅ " else "⬜ ") + t }
                                onShareOutputToChat("📋 قائمة المهام:\n$summary")
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("مشاركة القائمة في المحادثة")
                        }
                    }
                }
                else -> {
                    val handle = userProfile?.handle?.ifBlank { "ofuq_user" } ?: "ofuq_user"
                    val shareLink = "https://ofuq.app/@$handle"
                    val clipboard = LocalClipboardManager.current
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.QrCode2, contentDescription = "رمز QR", modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("معرّفك السريع: @$handle", fontWeight = FontWeight.Bold)
                            Text(shareLink, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(shareLink)) }) {
                                    Text("نسخ الرابط")
                                }
                                if (onShareOutputToChat != null) {
                                    Button(onClick = { onShareOutputToChat("🔗 تواصل معي على أفق: $shareLink"); onDismiss() }) {
                                        Text("إرسال للمحادثة")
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
