package com.mygallery.app.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.os.Bundle
import android.provider.BaseColumns
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Phone ki MediaStore se tamam photos aur videos parhta hai. */
class MediaRepository(context: Context) {

    private val resolver: ContentResolver = context.contentResolver
    private val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    private val projection = arrayOf(
        BaseColumns._ID,
        MediaColumns.DISPLAY_NAME,
        MediaColumns.DATE_TAKEN,
        MediaColumns.DATE_ADDED,
        FileColumns.MEDIA_TYPE,
        MediaColumns.BUCKET_ID,
        MediaColumns.BUCKET_DISPLAY_NAME,
        MediaColumns.DURATION,
        MediaColumns.SIZE,
        MediaColumns.WIDTH,
        MediaColumns.HEIGHT,
        MediaColumns.MIME_TYPE,
        MediaColumns.DATE_EXPIRES,
        MediaColumns.RELATIVE_PATH
    )

    suspend fun loadMedia(): List<MediaItem> = withContext(Dispatchers.IO) { query(trashed = false) }

    suspend fun loadTrash(): List<MediaItem> = withContext(Dispatchers.IO) { query(trashed = true) }

    private fun query(trashed: Boolean): List<MediaItem> {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${FileColumns.MEDIA_TYPE} IN (?, ?)")
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(
                    FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    FileColumns.MEDIA_TYPE_VIDEO.toString()
                )
            )
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaColumns.DATE_ADDED} DESC")
            if (trashed) putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }

        val out = ArrayList<MediaItem>()
        try {
            resolver.query(collection, projection, args, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(BaseColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaColumns.DISPLAY_NAME)
                val takenCol = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
                val addedCol = c.getColumnIndexOrThrow(MediaColumns.DATE_ADDED)
                val typeCol = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
                val bucketIdCol = c.getColumnIndexOrThrow(MediaColumns.BUCKET_ID)
                val bucketNameCol = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
                val durationCol = c.getColumnIndexOrThrow(MediaColumns.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaColumns.SIZE)
                val widthCol = c.getColumnIndexOrThrow(MediaColumns.WIDTH)
                val heightCol = c.getColumnIndexOrThrow(MediaColumns.HEIGHT)
                val mimeCol = c.getColumnIndexOrThrow(MediaColumns.MIME_TYPE)
                val expiresCol = c.getColumnIndexOrThrow(MediaColumns.DATE_EXPIRES)
                val pathCol = c.getColumnIndexOrThrow(MediaColumns.RELATIVE_PATH)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val isVideo = c.getInt(typeCol) == FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val taken = if (c.isNull(takenCol)) 0L else c.getLong(takenCol)
                    val added = c.getLong(addedCol) * 1000L

                    out += MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        name = c.getString(nameCol) ?: "",
                        dateTaken = if (taken > 0) taken else added,
                        isVideo = isVideo,
                        bucketId = c.getString(bucketIdCol) ?: "0",
                        bucketName = c.getString(bucketNameCol) ?: "Other",
                        duration = c.getLong(durationCol),
                        size = c.getLong(sizeCol),
                        width = c.getInt(widthCol),
                        height = c.getInt(heightCol),
                        mimeType = c.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*",
                        dateExpires = c.getLong(expiresCol),
                        relativePath = c.getString(pathCol) ?: ""
                    )
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        out.sortByDescending { it.dateTaken }
        return out
    }
}
