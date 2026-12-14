package app.keeporsweep.data

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Settings (SharedPreferences) plus the app's own trash and "kept" memory (files). */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val trashFile = File(context.filesDir, "trash.json")
    private val keptFile = File(context.filesDir, "kept.txt")

    var serverUrl: String
        get() = prefs.getString("serverUrl", "") ?: ""
        set(v) = prefs.edit().putString("serverUrl", v).apply()
    var apiKey: String
        get() = prefs.getString("apiKey", "") ?: ""
        set(v) = prefs.edit().putString("apiKey", v).apply()
    var userName: String
        get() = prefs.getString("userName", "") ?: ""
        set(v) = prefs.edit().putString("userName", v).apply()
    var rememberKept: Boolean
        get() = prefs.getBoolean("rememberKept", true)
        set(v) = prefs.edit().putBoolean("rememberKept", v).apply()

    fun api(): ImmichApi? =
        if (serverUrl.isNotBlank() && apiKey.isNotBlank()) ImmichApi(ImmichApi.normalizeUrl(serverUrl), apiKey) else null

    // ---- Trash ----
    fun loadTrash(): List<Asset> = runCatching {
        val arr = JSONArray(trashFile.readText())
        (0 until arr.length()).map { Asset.fromLocalJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    @Synchronized
    fun saveTrash(items: List<Asset>) {
        val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
        val tmp = File(trashFile.path + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(trashFile)
    }

    // ---- Kept ----
    val kept: MutableSet<String> = runCatching { keptFile.readLines().filter { it.isNotBlank() } }
        .getOrDefault(emptyList()).toHashSet()

    @Synchronized
    fun addKept(id: String) {
        if (kept.add(id)) keptFile.appendText("$id\n")
    }

    @Synchronized
    fun removeKept(id: String) {
        if (kept.remove(id)) keptFile.writeText(kept.joinToString("\n", postfix = "\n"))
    }

    @Synchronized
    fun clearKept() {
        kept.clear(); keptFile.delete()
    }
}
