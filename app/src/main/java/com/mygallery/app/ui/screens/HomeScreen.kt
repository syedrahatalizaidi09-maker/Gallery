package com.mygallery.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import com.mygallery.app.ui.canManageMedia
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.data.MediaItem
import com.mygallery.app.ui.MediaRequester
import com.mygallery.app.ui.Routes
import com.mygallery.app.ui.components.EmptyView
import com.mygallery.app.ui.components.MediaGrid
import com.mygallery.app.ui.components.SelectionActionBar
import com.mygallery.app.ui.components.SelectionTopBar
import com.mygallery.app.ui.components.toggle

private val tabTitles = listOf("Pictures", "Albums", "Stories")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: GalleryViewModel, nav: NavController, requester: MediaRequester) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val media by vm.media.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val columns by vm.gridColumns.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var menuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = selected.isNotEmpty()) { selected = emptySet() }
    BackHandler(enabled = selected.isEmpty() && tab != 0) { tab = 0 }

    // Pehli dafa: "Media management" ki ijazat maango (phir delete/move par Android popup nahi)
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app", Context.MODE_PRIVATE) }
    var askManageMedia by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !canManageMedia(context) && !prefs.getBoolean("asked_manage_media", false)
        )
    }
    if (askManageMedia) {
        AlertDialog(
            onDismissRequest = {
                askManageMedia = false
                prefs.edit().putBoolean("asked_manage_media", true).apply()
            },
            title = { Text("Delete and move without pop-ups") },
            text = {
                Text(
                    "Allow Gallery to manage media so it can delete, restore and move your pictures " +
                        "with a single tap, like Samsung Gallery. Turn on \"Allow\" on the next screen."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askManageMedia = false
                    prefs.edit().putBoolean("asked_manage_media", true).apply()
                    openManageMedia(context)
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = {
                    askManageMedia = false
                    prefs.edit().putBoolean("asked_manage_media", true).apply()
                }) { Text("Not now") }
            }
        )
    }

    // One UI jaisa: bara title jo scroll karne par chhota ho jata hai
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(
                    count = selected.size,
                    onClose = { selected = emptySet() },
                    onSelectAll = { selected = media.map { it.id }.toSet() }
                )
            } else {
                LargeTopAppBar(
                    scrollBehavior = scrollBehavior,
                    title = {
                        Column {
                            Text(tabTitles[tab], fontWeight = FontWeight.SemiBold)
                            if (tab == 0 && media.isNotEmpty()) {
                                val photos = media.count { !it.isVideo }
                                val videos = media.size - photos
                                Text(
                                    "$photos pictures, $videos videos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { nav.navigate(Routes.SEARCH) }) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (tab == 0) {
                                    DropdownMenuItem(
                                        text = { Text("Bigger thumbnails") },
                                        onClick = { vm.setGridColumns(columns - 1); menuOpen = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Smaller thumbnails") },
                                        onClick = { vm.setGridColumns(columns + 1); menuOpen = false }
                                    )
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canManageMedia(context)) {
                                    DropdownMenuItem(
                                        text = { Text("Delete without pop-ups") },
                                        onClick = { menuOpen = false; openManageMedia(context) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Recycle bin") },
                                    onClick = { menuOpen = false; nav.navigate(Routes.TRASH) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh") },
                                    onClick = { menuOpen = false; vm.refresh() }
                                )
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                SelectionActionBar(
                    items = media.filter { it.id in selected },
                    vm = vm,
                    requester = requester,
                    onDone = { selected = emptySet() }
                )
            } else {
                NavigationBar {
                    val icons = listOf(Icons.Outlined.Image, Icons.Outlined.PhotoLibrary, Icons.Outlined.AutoAwesome)
                    tabTitles.forEachIndexed { i, title ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(icons[i], contentDescription = title) },
                            label = { Text(title) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        when (tab) {
            0 -> when {
                loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                media.isEmpty() -> EmptyView("No pictures or videos", padding)
                else -> MediaGrid(
                    items = media,
                    columns = columns,
                    selected = selected,
                    favorites = favorites,
                    grouped = true,
                    contentPadding = padding,
                    onItemClick = { i ->
                        if (selected.isNotEmpty()) selected = selected.toggle(media[i].id)
                        else {
                            vm.openViewer(media, i)
                            nav.navigate(Routes.VIEWER)
                        }
                    },
                    onItemLongClick = { selected = selected + it.id },
                    onHeaderClick = { ids ->
                        selected = if (ids.all { it in selected }) selected - ids.toSet() else selected + ids
                    },
                    onColumnsChange = vm::setGridColumns,
                    scrollToId = vm.returnToId,
                    onScrolledTo = { vm.returnToId = null },
                    autoPreview = true,
                    onDragSelect = { selected = it }
                )
            }
            1 -> AlbumsContent(vm, padding) { key -> nav.navigate(Routes.album(key)) }
            else -> StoriesContent(vm, padding) { key -> nav.navigate(Routes.album(key)) }
        }
    }
}

@Composable
private fun AlbumsContent(vm: GalleryViewModel, padding: PaddingValues, onOpen: (String) -> Unit) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val media by vm.media.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val favItems = remember(media, favorites) { media.filter { it.id in favorites } }
    val videos = remember(media) { media.filter { it.isVideo } }

    if (albums.isEmpty()) {
        EmptyView("No albums", padding)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 105.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 8.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (favItems.isNotEmpty()) {
            item(key = "special_fav") {
                AlbumCard("Favourites", favItems.first(), favItems.size) { onOpen(GalleryViewModel.KEY_FAVORITES) }
            }
        }
        if (videos.isNotEmpty()) {
            item(key = "special_videos") {
                AlbumCard("Videos", videos.first(), videos.size) { onOpen(GalleryViewModel.KEY_VIDEOS) }
            }
        }
        items(albums, key = { "album_" + it.id }) { album ->
            AlbumCard(album.name, album.cover, album.count) { onOpen(album.id) }
        }
    }
}

@Composable
private fun AlbumCard(title: String, cover: MediaItem, count: Int, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = cover.uri,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            count.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StoriesContent(vm: GalleryViewModel, padding: PaddingValues, onOpen: (String) -> Unit) {
    val stories by vm.stories.collectAsStateWithLifecycle()
    if (stories.isEmpty()) {
        EmptyView("No stories yet", padding, "Stories are created automatically from your photos every month.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 8.dp
        )
    ) {
        items(stories, key = { it.key }) { story ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { onOpen(story.key) },
                shape = RoundedCornerShape(20.dp)
            ) {
                Box {
                    AsyncImage(
                        model = story.cover.uri,
                        contentDescription = story.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                    )
                    Box(
                        Modifier
                            .matchParentSizeCompat()
                            .background(
                                Brush.verticalGradient(
                                    0.5f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.65f)
                                )
                            )
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            story.title, color = Color.White,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${story.count} items", color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

/** Story card ke upar gradient (image ke size ke barabar). */
private fun Modifier.matchParentSizeCompat(): Modifier = this
    .fillMaxWidth()
    .aspectRatio(16f / 10f)

/** Android Settings mein "Media management" wala page kholo. */
private fun openManageMedia(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(intent) }
}
