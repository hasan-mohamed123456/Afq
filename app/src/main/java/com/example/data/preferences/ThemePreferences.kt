package com.example.data.preferences

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.ConnectedDeviceSession
import com.example.data.model.CustomSticker
import com.example.data.model.MarketplaceItem
import com.example.data.model.MoodAura
import com.example.data.model.ProfileExtendedInfo
import com.example.data.model.QuickNoteEntry
import com.example.data.model.SmartDndMode
import com.example.data.model.SocialEventItem
import com.example.data.model.ThemeMode
import com.example.data.model.TimeCapsuleEntry
import com.example.data.model.TurnServerConfig
import com.example.data.model.UnifiedPrivacyConfig
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

private val Context.watsChatDataStore: DataStore<Preferences> by preferencesDataStore(name = "watschat_prefs")

private data class StoredAccountRecord(
    val profile: UserProfile,
    val salt: String,
    val passwordHash: String
)

class ThemePreferences(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CHAT_WALLPAPER = stringPreferencesKey("chat_wallpaper")
        val CHAT_WALLPAPER_FILES_JSON = stringPreferencesKey("chat_wallpaper_files_json")
        val READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        val ENTER_TO_SEND = booleanPreferencesKey("enter_to_send")
        val LAST_SEEN_VISIBLE = booleanPreferencesKey("last_seen_visible")
        val HIDE_PREVIEW_LOCKED = booleanPreferencesKey("hide_preview_locked")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val WEBSOCKET_URL = stringPreferencesKey("websocket_url")
        val WEBSOCKET_ENABLED = booleanPreferencesKey("websocket_enabled")
        val LOCAL_SESSION_JSON = stringPreferencesKey("local_session_json")
        val REGISTERED_ACCOUNTS_JSON = stringPreferencesKey("registered_accounts_json")
        val CUSTOM_STICKERS_JSON = stringPreferencesKey("custom_stickers_json")
        val PENDING_REG_NAME = stringPreferencesKey("pending_reg_name")
        val PENDING_REG_PHONE = stringPreferencesKey("pending_reg_phone")
        val PENDING_REG_PHOTO = stringPreferencesKey("pending_reg_photo")
        val SMART_DND_MODE = stringPreferencesKey("smart_dnd_mode")
        val SMART_DND_AUTO_REPLY = stringPreferencesKey("smart_dnd_auto_reply")
        val VAULT_PASSCODE = stringPreferencesKey("vault_passcode")
        val MOOD_AURA = stringPreferencesKey("mood_aura")
        val MOOD_NOTE = stringPreferencesKey("mood_note")
        val TIME_CAPSULES_JSON = stringPreferencesKey("time_capsules_json")
        val CHAT_DRAFTS_JSON = stringPreferencesKey("chat_drafts_json")
        val VIEWED_ONCE_IDS_JSON = stringPreferencesKey("viewed_once_ids_json")
        val QUICK_NOTES_JSON = stringPreferencesKey("quick_notes_json")
        val UNIFIED_PRIVACY_JSON = stringPreferencesKey("unified_privacy_json")
        val PROFILE_EXTENDED_JSON = stringPreferencesKey("profile_extended_json")
        val CONNECTED_DEVICES_JSON = stringPreferencesKey("connected_devices_json")
        val SOCIAL_EVENTS_JSON = stringPreferencesKey("social_events_json")
        val MARKETPLACE_ITEMS_JSON = stringPreferencesKey("marketplace_items_json")
        val TURN_SERVER_URL = stringPreferencesKey("turn_server_url")
        val TURN_SERVER_USER = stringPreferencesKey("turn_server_user")
        val TURN_SERVER_PASS = stringPreferencesKey("turn_server_pass")
    }

    val themeMode: Flow<ThemeMode> = appContext.watsChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val chatWallpaper: Flow<ChatWallpaperPreset> = appContext.watsChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.CHAT_WALLPAPER] ?: ChatWallpaperPreset.CLASSIC.name
        ChatWallpaperPreset.entries.firstOrNull { it.name == raw } ?: ChatWallpaperPreset.CLASSIC
    }

    val chatWallpaperPhotos: Flow<Map<String, String>> = appContext.watsChatDataStore.data.map { prefs ->
        decodeStringMap(prefs[Keys.CHAT_WALLPAPER_FILES_JSON].orEmpty())
    }

    val readReceiptsEnabled: Flow<Boolean> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.READ_RECEIPTS] ?: true
    }

    val enterToSend: Flow<Boolean> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.ENTER_TO_SEND] ?: false
    }

    val lastSeenVisible: Flow<Boolean> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.LAST_SEEN_VISIBLE] ?: true
    }

    val hidePreviewWhenLocked: Flow<Boolean> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.HIDE_PREVIEW_LOCKED] ?: false
    }

    val appLockPin: Flow<String?> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_PIN]?.takeIf { it.length == 4 }
    }

    val webSocketUrl: Flow<String> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.WEBSOCKET_URL].orEmpty()
    }

    val webSocketEnabled: Flow<Boolean> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.WEBSOCKET_ENABLED] ?: false
    }

    val localSessionProfile: Flow<UserProfile?> = appContext.watsChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.LOCAL_SESSION_JSON].orEmpty()
        if (raw.isBlank()) null else decodeUserProfile(raw)
    }

    val registeredAccountProfiles: Flow<List<UserProfile>> = appContext.watsChatDataStore.data.map { prefs ->
        decodeAccountRecords(prefs[Keys.REGISTERED_ACCOUNTS_JSON].orEmpty()).map { it.profile }
    }

    val customStickers: Flow<List<CustomSticker>> = appContext.watsChatDataStore.data.map { prefs ->
        decodeStickers(prefs[Keys.CUSTOM_STICKERS_JSON].orEmpty())
    }

    val smartDndMode: Flow<SmartDndMode> = appContext.watsChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.SMART_DND_MODE] ?: SmartDndMode.OFF.name
        SmartDndMode.entries.firstOrNull { it.name == raw } ?: SmartDndMode.OFF
    }

    val smartDndAutoReply: Flow<String> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.SMART_DND_AUTO_REPLY] ?: "في وضع التركيز الذكي حالياً؛ سأرد عليك فور تفرغي ✨"
    }

    val vaultPasscode: Flow<String?> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.VAULT_PASSCODE]?.takeIf { it.length == 4 }
    }

    val moodAura: Flow<MoodAura> = appContext.watsChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.MOOD_AURA] ?: MoodAura.CLASSIC.name
        MoodAura.entries.firstOrNull { it.name == raw } ?: MoodAura.CLASSIC
    }

    val moodNote: Flow<String> = appContext.watsChatDataStore.data.map { prefs ->
        prefs[Keys.MOOD_NOTE].orEmpty()
    }

    val timeCapsules: Flow<List<TimeCapsuleEntry>> = appContext.watsChatDataStore.data.map { prefs ->
        decodeTimeCapsules(prefs[Keys.TIME_CAPSULES_JSON].orEmpty())
    }

    val chatDrafts: Flow<Map<String, String>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeDrafts(prefs[Keys.CHAT_DRAFTS_JSON].orEmpty())
    }

    val viewedOnceMessageIds: Flow<Set<String>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeStringSet(prefs[Keys.VIEWED_ONCE_IDS_JSON].orEmpty())
    }

    val quickNotes: Flow<List<QuickNoteEntry>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeQuickNotes(prefs[Keys.QUICK_NOTES_JSON].orEmpty())
    }

    val unifiedPrivacyConfig: Flow<UnifiedPrivacyConfig> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodePrivacyConfig(prefs[Keys.UNIFIED_PRIVACY_JSON].orEmpty())
    }

    val profileExtendedInfo: Flow<ProfileExtendedInfo> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeProfileExtended(prefs[Keys.PROFILE_EXTENDED_JSON].orEmpty())
    }

    val connectedDevices: Flow<List<ConnectedDeviceSession>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeDevices(prefs[Keys.CONNECTED_DEVICES_JSON].orEmpty())
    }

    val socialEvents: Flow<List<SocialEventItem>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeEvents(prefs[Keys.SOCIAL_EVENTS_JSON].orEmpty())
    }

    val marketplaceItems: Flow<List<MarketplaceItem>> = appContext.watsChatDataStore.data.map { prefs ->
        UnifiedPreferencesCodec.decodeMarketplace(prefs[Keys.MARKETPLACE_ITEMS_JSON].orEmpty())
    }

    val turnServerConfig: Flow<TurnServerConfig> = appContext.watsChatDataStore.data.map { prefs ->
        TurnServerConfig(
            url = prefs[Keys.TURN_SERVER_URL].orEmpty(),
            username = prefs[Keys.TURN_SERVER_USER].orEmpty(),
            password = prefs[Keys.TURN_SERVER_PASS].orEmpty()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.watsChatDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setChatWallpaper(preset: ChatWallpaperPreset) {
        appContext.watsChatDataStore.edit { it[Keys.CHAT_WALLPAPER] = preset.name }
    }

    suspend fun saveWallpaperPhotoFromUri(targetKey: String, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val safeKey = targetKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "global" }
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة الصورة المختارة"))
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@withContext Result.failure(IllegalStateException("ملف الصورة غير صالح"))
                val maxDim = 1280f
                val ratio = minOf(maxDim / decoded.width, maxDim / decoded.height, 1f)
                val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
                val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also { decoded.recycle() }
                } else {
                    decoded
                }
                val dir = File(appContext.filesDir, "wallpapers").apply { mkdirs() }
                val file = File(dir, "wp_${safeKey}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }
                scaled.recycle()

                var oldPath: String? = null
                appContext.watsChatDataStore.edit { prefs ->
                    val current = decodeStringMap(prefs[Keys.CHAT_WALLPAPER_FILES_JSON].orEmpty()).toMutableMap()
                    oldPath = current[safeKey]
                    current[safeKey] = file.absolutePath
                    prefs[Keys.CHAT_WALLPAPER_FILES_JSON] = encodeStringMap(current)
                }
                oldPath?.takeIf { it != file.absolutePath }?.let { runCatching { File(it).delete() } }
                Result.success(file.absolutePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun clearWallpaperPhoto(targetKey: String) {
        val safeKey = targetKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "global" }
        var oldPath: String? = null
        appContext.watsChatDataStore.edit { prefs ->
            val current = decodeStringMap(prefs[Keys.CHAT_WALLPAPER_FILES_JSON].orEmpty()).toMutableMap()
            oldPath = current.remove(safeKey)
            prefs[Keys.CHAT_WALLPAPER_FILES_JSON] = encodeStringMap(current)
        }
        oldPath?.let { runCatching { File(it).delete() } }
    }

    private fun decodeStringMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k ->
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeStringMap(map: Map<String, String>): String =
        JSONObject(map).toString()

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        appContext.watsChatDataStore.edit { it[Keys.READ_RECEIPTS] = enabled }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        appContext.watsChatDataStore.edit { it[Keys.ENTER_TO_SEND] = enabled }
    }

    suspend fun setLastSeenVisible(visible: Boolean) {
        appContext.watsChatDataStore.edit { it[Keys.LAST_SEEN_VISIBLE] = visible }
    }

    suspend fun setHidePreviewWhenLocked(hide: Boolean) {
        appContext.watsChatDataStore.edit { it[Keys.HIDE_PREVIEW_LOCKED] = hide }
    }

    suspend fun setAppLockPin(pin: String?) {
        appContext.watsChatDataStore.edit {
            val clean = pin?.filter { ch -> ch.isDigit() }?.take(4)
            if (!clean.isNullOrBlank() && clean.length == 4) {
                it[Keys.APP_LOCK_PIN] = clean
            } else {
                it.remove(Keys.APP_LOCK_PIN)
            }
        }
    }

    suspend fun setWebSocketConfig(url: String, enabled: Boolean) {
        appContext.watsChatDataStore.edit {
            it[Keys.WEBSOCKET_URL] = url.trim()
            it[Keys.WEBSOCKET_ENABLED] = enabled
        }
    }

    suspend fun setTurnServerConfig(config: TurnServerConfig) {
        appContext.watsChatDataStore.edit {
            val cleanUrl = config.url.trim()
            if (cleanUrl.isNotBlank()) {
                it[Keys.TURN_SERVER_URL] = cleanUrl
                it[Keys.TURN_SERVER_USER] = config.username.trim()
                it[Keys.TURN_SERVER_PASS] = config.password
            } else {
                it.remove(Keys.TURN_SERVER_URL)
                it.remove(Keys.TURN_SERVER_USER)
                it.remove(Keys.TURN_SERVER_PASS)
            }
        }
    }

    suspend fun setSmartDndConfig(mode: SmartDndMode, autoReply: String) {
        appContext.watsChatDataStore.edit {
            it[Keys.SMART_DND_MODE] = mode.name
            val cleanReply = autoReply.trim().take(160)
            if (cleanReply.isNotBlank()) {
                it[Keys.SMART_DND_AUTO_REPLY] = cleanReply
            } else {
                it.remove(Keys.SMART_DND_AUTO_REPLY)
            }
        }
    }

    suspend fun setVaultPasscode(pin: String?) {
        appContext.watsChatDataStore.edit {
            val clean = pin?.filter { ch -> ch.isDigit() }?.take(4)
            if (!clean.isNullOrBlank() && clean.length == 4) {
                it[Keys.VAULT_PASSCODE] = clean
            } else {
                it.remove(Keys.VAULT_PASSCODE)
            }
        }
    }

    suspend fun setMoodAuraConfig(aura: MoodAura, note: String) {
        appContext.watsChatDataStore.edit {
            it[Keys.MOOD_AURA] = aura.name
            val clean = note.trim().take(80)
            if (clean.isNotBlank()) it[Keys.MOOD_NOTE] = clean else it.remove(Keys.MOOD_NOTE)
        }
    }

    suspend fun addTimeCapsule(
        title: String,
        secretText: String,
        durationMillis: Long,
        sealedLabel: String
    ): TimeCapsuleEntry {
        val now = System.currentTimeMillis()
        val entry = TimeCapsuleEntry(
            id = "cap_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().take(80),
            secretText = secretText.trim().take(600),
            createdAtMillis = now,
            unlockAtMillis = now + durationMillis.coerceAtLeast(10_000L),
            sealedLabel = sealedLabel
        )
        appContext.watsChatDataStore.edit { prefs ->
            val current = decodeTimeCapsules(prefs[Keys.TIME_CAPSULES_JSON].orEmpty())
            val updated = (listOf(entry) + current).take(30)
            prefs[Keys.TIME_CAPSULES_JSON] = encodeTimeCapsules(updated)
        }
        return entry
    }

    suspend fun deleteTimeCapsule(capsuleId: String) {
        appContext.watsChatDataStore.edit { prefs ->
            val current = decodeTimeCapsules(prefs[Keys.TIME_CAPSULES_JSON].orEmpty())
            prefs[Keys.TIME_CAPSULES_JSON] = encodeTimeCapsules(current.filterNot { it.id == capsuleId })
        }
    }

    suspend fun saveChatDraft(chatId: String, draftText: String) {
        if (chatId.isBlank()) return
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeDrafts(prefs[Keys.CHAT_DRAFTS_JSON].orEmpty()).toMutableMap()
            val trimmed = draftText.take(2000)
            if (trimmed.isBlank()) current.remove(chatId) else current[chatId] = trimmed
            prefs[Keys.CHAT_DRAFTS_JSON] = UnifiedPreferencesCodec.encodeDrafts(current)
        }
    }

    suspend fun markMessageViewedOnce(messageId: String) {
        if (messageId.isBlank()) return
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeStringSet(prefs[Keys.VIEWED_ONCE_IDS_JSON].orEmpty()).toMutableSet()
            current.add(messageId)
            prefs[Keys.VIEWED_ONCE_IDS_JSON] = UnifiedPreferencesCodec.encodeStringSet(current)
        }
    }

    suspend fun addQuickNote(authorUid: String, authorName: String, noteText: String, musicTag: String, audience: String) {
        val clean = noteText.trim().take(60)
        if (clean.isEmpty()) return
        val entry = QuickNoteEntry(
            id = "note_${UUID.randomUUID().toString().take(8)}",
            authorUid = authorUid,
            authorName = authorName.ifBlank { "أنا" },
            noteText = clean,
            musicTag = musicTag.trim().take(40),
            audience = audience.ifBlank { "الجميع" },
            createdAtMillis = System.currentTimeMillis()
        )
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeQuickNotes(prefs[Keys.QUICK_NOTES_JSON].orEmpty())
                .filterNot { it.authorUid == authorUid }
            prefs[Keys.QUICK_NOTES_JSON] = UnifiedPreferencesCodec.encodeQuickNotes((listOf(entry) + current).take(25))
        }
    }

    suspend fun deleteQuickNote(noteId: String) {
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeQuickNotes(prefs[Keys.QUICK_NOTES_JSON].orEmpty())
            prefs[Keys.QUICK_NOTES_JSON] = UnifiedPreferencesCodec.encodeQuickNotes(current.filterNot { it.id == noteId })
        }
    }

    suspend fun updateUnifiedPrivacyConfig(config: UnifiedPrivacyConfig) {
        appContext.watsChatDataStore.edit { prefs ->
            prefs[Keys.UNIFIED_PRIVACY_JSON] = UnifiedPreferencesCodec.encodePrivacyConfig(config)
        }
    }

    suspend fun updateProfileExtendedInfo(info: ProfileExtendedInfo) {
        appContext.watsChatDataStore.edit { prefs ->
            prefs[Keys.PROFILE_EXTENDED_JSON] = UnifiedPreferencesCodec.encodeProfileExtended(info)
        }
    }

    suspend fun terminateOtherSessions() {
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeDevices(prefs[Keys.CONNECTED_DEVICES_JSON].orEmpty())
            val onlyCurrent = current.filter { it.isCurrent }.ifEmpty { UnifiedPreferencesCodec.defaultDevices().take(1) }
            prefs[Keys.CONNECTED_DEVICES_JSON] = UnifiedPreferencesCodec.encodeDevices(onlyCurrent)
        }
    }

    suspend fun addLinkedDeviceSession(deviceName: String, platform: String) {
        val cleanName = deviceName.trim().take(50)
        if (cleanName.isEmpty()) return
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeDevices(prefs[Keys.CONNECTED_DEVICES_JSON].orEmpty())
            val added = ConnectedDeviceSession(
                id = "dev_${UUID.randomUUID().toString().take(6)}",
                deviceName = cleanName,
                platform = platform.ifBlank { "Desktop • أفق" },
                location = "تم الربط للتو",
                lastActiveLabel = "متصل الآن",
                isCurrent = false
            )
            prefs[Keys.CONNECTED_DEVICES_JSON] = UnifiedPreferencesCodec.encodeDevices((current + added).take(8))
        }
    }

    suspend fun addSocialEvent(
        title: String,
        dateLabel: String,
        location: String,
        organizerName: String
    ): SocialEventItem? {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return null
        val event = SocialEventItem(
            id = "evt_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            dateLabel = dateLabel.trim().ifBlank { "قريباً" },
            location = location.trim().ifBlank { "عبر الإنترنت" },
            organizerName = organizerName.ifBlank { "عضو أفق" },
            rsvpStatus = "going",
            attendeeCount = 1
        )
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeEvents(prefs[Keys.SOCIAL_EVENTS_JSON].orEmpty())
            prefs[Keys.SOCIAL_EVENTS_JSON] = UnifiedPreferencesCodec.encodeEvents((listOf(event) + current).take(30))
        }
        return event
    }

    suspend fun upsertRemoteSocialEvent(event: SocialEventItem) {
        if (event.id.isBlank() || event.title.isBlank()) return
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeEvents(prefs[Keys.SOCIAL_EVENTS_JSON].orEmpty())
            if (current.any { it.id == event.id }) return@edit
            prefs[Keys.SOCIAL_EVENTS_JSON] = UnifiedPreferencesCodec.encodeEvents((listOf(event) + current).take(30))
        }
    }

    suspend fun toggleEventRsvp(eventId: String, newStatus: String) {
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeEvents(prefs[Keys.SOCIAL_EVENTS_JSON].orEmpty())
            val updated = current.map { evt ->
                if (evt.id != eventId) evt
                else {
                    val wasActive = evt.rsvpStatus == "going" || evt.rsvpStatus == "interested"
                    val nowActive = newStatus == "going" || newStatus == "interested"
                    val delta = when {
                        !wasActive && nowActive -> 1
                        wasActive && !nowActive -> -1
                        else -> 0
                    }
                    evt.copy(
                        rsvpStatus = newStatus,
                        attendeeCount = (evt.attendeeCount + delta).coerceAtLeast(0)
                    )
                }
            }
            prefs[Keys.SOCIAL_EVENTS_JSON] = UnifiedPreferencesCodec.encodeEvents(updated)
        }
    }

    suspend fun addMarketplaceItem(
        title: String,
        priceLabel: String,
        city: String,
        sellerName: String,
        category: String
    ): MarketplaceItem? {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return null
        val item = MarketplaceItem(
            id = "mkt_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            priceLabel = priceLabel.trim().ifBlank { "تواصل للسعر" },
            city = city.trim().ifBlank { "المدينة" },
            sellerName = sellerName.ifBlank { "بائع" },
            category = category.trim().ifBlank { "عام" }
        )
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeMarketplace(prefs[Keys.MARKETPLACE_ITEMS_JSON].orEmpty())
            prefs[Keys.MARKETPLACE_ITEMS_JSON] = UnifiedPreferencesCodec.encodeMarketplace((listOf(item) + current).take(30))
        }
        return item
    }

    suspend fun upsertRemoteMarketplaceItem(item: MarketplaceItem) {
        if (item.id.isBlank() || item.title.isBlank()) return
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeMarketplace(prefs[Keys.MARKETPLACE_ITEMS_JSON].orEmpty())
            if (current.any { it.id == item.id }) return@edit
            prefs[Keys.MARKETPLACE_ITEMS_JSON] = UnifiedPreferencesCodec.encodeMarketplace((listOf(item) + current).take(30))
        }
    }

    suspend fun toggleMarketplaceSaved(itemId: String) {
        appContext.watsChatDataStore.edit { prefs ->
            val current = UnifiedPreferencesCodec.decodeMarketplace(prefs[Keys.MARKETPLACE_ITEMS_JSON].orEmpty())
            val updated = current.map { if (it.id == itemId) it.copy(saved = !it.saved) else it }
            prefs[Keys.MARKETPLACE_ITEMS_JSON] = UnifiedPreferencesCodec.encodeMarketplace(updated)
        }
    }

    suspend fun registerAccount(profile: UserProfile, password: String): Result<UserProfile> {
        val cleanPassword = password.trim()
        if (cleanPassword.length < 6) {
            return Result.failure(IllegalArgumentException("كلمة المرور يجب أن تكون 6 أحرف على الأقل"))
        }
        val cleanPhone = profile.phoneNumber?.trim().orEmpty()
        val cleanHandle = profile.handle.trim().lowercase().removePrefix("@")
        val prefsSnapshot = appContext.watsChatDataStore.data.first()
        val existing = decodeAccountRecords(prefsSnapshot[Keys.REGISTERED_ACCOUNTS_JSON].orEmpty())

        if (cleanPhone.isNotBlank() && existing.any { it.profile.phoneNumber == cleanPhone }) {
            return Result.failure(IllegalStateException("يوجد حساب مسجّل بهذا الرقم بالفعل. انتقل إلى تسجيل الدخول."))
        }
        if (cleanHandle.isNotBlank() && existing.any { it.profile.handle.equals(cleanHandle, ignoreCase = true) }) {
            return Result.failure(IllegalStateException("اسم المستخدم @$cleanHandle مستخدم بالفعل."))
        }

        val salt = generateSaltHex()
        val hash = hashPassword(salt, cleanPassword)
        val record = StoredAccountRecord(
            profile = profile.copy(handle = cleanHandle, online = true),
            salt = salt,
            passwordHash = hash
        )
        val updatedList = (listOf(record) + existing).take(10)
        appContext.watsChatDataStore.edit { prefs ->
            prefs[Keys.REGISTERED_ACCOUNTS_JSON] = encodeAccountRecords(updatedList)
            prefs[Keys.LOCAL_SESSION_JSON] = encodeUserProfile(record.profile)
        }
        return Result.success(record.profile)
    }

    suspend fun signInWithAccount(identifier: String, password: String): Result<UserProfile> {
        val cleanId = identifier.trim()
        val cleanPassword = password.trim()
        if (cleanId.isEmpty() || cleanPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("أدخل اسم المستخدم أو الاسم مع كلمة المرور"))
        }
        val normalizedDigits = cleanId.filter { it.isDigit() }
        val normalizedHandle = cleanId.lowercase().removePrefix("@")

        val prefsSnapshot = try {
            appContext.watsChatDataStore.data.first()
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("تعذر قراءة الحسابات المحفوظة على الجهاز"))
        }
        val accounts = decodeAccountRecords(prefsSnapshot[Keys.REGISTERED_ACCOUNTS_JSON].orEmpty())

        val matched = accounts.firstOrNull { rec ->
            val phone = rec.profile.phoneNumber.orEmpty()
            val phoneDigits = phone.filter { it.isDigit() }
            val matchesHandle = rec.profile.handle.isNotBlank() &&
                rec.profile.handle.equals(normalizedHandle, ignoreCase = true)
            val matchesName = rec.profile.displayName.isNotBlank() &&
                rec.profile.displayName.trim().equals(cleanId, ignoreCase = true)
            val matchesEmail = !rec.profile.email.isNullOrBlank() &&
                rec.profile.email.equals(cleanId, ignoreCase = true)
            val matchesPhone = phone.isNotBlank() && (
                phone.equals(cleanId, ignoreCase = true) ||
                    (normalizedDigits.length >= 7 && phoneDigits.endsWith(normalizedDigits.takeLast(9)))
                )
            matchesHandle || matchesName || matchesEmail || matchesPhone
        } ?: return Result.failure(IllegalStateException("لا يوجد حساب مسجّل بهذه البيانات على هذا الجهاز. يمكنك إنشاء حساب جديد أو استخدام الدخول الفوري."))

        val computed = hashPassword(matched.salt, cleanPassword)
        if (!constantTimeEquals(computed, matched.passwordHash)) {
            return Result.failure(IllegalStateException("كلمة المرور غير صحيحة"))
        }

        val activeProfile = matched.profile.copy(online = true)
        appContext.watsChatDataStore.edit { prefs ->
            prefs[Keys.LOCAL_SESSION_JSON] = encodeUserProfile(activeProfile)
        }
        return Result.success(activeProfile)
    }

    suspend fun saveLocalSession(profile: UserProfile) {
        appContext.watsChatDataStore.edit { prefs ->
            prefs[Keys.LOCAL_SESSION_JSON] = encodeUserProfile(profile)
            val existing = decodeAccountRecords(prefs[Keys.REGISTERED_ACCOUNTS_JSON].orEmpty())
            val idx = existing.indexOfFirst { it.profile.uid == profile.uid }
            if (idx >= 0) {
                val updated = existing.toMutableList().apply {
                    set(idx, existing[idx].copy(profile = profile))
                }
                prefs[Keys.REGISTERED_ACCOUNTS_JSON] = encodeAccountRecords(updated)
            }
        }
    }

    suspend fun clearLocalSession() {
        appContext.watsChatDataStore.edit {
            it.remove(Keys.LOCAL_SESSION_JSON)
        }
    }

    suspend fun addCustomSticker(base64: String, label: String): CustomSticker {
        val sticker = CustomSticker(
            id = "stk_${UUID.randomUUID().toString().take(8)}",
            base64 = base64,
            label = label.trim().take(40)
        )
        appContext.watsChatDataStore.edit { prefs ->
            val current = decodeStickers(prefs[Keys.CUSTOM_STICKERS_JSON].orEmpty())
            val updated = (listOf(sticker) + current).take(30)
            prefs[Keys.CUSTOM_STICKERS_JSON] = encodeStickers(updated)
        }
        return sticker
    }

    suspend fun deleteCustomSticker(stickerId: String) {
        appContext.watsChatDataStore.edit { prefs ->
            val current = decodeStickers(prefs[Keys.CUSTOM_STICKERS_JSON].orEmpty())
            prefs[Keys.CUSTOM_STICKERS_JSON] = encodeStickers(current.filterNot { it.id == stickerId })
        }
    }

    suspend fun savePendingRegistration(name: String, phone: String?, photoBase64: String?) {
        appContext.watsChatDataStore.edit {
            it[Keys.PENDING_REG_NAME] = name.trim().take(80)
            if (!phone.isNullOrBlank()) it[Keys.PENDING_REG_PHONE] = phone.trim().take(30) else it.remove(Keys.PENDING_REG_PHONE)
            if (!photoBase64.isNullOrBlank()) it[Keys.PENDING_REG_PHOTO] = photoBase64 else it.remove(Keys.PENDING_REG_PHOTO)
        }
    }

    suspend fun consumePendingRegistration(): Triple<String?, String?, String?> {
        var result: Triple<String?, String?, String?> = Triple(null, null, null)
        appContext.watsChatDataStore.edit { prefs ->
            result = Triple(
                prefs[Keys.PENDING_REG_NAME]?.takeIf { it.isNotBlank() },
                prefs[Keys.PENDING_REG_PHONE]?.takeIf { it.isNotBlank() },
                prefs[Keys.PENDING_REG_PHOTO]?.takeIf { it.isNotBlank() }
            )
            prefs.remove(Keys.PENDING_REG_NAME)
            prefs.remove(Keys.PENDING_REG_PHONE)
            prefs.remove(Keys.PENDING_REG_PHOTO)
        }
        return result
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPassword(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun encodeAccountRecords(records: List<StoredAccountRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(JSONObject().apply {
                put("profile", JSONObject(encodeUserProfile(rec.profile)))
                put("salt", rec.salt)
                put("passwordHash", rec.passwordHash)
            })
        }
        return arr.toString()
    }

    private fun decodeAccountRecords(raw: String): List<StoredAccountRecord> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val profileJson = obj.optJSONObject("profile")?.toString().orEmpty()
                val profile = decodeUserProfile(profileJson) ?: return@List null
                val salt = obj.optString("salt")
                val hash = obj.optString("passwordHash")
                if (salt.isBlank() || hash.isBlank()) return@List null
                StoredAccountRecord(profile, salt, hash)
            }.filterNotNull()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeUserProfile(profile: UserProfile): String = JSONObject().apply {
        put("id", profile.id)
        put("uid", profile.uid)
        put("displayName", profile.displayName)
        put("email", profile.email.orEmpty())
        put("phoneNumber", profile.phoneNumber.orEmpty())
        put("handle", profile.handle)
        put("about", profile.about)
        put("photoUrl", profile.photoUrl.orEmpty())
        put("photoBase64", profile.photoBase64.orEmpty())
        put("online", profile.online)
    }.toString()

    private fun decodeUserProfile(raw: String): UserProfile? = try {
        val json = JSONObject(raw)
        val uid = json.optString("uid").ifBlank { return null }
        UserProfile(
            id = json.optString("id").ifBlank { uid },
            uid = uid,
            displayName = json.optString("displayName").ifBlank { "مستخدم أفق" },
            email = json.optString("email").takeIf { it.isNotBlank() },
            phoneNumber = json.optString("phoneNumber").takeIf { it.isNotBlank() },
            handle = json.optString("handle").ifBlank { "user_01" },
            about = json.optString("about").ifBlank { "مرحباً! أستخدم أفق" },
            photoUrl = json.optString("photoUrl").takeIf { it.isNotBlank() },
            photoBase64 = json.optString("photoBase64").takeIf { it.isNotBlank() },
            online = json.optBoolean("online", true)
        )
    } catch (_: Exception) {
        null
    }

    private fun encodeStickers(list: List<CustomSticker>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("base64", s.base64)
                put("label", s.label)
            })
        }
        return arr.toString()
    }

    private fun decodeStickers(raw: String): List<CustomSticker> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                CustomSticker(
                    id = o.optString("id"),
                    base64 = o.optString("base64"),
                    label = o.optString("label")
                )
            }.filter { it.id.isNotBlank() && it.base64.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeTimeCapsules(list: List<TimeCapsuleEntry>): String {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("secretText", c.secretText)
                put("createdAtMillis", c.createdAtMillis)
                put("unlockAtMillis", c.unlockAtMillis)
                put("sealedLabel", c.sealedLabel)
            })
        }
        return arr.toString()
    }

    private fun decodeTimeCapsules(raw: String): List<TimeCapsuleEntry> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TimeCapsuleEntry(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    secretText = o.optString("secretText"),
                    createdAtMillis = o.optLong("createdAtMillis"),
                    unlockAtMillis = o.optLong("unlockAtMillis"),
                    sealedLabel = o.optString("sealedLabel")
                )
            }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object SmartMessageCrypto {
    fun generateSaltHex(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashSecretKey(salt: String, rawKey: String): String {
        val normalized = rawKey.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$normalized".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifySecretKey(salt: String, rawKey: String, expectedHash: String): Boolean {
        val actual = hashSecretKey(salt, rawKey)
        if (actual.length != expectedHash.length) return false
        var diff = 0
        for (i in actual.indices) {
            diff = diff or (actual[i].code xor expectedHash[i].code)
        }
        return diff == 0
    }
}
