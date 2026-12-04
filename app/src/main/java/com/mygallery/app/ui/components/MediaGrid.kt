package com.mygallery.app.ui.components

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mygallery.app.data.MediaItem

private sealed interface GridRow {
    val key: Any
}

private data class HeaderRow(val title: String, val dayKey: Long, val ids: List<Long>) : GridRow {
    override val key: Any get() = "h_$dayKey"
}

private data class CellRow(val item: MediaItem, val index: Int) : GridRow {
    override val key: Any get() = item.id
}

private fun buildRows(items: List<MediaItem>, grouped: Boolean): List<GridRow> {
    if (!grouped) return items.mapIndexed { i, item -> CellRow(item, i) }
    val rows = ArrayList<GridRow>(items.size + 64)
    var i = 0
    while (i < items.size) {
        val day = localDate(items[i].dateTaken)
        var j = i
        while (j < items.size && localDate(items[j].dateTaken) == day) j++
        rows += HeaderRow(formatDateHeader(items[i].dateTaken), day.toEpochDay(), items.subList(i, j).map { it.id })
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
    badge: (@Composable BoxScope.(MediaItem) -> Unit)? = null
) {
    val rows = remember(items, grouped) { buildRows(items, grouped) }
    val selectionMode = selected.isNotEmpty()
    val currentOnColumnsChange by rememberUpdatedState(onColumnsChange)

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
        modifier = modifier
            .fillMaxSize()
            .then(pinchModifier),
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
                    onLongClick = { onItemLongClick(row.item) },
                    badge = badge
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
    badge: (@Composable BoxScope.(MediaItem) -> Unit)?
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
