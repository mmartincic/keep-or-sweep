package app.keeporsweep.data

import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Asset(
    val id: String,
    val isVideo: Boolean,
    val fileName: String,
    /** Immich `localDateTime`: wall-clock time where the photo was taken, encoded with a Z suffix. */
    val takenAt: String?,
    val duration: String?,
    val city: String?,
    val country: String?,
    val visible: Boolean = true,
) {
    val localTime: LocalDateTime?
        get() = takenAt?.let { runCatching { OffsetDateTime.parse(it).toLocalDateTime() }.getOrNull() }

    val dateLabel: String
        get() = localTime?.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy • HH:mm", Locale.getDefault())) ?: ""

    val locationLabel: String?
        get() = listOfNotNull(city?.takeIf { it.isNotBlank() }, country?.takeIf { it.isNotBlank() })
            .joinToString(", ").ifBlank { null }

    /** "0:01:23.456000" -> "1:23" */
    val durationLabel: String?
        get() {
            val d = duration ?: return null
            val parts = d.split(":")
            if (parts.size != 3) return null
            val h = parts[0].toIntOrNull() ?: 0
            val m = parts[1].toIntOrNull() ?: 0
            val s = parts[2].substringBefore('.').toIntOrNull() ?: 0
            if (h == 0 && m == 0 && s == 0) return null
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("isVideo", isVideo); put("fileName", fileName)
        put("takenAt", takenAt); put("duration", duration); put("city", city); put("country", country)
    }

    companion object {
        fun fromLocalJson(o: JSONObject) = Asset(
            id = o.getString("id"),
            isVideo = o.optBoolean("isVideo"),
            fileName = o.optString("fileName"),
            takenAt = o.optStringOrNull("takenAt"),
            duration = o.optStringOrNull("duration"),
            city = o.optStringOrNull("city"),
            country = o.optStringOrNull("country"),
        )

        /** Parses an Immich AssetResponseDto. */
        fun fromApi(o: JSONObject): Asset {
            val exif = o.optJSONObject("exifInfo")
            val visibility = o.optStringOrNull("visibility")
            val visible = o.optBoolean("isVisible", true) &&
                visibility != "hidden" && visibility != "locked" &&
                !o.optBoolean("isTrashed", false)
            return Asset(
                id = o.getString("id"),
                isVideo = o.optString("type") == "VIDEO",
                fileName = o.optString("originalFileName"),
                takenAt = o.optStringOrNull("localDateTime") ?: o.optStringOrNull("fileCreatedAt"),
                duration = o.optStringOrNull("duration"),
                city = exif?.optStringOrNull("city"),
                country = exif?.optStringOrNull("country"),
                visible = visible,
            )
        }
    }
}

data class Album(val id: String, val name: String, val count: Int, val thumbnailId: String?)

/** A month in the library, [key] = "2024-05". */
data class MonthBucket(val key: String, val count: Int) {
    val year: Int get() = key.substring(0, 4).toInt()
    val month: Int get() = key.substring(5, 7).toInt()
    val label: String
        get() = java.time.YearMonth.of(year, month)
            .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}

enum class SessionMode(val title: String, val description: String) {
    RANDOM("Random", "Shuffle through your whole library"),
    OLDEST("Oldest first", "Start from the very beginning"),
    NEWEST("Newest first", "Start with your latest uploads"),
    MONTH("A specific month", "Clean up one month at a time"),
    ALBUM("An album", "Go through a single album"),
}

enum class MediaFilter(val label: String, val apiType: String?) {
    ALL("All", null), PHOTOS("Photos", "IMAGE"), VIDEOS("Videos", "VIDEO")
}

data class Session(
    val mode: SessionMode,
    val filter: MediaFilter,
    val month: MonthBucket? = null,
    val album: Album? = null,
) {
    val label: String
        get() = when (mode) {
            SessionMode.MONTH -> month?.label ?: mode.title
            SessionMode.ALBUM -> album?.name ?: mode.title
            else -> mode.title
        }
}

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
