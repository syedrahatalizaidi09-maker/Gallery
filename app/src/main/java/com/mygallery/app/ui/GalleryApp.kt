package com.mygallery.app.ui

import android.app.Activity
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mygallery.app.GalleryViewModel
import com.mygallery.app.ui.screens.AlbumDetailScreen
import com.mygallery.app.ui.screens.HomeScreen
import com.mygallery.app.ui.screens.SearchScreen
import com.mygallery.app.ui.screens.TrashScreen
import com.mygallery.app.ui.screens.VideoPlayerScreen
import com.mygallery.app.ui.screens.ViewerScreen

/** Android ka "Allow delete?" popup dikhata hai aur OK hone par [onDone] chalata hai. */
fun interface MediaRequester {
    fun request(sender: IntentSender?, onDone: () -> Unit)
}

@Composable
fun rememberMediaRequester(): MediaRequester {
    val pending = remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) pending.value?.invoke()
        pending.value = null
    }
    return remember(launcher) {
        MediaRequester { sender, onDone ->
            if (sender != null) {
                pending.value = onDone
                launcher.launch(IntentSenderRequest.Builder(sender).build())
            }
        }
    }
}

object Routes {
    const val HOME = "home"
    const val ALBUM = "album/{key}"
    const val VIEWER = "viewer"
    const val TRASH = "trash"
    const val SEARCH = "search"
    const val VIDEO = "video"
    fun album(key: String) = "album/$key"
}

@Composable
fun GalleryApp(vm: GalleryViewModel) {
    val nav = rememberNavController()
    val requester = rememberMediaRequester()

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(vm, nav, requester) }
        composable(Routes.ALBUM) { entry ->
            AlbumDetailScreen(vm, nav, requester, entry.arguments?.getString("key").orEmpty())
        }
        composable(Routes.VIEWER) { ViewerScreen(vm, nav, requester) }
        composable(Routes.TRASH) { TrashScreen(vm, nav, requester) }
        composable(Routes.SEARCH) { SearchScreen(vm, nav) }
        composable(Routes.VIDEO) { VideoPlayerScreen(vm, nav, requester) }
    }
}
