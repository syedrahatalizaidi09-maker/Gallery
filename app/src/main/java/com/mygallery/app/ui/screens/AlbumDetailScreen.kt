package com.mygallery.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.ui.MediaRequester
import com.mygallery.app.ui.Routes
import com.mygallery.app.ui.components.EmptyView
import com.mygallery.app.ui.components.MediaGrid
import com.mygallery.app.ui.components.SelectionActionBar
import com.mygallery.app.ui.components.SelectionTopBar
import com.mygallery.app.ui.components.toggle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(vm: GalleryViewModel, nav: NavController, requester: MediaRequester, key: String) {
    val media by vm.media.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val stories by vm.stories.collectAsStateWithLifecycle()
    val items = remember(media, favorites, key) { vm.itemsFor(key, media, favorites) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var columns by rememberSaveable { mutableIntStateOf(4) }

    val title = when {
        key == GalleryViewModel.KEY_FAVORITES -> "Favourites"
        key == GalleryViewModel.KEY_VIDEOS -> "Videos"
        key.startsWith(GalleryViewModel.STORY_PREFIX) -> stories.firstOrNull { it.key == key }?.title ?: "Story"
        else -> albums.firstOrNull { it.id == key }?.name ?: "Album"
    }

    BackHandler(enabled = selected.isNotEmpty()) { selected = emptySet() }

    Scaffold(
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(selected.size, { selected = emptySet() }, { selected = items.map { it.id }.toSet() })
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(title)
                            Text("${items.size} items", style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                SelectionActionBar(items.filter { it.id in selected }, vm, requester) { selected = emptySet() }
            }
        }
    ) { padding ->
        if (items.isEmpty()) {
            EmptyView("Nothing here", padding)
        } else {
            MediaGrid(
                items = items,
                columns = columns,
                selected = selected,
                favorites = favorites,
                grouped = true,
                contentPadding = padding,
                onItemClick = { i ->
                    if (selected.isNotEmpty()) selected = selected.toggle(items[i].id)
                    else {
                        vm.openViewer(items, i)
                        nav.navigate(Routes.VIEWER)
                    }
                },
                onItemLongClick = { selected = selected + it.id },
                onHeaderClick = { ids ->
                    selected = if (ids.all { it in selected }) selected - ids.toSet() else selected + ids
                },
                onColumnsChange = { columns = it.coerceIn(2, 7) },
                scrollToId = vm.returnToId,
                onScrolledTo = { vm.returnToId = null },
                autoPreview = true,
                onDragSelect = { selected = it }
            )
        }
    }
}
