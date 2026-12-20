package com.nuvio.tv.core.downloads

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.database.Cursor
import com.nuvio.tv.core.debrid.DirectDebridPlayableResult
import com.nuvio.tv.core.debrid.DirectDebridResolver
import com.nuvio.tv.core.profile.ProtectedProfilePreferences
import com.nuvio.tv.domain.model.Stream
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

data class CatalogDownload(
    val id: Long,
    val title: String,
    val contentId: String,
    val contentType: String,
    val contentName: String,
    val videoId: String,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String,
    val poster: String?,
    val status: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val uri: Uri?
)

@Singleton
class CatalogDownloads @Inject constructor(
    @ApplicationContext private val context: Context,
    private val directDebrid: DirectDebridResolver
) {
    private val manager = context.getSystemService(DownloadManager::class.java)
    private val store = ProtectedProfilePreferences(
        context,
        "catalog_offline_downloads",
        "com.nuvio.tv.catalogdownloads.v1"
    )

    suspend fun enqueue(
        profileId: Int,
        stream: Stream,
        title: String,
        contentId: String,
        contentType: String,
        contentName: String,
        videoId: String,
        season: Int?,
        episode: Int?,
        episodeTitle: String,
        poster: String?
    ): String? {
        val source = try {
            downloadableUrl(stream, season, episode)
        } catch (error: CancellationException) {
            throw error
        } catch (_: RuntimeException) {
            return "Could not resolve this source for download."
        } ?: return "This source cannot be downloaded."
        val target = source.toHttpUrlOrNull()?.takeIf { it.isDownloadable() } ?: return "This source is not a downloadable video file."
        val requestUrl = target.newBuilder().username("").password("").fragment(null).build()
        val headers = safeHeaders(stream.behaviorHints?.proxyHeaders?.request.orEmpty()).toMutableMap()
        if ((target.username.isNotEmpty() || target.password.isNotEmpty()) &&
            headers.keys.none { it.equals("Authorization", ignoreCase = true) }
        ) {
            headers["Authorization"] = Credentials.basic(target.username, target.password, Charsets.UTF_8)
        }

        return try {
            val request = DownloadManager.Request(Uri.parse(requestUrl.toString()))
                .setTitle(title)
                .setDescription(context.getString(com.nuvio.tv.R.string.nav_downloads))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_DOWNLOADS,
                    "Nuvio/${fileName(title, requestUrl.encodedPath, UUID.randomUUID().toString().take(8))}"
                )
            headers.forEach { (name, value) -> request.addRequestHeader(name, value) }

            val id = manager.enqueue(request)
            val record = JSONObject()
                .put("id", id)
                .put("title", title)
                .put("contentId", contentId)
                .put("contentType", contentType)
                .put("contentName", contentName)
                .put("videoId", videoId)
                .put("season", season ?: JSONObject.NULL)
                .put("episode", episode ?: JSONObject.NULL)
                .put("episodeTitle", episodeTitle)
                .put("poster", poster ?: JSONObject.NULL)
                .put("url", requestUrl.toString())
                .put("headers", JSONObject(headers))
            try {
                edit(profileId) { it.put(id.toString(), record) }
            } catch (error: RuntimeException) {
                manager.remove(id)
                throw error
            }
            null
        } catch (error: CancellationException) {
            throw error
        } catch (_: RuntimeException) {
            "Could not start this download."
        }
    }

    fun entries(profileId: Int): List<CatalogDownload> {
        val records = read(profileId)
        return records.keys().asSequence().mapNotNull { key ->
            val record = records.optJSONObject(key) ?: return@mapNotNull null
            val id = record.optLong("id", -1L).takeIf { it >= 0L } ?: return@mapNotNull null
            val query = DownloadManager.Query().setFilterById(id)
            val cursor = manager.query(query)
            cursor.useOrNull { row ->
                if (!row.moveToFirst()) return@useOrNull null
                val statusIndex = row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
                val downloadedIndex = row.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIndex = row.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val status = row.getInt(statusIndex)
                CatalogDownload(
                    id = id,
                    title = record.optString("title"),
                    contentId = record.optString("contentId"),
                    contentType = record.optString("contentType"),
                    contentName = record.optString("contentName"),
                    videoId = record.optString("videoId"),
                    season = record.intOrNull("season"),
                    episode = record.intOrNull("episode"),
                    episodeTitle = record.optString("episodeTitle"),
                    poster = record.optString("poster").takeIf(String::isNotBlank),
                    status = status,
                    downloadedBytes = row.getLong(downloadedIndex),
                    totalBytes = row.getLong(totalIndex),
                    uri = if (status == DownloadManager.STATUS_SUCCESSFUL) manager.getUriForDownloadedFile(id) else null
                )
            }
        }.filterNotNull().sortedByDescending { it.id }.toList()
    }

    fun retry(profileId: Int, id: Long): String? {
        val record = read(profileId).optJSONObject(id.toString()) ?: return "Download not found."
        val url = record.optString("url").toHttpUrlOrNull()?.takeIf { it.isDownloadable() }
            ?: return "The saved download link is no longer valid."
        val headers = record.optJSONObject("headers").toStringMap()
        return try {
            val request = DownloadManager.Request(Uri.parse(url.toString()))
                .setTitle(record.optString("title"))
                .setDescription(context.getString(com.nuvio.tv.R.string.nav_downloads))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_DOWNLOADS,
                    "Nuvio/${fileName(record.optString("title"), url.encodedPath, UUID.randomUUID().toString().take(8))}"
                )
            headers.forEach { (name, value) -> request.addRequestHeader(name, value) }
            val newId = manager.enqueue(request)
            edit(profileId) {
                it.remove(id.toString())
                it.put(newId.toString(), JSONObject(record.toString()).put("id", newId))
            }
            null
        } catch (_: RuntimeException) {
            "Could not restart this download."
        }
    }

    fun remove(profileId: Int, id: Long) {
        manager.remove(id)
        edit(profileId) { it.remove(id.toString()) }
    }

    private suspend fun downloadableUrl(stream: Stream, season: Int?, episode: Int?): String? {
        if (stream.isYouTube() || stream.isUsenet() || stream.isExternal() || stream.serverTarget != null) return null
        stream.getStreamUrl()?.let { return it }
        if (!stream.needsLocalDebridResolve() && !stream.isDirectDebrid()) return null
        return (directDebrid.resolveToPlayableStream(stream, season, episode, forceRefresh = true)
            as? DirectDebridPlayableResult.Success)?.stream?.getStreamUrl()
    }

    private fun read(profileId: Int): JSONObject =
        store.read(profileId)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

    private fun edit(profileId: Int, action: (JSONObject) -> Unit) {
        val value = read(profileId)
        action(value)
        store.write(profileId, value.toString())
    }

    private fun fileName(title: String, path: String, suffix: String): String {
        val extension = path.substringAfterLast('.', "")
            .takeIf { it.matches(Regex("[A-Za-z0-9]{2,5}")) }
            ?: "mp4"
        val safe = title.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]+"), "_")
            .trim('_', '.', '-')
            .take(80)
            .ifBlank { "video" }
        return "$safe-$suffix.$extension"
    }

    private fun HttpUrl.isDownloadable(): Boolean =
        (scheme == "http" || scheme == "https") &&
            host != "localhost" && !host.endsWith(".localhost") &&
            !host.startsWith("127.") && host != "::1" && host != "0.0.0.0" &&
            !encodedPath.substringAfterLast('/').substringAfterLast('.', "").equals("m3u8", true) &&
            !encodedPath.substringAfterLast('/').substringAfterLast('.', "").equals("mpd", true) &&
            listOf("youtube.com", "youtube-nocookie.com", "youtu.be").none { host == it || host.endsWith(".$it") }

    private fun safeHeaders(headers: Map<String, String>): Map<String, String> {
        val allowed = setOf(
            "accept", "accept-language", "authorization", "cookie", "origin", "referer",
            "user-agent", "x-api-key", "x-auth-token", "x-device-id", "x-token"
        )
        return headers.entries.mapNotNull { (name, value) ->
            val cleanName = name.trim()
            val cleanValue = value.trim()
            if (
                cleanName.lowercase(Locale.ROOT) in allowed &&
                cleanValue.isNotBlank() &&
                cleanValue.none { it == '\r' || it == '\n' }
            ) {
                cleanName to cleanValue
            } else {
                null
            }
        }.toMap()
    }

    private fun JSONObject.intOrNull(name: String): Int? =
        if (isNull(name)) null else optInt(name).takeIf { it != 0 || opt(name) == 0 }

    private fun JSONObject?.toStringMap(): Map<String, String> {
        val value = this ?: return emptyMap()
        return value.keys().asSequence().mapNotNull { key ->
            value.optString(key).takeIf(String::isNotBlank)?.let { key to it }
        }.toMap()
    }

    private inline fun <T> Cursor?.useOrNull(block: (Cursor) -> T?): T? {
        if (this == null) return null
        return use { block(it) }
    }
}
