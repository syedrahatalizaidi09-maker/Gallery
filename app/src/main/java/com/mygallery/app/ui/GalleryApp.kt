package com.mygallery.app.ui

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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

/** App ko "Media management" ki ijazat hai? (Phir Android har delete par popup nahi dikhata.) */
fun canManageMedia(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)

private class Confirm(val message: String, val action: String, val run: () -> Unit)

/**
 * Delete / move ke liye ijazat leta hai.
 *  - "Media management" ki ijazat ho: Samsung jaisa apna chhota sawal ("Move to Recycle bin?")
 *  - na ho: Android ka apna popup
 */
class MediaRequester internal constructor(
    private val context: Context,
    private val launch: (IntentSender, () -> Unit) -> Unit,
    private val confirmState: MutableState<Any?>
) {
    /** Bina kisi sawal ke (move / restore waghera). */
    fun request(sender: IntentSender?, onDone: () -> Unit) {
        if (sender != null) launch(sender, onDone)
    }

    /** Pehle tasdeeq ("Move to Recycle bin?"), phir kaam. */
    fun requestWithConfirm(message: String, action: String, sender: IntentSender?, onDone: () -> Unit) {
        if (sender == null) return
        if (canManageMedia(context)) {
            confirmState.value = Confirm(message, action) { launch(sender, onDone) }
        } else {
            launch(sender, onDone)   // Android khud poochega
        }
    }
}

@Composable
fun rememberMediaRequester(): MediaRequester {
    val context = LocalContext.current
    val pending = remember { mutableStateOf<(() -> Unit)?>(null) }
    val confirmState = remember { mutableStateOf<Any?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) pending.value?.invoke()
        pending.value = null
    }

    // Samsung jaisa tasdeeq wala dabba
    (confirmState.value as? Confirm)?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmState.value = null },
            text = { Text(c.message, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = {
                    confirmState.value = null
                    c.run()
                }) { Text(c.action, color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmState.value = null }) { Text("Cancel") }
            }
        )
    }

    return remember(launcher) {
        MediaRequester(
            context = context,
            launch = { sender, onDone ->
                pending.value = onDone
                launcher.launch(IntentSenderRequest.Builder(sender).build())
            },
            confirmState = confirmState
        )
    }
}

fun itemsText(n: Int) = if (n == 1) "1 item" else "$n items"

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
