package com.example.data.preferences

import com.example.data.model.ConnectedDeviceSession
import com.example.data.model.MarketplaceItem
import com.example.data.model.PrivacyAudience
import com.example.data.model.ProfileExtendedInfo
import com.example.data.model.QuickNoteEntry
import com.example.data.model.SocialEventItem
import com.example.data.model.UnifiedPrivacyConfig
import org.json.JSONArray
import org.json.JSONObject

internal object UnifiedPreferencesCodec {

    fun encodeDrafts(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> if (v.isNotBlank()) obj.put(k, v) }
        return obj.toString()
    }

    fun decodeDrafts(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun encodeStringSet(items: Set<String>): String =
        JSONArray().apply { items.forEach { put(it) } }.toString()

    fun decodeStringSet(raw: String): Set<String> {
        if (raw.isBlank()) return emptySet()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun encodeQuickNotes(list: List<QuickNoteEntry>): String =
        JSONArray().apply {
            list.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("authorUid", n.authorUid)
                    put("authorName", n.authorName)
                    put("noteText", n.noteText)
                    put("musicTag", n.musicTag)
                    put("audience", n.audience)
                    put("createdAtMillis", n.createdAtMillis)
                })
            }
        }.toString()

    fun decodeQuickNotes(raw: String): List<QuickNoteEntry> {
        if (raw.isBlank()) return emptyList()
        val cutoff = System.currentTimeMillis() - 86_400_000L
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                QuickNoteEntry(
                    id = o.optString("id"),
                    authorUid = o.optString("authorUid"),
                    authorName = o.optString("authorName"),
                    noteText = o.optString("noteText"),
                    musicTag = o.optString("musicTag"),
                    audience = o.optString("audience").ifBlank { "الجميع" },
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }.filter { it.id.isNotBlank() && it.noteText.isNotBlank() && it.createdAtMillis >= cutoff }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodePrivacyConfig(cfg: UnifiedPrivacyConfig): String = JSONObject().apply {
        put("phoneVisibility", cfg.phoneVisibility.name)
        put("profilePhotoVisibility", cfg.profilePhotoVisibility.name)
        put("callsAllowedFrom", cfg.callsAllowedFrom.name)
        put("groupsAddAllowedFrom", cfg.groupsAddAllowedFrom.name)
        put("storiesVisibility", cfg.storiesVisibility.name)
        put("muteUnknownCallers", cfg.muteUnknownCallers)
        put("protectCallIp", cfg.protectCallIp)
        put("twoFactorEnabled", cfg.twoFactorEnabled)
        put("passkeyEnabled", cfg.passkeyEnabled)
        put("autoDeleteInactiveMonths", cfg.autoDeleteInactiveMonths)
        put("hideMemberListInGroups", cfg.hideMemberListInGroups)
        put("blockedKeywords", JSONArray().apply { cfg.blockedKeywords.forEach { put(it) } })
        put("closeFriendsUids", JSONArray().apply { cfg.closeFriendsUids.forEach { put(it) } })
    }.toString()

    fun decodePrivacyConfig(raw: String): UnifiedPrivacyConfig {
        if (raw.isBlank()) return UnifiedPrivacyConfig()
        return try {
            val o = JSONObject(raw)
            fun aud(key: String, def: PrivacyAudience): PrivacyAudience =
                PrivacyAudience.entries.firstOrNull { it.name == o.optString(key) } ?: def
            fun strList(key: String): List<String> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return List(a.length()) { a.optString(it) }.filter { it.isNotBlank() }
            }
            UnifiedPrivacyConfig(
                phoneVisibility = aud("phoneVisibility", PrivacyAudience.CONTACTS),
                profilePhotoVisibility = aud("profilePhotoVisibility", PrivacyAudience.EVERYONE),
                callsAllowedFrom = aud("callsAllowedFrom", PrivacyAudience.EVERYONE),
                groupsAddAllowedFrom = aud("groupsAddAllowedFrom", PrivacyAudience.EVERYONE),
                storiesVisibility = aud("storiesVisibility", PrivacyAudience.EVERYONE),
                muteUnknownCallers = o.optBoolean("muteUnknownCallers", false),
                protectCallIp = o.optBoolean("protectCallIp", true),
                twoFactorEnabled = o.optBoolean("twoFactorEnabled", false),
                passkeyEnabled = o.optBoolean("passkeyEnabled", false),
                autoDeleteInactiveMonths = o.optInt("autoDeleteInactiveMonths", 0),
                hideMemberListInGroups = o.optBoolean("hideMemberListInGroups", false),
                blockedKeywords = strList("blockedKeywords"),
                closeFriendsUids = strList("closeFriendsUids")
            )
        } catch (_: Exception) {
            UnifiedPrivacyConfig()
        }
    }

    fun encodeProfileExtended(info: ProfileExtendedInfo): String = JSONObject().apply {
        put("work", info.work)
        put("education", info.education)
        put("city", info.city)
        put("websiteUrl", info.websiteUrl)
        put("profileSong", info.profileSong)
        put("highlights", JSONArray().apply { info.highlights.forEach { put(it) } })
        put("isPrivateAccount", info.isPrivateAccount)
        put("isProfessionalAccount", info.isProfessionalAccount)
        put("professionalCategory", info.professionalCategory)
    }.toString()

    fun decodeProfileExtended(raw: String): ProfileExtendedInfo {
        if (raw.isBlank()) return ProfileExtendedInfo()
        return try {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("highlights")
            val highlights = if (arr != null) {
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            } else {
                listOf("يومياتي", "مشاريع", "رحلات")
            }
            ProfileExtendedInfo(
                work = o.optString("work"),
                education = o.optString("education"),
                city = o.optString("city"),
                websiteUrl = o.optString("websiteUrl"),
                profileSong = o.optString("profileSong"),
                highlights = highlights,
                isPrivateAccount = o.optBoolean("isPrivateAccount", false),
                isProfessionalAccount = o.optBoolean("isProfessionalAccount", false),
                professionalCategory = o.optString("professionalCategory").ifBlank { "صانع محتوى" }
            )
        } catch (_: Exception) {
            ProfileExtendedInfo()
        }
    }

    fun defaultDevices(): List<ConnectedDeviceSession> = listOf(
        ConnectedDeviceSession(
            id = "dev_current",
            deviceName = android.os.Build.MODEL.ifBlank { "هاتف Android الحالي" },
            platform = "Android • أفق",
            location = "الجلسة الحالية",
            lastActiveLabel = "متصل الآن",
            isCurrent = true
        ),
        ConnectedDeviceSession(
            id = "dev_web",
            deviceName = "أفق ويب (Chrome)",
            platform = "Web • متصفح",
            location = "جلسة مرتبطة",
            lastActiveLabel = "نشط منذ ساعة",
            isCurrent = false
        )
    )

    fun encodeDevices(list: List<ConnectedDeviceSession>): String =
        JSONArray().apply {
            list.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("deviceName", d.deviceName)
                    put("platform", d.platform)
                    put("location", d.location)
                    put("lastActiveLabel", d.lastActiveLabel)
                    put("isCurrent", d.isCurrent)
                })
            }
        }.toString()

    fun decodeDevices(raw: String): List<ConnectedDeviceSession> {
        if (raw.isBlank()) return defaultDevices()
        return try {
            val arr = JSONArray(raw)
            val parsed = List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ConnectedDeviceSession(
                    id = o.optString("id"),
                    deviceName = o.optString("deviceName"),
                    platform = o.optString("platform"),
                    location = o.optString("location"),
                    lastActiveLabel = o.optString("lastActiveLabel"),
                    isCurrent = o.optBoolean("isCurrent", false)
                )
            }.filter { it.id.isNotBlank() && it.deviceName.isNotBlank() }
            parsed.ifEmpty { defaultDevices() }
        } catch (_: Exception) {
            defaultDevices()
        }
    }

    fun encodeEvents(list: List<SocialEventItem>): String =
        JSONArray().apply {
            list.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("dateLabel", e.dateLabel)
                    put("location", e.location)
                    put("organizerName", e.organizerName)
                    put("rsvpStatus", e.rsvpStatus)
                    put("attendeeCount", e.attendeeCount)
                })
            }
        }.toString()

    fun decodeEvents(raw: String): List<SocialEventItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SocialEventItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    dateLabel = o.optString("dateLabel"),
                    location = o.optString("location"),
                    organizerName = o.optString("organizerName"),
                    rsvpStatus = o.optString("rsvpStatus").ifBlank { "none" },
                    attendeeCount = o.optInt("attendeeCount", 1)
                )
            }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeMarketplace(list: List<MarketplaceItem>): String =
        JSONArray().apply {
            list.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("priceLabel", m.priceLabel)
                    put("city", m.city)
                    put("sellerName", m.sellerName)
                    put("category", m.category)
                    put("saved", m.saved)
                })
            }
        }.toString()

    fun decodeMarketplace(raw: String): List<MarketplaceItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                MarketplaceItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    priceLabel = o.optString("priceLabel"),
                    city = o.optString("city"),
                    sellerName = o.optString("sellerName"),
                    category = o.optString("category").ifBlank { "عام" },
                    saved = o.optBoolean("saved", false)
                )
            }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
