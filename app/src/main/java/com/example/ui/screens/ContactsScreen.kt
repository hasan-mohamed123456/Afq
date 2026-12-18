package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Contact
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalWatsChatColors

private enum class ContactFilter(val labelAr: String) {
    ALL("الكل"),
    ACTIVE_STATUS("متاح / لديه حالة"),
    BLOCKED("المحظورة")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    contactsState: UiState<List<Contact>>,
    statusesState: UiState<List<StatusUpdate>>,
    isBusy: Boolean,
    showAddDialogExternal: Boolean,
    onDismissAddDialogExternal: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onAddContactByHandle: (String, () -> Unit) -> Unit,
    onStartChat: (UserProfile, Contact) -> Unit,
    onOpenSelfChat: (UserProfile) -> Unit,
    onStartCall: (receiverUid: String, receiverName: String, callType: String) -> Unit,
    onToggleBlock: (Contact) -> Unit,
    onDeleteContact: (Contact) -> Unit,
    onRetryInit: () -> Unit
) {
    val watsColors = LocalWatsChatColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ContactFilter.ALL) }
    var contactPendingDelete by remember { mutableStateOf<Contact?>(null) }

    val allContacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val latestStatusByUser = remember(statusesState) {
        (statusesState as? UiState.Success)?.data
            ?.groupBy { it.userId }
            ?.mapValues { (_, list) -> list.firstOrNull() }
            .orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = stringResource(R.string.contacts_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (contactsState is UiState.Success) {
                        Text(
                            text = "${allContacts.size} جهة اتصال",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = watsColors.topBarContainer
            ),
            actions = {
                IconButton(
                    onClick = onOpenAddDialog,
                    modifier = Modifier.testTag("contacts_topbar_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = stringResource(R.string.add_by_handle),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        // Instant Search Field
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.search_contacts_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.testTag("contacts_clear_search_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("contacts_search_input")
        )

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ContactFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(
                            text = filter.labelAr,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("contacts_filter_${filter.name.lowercase()}")
                )
            }
        }

        HorizontalDivider(color = watsColors.divider, thickness = 0.7.dp)

        if (userProfile == null && contactsState is UiState.Success) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "تعذر تحميل ملفك الشخصي بعد",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryInit, enabled = !isBusy) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        }

        when (contactsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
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
                        text = contactsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val filteredContacts = remember(allContacts, searchQuery, selectedFilter, latestStatusByUser) {
                    val q = searchQuery.trim().lowercase()
                    allContacts.filter { contact ->
                        val activeStatus = latestStatusByUser[contact.contactUid]
                        val matchesFilter = when (selectedFilter) {
                            ContactFilter.ALL -> true
                            ContactFilter.ACTIVE_STATUS -> !contact.blocked &&
                                (activeStatus != null || contact.about.isNotBlank())
                            ContactFilter.BLOCKED -> contact.blocked
                        }
                        val matchesQuery = q.isEmpty() ||
                            contact.displayName.lowercase().contains(q) ||
                            contact.handle.lowercase().contains(q) ||
                            contact.about.lowercase().contains(q) ||
                            (activeStatus?.text?.lowercase()?.contains(q) == true)
                        matchesFilter && matchesQuery
                    }
                }

                if (filteredContacts.isEmpty()) {
                    EmptyContactsView(
                        isFiltering = searchQuery.isNotBlank() || selectedFilter != ContactFilter.ALL,
                        onAddContact = onOpenAddDialog
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp)
                    ) {
                        if (userProfile != null && searchQuery.isBlank() && selectedFilter == ContactFilter.ALL) {
                            item(key = "self_contact_card") {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .clickable { onOpenSelfChat(userProfile) }
                                        .testTag("contacts_self_chat_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            name = userProfile.displayName,
                                            isSelf = true,
                                            size = 48.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${userProfile.displayName} (أنت)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = userProfile.about.ifBlank { "مساحتك الخاصة لحفظ الملاحظات" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = "فتح ملاحظاتي",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredContacts, key = { it.id }) { contact ->
                            val latestStatus = latestStatusByUser[contact.contactUid]
                            val hasUnseenStatus = latestStatus != null && currentUserId !in latestStatus.seenBy

                            ContactManagementRow(
                                contact = contact,
                                latestStatusText = latestStatus?.text,
                                hasUnseenStatus = hasUnseenStatus,
                                canStartChat = userProfile != null && !contact.blocked,
                                onStartChat = {
                                    if (userProfile != null && !contact.blocked) {
                                        onStartChat(userProfile, contact)
                                    }
                                },
                                onVoiceCall = {
                                    onStartCall(contact.contactUid, contact.displayName, "voice")
                                },
                                onVideoCall = {
                                    onStartCall(contact.contactUid, contact.displayName, "video")
                                },
                                onToggleBlock = { onToggleBlock(contact) },
                                onRequestDelete = { contactPendingDelete = contact }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialogExternal) {
        AddContactDialog(
            ownHandle = userProfile?.handle,
            isBusy = isBusy,
            onDismiss = onDismissAddDialogExternal,
            onSubmit = { handle ->
                onAddContactByHandle(handle) {
                    onDismissAddDialogExternal()
                }
            }
        )
    }

    contactPendingDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = { contactPendingDelete = null },
            title = { Text("حذف جهة الاتصال") },
            text = { Text("هل تريد إزالة ${contact.displayName} (@${contact.handle}) من قائمة جهات الاتصال؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteContact(contact)
                        contactPendingDelete = null
                    }
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { contactPendingDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun ContactManagementRow(
    contact: Contact,
    latestStatusText: String?,
    hasUnseenStatus: Boolean,
    canStartChat: Boolean,
    onStartChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleBlock: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .alpha(if (contact.blocked) 0.68f else 1f)
            .clickable(enabled = canStartChat, onClick = onStartChat)
            .testTag("contact_card_${contact.contactUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = contact.displayName,
                photoUrl = contact.photoUrl,
                photoBase64 = contact.photoBase64,
                hasUnseenStatus = hasUnseenStatus && !contact.blocked,
                size = 52.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (contact.blocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "محظور",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "@${contact.handle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = contact.about.ifBlank { "مرحباً! أستخدم واتس شات" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!latestStatusText.isNullOrBlank() && !contact.blocked) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "حالة حالية: $latestStatusText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // One-tap start chat button
            IconButton(
                onClick = onStartChat,
                enabled = canStartChat,
                modifier = Modifier.testTag("start_chat_button_${contact.contactUid}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "بدء محادثة جديدة",
                    tint = if (canStartChat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("contact_menu_button_${contact.contactUid}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "خيارات جهة الاتصال"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("بدء محادثة") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                        enabled = canStartChat,
                        onClick = {
                            menuExpanded = false
                            onStartChat()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("مكالمة صوتية") },
                        leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                        enabled = !contact.blocked,
                        onClick = {
                            menuExpanded = false
                            onVoiceCall()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("مكالمة فيديو") },
                        leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                        enabled = !contact.blocked,
                        onClick = {
                            menuExpanded = false
                            onVideoCall()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (contact.blocked) "إلغاء الحظر" else "حظر جهة الاتصال") },
                        leadingIcon = {
                            Icon(
                                if (contact.blocked) Icons.Filled.CheckCircle else Icons.Filled.Block,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleBlock()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("حذف جهة الاتصال", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyContactsView(
    isFiltering: Boolean,
    onAddContact: () -> Unit
) {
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
                imageVector = Icons.Filled.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isFiltering) "لا توجد نتائج مطابقة" else "لا توجد جهات اتصال بعد",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isFiltering) {
                "جرّب البحث باسم آخر أو تغيير الفلتر."
            } else {
                "أضف أصدقاءك عبر معرّفهم الخاص لعرض حالاتهم وبدء محادثة بنقرة واحدة."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!isFiltering) {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onAddContact,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_contacts_add_button")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_by_handle))
            }
        }
    }
}

@Composable
private fun AddContactDialog(
    ownHandle: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var handleInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_by_handle)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "أدخل معرّف صديقك (مثال: ahmed_99) لإضافته إلى قائمة جهات الاتصال.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = handleInput,
                    onValueChange = { handleInput = it },
                    label = { Text("المعرّف") },
                    placeholder = { Text(stringResource(R.string.handle_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_dialog_handle_input")
                )
                if (!ownHandle.isNullOrBlank()) {
                    Text(
                        text = "معرّفك الخاص للمشاركة: @$ownHandle",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(handleInput) },
                enabled = !isBusy && handleInput.isNotBlank(),
                modifier = Modifier.testTag("contacts_dialog_add_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("إضافة")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
