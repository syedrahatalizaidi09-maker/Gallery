package com.mygallery.app.ui.screens

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.mygallery.app.ui.components.MoveCopyDialog
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableLongStateOf
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.rememberUpdatedState
import com.mygallery.app.ui.Routes
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.data.MediaItem
import com.mygallery.app.ui.MediaRequester
import com.mygallery.app.ui.components.editItem
import com.mygallery.app.ui.components.formatDuration
import com.mygallery.app.ui.components.formatFullDate
import com.mygallery.app.ui.components.formatSize
import com.mygallery.app.ui.components.formatViewerDate
import com.mygallery.app.ui.components.formatViewerTime
import com.mygallery.app.ui.components.setAsItem
import com.mygallery.app.ui.components.shareItems

private val barColor = Color.Black.copy(alpha = 0.45f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(vm: GalleryViewModel, nav: NavController, requester: MediaRequester) {
    val items = vm.viewerItems
    val context = LocalContext.current
    val favorites by vm.favorites.collectAsStateWithLifecycle()

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }

    val pagerState = rememberPagerState(initialPage = vm.viewerStart.coerceIn(0, items.lastIndex)) { items.size }
    var showUi by remember { mutableStateOf(true) }
    var showInfo by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var albumMode by remember { mutableStateOf<String?>(null) }
    val current = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    // Wapas jaate waqt grid ko batao ke aakhri photo kaun si thi
    val latestId by rememberUpdatedState(current.id)
    DisposableEffect(Unit) {
        onDispose {
            vm.onViewerClosed(latestId)
            if (!vm.fullPlayerOpen) vm.stopVideo()
        }
    }
    val isFav = current.id in favorites

    // Video player se wapas aaye to usi video par jao jo wahan chal rahi thi
    LaunchedEffect(vm.viewerJumpId) {
        val id = vm.viewerJumpId ?: return@LaunchedEffect
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0) pagerState.scrollToPage(idx)
        vm.viewerJumpId = null
    }

    // Samsung jaisa: neeche swipe = band, upar swipe = details
    var dragY by remember { mutableFloatStateOf(0f) }
    var viewerHeight by remember { mutableIntStateOf(1) }
    val dragScope = rememberCoroutineScope()
    val dismissFraction = (dragY / viewerHeight).coerceIn(0f, 1f)

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { viewerHeight = it.height.coerceAtLeast(1) }
            .background(Color.Black.copy(alpha = 1f - dismissFraction * 0.9f))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { showUi = false },
                    onDragEnd = {
                        when {
                            dragY > size.height * 0.15f -> nav.popBackStack()
                            dragY < -size.height * 0.08f -> {
                                showInfo = true
                                dragScope.launch { animate(dragY, 0f) { v, _ -> dragY = v } }
                            }
                            else -> dragScope.launch { animate(dragY, 0f) { v, _ -> dragY = v } }
                        }
                    },
                    onDragCancel = { dragScope.launch { animate(dragY, 0f) { v, _ -> dragY = v } } }
                ) { change, dy ->
                    change.consume()
                    dragY += dy
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val down = dragY.coerceAtLeast(0f)
                    translationY = if (dragY > 0f) down else dragY * 0.3f
                    val scale = 1f - dismissFraction * 0.35f
                    scaleX = scale
                    scaleY = scale
                },
            key = { items[it].id }
        ) { page ->
            val item = items[page]
            if (item.isVideo) {
                VideoInlinePage(
                    vm = vm,
                    item = item,
                    active = pagerState.settledPage == page,
                    controlsVisible = showUi,
                    onTap = { showUi = !showUi }
                )
            } else {
                ZoomableImage(item, onTap = { showUi = !showUi })
            }
        }

        // ---- Top bar ----
        AnimatedVisibility(
            visible = showUi,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(), exit = fadeOut()
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(formatViewerDate(current.dateTaken), style = MaterialTheme.typography.titleMedium)
                        Text(formatViewerTime(current.dateTaken), style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfo = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Details")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (current.isVideo) {
                                DropdownMenuItem(
                                    text = { Text("Open in video player") },
                                    onClick = {
                                        menuOpen = false
                                        vm.openPlayer(current)
                                        nav.navigate(Routes.VIDEO)
                                    }
                                )
                            }
                            if (!current.isVideo) {
                                DropdownMenuItem(
                                    text = { Text("Set as wallpaper") },
                                    onClick = { menuOpen = false; setAsItem(context, current) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Details") },
                                onClick = { menuOpen = false; showInfo = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy to album") },
                                onClick = { menuOpen = false; albumMode = "copy" }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to album") },
                                onClick = { menuOpen = false; albumMode = "move" }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete permanently") },
                                onClick = {
                                    menuOpen = false
                                    val item = current
                                    requester.requestWithConfirm(
                                        "Delete this ${if (item.isVideo) "video" else "picture"} permanently? It can't be restored.",
                                        "Delete",
                                        vm.deleteForeverRequest(listOf(item))
                                    ) { vm.onRemoved(setOf(item.id)) }
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = barColor,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }

        // ---- Bottom bar ----
        AnimatedVisibility(
            visible = showUi,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(), exit = fadeOut()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(barColor)
                    .navigationBarsPadding()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ViewerButton(
                    icon = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    label = "Favourite",
                    tint = if (isFav) Color(0xFFFF4D6D) else Color.White
                ) { vm.toggleFavorite(listOf(current.id)) }
                ViewerButton(Icons.Outlined.Edit, "Edit") { editItem(context, current) }
                ViewerButton(Icons.Outlined.Share, "Share") { shareItems(context, listOf(current)) }
                ViewerButton(Icons.Outlined.Delete, "Delete") {
                    val item = current
                    requester.requestWithConfirm(
                        "Move this ${if (item.isVideo) "video" else "picture"} to the Recycle bin?",
                        "Move to Recycle bin",
                        vm.trashRequest(listOf(item))
                    ) { vm.onRemoved(setOf(item.id)) }
                }
            }
        }
    }

    if (showInfo) InfoSheet(current) { showInfo = false }
    albumMode?.let { mode ->
        MoveCopyDialog(
            mode = mode,
            items = listOf(current),
            vm = vm,
            requester = requester,
            onDismiss = { albumMode = null },
            onFinished = { albumMode = null }
        )
    }
}

@Composable
private fun ViewerButton(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

/** Pinch-zoom, double-tap zoom aur drag wali image. */
@Composable
fun ZoomableImage(item: MediaItem, onTap: () -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = size.width * (s - 1f) / 2f
        val maxY = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    val request = remember(item.uri) {
        ImageRequest.Builder(context).data(item.uri).size(2560).build()
    }

    AsyncImage(
        model = request,
        contentDescription = item.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val target = 2.5f
                            scale = target
                            offset = clamp(
                                Offset(
                                    (size.width / 2f - tap.x) * (target - 1f),
                                    (size.height / 2f - tap.y) * (target - 1f)
                                ),
                                target
                            )
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            val newScale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale <= 1f) Offset.Zero
                            else clamp(offset + event.calculatePan(), newScale)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}

/**
 * Viewer mein video wahin chalti hai (awaaz ke saath).
 * Swipe karne par agli/pichli photo ya video aati hai.
 * Zyada features ke liye: ⋮ > Open in video player.
 */
@Composable
fun VideoInlinePage(
    vm: GalleryViewModel,
    item: MediaItem,
    active: Boolean,
    controlsVisible: Boolean,
    onTap: () -> Unit
) {
    if (!active) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = item.uri,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Icon(Icons.Filled.PlayCircle, null, tint = Color.White, modifier = Modifier.size(64.dp))
        }
        return
    }

    // Poori app ka ek hi player (ViewModel mein)
    val player = remember { vm.videoPlayer() }
    LaunchedEffect(item.id) { vm.playVideo(item) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(item.id, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Swipe karke agle page par gaye: video rok do
            // (full video player khul raha ho to nahi, wahan yahi video chalti rahegi)
            if (!vm.fullPlayerOpen) player.pause()
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
            if (!dragging) position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
    ) {
        // useController = false: is se swipe karke agli photo par ja sakte hain
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            onRelease = { view -> view.player = null },
            update = { view -> if (view.player !== player) view.player = player },
            modifier = Modifier.fillMaxSize()
        )

        if (controlsVisible) {
            IconButton(
                onClick = {
                    if (player.isPlaying) player.pause()
                    else {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        player.play()
                    }
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .background(Color.Black.copy(alpha = 0.4f), CircleShape)
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 72.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatDuration(position), color = Color.White, style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                    onValueChange = { f ->
                        dragging = true
                        position = (f * duration).toLong()
                    },
                    onValueChangeFinished = {
                        player.seekTo(position)
                        dragging = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(formatDuration(duration), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(item: MediaItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("Details", style = MaterialTheme.typography.titleLarge)
            InfoRow("Name", item.name)
            InfoRow("Date", formatFullDate(item.dateTaken))
            InfoRow("Album", item.bucketName)
            InfoRow("Size", formatSize(context, item.size))
            if (item.width > 0 && item.height > 0) InfoRow("Resolution", "${item.width} x ${item.height}")
            if (item.isVideo) InfoRow("Duration", formatDuration(item.duration))
            InfoRow("Type", item.mimeType)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

/** Kisi dusri app (WhatsApp, File Manager) se photo/video kholne ke liye. */
@Composable
fun ExternalViewer(uri: Uri, mimeType: String?, onClose: () -> Unit) {
    val isVideo = mimeType?.startsWith("video") == true
    val item = remember(uri) {
        MediaItem(
            id = uri.hashCode().toLong(), uri = uri, name = uri.lastPathSegment.orEmpty(),
            dateTaken = 0L, isVideo = isVideo, bucketId = "", bucketName = "",
            duration = 0L, size = 0L, width = 0, height = 0,
            mimeType = mimeType ?: if (isVideo) "video/*" else "image/*"
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isVideo) {
            val context = LocalContext.current
            val player = remember { buildVideoPlayer(context) }
            DisposableEffect(player) {
                player.setMediaItem(androidx.media3.common.MediaItem.fromUri(item.uri))
                player.prepare()
                player.playWhenReady = true
                onDispose { player.release() }
            }
            FullVideoPlayer(player, item, onBack = onClose, onDelete = null)
        } else {
            ZoomableImage(item, onTap = {})
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
