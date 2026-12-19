package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode(val labelAr: String) {
    SYSTEM("تلقائي حسب النظام"),
    LIGHT("الوضع الفاتح"),
    DARK("الوضع الداكن")
}

enum class ChatWallpaperPreset(val labelAr: String, val lightColorHex: Long, val darkColorHex: Long) {
    CLASSIC("أزرق ليلي وأبيض ناصع", 0xFFFFFFFFL, 0xFF060D1EL),
    AZURE_GLASS("زجاجي أزرق سطحي", 0xFFEFF6FFL, 0xFF0A1936L),
    EMERALD_MINT("نعناع زمردي", 0xFFE6F4EAL, 0xFF091B16L),
    WARM_SAND("رملي دافئ", 0xFFF7EFE5L, 0xFF1A1612L),
    MIDNIGHT_SLATE("داكن أنيق", 0xFFECEFF4L, 0xFF111827L)
}

enum class SmartDndMode(val labelAr: String, val shortHintAr: String) {
    OFF("متاح (الكل)", "استقبال جميع التنبيهات كالمعتاد"),
    FOCUS_URGENT_ONLY("عدم المقاطعة الذكي", "يسمح فقط بالرسائل العاجلة أو ذات المفتاح"),
    DEEP_SILENCE("وضع الصمت العميق", "تركيز كامل بدون أي مقاطعة")
}

enum class MoodAura(
    val labelAr: String,
    val emoji: String,
    val hintAr: String,
    val accentHex: Long
) {
    CLASSIC("أفق هادئ", "✨", "التوازن الكلاسيكي اليومي", 0xFF1D4ED8L),
    FOCUS("تركيز عميق", "🌊", "منغمس في الإنجاز والإبداع", 0xFF0284C7L),
    INSPIRED("إلهام وطاقة", "⚡", "أفكار متجددة وحماس", 0xFF38BDF8L),
    NIGHT_OWL("سكون ليلي", "🌙", "أجواء ليلية دافئة", 0xFF6366F1L),
    CELEBRATE("لحظة فرح", "🎉", "مشاركة البهجة مع الأصدقاء", 0xFFF59E0BL)
}

@Keep
data class TimeCapsuleEntry(
    val id: String = "",
    val title: String = "",
    val secretText: String = "",
    val createdAtMillis: Long = 0L,
    val unlockAtMillis: Long = 0L,
    val sealedLabel: String = ""
) {
    fun isUnlocked(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= unlockAtMillis
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phoneNumber: String? = null,
    val handle: String = "",
    val about: String = "مرحباً! أستخدم أفق",
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val online: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicHandle(
    @DocumentId val id: String = "",
    val uid: String = "",
    val handle: String = "",
    val displayName: String = "",
    val about: String = "",
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val online: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Contact(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val handle: String = "",
    val displayName: String = "",
    val about: String = "",
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val chatType: String = "direct",
    val title: String = "",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberPhotos: Map<String, String> = emptyMap(),
    val createdBy: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageType: String = "text",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val pinnedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val archivedBy: List<String> = emptyList(),
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    val disappearingSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolveTitle(currentUid: String): String {
        return when (chatType) {
            "self" -> if (title.isNotBlank()) title else "الرسائل المحفوظة (ملاحظاتي)"
            "group" -> if (title.isNotBlank()) title else "مجموعة"
            "channel" -> if (title.isNotBlank()) title else "قناة"
            "secret" -> {
                val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
                val peer = memberNames[otherUid]?.takeIf { it.isNotBlank() } ?: title.ifBlank { "مستخدم" }
                "🔒 $peer"
            }
            else -> {
                val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
                memberNames[otherUid]?.takeIf { it.isNotBlank() } ?: title.ifBlank { "مستخدم" }
            }
        }
    }

    fun resolvePhotoUrl(currentUid: String): String? {
        if (chatType == "group" || chatType == "channel") return null
        val otherUid = if (chatType == "self") currentUid else memberUids.firstOrNull { it != currentUid } ?: currentUid
        return memberPhotos[otherUid]?.takeIf { it.isNotBlank() }
    }

    fun unreadCountFor(uid: String): Int {
        val raw = unreadCounts[uid]
        return (raw as? Number)?.toInt() ?: 0
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "text",
    val text: String = "",
    val imageBase64: String? = null,
    val audioBase64: String? = null,
    val audioDurationSec: Long = 0L,
    val fileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val locationLabel: String? = null,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val sharedContactName: String? = null,
    val sharedContactHandle: String? = null,
    val forwardedFromName: String? = null,
    val edited: Boolean = false,
    val expiresAtMillis: Long? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val readBy: List<String> = emptyList(),
    val starredBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    // Phase 1 Smart Conversations fields
    val moodCondition: String? = null,
    val releaseAtMillis: Long? = null,
    val unlockedBy: List<String> = emptyList(),
    val vaultHiddenBy: List<String> = emptyList(),
    val endingOptions: List<String> = emptyList(),
    val endingOutcomes: List<String> = emptyList(),
    val chosenEndingIndex: Long? = null,
    val chosenEndingBy: String? = null,
    val parentThreadId: String? = null,
    val sequenceSteps: List<String> = emptyList(),
    val sequenceUnlockedCount: Long = 1L,
    val lockHint: String? = null,
    val lockKeySalt: String? = null,
    val lockKeyHash: String? = null,
    val isUrgentKey: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val isPendingWrite: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val mediaType: String = "text",
    val mediaBase64: String? = null,
    val videoUri: String? = null,
    val text: String = "",
    val backgroundColorHex: String = "#1D4ED8",
    val viewerUids: List<String> = emptyList(),
    val seenBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val memberUids: List<String> = emptyList(),
    val callType: String = "voice",
    val status: String = "ringing",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSignal(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val type: String = "", // "offer" | "answer" | "candidate"
    val sdp: String = "",
    val sdpMid: String? = null,
    val sdpMLineIndex: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class TurnServerConfig(
    val url: String = "",
    val username: String = "",
    val password: String = ""
) {
    val isConfigured: Boolean
        get() = url.trim().startsWith("turn:") || url.trim().startsWith("turns:")
}

data class CustomSticker(
    val id: String,
    val base64: String,
    val label: String = ""
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String? = null,
    val authorPhotoBase64: String? = null,
    val sectionType: String = "community", // "community" | "media" | "reel"
    val caption: String = "",
    val mediaImagesBase64: List<String> = emptyList(),
    val videoUri: String? = null,
    val reelAudioTitle: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val categoryTag: String = "عام",
    val sharedFromTitle: String? = null,
    val likedBy: List<String> = emptyList(),
    val reactionCounts: Map<String, Long> = emptyMap(),
    val savedBy: List<String> = emptyList(),
    val commentCount: Long = 0L,
    val shareCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoBase64: String? = null,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialStory(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoBase64: String? = null,
    val mediaType: String = "text", // "text" | "image" | "video"
    val imageBase64: String? = null,
    val videoUri: String? = null,
    val text: String = "",
    val backgroundHex: String = "#0B2559",
    val seenBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "عام",
    val coverHex: String = "#1D4ED8",
    val creatorId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialFollow(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    val followerName: String = "",
    val targetName: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PrivacyAudience(val labelAr: String) {
    EVERYONE("الجميع"),
    CONTACTS("جهات الاتصال"),
    CLOSE_FRIENDS("الأصدقاء المقربون"),
    NOBODY("لا أحد")
}

data class UnifiedPrivacyConfig(
    val phoneVisibility: PrivacyAudience = PrivacyAudience.CONTACTS,
    val profilePhotoVisibility: PrivacyAudience = PrivacyAudience.EVERYONE,
    val callsAllowedFrom: PrivacyAudience = PrivacyAudience.EVERYONE,
    val groupsAddAllowedFrom: PrivacyAudience = PrivacyAudience.EVERYONE,
    val storiesVisibility: PrivacyAudience = PrivacyAudience.EVERYONE,
    val muteUnknownCallers: Boolean = false,
    val protectCallIp: Boolean = true,
    val twoFactorEnabled: Boolean = false,
    val passkeyEnabled: Boolean = false,
    val autoDeleteInactiveMonths: Int = 0,
    val hideMemberListInGroups: Boolean = false,
    val blockedKeywords: List<String> = emptyList(),
    val closeFriendsUids: List<String> = emptyList()
)

data class ConnectedDeviceSession(
    val id: String,
    val deviceName: String,
    val platform: String,
    val location: String,
    val lastActiveLabel: String,
    val isCurrent: Boolean = false
)

data class QuickNoteEntry(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val noteText: String,
    val musicTag: String = "",
    val audience: String = "الجميع",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class ProfileExtendedInfo(
    val work: String = "",
    val education: String = "",
    val city: String = "",
    val websiteUrl: String = "",
    val profileSong: String = "",
    val highlights: List<String> = listOf("يومياتي", "مشاريع", "رحلات"),
    val isPrivateAccount: Boolean = false,
    val isProfessionalAccount: Boolean = false,
    val professionalCategory: String = "صانع محتوى"
)

data class SocialEventItem(
    val id: String,
    val title: String,
    val dateLabel: String,
    val location: String,
    val organizerName: String,
    val rsvpStatus: String = "none", // "going" | "interested" | "none"
    val attendeeCount: Int = 1
)

data class MarketplaceItem(
    val id: String,
    val title: String,
    val priceLabel: String,
    val city: String,
    val sellerName: String,
    val category: String = "إلكترونيات",
    val saved: Boolean = false
)

