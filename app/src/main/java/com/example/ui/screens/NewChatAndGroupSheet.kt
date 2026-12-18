package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Contact
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimerLabel
import com.example.ui.theme.LocalWatsChatColors

enum class NewChatMode {
    MAIN,
    GROUP,
    CHANNEL,
    SECRET
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatSheet(
    userProfile: UserProfile?,
    contactsState: UiState<List<Contact>>,
    isBusy: Boolean,
    initialMode: NewChatMode = NewChatMode.MAIN,
    onDismiss: () -> Unit,
    onOpenSelfChat: (UserProfile) -> Unit,
    onOpenDirectChat: (UserProfile, Contact) -> Unit,
    onAddContactByHandle: (String) -> Unit,
    onCreateGroup: (UserProfile, String, List<Contact>, String) -> Unit,
    onCreateChannel: (UserProfile, String, String, List<Contact>) -> Unit,
    onCreateSecretChat: (UserProfile, Contact, Long) -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var mode by remember { mutableStateOf(initialMode) }
    var handleInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var secretTimerSec by remember { mutableLongStateOf(60L) }
    val selectedMembers = remember { mutableStateListOf<Contact>() }
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = when (mode) {
                    NewChatMode.MAIN -> stringResource(R.string.new_chat)
                    NewChatMode.GROUP -> stringResource(R.string.new_group)
                    NewChatMode.CHANNEL -> "إنشاء قناة بث جديدة"
                    NewChatMode.SECRET -> "محادثة سرية جديدة"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (mode) {
                NewChatMode.MAIN -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = handleInput,
                            onValueChange = { handleInput = it },
                            label = { Text(stringResource(R.string.add_by_handle)) },
                            placeholder = { Text(stringResource(R.string.handle_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_contact_handle_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (handleInput.isNotBlank()) {
                                    onAddContactByHandle(handleInput)
                                    handleInput = ""
                                }
                            },
                            enabled = !isBusy && handleInput.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("add_contact_submit_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.PersonAdd, contentDescription = "إضافة")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = watsColors.divider)

                    if (userProfile != null) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.message_yourself),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = { Text("مساحة سريعة لحفظ الملاحظات والملفات والملصقات") },
                            leadingContent = {
                                UserAvatar(name = userProfile.displayName, isSelf = true, size = 42.dp)
                            },
                            modifier = Modifier
                                .clickable { onOpenSelfChat(userProfile) }
                                .testTag("sheet_self_chat_item")
                        )
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.new_group),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = { Text("مجموعة تفاعلية مع استطلاعات وملفات ونقاشات فرعية") },
                            leadingContent = {
                                UserAvatar(name = "Group", isGroup = true, size = 42.dp)
                            },
                            modifier = Modifier
                                .clickable { mode = NewChatMode.GROUP }
                                .testTag("sheet_new_group_item")
                        )
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "قناة بث جديدة",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = { Text("انشر أخبارك ومنشوراتك للمشتركين") },
                            leadingContent = {
                                UserAvatar(name = "Channel", isChannel = true, size = 42.dp)
                            },
                            modifier = Modifier
                                .clickable { mode = NewChatMode.CHANNEL }
                                .testTag("sheet_new_channel_item")
                        )
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "محادثة سرية (اختفاء تلقائي)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = { Text("رسائل مؤقتة تختفي تلقائياً حسب اختيارك") },
                            leadingContent = {
                                UserAvatar(name = "Secret", isSecret = true, size = 42.dp)
                            },
                            modifier = Modifier
                                .clickable { mode = NewChatMode.SECRET }
                                .testTag("sheet_new_secret_item")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "جهات الاتصال (${contacts.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (contacts.isEmpty()) {
                        Text(
                            text = "لا توجد جهات اتصال مضافة بعد. أدخل معرّف صديقك أعلاه لإضافته.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(175.dp)) {
                            items(contacts, key = { it.id }) { contact ->
                                ListItem(
                                    headlineContent = { Text(contact.displayName) },
                                    supportingContent = { Text("@${contact.handle} • ${contact.about}") },
                                    leadingContent = {
                                        UserAvatar(
                                            name = contact.displayName,
                                            photoUrl = contact.photoUrl,
                                            photoBase64 = contact.photoBase64,
                                            size = 42.dp
                                        )
                                    },
                                    modifier = Modifier
                                        .clickable {
                                            if (userProfile != null) {
                                                onOpenDirectChat(userProfile, contact)
                                            }
                                        }
                                        .testTag("contact_item_${contact.contactUid}")
                                )
                            }
                        }
                    }
                }

                NewChatMode.GROUP, NewChatMode.CHANNEL -> {
                    val isChannel = mode == NewChatMode.CHANNEL
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text(if (isChannel) "اسم القناة" else "اسم المجموعة") },
                        placeholder = { Text(if (isChannel) "مثال: أخبار التقنية" else "مثال: مجموعة العائلة") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_title_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { if (it.length <= 300) descInput = it },
                        label = { Text(if (isChannel) "وصف القناة" else "وصف المجموعة (اختياري)") },
                        maxLines = 2,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isChannel) {
                            "اختر المشتركين (${selectedMembers.size}):"
                        } else {
                            "اختر الأعضاء (${selectedMembers.size} محدد):"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(contacts, key = { it.id }) { contact ->
                            val isSelected = selectedMembers.any { it.contactUid == contact.contactUid }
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
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.clickable {
                                    if (isSelected) {
                                        selectedMembers.removeAll { it.contactUid == contact.contactUid }
                                    } else {
                                        selectedMembers.add(contact)
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { mode = NewChatMode.MAIN },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("رجوع")
                        }
                        Button(
                            onClick = {
                                if (userProfile != null && titleInput.isNotBlank()) {
                                    if (isChannel) {
                                        onCreateChannel(userProfile, titleInput, descInput, selectedMembers.toList())
                                    } else {
                                        onCreateGroup(userProfile, titleInput, selectedMembers.toList(), descInput)
                                    }
                                }
                            },
                            enabled = !isBusy && titleInput.isNotBlank() && userProfile != null,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("create_group_confirm_button")
                        ) {
                            Icon(if (isChannel) Icons.Filled.Campaign else Icons.Filled.GroupAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isChannel) "إنشاء القناة" else "إنشاء")
                        }
                    }
                }

                NewChatMode.SECRET -> {
                    Text(
                        text = "مدة الاختفاء التلقائي للرسائل:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10L, 300L, 3600L, 86400L).forEach { sec ->
                            FilterChip(
                                selected = secretTimerSec == sec,
                                onClick = { secretTimerSec = sec },
                                label = { Text(formatTimerLabel(sec)) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "اختر جهة اتصال لبدء المحادثة السرية:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (contacts.isEmpty()) {
                        Text(
                            text = "أضف جهة اتصال أولاً لبدء محادثة سرية.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(210.dp)) {
                            items(contacts, key = { it.id }) { contact ->
                                ListItem(
                                    headlineContent = { Text("🔒 ${contact.displayName}") },
                                    supportingContent = { Text("@${contact.handle}") },
                                    leadingContent = {
                                        UserAvatar(
                                            name = contact.displayName,
                                            photoUrl = contact.photoUrl,
                                            photoBase64 = contact.photoBase64,
                                            isSecret = true,
                                            size = 42.dp
                                        )
                                    },
                                    trailingContent = {
                                        Icon(Icons.Filled.Lock, contentDescription = null)
                                    },
                                    modifier = Modifier.clickable {
                                        if (userProfile != null) {
                                            onCreateSecretChat(userProfile, contact, secretTimerSec)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { mode = NewChatMode.MAIN },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("رجوع")
                    }
                }
            }
        }
    }
}
