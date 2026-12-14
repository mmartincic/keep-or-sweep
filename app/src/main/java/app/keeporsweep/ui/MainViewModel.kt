package app.keeporsweep.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.keeporsweep.KeepOrSweepApp
import app.keeporsweep.data.Album
import app.keeporsweep.data.ApiException
import app.keeporsweep.data.Asset
import app.keeporsweep.data.ImmichApi
import app.keeporsweep.data.MonthBucket
import app.keeporsweep.data.Session
import app.keeporsweep.data.SessionMode
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = (app as KeepOrSweepApp).store
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.IO.limitedParallelism(1)

    // ---- Connection ----
    var api by mutableStateOf(store.api()); private set
    var serverUrl by mutableStateOf(store.serverUrl); private set
    var apiKey by mutableStateOf(store.apiKey); private set
    var userName by mutableStateOf(store.userName); private set

    /** Verifies the credentials and saves them. Returns an error message, or null on success. */
    suspend fun connect(url: String, key: String): String? {
        if (url.isBlank()) return "Enter your server URL"
        if (key.isBlank()) return "Enter an API key"
        val candidate = ImmichApi(ImmichApi.normalizeUrl(url), key.trim())
        return try {
            val me = candidate.me()
            store.serverUrl = url.trim(); store.apiKey = key.trim(); store.userName = me
            serverUrl = store.serverUrl; apiKey = store.apiKey; userName = me
            if (api?.baseUrl != candidate.baseUrl || api?.apiKey != candidate.apiKey) endSession()
            api = candidate
            albums = emptyList(); months = emptyList()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            friendly(e)
        }
    }

    fun logout() {
        endSession()
        store.apiKey = ""; store.userName = ""
        apiKey = ""; userName = ""
        api = null
        albums = emptyList(); months = emptyList()
    }

    // ---- Settings ----
    var rememberKept by mutableStateOf(store.rememberKept); private set
    var keptCount by mutableIntStateOf(store.kept.size); private set

    fun updateRememberKept(v: Boolean) { store.rememberKept = v; rememberKept = v }
    fun forgetKept() { store.clearKept(); keptCount = 0 }

    // ---- Trash ----
    val trash = mutableStateListOf<Asset>().apply { addAll(store.loadTrash()) }
    var deleting by mutableStateOf(false); private set

    private fun persistTrash() {
        val snapshot = trash.toList()
        viewModelScope.launch(io) { store.saveTrash(snapshot) }
    }

    fun restore(ids: Set<String>) {
        trash.removeAll { it.id in ids }
        persistTrash()
    }

    /** Moves the given trash items (or all) to Immich's trash. Returns a message for the user. */
    suspend fun deleteFromImmich(ids: Set<String>?): String {
        val api = api ?: return "Not connected"
        val targets = trash.filter { ids == null || it.id in ids }.map { it.id }
        if (targets.isEmpty()) return "Nothing to delete"
        deleting = true
        var done = 0
        try {
            for (chunk in targets.chunked(200)) {
                api.trashAssets(chunk)
                done += chunk.size
                val set = chunk.toHashSet()
                trash.removeAll { it.id in set }
                persistTrash()
            }
            return "Moved $done ${if (done == 1) "item" else "items"} to the Immich trash"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return (if (done > 0) "Deleted $done, then failed: " else "Delete failed: ") + friendly(e)
        } finally {
            deleting = false
        }
    }

    // ---- Session setup data ----
    var albums by mutableStateOf<List<Album>>(emptyList()); private set
    var months by mutableStateOf<List<MonthBucket>>(emptyList()); private set
    var setupError by mutableStateOf<String?>(null); private set
    var setupLoading by mutableStateOf(false); private set

    fun loadAlbums() = loadSetup { albums = it.albums() }
    fun loadMonths() = loadSetup { months = it.months() }

    private fun loadSetup(block: suspend (ImmichApi) -> Unit) {
        val api = api ?: return
        viewModelScope.launch {
            setupLoading = true; setupError = null
            try { block(api) } catch (e: CancellationException) { throw e } catch (e: Exception) { setupError = friendly(e) }
            setupLoading = false
        }
    }

    // ---- Swiping session ----
    var session by mutableStateOf<Session?>(null); private set
    val queue = mutableStateListOf<Asset>()
    var loading by mutableStateOf(false); private set
    var exhausted by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var reviewed by mutableIntStateOf(0); private set
    var swept by mutableIntStateOf(0); private set
    var canUndo by mutableStateOf(false); private set
    var muted by mutableStateOf(true)

    private data class Decision(val asset: Asset, val keep: Boolean)
    private val history = ArrayDeque<Decision>()
    private val seen = HashSet<String>()
    private var nextPage: ImmichApi.PageToken? = ImmichApi.PageToken.FIRST
    private var albumAssets: List<Asset>? = null
    private var albumIndex = 0
    private var randomMisses = 0
    private var fetchJob: Job? = null

    fun startSession(s: Session) {
        endSession()
        session = s
        ensureQueue()
    }

    fun endSession() {
        fetchJob?.cancel()
        session = null
        queue.clear(); history.clear(); seen.clear()
        nextPage = ImmichApi.PageToken.FIRST; albumAssets = null; albumIndex = 0; randomMisses = 0
        loading = false; exhausted = false; error = null
        reviewed = 0; swept = 0; canUndo = false
    }

    fun retry() { error = null; ensureQueue() }

    fun decide(asset: Asset, keep: Boolean) {
        if (queue.firstOrNull()?.id != asset.id) return
        queue.removeAt(0)
        if (keep) {
            if (rememberKept) { store.addKept(asset.id); keptCount = store.kept.size }
        } else {
            trash.add(0, asset); persistTrash(); swept++
        }
        reviewed++
        history.addLast(Decision(asset, keep))
        if (history.size > 50) history.removeFirst()
        canUndo = true
        ensureQueue()
    }

    fun undo() {
        val d = history.removeLastOrNull() ?: return
        if (d.keep) {
            store.removeKept(d.asset.id); keptCount = store.kept.size
        } else {
            trash.removeAll { it.id == d.asset.id }; persistTrash(); swept--
        }
        reviewed--
        queue.add(0, d.asset)
        canUndo = history.isNotEmpty()
    }

    private fun eligible(a: Asset): Boolean {
        val filter = session?.filter?.apiType
        return a.visible &&
            (filter == null || (filter == "VIDEO") == a.isVideo) &&
            a.id !in seen &&
            !(rememberKept && a.id in store.kept)
    }

    private fun accept(items: List<Asset>): Int {
        val trashIds = trash.mapTo(HashSet()) { it.id }
        val fresh = items.filter { it.id !in trashIds && eligible(it) }
        fresh.forEach { seen += it.id }
        queue.addAll(fresh)
        prefetch(fresh)
        return fresh.size
    }

    private fun prefetch(items: List<Asset>) {
        val api = api ?: return
        val ctx = getApplication<Application>()
        items.take(6).forEach {
            ctx.imageLoader.enqueue(ImageRequest.Builder(ctx).data(api.previewUrl(it.id)).build())
        }
    }

    private fun ensureQueue() {
        if (session == null || exhausted || error != null || fetchJob?.isActive == true || queue.size >= 8) return
        fetchJob = viewModelScope.launch {
            loading = true
            try {
                fetchMore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                loading = false
            }
            if (error == null && !exhausted && queue.size < 8) {
                fetchJob = null
                ensureQueue()
            }
        }
    }

    private suspend fun fetchMore() {
        val api = api ?: return
        val s = session ?: return
        when (s.mode) {
            SessionMode.RANDOM -> {
                val added = accept(api.random(60, s.filter.apiType))
                if (added == 0) { if (++randomMisses >= 6) exhausted = true } else randomMisses = 0
            }
            SessionMode.ALBUM -> {
                val all = albumAssets ?: api.albumAssets(s.album!!).also { albumAssets = it }
                var added = 0
                while (added < 20 && albumIndex < all.size) {
                    val end = minOf(albumIndex + 50, all.size)
                    added += accept(all.subList(albumIndex, end))
                    albumIndex = end
                }
                if (albumIndex >= all.size) exhausted = true
            }
            else -> {
                val range = s.month?.let { ImmichApi.monthRange(it) }
                val order = if (s.mode == SessionMode.NEWEST) "desc" else "asc"
                var added = 0
                var rounds = 0
                while (added < 15 && rounds < 10) {
                    val page = nextPage ?: break
                    val p = api.search(page, 100, order, s.filter.apiType, range?.first, range?.second)
                    added += accept(p.items)
                    nextPage = p.next
                    rounds++
                }
                if (nextPage == null) exhausted = true
            }
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is ApiException -> e.message ?: "Server error"
        is java.net.UnknownHostException -> "Server not found – check the URL"
        is java.net.ConnectException -> "Could not connect to the server"
        is java.net.SocketTimeoutException -> "The server took too long to respond"
        is javax.net.ssl.SSLException -> "Secure connection failed (${e.message})"
        is IOException -> e.message ?: "Network error"
        is IllegalArgumentException -> "Invalid server URL"
        is org.json.JSONException -> "Unexpected response – is this an Immich server?"
        else -> e.message ?: e.javaClass.simpleName
    }
}
