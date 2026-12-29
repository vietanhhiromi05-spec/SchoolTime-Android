package com.schooltime.app.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class InAppAnnouncement(
    val id: String,
    val title: String,
    val message: String,
    val actionUrl: String = "",
    val badge: String = "Thông báo",
    val date: String = ""
)

/**
 * Hệ thống thông báo chung trong ứng dụng (không dùng Firebase / SDK theo dõi).
 *
 * Cách dùng trên GitHub:
 * 1. Tạo file `announcement.json` (hỗ trợ cả 1 object {...} hoặc danh sách [{...}, {...}]).
 * 2. Dán link Raw GitHub (HTTPS) vào ANNOUNCEMENT_JSON_URL bên dưới.
 * 3. Mỗi thông báo có `id` riêng. Khi người dùng chọn "Không hiện lại", ID đó được lưu
 *    vào tập hợp `dismissed_announcement_ids` nên không bao giờ hiện trùng lại.
 */
object AppAnnouncementChecker {
    const val ANNOUNCEMENT_JSON_URL: String =
        "https://raw.githubusercontent.com/vietanhhiromi05-spec/SchoolTime-Updates/main/announcement.json"

    private const val PREFS_NAME = "schooltime_announcement_prefs"
    private const val KEY_DISMISSED_IDS = "dismissed_announcement_ids"
    private const val KEY_LEGACY_LAST_SEEN_ID = "last_seen_announcement_id"
    private const val MAX_RESPONSE_BYTES = 128 * 1024
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchUnseenAnnouncement(context: Context): InAppAnnouncement? = withContext(Dispatchers.IO) {
        val urlStr = ANNOUNCEMENT_JSON_URL.trim()
        if (urlStr.isBlank() || !urlStr.startsWith("https://")) return@withContext null

        val dismissedIds = getDismissedIds(context)
        var conn: HttpURLConnection? = null
        try {
            val sep = if (urlStr.contains("?")) "&" else "?"
            val freshUrl = "$urlStr${sep}t=${System.currentTimeMillis()}"
            conn = (URL(freshUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                defaultUseCaches = false
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = readBoundedText(conn.inputStream, MAX_RESPONSE_BYTES) ?: return@withContext null
            parseFirstUnseenAnnouncement(body, dismissedIds)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseFirstUnseenAnnouncement(
        rawJson: String,
        dismissedIds: Set<String>
    ): InAppAnnouncement? {
        val element = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null
        val objects = when (element) {
            is JsonArray -> element.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf(element)
            else -> emptyList()
        }
        for (obj in objects) {
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val message = obj["message"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (id.isBlank() || title.isBlank() || message.isBlank()) continue
            if (dismissedIds.contains(id)) continue

            val actionUrl = obj["actionUrl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val badge = obj["badge"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "Thông báo" }
            val date = obj["date"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            return InAppAnnouncement(
                id = id,
                title = title,
                message = message,
                actionUrl = actionUrl,
                badge = badge,
                date = date
            )
        }
        return null
    }

    fun getDismissedIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val legacy = prefs.getString(KEY_LEGACY_LAST_SEEN_ID, null)?.trim().orEmpty()
        if (legacy.isNotBlank()) result.add(legacy)
        return result
    }

    fun markDismissedForever(context: Context, announcementId: String) {
        val cleanId = announcementId.trim()
        if (cleanId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        updated.add(cleanId)
        prefs.edit().putStringSet(KEY_DISMISSED_IDS, updated).apply()
    }

    fun markSeen(context: Context, announcementId: String) {
        markDismissedForever(context, announcementId)
    }

    private fun readBoundedText(input: InputStream, maxBytes: Int): String? {
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val n = stream.read(buf)
                if (n == -1) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
