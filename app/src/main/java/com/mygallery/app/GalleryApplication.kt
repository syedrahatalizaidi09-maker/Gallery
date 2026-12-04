package com.mygallery.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class GalleryApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
    }

    /**
     * App crash ho to error ka poora text file mein likh do.
     * Agli dafa app khulne par MainActivity yeh report dikhati hai (Copy / Share).
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val version = runCatching {
                    packageManager.getPackageInfo(packageName, 0).versionName
                }.getOrNull()
                crashFile(this).writeText(
                    buildString {
                        appendLine("App: Gallery $version")
                        appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                        appendLine("Thread: ${thread.name}")
                        appendLine()
                        append(trace)
                    }
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Coil image loader jo video thumbnails bhi bana sakta hai. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()

    companion object {
        fun crashFile(app: android.content.Context): File = File(app.filesDir, "last_crash.txt")
    }
}
