package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.ui.theme.LocalWatsChatColors
import com.example.ui.theme.VaultViolet

@Composable
fun SmartMessageBubbleContent(
    message: ChatMessage,
    currentUserId: String,
    onUnlockMood: () -> Unit,
    onChooseEnding: (Int) -> Unit,
    onAdvanceSequence: () -> Unit,
    onVerifyKeyUnlock: (String) -> Unit
) {
    val watsColors = LocalWatsChatColors.current

    if (message.isUrgentKey) {
        Surface(
            color = watsColors.urgentAccent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = "رسالة عاجلة",
                    tint = watsColors.urgentAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "عاجلة • تتجاوز عدم المقاطعة",
                    style = MaterialTheme.typography.labelSmall,
                    color = watsColors.urgentAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    when (message.messageType) {
        "mood_delayed" -> {
            val isUnlocked = message.senderId == currentUserId || currentUserId in message.unlockedBy
            val releaseAt = message.releaseAtMillis
            val remainingMillis = if (releaseAt != null) (releaseAt - System.currentTimeMillis()).coerceAtLeast(0L) else 0L
            val timeReady = releaseAt == null || remainingMillis == 0L

            Surface(
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "رسالة مؤجلة شعورياً",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "رسالة مؤجلة شعورياً",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Text(
                        text = "الشرط: ${message.moodCondition.orEmpty().ifBlank { "عندما تكون مستعداً" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = watsColors.onBubble
                    )

                    if (!timeReady) {
                        val mins = ((remainingMillis + 59_999L) / 60_000L).coerceAtLeast(1L)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = watsColors.bubbleTimestamp,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تُفتح بعد ~ $mins دقيقة",
                                style = MaterialTheme.typography.labelSmall,
                                color = watsColors.bubbleTimestamp
                            )
                        }
                    }

                    if (isUnlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = watsColors.onBubble,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onUnlockMood,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("mood_unlock_button_${message.id}")
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حققت الشرط — افتح الرسالة")
                        }
                    }
                }
            }
        }

        "multi_ending" -> {
            val chosen = message.chosenEndingIndex?.toInt()
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AltRoute,
                            contentDescription = "رسالة متعددة النهايات",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "رسالة متعددة النهايات",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = watsColors.onBubble
                    )

                    message.endingOptions.forEachIndexed { idx, opt ->
                        val isChosen = chosen == idx
                        val isLocked = chosen != null
                        OutlinedButton(
                            onClick = { if (!isLocked) onChooseEnding(idx) },
                            enabled = !isLocked || isChosen,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isChosen) 1.6.dp else 1.dp,
                                color = if (isChosen) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ending_option_${message.id}_$idx")
                        ) {
                            if (isChosen) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = opt,
                                color = if (isChosen) MaterialTheme.colorScheme.secondary else watsColors.onBubble
                            )
                        }
                    }

                    if (chosen != null) {
                        val outcome = message.endingOutcomes.getOrNull(chosen).orEmpty()
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = outcome.ifBlank { "تم اختيار النهاية #${chosen + 1}" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "اختر مساراً واحداً لإظهار النهاية المقفلة",
                            style = MaterialTheme.typography.labelSmall,
                            color = watsColors.bubbleTimestamp
                        )
                    }
                }
            }
        }

        "sequence" -> {
            val total = message.sequenceSteps.size.coerceAtLeast(1)
            val unlocked = message.sequenceUnlockedCount.toInt().coerceIn(1, total)
            Surface(
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.ViewCarousel,
                                contentDescription = "رسالة متسلسلة",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "رسالة متسلسلة",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = "$unlocked / $total",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (message.text.isNotBlank() && message.text != message.sequenceSteps.firstOrNull()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = watsColors.onBubble
                        )
                    }

                    LinearProgressIndicator(
                        progress = { unlocked.toFloat() / total.toFloat() },
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    message.sequenceSteps.take(unlocked).forEachIndexed { idx, stepText ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. $stepText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = watsColors.onBubble,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    if (unlocked < total) {
                        Button(
                            onClick = onAdvanceSequence,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sequence_advance_button_${message.id}")
                        ) {
                            Text("عرض الخطوة التالية (${unlocked + 1} من $total)")
                        }
                    }
                }
            }
        }

        "key_locked" -> {
            val isUnlocked = message.senderId == currentUserId || currentUserId in message.unlockedBy
            var keyDraft by remember(message.id) { mutableStateOf("") }

            Surface(
                color = VaultViolet.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, VaultViolet.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = "رسالة ذات مفتاح",
                            tint = VaultViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isUnlocked) "رسالة بمفتاح (مفتوحة)" else "رسالة مقفلة بمفتاح",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VaultViolet
                        )
                    }

                    if (!message.lockHint.isNullOrBlank()) {
                        Text(
                            text = "التلميح: ${message.lockHint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = watsColors.bubbleTimestamp
                        )
                    }

                    if (isUnlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = watsColors.onBubble,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            label = { Text("أدخل المفتاح السري") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("key_unlock_input_${message.id}")
                        )
                        Button(
                            onClick = { onVerifyKeyUnlock(keyDraft.trim()) },
                            enabled = keyDraft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultViolet),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("key_unlock_button_${message.id}")
                        ) {
                            Text("فك القفل بالمفتاح")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubChatThreadPill(
    replyCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Forum,
                contentDescription = "محادثة فرعية",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "محادثة داخل محادثة ($replyCount)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
