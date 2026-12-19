package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.SmartDndMode
import com.example.ui.theme.LocalWatsChatColors
import com.example.ui.theme.UrgentCoral
import com.example.ui.theme.VaultViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFeaturePickerSheet(
    onDismiss: () -> Unit,
    onPickMoodDelayed: () -> Unit,
    onPickMultiEnding: () -> Unit,
    onPickSequence: () -> Unit,
    onPickKeyLocked: () -> Unit,
    onPickVaultMessage: () -> Unit,
    onPickUrgentMessage: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "المحادثات الذكية",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            SmartPickRow(
                icon = Icons.Filled.Favorite,
                tint = MaterialTheme.colorScheme.tertiary,
                title = "رسالة مؤجلة شعورياً",
                subtitle = "تُفتح عند تحقق الحالة أو الوقت المحدد",
                tag = "smart_pick_mood_delayed",
                onClick = { onDismiss(); onPickMoodDelayed() }
            )
            SmartPickRow(
                icon = Icons.AutoMirrored.Filled.AltRoute,
                tint = MaterialTheme.colorScheme.primary,
                title = "رسالة متعددة النهايات",
                subtitle = "يختار الطرف الآخر مساراً ليرى نهايته",
                tag = "smart_pick_multi_ending",
                onClick = { onDismiss(); onPickMultiEnding() }
            )
            SmartPickRow(
                icon = Icons.Filled.ViewCarousel,
                tint = MaterialTheme.colorScheme.secondary,
                title = "رسالة متسلسلة",
                subtitle = "عرض القصة أو الخطوات واحدة تلو الأخرى",
                tag = "smart_pick_sequence",
                onClick = { onDismiss(); onPickSequence() }
            )
            SmartPickRow(
                icon = Icons.Filled.Key,
                tint = VaultViolet,
                title = "رسالة ذات مفتاح سري",
                subtitle = "مقفلة بكلمة سر وتلميح ولا تُفتح إلا بالمفتاح",
                tag = "smart_pick_key_locked",
                onClick = { onDismiss(); onPickKeyLocked() }
            )
            SmartPickRow(
                icon = Icons.Filled.EnhancedEncryption,
                tint = VaultViolet,
                title = "إرسال لصندوق الرسائل المخفية",
                subtitle = "تختفي فوراً داخل الصندوق السري للمحادثة",
                tag = "smart_pick_vault_text",
                onClick = { onDismiss(); onPickVaultMessage() }
            )
            SmartPickRow(
                icon = Icons.Filled.Bolt,
                tint = UrgentCoral,
                title = "رسالة عاجلة (تتجاوز عدم المقاطعة)",
                subtitle = "تمييز عاجل يتخطى وضع التركيز الذكي",
                tag = "smart_pick_urgent_text",
                onClick = { onDismiss(); onPickUrgentMessage() }
            )
        }
    }
}

@Composable
private fun SmartPickRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.18f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun MoodDelayedComposerDialog(
    onDismiss: () -> Unit,
    onSend: (text: String, moodCondition: String, delayMinutes: Int, hideInVault: Boolean) -> Unit
) {
    val moodPresets = listOf("عندما تحتاج ابتسامة", "عندما تشعر بالحنين", "عندما تنجح في مهمتك", "قبل النوم")
    var mood by remember { mutableStateOf(moodPresets.first()) }
    var text by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(0) }
    var hideInVault by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رسالة مؤجلة شعورياً") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    moodPresets.forEach { preset ->
                        FilterChip(
                            selected = mood == preset,
                            onClick = { mood = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = mood,
                    onValueChange = { if (it.length <= 120) mood = it },
                    label = { Text("الشرط الشعوري لفتح الرسالة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mood_condition_input")
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 2000) text = it },
                    label = { Text("محتوى الرسالة") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("mood_message_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "فوري بالشرط", 5 to "5 د", 30 to "30 د", 60 to "ساعة").forEach { (mins, label) ->
                        FilterChip(
                            selected = delayMinutes == mins,
                            onClick = { delayMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { hideInVault = !hideInVault }
                ) {
                    Checkbox(checked = hideInVault, onCheckedChange = { hideInVault = it })
                    Text("إخفاء داخل صندوق الرسائل المخفية")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(text.trim(), mood.trim(), delayMinutes, hideInVault) },
                enabled = text.isNotBlank() && mood.isNotBlank(),
                modifier = Modifier.testTag("mood_send_button")
            ) { Text("إرسال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun MultiEndingComposerDialog(
    onDismiss: () -> Unit,
    onSend: (intro: String, options: List<String>, outcomes: List<String>) -> Unit
) {
    var intro by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("أوافق فوراً") }
    var out1 by remember { mutableStateOf("رائع! سنبدأ التجهيز اليوم 🎉") }
    var opt2 by remember { mutableStateOf("أحتاج وقتاً للتفكير") }
    var out2 by remember { mutableStateOf("بكل سرور، خذ وقتك وأخبرني لاحقاً 🌿") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رسالة متعددة النهايات") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = intro,
                    onValueChange = { if (it.length <= 1000) intro = it },
                    label = { Text("بداية الرسالة / الموقف") },
                    modifier = Modifier.fillMaxWidth().testTag("multi_ending_intro_input")
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { opt1 = it.take(80) },
                    label = { Text("الخيار الأول") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = out1,
                    onValueChange = { out1 = it.take(400) },
                    label = { Text("نهاية الخيار الأول") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { opt2 = it.take(80) },
                    label = { Text("الخيار الثاني") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = out2,
                    onValueChange = { out2 = it.take(400) },
                    label = { Text("نهاية الخيار الثاني") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val valid = intro.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank()
            Button(
                onClick = { onSend(intro.trim(), listOf(opt1.trim(), opt2.trim()), listOf(out1.trim(), out2.trim())) },
                enabled = valid,
                modifier = Modifier.testTag("multi_ending_send_button")
            ) { Text("إرسال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun SequenceComposerDialog(
    onDismiss: () -> Unit,
    onSend: (title: String, steps: List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    val steps = remember { mutableStateListOf("", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رسالة متسلسلة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("عنوان السلسلة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sequence_title_input")
                )
                steps.forEachIndexed { idx, step ->
                    OutlinedTextField(
                        value = step,
                        onValueChange = { steps[idx] = it.take(500) },
                        label = { Text("الخطوة ${idx + 1}") },
                        modifier = Modifier.fillMaxWidth().testTag("sequence_step_input_$idx")
                    )
                }
                if (steps.size < 6) {
                    TextButton(onClick = { steps.add("") }) { Text("+ إضافة خطوة جديدة") }
                }
            }
        },
        confirmButton = {
            val cleanSteps = steps.map { it.trim() }.filter { it.isNotEmpty() }
            Button(
                onClick = { onSend(title.trim(), cleanSteps) },
                enabled = cleanSteps.size >= 2,
                modifier = Modifier.testTag("sequence_send_button")
            ) { Text("إرسال (${cleanSteps.size} خطوات)") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun KeyLockedComposerDialog(
    onDismiss: () -> Unit,
    onSend: (text: String, hint: String, secretKey: String, isUrgent: Boolean, hideInVault: Boolean) -> Unit
) {
    var secretText by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }
    var isUrgent by remember { mutableStateOf(false) }
    var hideInVault by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رسالة مقفلة بمفتاح") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = secretText,
                    onValueChange = { secretText = it.take(2000) },
                    label = { Text("الرسالة السرية") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("key_message_input")
                )
                OutlinedTextField(
                    value = secretKey,
                    onValueChange = { secretKey = it.take(64) },
                    label = { Text("المفتاح / كلمة السر") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("key_secret_input")
                )
                OutlinedTextField(
                    value = hint,
                    onValueChange = { hint = it.take(160) },
                    label = { Text("تلميح للمستلم (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("key_hint_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { isUrgent = !isUrgent }
                ) {
                    Checkbox(checked = isUrgent, onCheckedChange = { isUrgent = it })
                    Text("مفتاح عاجل (يتخطى وضع عدم المقاطعة)")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { hideInVault = !hideInVault }
                ) {
                    Checkbox(checked = hideInVault, onCheckedChange = { hideInVault = it })
                    Text("حفظ في صندوق المخفية")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(secretText.trim(), hint.trim(), secretKey.trim(), isUrgent, hideInVault) },
                enabled = secretText.isNotBlank() && secretKey.isNotBlank(),
                modifier = Modifier.testTag("key_send_button")
            ) { Text("قفل وإرسال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun SpecialFlaggedComposerDialog(
    isVaultMode: Boolean,
    onDismiss: () -> Unit,
    onSend: (text: String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isVaultMode) "إرسال لصندوق المخفية 🔐" else "رسالة عاجلة ⚡") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(2000) },
                label = { Text("اكتب رسالتك...") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("special_flagged_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSend(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("special_flagged_send_button")
            ) { Text("إرسال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubChatBottomSheet(
    parentMessage: ChatMessage,
    subMessages: List<ChatMessage>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSendSubMessage: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("التعليقات على الرسالة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(parentMessage.senderName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(parentMessage.text.ifBlank { "محتوى تفاعلي" }, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (subMessages.isEmpty()) {
                    item {
                        Text(
                            text = "أضف أول تعليق على هذه الرسالة ليراه الجميع في هذا النقاش.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    items(subMessages, key = { it.id }) { sub ->
                        val mine = sub.senderId == currentUserId
                        Surface(
                            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(sub.senderName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(sub.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("اكتب تعليقاً...") },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("subchat_composer_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendSubMessage(draft.trim())
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp).testTag("subchat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال في الفرعية", tint = Color.White)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenVaultBottomSheet(
    vaultMessages: List<ChatMessage>,
    configuredPasscode: String?,
    onSetPasscode: (String?) -> Unit,
    onRestoreMessage: (ChatMessage) -> Unit,
    onDismiss: () -> Unit
) {
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EnhancedEncryption, contentDescription = null, tint = VaultViolet)
                Spacer(modifier = Modifier.width(8.dp))
                Text("صندوق الرسائل المخفية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (configuredPasscode.isNullOrBlank()) {
                Text("أنشئ رمزاً مكوّناً من 4 أرقام لحماية صندوق الرسائل المخفية:", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { ch -> pinInput = ch.filter { it.isDigit() }.take(4) },
                    label = { Text("رمز الصندوق (4 أرقام)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_set_pin_input")
                )
                Button(
                    onClick = {
                        onSetPasscode(pinInput)
                        unlocked = true
                        pinInput = ""
                    },
                    enabled = pinInput.length == 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("vault_save_pin_button")
                ) { Text("حفظ وفتح الصندوق") }
            } else if (!unlocked) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { ch ->
                        pinInput = ch.filter { it.isDigit() }.take(4)
                        pinError = null
                    },
                    label = { Text("أدخل رمز الصندوق لفتحه") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_unlock_pin_input")
                )
                if (pinError != null) {
                    Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = {
                        if (pinInput == configuredPasscode) {
                            unlocked = true
                            pinInput = ""
                        } else {
                            pinError = "الرمز غير صحيح"
                        }
                    },
                    enabled = pinInput.length == 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("vault_unlock_button")
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("فتح الصندوق")
                }
            } else {
                if (vaultMessages.isEmpty()) {
                    Text("لا توجد رسائل مخفية في هذه المحادثة. يمكنك إخفاء أي رسالة بالضغط المطوّل عليها.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vaultMessages, key = { it.id }) { m ->
                            Surface(
                                color = VaultViolet.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.senderName, style = MaterialTheme.typography.labelMedium, color = VaultViolet, fontWeight = FontWeight.Bold)
                                        Text(m.text.ifBlank { "محتوى مشفر (${m.messageType})" }, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    TextButton(
                                        onClick = { onRestoreMessage(m) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("vault_restore_button_${m.id}")
                                    ) { Text("إرجاع") }
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { onSetPasscode(null); unlocked = false }) {
                    Text("إعادة تعيين رمز الصندوق")
                }
            }
        }
    }
}

@Composable
fun SmartDndDialog(
    currentMode: SmartDndMode,
    currentAutoReply: String,
    onDismiss: () -> Unit,
    onSave: (SmartDndMode, String) -> Unit
) {
    var mode by remember(currentMode) { mutableStateOf(currentMode) }
    var autoReply by remember(currentAutoReply) { mutableStateOf(currentAutoReply) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("وضع عدم المقاطعة الذكي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmartDndMode.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { mode = option }
                            .testTag("smart_dnd_option_${option.name.lowercase()}")
                    ) {
                        RadioButton(selected = mode == option, onClick = { mode = option })
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(option.labelAr, fontWeight = FontWeight.SemiBold)
                            Text(option.shortHintAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedTextField(
                    value = autoReply,
                    onValueChange = { if (it.length <= 200) autoReply = it },
                    label = { Text("حالة الرد الذكي التلقائي") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("smart_dnd_autoreply_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(mode, autoReply.trim()) },
                modifier = Modifier.testTag("smart_dnd_save_button")
            ) { Text("تفعيل وحفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractiveTimelineArchiveSheet(
    messages: List<ChatMessage>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onJumpToMessage: (ChatMessage) -> Unit
) {
    var filterTab by remember { mutableIntStateOf(0) } // 0: All, 1: Smart, 2: Media, 3: Starred
    val watsColors = LocalWatsChatColors.current

    val filtered = remember(messages, filterTab, currentUserId) {
        val visible = messages.filter { !it.deleted && it.parentThreadId == null && currentUserId !in it.vaultHiddenBy }
        when (filterTab) {
            1 -> visible.filter { it.messageType in setOf("mood_delayed", "multi_ending", "sequence", "key_locked") || it.isUrgentKey }
            2 -> visible.filter { it.imageBase64 != null || it.audioBase64 != null || it.fileName != null }
            3 -> visible.filter { currentUserId in it.starredBy }
            else -> visible
        }.reversed()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("الأرشيف الزمني التفاعلي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("الكل", "الذكية", "الوسائط", "المميزة").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = filterTab == idx,
                        onClick = { filterTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("timeline_filter_$idx")
                    )
                }
            }

            HorizontalDivider(color = watsColors.divider)

            LazyColumn(modifier = Modifier.heightIn(min = 140.dp, max = 300.dp)) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد محطات زمنية ضمن هذا التصنيف.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = item.text.ifBlank { item.pollQuestion ?: item.fileName ?: "محتوى تفاعلي (${item.messageType})" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text("${formatMessageDayLabel(item.createdAt)} • ${formatMessageTime(item.createdAt)} • ${item.senderName}")
                            },
                            modifier = Modifier
                                .clickable {
                                    onDismiss()
                                    onJumpToMessage(item)
                                }
                                .testTag("timeline_entry_${item.id}")
                        )
                    }
                }
            }
        }
    }
}
