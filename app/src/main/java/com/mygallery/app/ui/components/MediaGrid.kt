package com.mygallery.app.ui.components

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import android.view.TextureView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mygallery.app.data.MediaItem
import kotlinx.coroutines.delay

/** Ek waqt mein zyada se zyada itni videos grid mein chalengi. */
private const val MAX_PREVIEWS = 3

private sealed interface GridRow {
    val key: Any
}

private data class HeaderRow(val title: String, val groupKey: String, val ids: List<Long>) : GridRow {
    override val key: Any get() = "h_$groupKey"
}

private data class CellRow(val item: MediaItem, val index: Int) : GridRow {
    override val key: Any get() = item.id
}

/** Itne ya zyada columns par grid mahine (Month view) ke hisaab se. */
private const val MONTH_VIEW_COLUMNS = 6

private val monthTitle = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.getDefault())

private fun buildRows(items: List<MediaItem>, grouped: Boolean, byMonth: Boolean): List<GridRow> {
    if (!grouped) return items.mapIndexed { i, item -> CellRow(item, i) }
    val rows = ArrayList<GridRow>(items.size + 64)
    fun groupOf(item: MediaItem): String {
        val d = localDate(item.dateTaken)
        return if (byMonth) "m_${d.year}_${d.monthValue}" else "d_${d.toEpochDay()}"
    }
    var i = 0
    while (i < items.size) {
        val group = groupOf(items[i])
        var j = i
        while (j < items.size && groupOf(items[j]) == group) j++
        val title = if (byMonth) localDate(items[i].dateTaken).format(monthTitle) else formatDateHeader(items[i].dateTaken)
        rows += HeaderRow(title, group, items.subList(i, j).map { it.id })
        for (k in i until j) rows += CellRow(items[k], k)
        i = j
    }
    return rows
}

/**
 * Samsung style photo grid:
 *  - date ke hisaab se headers
 *  - do ungliyon se pinch karke grid chhota/bara
 *  - long-press se selection
 *  - videos grid mein khud chalte hain (bina awaaz)
 *  - viewer se wapas aane par aakhri dekhi photo tak scroll
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<MediaItem>,
    columns: Int,
    selected: Set<Long>,
    favorites: Set<Long>,
    grouped: Boolean,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onHeaderClick: ((List<Long>) -> Unit)? = null,
    onColumnsChange: ((Int) -> Unit)? = null,
    badge: (@Composable BoxScope.(MediaItem) -> Unit)? = null,
    state: LazyGridState = rememberLazyGridState(),
    scrollToId: Long? = null,
    onScrolledTo: () -> Unit = {},
    autoPreview: Boolean = false,
    onDragSelect: ((Set<Long>) -> Unit)? = null
) {
    val byMonth = grouped && columns >= MONTH_VIEW_COLUMNS
    val rows = remember(items, grouped, byMonth) { buildRows(items, grouped, byMonth) }
    val selectionMode = selected.isNotEmpty()
    val currentOnColumnsChange by rememberUpdatedState(onColumnsChange)
    val context = LocalContext.current

    // Viewer se wapas aaye to us photo tak scroll karo jo aakhri dafa dekhi thi
    LaunchedEffect(scrollToId, rows) {
        val id = scrollToId ?: return@LaunchedEffect
        val idx = rows.indexOfFirst { it is CellRow && it.item.id == id }
        if (idx >= 0) {
            val visible = state.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull()?.index ?: -1
            val last = visible.lastOrNull()?.index ?: -1
            val comfortablyVisible = idx > first && idx < last
            if (!comfortablyVisible) {
                state.scrollToItem((idx - columns).coerceAtLeast(0))
            }
        }
        onScrolledTo()
    }

    // Screen par nazar aane wali saari videos ek saath chalti hain (bina awaaz).
    // Scroll ke dauran ruk jati hain taa ke grid smooth rahe.
    val activePreviewIds by remember(rows, autoPreview) {
        derivedStateOf {
            if (!autoPreview || state.isScrollInProgress) emptySet()
            else state.layoutInfo.visibleItemsInfo.asSequence()
                .mapNotNull { (rows.getOrNull(it.index) as? CellRow)?.item }
                .filter { it.isVideo }
                .take(MAX_PREVIEWS)
                .map { it.id }
                .toSet()
        }
    }

    // Samsung jaisa: long-press karke ungli ghumao, beech ki saari photos select
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestSelected by rememberUpdatedState(selected)
    val latestOnDragSelect by rememberUpdatedState(onDragSelect)

    fun cellIndexAt(pos: Offset): Int? {
        val info = state.layoutInfo
        val y = pos.y.toInt() + info.viewportStartOffset
        val x = pos.x.toInt()
        return info.visibleItemsInfo.firstOrNull {
            it.offset.y <= y && y < it.offset.y + it.size.height &&
                it.offset.x <= x && x < it.offset.x + it.size.width &&
                rows.getOrNull(it.index) is CellRow
        }?.index
    }

    val dragSelectModifier = if (onDragSelect != null) {
        Modifier.pointerInput(rows) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // Long-press ka intezar: ungli hil gayi ya uth gayi to yeh scroll/tap hai
                val notLongPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    var cancelled = false
                    while (!cancelled) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id }
                        cancelled = c == null || !c.pressed || ev.changes.size > 1 ||
                            (c.position - down.position).getDistance() > viewConfiguration.touchSlop
                    }
                    true
                }
                if (notLongPress != null) return@awaitEachGesture

                val anchor = cellIndexAt(down.position) ?: return@awaitEachGesture
                val anchorId = (rows[anchor] as CellRow).item.id
                val base = latestSelected
                val adding = anchorId !in base
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                fun selectTo(toIdx: Int) {
                    val lo = minOf(anchor, toIdx)
                    val hi = maxOf(anchor, toIdx)
                    val ids = (lo..hi).mapNotNull { (rows.getOrNull(it) as? CellRow)?.item?.id }.toSet()
                    latestOnDragSelect?.invoke(if (adding) base + ids else base - ids)
                }
                selectTo(anchor)

                val edge = 72.dp.toPx()
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ev.changes.forEach { it.consume() }
                    if (!c.pressed) break
                    cellIndexAt(c.position)?.let { selectTo(it) }
                    // Kinare par aao to grid khud scroll ho
                    when {
                        c.position.y < edge -> scope.launch { state.scrollBy(-28f) }
                        c.position.y > size.height - edge -> scope.launch { state.scrollBy(28f) }
                    }
                }
            }
        }
    } else Modifier

    val pinchModifier = if (onColumnsChange != null) {
        Modifier.pointerInput(columns) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var zoom = 1f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } >= 2) {
                        zoom *= event.calculateZoom()
                        event.changes.forEach { it.consume() }
                        if (zoom > 1.25f) {
                            currentOnColumnsChange?.invoke(columns - 1); zoom = 1f
                        } else if (zoom < 0.8f) {
                            currentOnColumnsChange?.invoke(columns + 1); zoom = 1f
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    } else Modifier

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = modifier
            .fillMaxSize()
            .then(pinchModifier)
            .then(dragSelectModifier),
        contentPadding = contentPadding
    ) {
        items(
            items = rows,
            key = { it.key },
            span = { row -> if (row is HeaderRow) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { if (it is HeaderRow) 0 else 1 }
        ) { row ->
            when (row) {
                is HeaderRow -> DateHeader(
                    title = row.title,
                    selectionMode = selectionMode,
                    allSelected = row.ids.all { it in selected },
                    onClick = { onHeaderClick?.invoke(row.ids) }
                )
                is CellRow -> Thumbnail(
                    item = row.item,
                    selected = row.item.id in selected,
                    selectionMode = selectionMode,
                    isFavorite = row.item.id in favorites,
                    onClick = { onItemClick(row.index) },
                    onLongClick = { if (onDragSelect == null) onItemLongClick(row.item) },
                    badge = badge,
                    previewActive = row.item.id in activePreviewIds
                )
            }
        }
    }
}

@Composable
private fun DateHeader(title: String, selectionMode: Boolean, allSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selectionMode) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (selectionMode) {
            Icon(
                if (allSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = "Select day",
                tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumbnail(
    item: MediaItem,
    selected: Boolean,
    selectionMode: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badge: (@Composable BoxScope.(MediaItem) -> Unit)?,
    previewActive: Boolean = false
) {
    val context = LocalContext.current
    val request = remember(item.uri) {
        ImageRequest.Builder(context).data(item.uri).size(320).crossfade(true).build()
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(1.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(if (selected) Modifier.padding(8.dp).clip(RoundedCornerShape(8.dp)) else Modifier)
        )
        if (previewActive && item.isVideo && !selected) {
            GridVideoPreview(item, Modifier.fillMaxSize())
        }
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Text(formatDuration(item.duration), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (isFavorite) {
            Icon(
                Icons.Filled.Favorite, contentDescription = "Favourite", tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .size(14.dp)
            )
        }
        badge?.invoke(this, item)
        if (selectionMode) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(22.dp)
            )
        }
    }
}

/** Ek grid cell ka apna halka player: bina awaaz, baar baar chalta hai. */
@Composable
private fun GridVideoPreview(item: MediaItem, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(item.uri) {
        runCatching { buildPreviewPlayer(context, item) }.getOrNull()
    } ?: return
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    VideoPreviewSurface(player, modifier)
}

private fun buildPreviewPlayer(context: android.content.Context, item: MediaItem): ExoPlayer =
        ExoPlayer.Builder(context)
            // Chhota buffer: jaldi shuru ho, kam memory
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(1_500, 4_000, 300, 600)
                    .build()
            )
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                // Awaaz decode hi na karo: CPU bachta hai, video smooth chalti hai
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
                setMediaItem(androidx.media3.common.MediaItem.fromUri(item.uri))
                prepare()
                playWhenReady = true
            }

/** Grid ke andar chhota sa (crop kiya hua) chalta video. */
@Composable
private fun VideoPreviewSurface(player: ExoPlayer, modifier: Modifier) {
    var firstFrame by remember { mutableStateOf(false) }
    var videoSize by remember { mutableStateOf(player.videoSize) }
    var textureView by remember { mutableStateOf<TextureView?>(null) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrame = true
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    DisposableEffect(player, textureView) {
        val tv = textureView
        if (tv != null) player.setVideoTextureView(tv)
        onDispose { if (tv != null) player.clearVideoTextureView(tv) }
    }

    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val rotated = videoSize.unappliedRotationDegrees == 90 || videoSize.unappliedRotationDegrees == 270
        val vw = (if (rotated) videoSize.height else videoSize.width) * videoSize.pixelWidthHeightRatio
        val vh = (if (rotated) videoSize.width else videoSize.height).toFloat()
        // "Center crop": video ko itna bara karo ke poora dabba bhar jaye
        val (w, h) = if (vw > 0f && vh > 0f && maxHeight.value > 0f) {
            val videoRatio = vw / vh
            val boxRatio = maxWidth.value / maxHeight.value
            if (videoRatio > boxRatio) (maxHeight * videoRatio) to maxHeight
            else maxWidth to (maxWidth / videoRatio)
        } else maxWidth to maxHeight
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { textureView = it } },
            modifier = Modifier
                .requiredSize(w, h)
                .alpha(if (firstFrame) 1f else 0f)
        )
    }
}
