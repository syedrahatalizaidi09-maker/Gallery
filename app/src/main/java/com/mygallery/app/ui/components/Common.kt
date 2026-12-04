package com.mygallery.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mygallery.app.ui.itemsText
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.data.MediaItem
import com.mygallery.app.ui.MediaRequester
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------- Formatting ----------------

fun localDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

private val headerThisYear = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
private val headerOtherYear = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
private val viewerDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
private val viewerTime = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a", Locale.getDefault())

fun formatDateHeader(millis: Long): String {
    val d = localDate(millis)
    val today = LocalDate.now()
    return when {
        d == today -> "Today"
        d == today.minusDays(1) -> "Yesterday"
        d.year == today.year -> d.format(headerThisYear)
        else -> d.format(headerOtherYear)
    }
}

private fun zoned(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
fun formatViewerDate(millis: Long): String = zoned(millis).format(viewerDate)
fun formatViewerTime(millis: Long): String = zoned(millis).format(viewerTime)
fun formatFullDate(millis: Long): String = zoned(millis).format(fullDate)

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}

fun formatSize(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id

// ---------------- Intents ----------------

fun shareItems(context: Context, items: List<MediaItem>) {
    if (items.isEmpty()) return
    val intent = if (items.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items[0].mimeType
            putExtra(Intent.EXTRA_STREAM, items[0].uri)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = when {
                items.all { !it.isVideo } -> "image/*"
                items.all { it.isVideo } -> "video/*"
                else -> "*/*"
            }
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(items.map { it.uri }))
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share"))
}

fun editItem(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_EDIT)
        .setDataAndType(item.uri, item.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Edit with"))
}

fun setAsItem(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_ATTACH_DATA)
        .setDataAndType(item.uri, item.mimeType)
        .putExtra("mimeType", item.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Set as"))
}

// ---------------- Shared UI ----------------

data class BarAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** Neeche wali action bar (Samsung style: icon + label). */
@Composable
fun ActionBar(actions: List<BarAction>) {
    BottomAppBar {
        actions.forEach { action ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = action.onClick)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(action.icon, contentDescription = action.label)
                Text(action.label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    TopAppBar(
        title = { Text(if (count == 1) "1 selected" else "$count selected") },
        navigationIcon = {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Cancel") }
        },
        actions = { TextButton(onClick = onSelectAll) { Text("All") } }
    )
}

/** Selected items par Share / Favourite / Copy / Move / Delete (Samsung jaisa). */
@Composable
fun SelectionActionBar(
    items: List<MediaItem>,
    vm: GalleryViewModel,
    requester: MediaRequester,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var albumMode by remember { mutableStateOf<String?>(null) }

    albumMode?.let { mode ->
        MoveCopyDialog(
            mode = mode,
            items = items,
            vm = vm,
            requester = requester,
            onDismiss = { albumMode = null },
            onFinished = {
                albumMode = null
                onDone()
            }
        )
    }

    ActionBar(
        listOf(
            BarAction(Icons.Outlined.Share, "Share") { shareItems(context, items) },
            BarAction(Icons.Outlined.FavoriteBorder, "Favourite") {
                vm.toggleFavorite(items.map { it.id })
                onDone()
            },
            BarAction(Icons.Outlined.LibraryAdd, "Copy") { albumMode = "copy" },
            BarAction(Icons.Outlined.DriveFolderUpload, "Move") { albumMode = "move" },
            BarAction(Icons.Outlined.Delete, "Delete") {
                val ids = items.map { it.id }.toSet()
                requester.requestWithConfirm(
                    "Move ${itemsText(items.size)} to the Recycle bin?",
                    "Move to Recycle bin",
                    vm.trashRequest(items)
                ) {
                    vm.onRemoved(ids)
                    onDone()
                }
            }
        )
    )
}

/** Album chun kar Move ya Copy. */
@Composable
fun MoveCopyDialog(
    mode: String,
    items: List<MediaItem>,
    vm: GalleryViewModel,
    requester: MediaRequester,
    onDismiss: () -> Unit,
    onFinished: () -> Unit
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val move = mode == "move"
    AlbumPickerDialog(
        title = if (move) "Move to album" else "Copy to album",
        albums = if (move) albums.filterNot { a -> items.all { it.bucketId == a.id } } else albums,
        onDismiss = onDismiss
    ) { path, name ->
        val chosen = items.toList()
        if (move) {
            requester.request(vm.writeRequest(chosen)) { vm.moveItems(chosen, path, name) }
        } else {
            vm.copyItems(chosen, path, name)
        }
        onFinished()
    }
}

@Composable
fun EmptyView(title: String, padding: PaddingValues = PaddingValues(0.dp), subtitle: String? = null) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (subtitle != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
