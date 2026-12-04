package com.mygallery.app.data

import android.net.Uri

/** Ek photo ya video. */
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val dateTaken: Long,      // milliseconds
    val isVideo: Boolean,
    val bucketId: String,
    val bucketName: String,
    val duration: Long,       // milliseconds (sirf video)
    val size: Long,           // bytes
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateExpires: Long = 0L, // seconds (sirf recycle bin)
    val relativePath: String = "" // jaise "DCIM/Camera/"
)

/** Ek folder / album. */
data class Album(
    val id: String,
    val name: String,
    val cover: MediaItem,
    val count: Int,
    val relativePath: String = ""
)

/** Mahine ke hisaab se "Story". */
data class Story(
    val key: String,
    val title: String,
    val cover: MediaItem,
    val count: Int
)
