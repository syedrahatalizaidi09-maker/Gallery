package com.mygallery.app

import android.app.Application
import android.content.ContentValues
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.IntentSender
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mygallery.app.ui.screens.buildVideoPlayer
import com.mygallery.app.data.Album
import com.mygallery.app.data.FavoritesStore
import com.mygallery.app.data.MediaItem
import com.mygallery.app.data.MediaRepository
import com.mygallery.app.data.Story
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    private val resolver = app.contentResolver
    private val repo = MediaRepository(app)
    private val favStore = FavoritesStore(app)

    private val _media = MutableStateFlow<List<MediaItem>>(emptyList())
    val media: StateFlow<List<MediaItem>> = _media.asStateFlow()

    private val _trash = MutableStateFlow<List<MediaItem>>(emptyList())
    val trash: StateFlow<List<MediaItem>> = _trash.asStateFlow()

    private val _favorites = MutableStateFlow(favStore.load())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _gridColumns = MutableStateFlow(4)
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    val albums: StateFlow<List<Album>> =
        _media.map { buildAlbums(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val stories: StateFlow<List<Story>> =
        _media.map { buildStories(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Full-screen viewer kaun si list dikhaye. */
    var viewerItems by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var viewerStart by mutableIntStateOf(0)
        private set

    /** Viewer mein aakhri dekhi gayi photo: wapas aane par grid wahin scroll hota hai. */
    var returnToId by mutableStateOf<Long?>(null)

    /** Video player band hone par viewer is video par aa jaye. */
    var viewerJumpId by mutableStateOf<Long?>(null)

    /** Full-screen video player mein kaun si video chal rahi hai. */
    var playerItem by mutableStateOf<MediaItem?>(null)
        private set

    private val playerPrefs = app.getSharedPreferences("player", android.content.Context.MODE_PRIVATE)

    /** Screen par double-tap se kitne second aage/peeche (10 ya 30). */
    var doubleTapSeconds by mutableIntStateOf(playerPrefs.getInt("double_tap", 30))
        private set

    fun setDoubleTap(seconds: Int) {
        doubleTapSeconds = seconds
        playerPrefs.edit().putInt("double_tap", seconds).apply()
    }

    fun openPlayer(item: MediaItem) {
        playerItem = item
        // Wapas aane par viewer isi video se shuru ho
        val idx = viewerItems.indexOfFirst { it.id == item.id }
        if (idx >= 0) viewerStart = idx
    }

    // ---------- Ek hi video player poori app ke liye ----------
    // Viewer aur full video player dono yahi player use karte hain,
    // is liye swipe / back par baar baar naya player nahi banta (crash nahi hota)
    // aur "Open in video player" par video wahin se aage chalti hai.

    private var sharedPlayer: ExoPlayer? = null
    private var currentVideoId: Long? = null

    /** Full video player khula hai (viewer se player par jaate waqt video na ruke). */
    var fullPlayerOpen = false

    fun videoPlayer(): ExoPlayer =
        sharedPlayer ?: buildVideoPlayer(getApplication()).also { sharedPlayer = it }

    fun playVideo(item: MediaItem) {
        val p = videoPlayer()
        if (currentVideoId != item.id) {
            p.setMediaItem(androidx.media3.common.MediaItem.fromUri(item.uri))
            p.prepare()
            currentVideoId = item.id
        } else if (p.playbackState == Player.STATE_IDLE) {
            p.prepare()
        } else if (p.playbackState == Player.STATE_ENDED) {
            p.seekTo(0L)
        }
        p.playWhenReady = true
    }

    fun pauseVideo() {
        sharedPlayer?.pause()
    }

    /** Viewer band: player ko khali kar do taa ke grid ki previews ke liye jagah bane. */
    fun stopVideo() {
        sharedPlayer?.let {
            it.stop()
            it.clearMediaItems()
        }
        currentVideoId = null
    }

    private var started = false
    private var refreshJob: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleRefresh()
        }
    }

    fun start() {
        if (started) return
        started = true
        resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch { load() }
    }

    private fun scheduleRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(400)
            load()
        }
    }

    private suspend fun load() {
        _media.value = repo.loadMedia()
        _trash.value = repo.loadTrash()
        _loading.value = false
    }

    override fun onCleared() {
        resolver.unregisterContentObserver(observer)
        sharedPlayer?.release()
        sharedPlayer = null
    }

    // ---------- Grid ----------

    fun setGridColumns(n: Int) {
        _gridColumns.value = n.coerceIn(2, 7)
    }

    // ---------- Viewer ----------

    fun openViewer(items: List<MediaItem>, index: Int) {
        viewerItems = items
        viewerStart = index
        returnToId = null
    }

    /** Viewer band hote waqt: jis photo par the woh yaad rakho. */
    fun onViewerClosed(lastId: Long?) {
        returnToId = lastId
    }

    // ---------- Favourites ----------

    fun toggleFavorite(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val current = _favorites.value
        val updated = if (ids.all { it in current }) current - ids.toSet() else current + ids
        _favorites.value = updated
        favStore.save(updated)
    }

    // ---------- Delete / Recycle bin (Android system popup) ----------

    fun trashRequest(items: List<MediaItem>): IntentSender? = runCatching {
        if (items.isEmpty()) return null
        MediaStore.createTrashRequest(resolver, items.map { it.uri }, true).intentSender
    }.getOrNull()

    fun restoreRequest(items: List<MediaItem>): IntentSender? = runCatching {
        if (items.isEmpty()) return null
        MediaStore.createTrashRequest(resolver, items.map { it.uri }, false).intentSender
    }.getOrNull()

    /** Photos ko doosre album mein le jaane ki ijazat. */
    fun writeRequest(items: List<MediaItem>): IntentSender? = runCatching {
        if (items.isEmpty()) return null
        MediaStore.createWriteRequest(resolver, items.map { it.uri }).intentSender
    }.getOrNull()

    /** Album mein MOVE (asal file us folder mein chali jati hai). */
    fun moveItems(items: List<MediaItem>, relativePath: String, albumName: String) {
        val path = normalizePath(relativePath)
        viewModelScope.launch {
            val moved = withContext(Dispatchers.IO) {
                items.count { item ->
                    runCatching {
                        val values = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, path) }
                        resolver.update(item.uri, values, null, null) > 0
                    }.getOrDefault(false)
                }
            }
            toast(
                if (moved == items.size) "Moved ${plural(moved)} to $albumName"
                else "Moved ${plural(moved)} to $albumName. ${items.size - moved} couldn't be moved."
            )
            scheduleRefresh()
        }
    }

    /** Album mein COPY (nayi file banti hai, asal wahin rehti hai). */
    fun copyItems(items: List<MediaItem>, relativePath: String, albumName: String) {
        val path = normalizePath(relativePath)
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) { items.count { copyOne(it, path) } }
            toast(
                if (copied == items.size) "Copied ${plural(copied)} to $albumName"
                else "Copied ${plural(copied)} to $albumName. ${items.size - copied} couldn't be copied."
            )
            scheduleRefresh()
        }
    }

    private fun copyOne(item: MediaItem, path: String): Boolean {
        val collection = if (item.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val newUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return false
        return try {
            resolver.openInputStream(item.uri).use { input ->
                resolver.openOutputStream(newUri).use { output ->
                    if (input == null || output == null) error("stream")
                    input.copyTo(output)
                }
            }
            resolver.update(newUri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            runCatching { resolver.delete(newUri, null, null) }
            false
        }
    }

    private fun normalizePath(path: String): String = path.trim().trim('/') + "/"

    private fun plural(n: Int) = if (n == 1) "1 item" else "$n items"

    private fun toast(message: String) {
        Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()
    }

    fun deleteForeverRequest(items: List<MediaItem>): IntentSender? = runCatching {
        if (items.isEmpty()) return null
        MediaStore.createDeleteRequest(resolver, items.map { it.uri }).intentSender
    }.getOrNull()

    /** Delete hone ke baad list foran update karo. */
    fun onRemoved(ids: Set<Long>) {
        if (currentVideoId in ids) stopVideo()
        _media.value = _media.value.filterNot { it.id in ids }
        viewerItems = viewerItems.filterNot { it.id in ids }
        scheduleRefresh()
    }

    // ---------- Albums / Stories / Search ----------

    fun itemsFor(key: String, media: List<MediaItem>, favorites: Set<Long>): List<MediaItem> = when {
        key == KEY_FAVORITES -> media.filter { it.id in favorites }
        key == KEY_VIDEOS -> media.filter { it.isVideo }
        key.startsWith(STORY_PREFIX) -> {
            val month = key.removePrefix(STORY_PREFIX)
            media.filter { monthKey(it) == month }
        }
        else -> media.filter { it.bucketId == key }
    }

    fun search(media: List<MediaItem>, query: String): List<MediaItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val wantsVideos = q == "video" || q == "videos"
        return media.filter { item ->
            (wantsVideos && item.isVideo) ||
                item.name.lowercase().contains(q) ||
                item.bucketName.lowercase().contains(q) ||
                searchDate(item).contains(q)
        }
    }

    private fun searchDate(item: MediaItem): String =
        Instant.ofEpochMilli(item.dateTaken).atZone(ZoneId.systemDefault())
            .format(SEARCH_DATE).lowercase()

    private fun buildAlbums(items: List<MediaItem>): List<Album> =
        items.groupBy { it.bucketId }
            .map { (id, list) -> Album(id, list.first().bucketName, list.first(), list.size, list.first().relativePath) }
            .sortedWith(compareBy<Album> { albumRank(it.name) }.thenByDescending { it.cover.dateTaken })

    private fun albumRank(name: String): Int = when (name.lowercase()) {
        "camera" -> 0
        "screenshots" -> 1
        "screen recordings", "screenrecorder" -> 2
        "download", "downloads" -> 3
        else -> 4
    }

    private fun buildStories(items: List<MediaItem>): List<Story> =
        items.groupBy { monthKey(it) }.map { (month, list) ->
            Story(
                key = STORY_PREFIX + month,
                title = YearMonth.parse(month).format(MONTH_TITLE),
                cover = list.first(),
                count = list.size
            )
        }

    private fun monthKey(item: MediaItem): String =
        YearMonth.from(Instant.ofEpochMilli(item.dateTaken).atZone(ZoneId.systemDefault())).toString()

    companion object {
        const val KEY_FAVORITES = "fav"
        const val KEY_VIDEOS = "videos"
        const val STORY_PREFIX = "story_"
        private val MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
        private val SEARCH_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy EEEE", Locale.ENGLISH)
    }
}
