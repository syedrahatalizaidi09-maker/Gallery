package com.mygallery.app.ui.screens

import com.mygallery.app.ui.itemsText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.ui.MediaRequester
import com.mygallery.app.ui.components.ActionBar
import com.mygallery.app.ui.components.BarAction
import com.mygallery.app.ui.components.EmptyView
import com.mygallery.app.ui.components.MediaGrid
import com.mygallery.app.ui.components.SelectionTopBar
import com.mygallery.app.ui.components.toggle

/** Recycle bin: deleted items 30 din tak yahan rehte hain. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: GalleryViewModel, nav: NavController, requester: MediaRequester) {
    val trash by vm.trash.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(Unit) { vm.refresh() }
    BackHandler(enabled = selected.isNotEmpty()) { selected = emptySet() }

    Scaffold(
        topBar = {
            if (selected.isNotEmpty()) {
                SelectionTopBar(selected.size, { selected = emptySet() }, { selected = trash.map { it.id }.toSet() })
            } else {
                TopAppBar(
                    title = { Text("Recycle bin") },
                    navigationIcon = {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (trash.isNotEmpty()) {
                            TextButton(onClick = {
                                requester.requestWithConfirm(
                                    "Delete all ${itemsText(trash.size)} in the Recycle bin permanently?", "Delete all",
                                    vm.deleteForeverRequest(trash)
                                ) { vm.refresh() }
                            }) {
                                Text("Empty")
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                val items = trash.filter { it.id in selected }
                ActionBar(
                    listOf(
                        BarAction(Icons.Outlined.Restore, "Restore") {
                            requester.request(vm.restoreRequest(items)) {
                                selected = emptySet()
                                vm.refresh()
                            }
                        },
                        BarAction(Icons.Outlined.DeleteForever, "Delete") {
                            requester.requestWithConfirm(
                                "Delete ${itemsText(items.size)} permanently? This can't be undone.", "Delete",
                                vm.deleteForeverRequest(items)
                            ) {
                                selected = emptySet()
                                vm.refresh()
                            }
                        }
                    )
                )
            }
        }
    ) { padding ->
        if (trash.isEmpty()) {
            EmptyView(
                "Recycle bin is empty", padding,
                "Deleted photos and videos stay here for 30 days before they're permanently deleted."
            )
        } else {
            MediaGrid(
                items = trash,
                columns = 4,
                selected = selected,
                favorites = emptySet(),
                grouped = false,
                contentPadding = padding,
                onItemClick = { i -> selected = selected.toggle(trash[i].id) },
                onItemLongClick = { selected = selected.toggle(it.id) },
                badge = { item ->
                    val days = ((item.dateExpires * 1000L - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
                    Text(
                        "${days}d",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp)
                    )
                }
            )
        }
    }
}
