package app.keeporsweep.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, message: String) : Exception(message)

class ImmichApi(val baseUrl: String, val apiKey: String) {

    private val json = "application/json".toMediaType()

    fun previewUrl(id: String) = "$baseUrl/assets/$id/thumbnail?size=preview"
    fun thumbnailUrl(id: String) = "$baseUrl/assets/$id/thumbnail?size=thumbnail"
    fun videoUrl(id: String) = "$baseUrl/assets/$id/video/playback"

    private fun req(path: String) = Request.Builder().url(baseUrl + path)
        .header("x-api-key", apiKey).header("Accept", "application/json")

    private suspend fun exec(request: Request): String = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ApiException(r.code, errorMessage(r.code, body))
            body
        }
    }

    private fun errorMessage(code: Int, body: String): String {
        val serverMsg = runCatching {
            val o = JSONObject(body)
            o.optJSONArray("message")?.let { arr -> (0 until arr.length()).joinToString { arr.getString(it) } }
                ?: o.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return when (code) {
            401 -> "Invalid API key"
            403 -> "Permission denied" + (serverMsg?.let { ": $it" } ?: ". Check the API key's permissions.")
            404 -> serverMsg ?: "Not found – is this an Immich server URL?"
            else -> serverMsg ?: "Server error ($code)"
        }
    }

    private suspend fun get(path: String) = exec(req(path).get().build())
    private suspend fun post(path: String, body: JSONObject) =
        exec(req(path).post(body.toString().toRequestBody(json)).build())

    /** Returns "Name (email)" of the API key's owner. */
    suspend fun me(): String {
        val o = JSONObject(get("/users/me"))
        val name = o.optString("name")
        val email = o.optString("email")
        return if (name.isNotBlank()) "$name ($email)" else email
    }

    /** Next-page token: old servers use page numbers, Immich >= 3.2 may hand out a cursor instead. */
    data class PageToken(val page: Int?, val cursor: String?) {
        companion object { val FIRST = PageToken(1, null) }
    }

    data class Page(val items: List<Asset>, val next: PageToken?)

    suspend fun search(
        token: PageToken,
        size: Int,
        order: String,
        type: String?,
        takenAfter: String? = null,
        takenBefore: String? = null,
        albumId: String? = null,
    ): Page {
        val body = JSONObject().apply {
            if (token.cursor != null) put("cursor", token.cursor) else put("page", token.page ?: 1)
            put("size", size); put("order", order); put("withExif", true)
            type?.let { put("type", it) }
            takenAfter?.let { put("takenAfter", it) }
            takenBefore?.let { put("takenBefore", it) }
            albumId?.let { put("albumIds", JSONArray().put(it)) }
        }
        val assets = JSONObject(post("/search/metadata", body)).getJSONObject("assets")
        val items = assets.getJSONArray("items").map { Asset.fromApi(it) }
        val nextPage = assets.optStringOrNull("nextPage")?.toIntOrNull()
        val nextCursor = assets.optStringOrNull("nextCursor")
        val next = when {
            nextPage != null -> PageToken(nextPage, null)
            nextCursor != null -> PageToken(null, nextCursor)
            else -> null
        }
        return Page(items, next)
    }

    suspend fun random(size: Int, type: String?): List<Asset> {
        val body = JSONObject().apply {
            put("size", size); put("withExif", true)
            type?.let { put("type", it) }
        }
        return JSONArray(post("/search/random", body)).map { Asset.fromApi(it) }
    }

    suspend fun albums(): List<Album> {
        val seen = HashSet<String>()
        val out = ArrayList<Album>()
        for (path in listOf("/albums")) {
            val result = runCatching { JSONArray(get(path)) }
            if (result.isFailure && path == "/albums") throw result.exceptionOrNull()!!
            val arr = result.getOrNull() ?: continue
            arr.map { it }.forEach { o ->
                val id = o.getString("id")
                if (seen.add(id)) out += Album(
                    id, o.optString("albumName"), o.optInt("assetCount"),
                    o.optStringOrNull("albumThumbnailAssetId"),
                )
            }
        }
        return out.sortedBy { it.name.lowercase() }
    }

    /** All assets in an album, oldest first. */
    suspend fun albumAssets(album: Album): List<Asset> {
        val o = JSONObject(get("/albums/${album.id}"))
        val list = o.optJSONArray("assets")?.map { Asset.fromApi(it) }.orEmpty()
        if (list.isNotEmpty() || album.count == 0) return list.sortedBy { it.takenAt ?: "" }
        // Newer servers (v2+) no longer embed assets in the album response: page through search instead.
        val out = ArrayList<Asset>()
        var token: PageToken? = PageToken.FIRST
        while (token != null) {
            val p = search(token, 500, "asc", null, albumId = album.id)
            out += p.items
            token = p.next
        }
        return out
    }

    /** Months that contain assets, newest first. */
    suspend fun months(): List<MonthBucket> {
        val raw = runCatching { get("/timeline/buckets?size=MONTH") }.getOrElse { get("/timeline/buckets") }
        return JSONArray(raw).map { o -> MonthBucket(o.getString("timeBucket").take(7), o.optInt("count")) }
            .filter { it.key.length == 7 }
            .sortedByDescending { it.key }
    }

    /** Moves assets to Immich's trash (force = false), so they stay restorable there. */
    suspend fun trashAssets(ids: List<String>) {
        val body = JSONObject().apply { put("ids", JSONArray(ids)); put("force", false) }
        exec(req("/assets").delete(body.toString().toRequestBody(json)).build())
    }

    companion object {
        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        /** "photos.example.com" -> "https://photos.example.com/api" */
        fun normalizeUrl(input: String): String {
            var u = input.trim().trimEnd('/')
            if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) u = "https://$u"
            if (!u.endsWith("/api")) u += "/api"
            return u
        }

        fun monthRange(m: MonthBucket): Pair<String, String> {
            val start = LocalDate.of(m.year, m.month, 1)
            val end = start.plusMonths(1)
            return start.atStartOfDay().toInstant(ZoneOffset.UTC).toString() to
                end.atStartOfDay().toInstant(ZoneOffset.UTC).toString()
        }
    }
}

private inline fun <T> JSONArray.map(f: (JSONObject) -> T): List<T> =
    (0 until length()).map { f(getJSONObject(it)) }
