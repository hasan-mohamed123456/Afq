package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomSticker
import kotlinx.coroutines.launch

private val StickerPaletteColors = listOf(
    "#1D4ED8",
    "#0284C7",
    "#7C3AED",
    "#DB2777",
    "#EA580C",
    "#0B162C"
)

private val StickerEmojiChoices = listOf(
    "😂", "❤️", "🔥", "🥳", "😎", "👍", "🤲", "🎉", "✨", "💯", "👑", "🚀"
)

private val BuiltInArabicStickers = listOf(
    Triple("🥳", "أهلاً بك!", "#1D4ED8"),
    Triple("👏", "عاشت ايدك", "#0284C7"),
    Triple("😂", "ضحكتني!", "#EA580C"),
    Triple("❤️", "شكراً لك", "#DB2777"),
    Triple("👍", "تمام التمام", "#7C3AED"),
    Triple("🚀", "على الطريق", "#0B162C")
)

private val ExtendedEmojis = listOf(
    "😊", "😂", "🤣", "❤️", "😍", "🥳", "👍", "👏",
    "🙏", "🔥", "✨", "🎉", "🤝", "💯", "😎", "🤯",
    "🤔", "😭", "🫶", "🌟", "📌", "🎤", "📸", "🚀"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiAndStickerTray(
    customStickers: List<CustomSticker>,
    onEmojiClick: (String) -> Unit,
    onSendStickerBase64: (base64: String, label: String) -> Unit,
    onDeleteCustomSticker: (String) -> Unit,
    onOpenStickerMaker: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emoji_sticker_tray")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("الإيموجي") },
                    modifier = Modifier.testTag("tray_tab_emoji")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الملصقات (${customStickers.size + BuiltInArabicStickers.size})") },
                    modifier = Modifier.testTag("tray_tab_stickers")
                )
            }

            if (selectedTab == 0) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    maxItemsInEachRow = 8
                ) {
                    ExtendedEmojis.forEach { emoji ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onEmojiClick(emoji) }
                        ) {
                            Text(text = emoji, fontSize = 23.sp)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Create Sticker Card
                        Surface(
                            onClick = onOpenStickerMaker,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(width = 96.dp, height = 102.dp)
                                .testTag("open_sticker_maker_button")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "صانع الملصقات",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "اصنع ملصقاً",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        // User Custom Stickers
                        customStickers.forEach { stk ->
                            val bmp = remember(stk.base64) { decodeBase64ToBitmap(stk.base64) }
                            Box(
                                modifier = Modifier
                                    .size(width = 96.dp, height = 102.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable { onSendStickerBase64(stk.base64, stk.label) }
                                    .padding(6.dp)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = stk.label.ifBlank { "ملصق مخصص" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(84.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCustomSticker(stk.id) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "حذف الملصق",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Built-in Arabic Stickers
                        BuiltInArabicStickers.forEach { (emoji, label, hex) ->
                            Surface(
                                onClick = {
                                    scope.launch {
                                        val rendered = renderStickerToBase64(
                                            photoBitmap = null,
                                            shapeIndex = 1,
                                            bgColorHex = hex,
                                            emoji = emoji,
                                            caption = label
                                        )
                                        if (rendered != null) {
                                            onSendStickerBase64(rendered, label)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = parseStickerHex(hex),
                                modifier = Modifier.size(width = 96.dp, height = 102.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    Text(text = emoji, fontSize = 34.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerMakerSheet(
    onDismiss: () -> Unit,
    onStickerCreated: (base64: String, label: String, sendNow: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var shapeIndex by remember { mutableIntStateOf(0) }
    var selectedHex by remember { mutableStateOf(StickerPaletteColors.first()) }
    var selectedEmoji by remember { mutableStateOf("😂") }
    var caption by remember { mutableStateOf("هلا والله") }
    var previewBase64 by remember { mutableStateOf<String?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                photoBitmap = decodeUriToBitmap(context, uri, 360)
            }
        }
    }

    LaunchedEffect(photoBitmap, shapeIndex, selectedHex, selectedEmoji, caption) {
        previewBase64 = renderStickerToBase64(
            photoBitmap = photoBitmap,
            shapeIndex = shapeIndex,
            bgColorHex = selectedHex,
            emoji = selectedEmoji,
            caption = caption
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "صانع الملصقات المدمج",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Live Rendered Sticker Preview
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(164.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val bmp = remember(previewBase64) {
                        previewBase64?.let { decodeBase64ToBitmap(it) }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "معاينة الملصق",
                            modifier = Modifier.size(144.dp)
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            }

            // Pick Photo or Clear Photo
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("sticker_pick_photo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (photoBitmap == null) "قص من صورة" else "تغيير الصورة")
                }
                if (photoBitmap != null) {
                    IconButton(onClick = { photoBitmap = null }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "إزالة الصورة",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Shape selector
            val shapes = listOf("دائري", "مربع", "وسام نجمي", "شفاف")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shapes.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = shapeIndex == idx,
                        onClick = { shapeIndex = idx },
                        label = { Text(label) }
                    )
                }
            }

            // Background Palette
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StickerPaletteColors.forEach { hex ->
                    val selected = selectedHex == hex
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(parseStickerHex(hex))
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { selectedHex = hex }
                    )
                }
            }

            // Emoji Overlay Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedEmoji.isEmpty(),
                    onClick = { selectedEmoji = "" },
                    label = { Text("بدون") }
                )
                StickerEmojiChoices.forEach { em ->
                    Surface(
                        onClick = { selectedEmoji = em },
                        shape = CircleShape,
                        color = if (selectedEmoji == em) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = em, fontSize = 22.sp)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 28) caption = it },
                label = { Text("نص الملصق (اختياري)") },
                placeholder = { Text("مثال: عاشت ايدك!") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sticker_caption_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isRendering = true
                        scope.launch {
                            val b64 = previewBase64 ?: renderStickerToBase64(
                                photoBitmap, shapeIndex, selectedHex, selectedEmoji, caption
                            )
                            isRendering = false
                            if (b64 != null) {
                                onStickerCreated(b64, caption.ifBlank { selectedEmoji }, false)
                            }
                        }
                    },
                    enabled = !isRendering && (caption.isNotBlank() || selectedEmoji.isNotBlank() || photoBitmap != null),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sticker_save_only_button")
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حفظ فقط")
                }
                Button(
                    onClick = {
                        isRendering = true
                        scope.launch {
                            val b64 = previewBase64 ?: renderStickerToBase64(
                                photoBitmap, shapeIndex, selectedHex, selectedEmoji, caption
                            )
                            isRendering = false
                            if (b64 != null) {
                                onStickerCreated(b64, caption.ifBlank { selectedEmoji }, true)
                            }
                        }
                    },
                    enabled = !isRendering && (caption.isNotBlank() || selectedEmoji.isNotBlank() || photoBitmap != null),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sticker_save_and_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حفظ وإرسال")
                }
            }
        }
    }
}

private fun parseStickerHex(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFF1D4ED8)
}
