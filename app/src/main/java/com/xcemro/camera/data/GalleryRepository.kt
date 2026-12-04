package com.xcemro.camera.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.MediaExifDetails
import com.xcemro.camera.model.MediaItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DeleteMediaResult {
    data object Deleted : DeleteMediaResult
    data class RequiresConfirmation(val intentSender: IntentSender) : DeleteMediaResult
    data class Failed(val message: String) : DeleteMediaResult
}

class GalleryRepository(private val context: Context) {

    suspend fun loadXcemroMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        items.addAll(queryImages())
        items.addAll(queryVideos())
        items.sortedByDescending { it.dateAddedSec }
    }

    private fun queryImages(): List<MediaItem> {
        val list = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%XCEMRO%", "XCEMRO_%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Images.Media.DATA} LIKE ? OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%/XCEMRO/%", "XCEMRO_%")
        }

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            selectionArgs,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                list.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = cursor.getString(nameCol) ?: "XCEMRO_IMG.jpg",
                        mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                        isVideo = false,
                        durationMs = 0L,
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedSec = cursor.getLong(dateCol),
                        width = cursor.getInt(widthCol),
                        height = cursor.getInt(heightCol)
                    )
                )
            }
        }
        return list
    }

    private fun queryVideos(): List<MediaItem> {
        val list = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%XCEMRO%", "XCEMRO_%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Video.Media.DATA} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%/XCEMRO/%", "XCEMRO_%")
        }

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            selectionArgs,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                list.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = cursor.getString(nameCol) ?: "XCEMRO_VID.mp4",
                        mimeType = cursor.getString(mimeCol) ?: "video/mp4",
                        isVideo = true,
                        durationMs = cursor.getLong(durationCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedSec = cursor.getLong(dateCol),
                        width = cursor.getInt(widthCol),
                        height = cursor.getInt(heightCol)
                    )
                )
            }
        }
        return list
    }

    suspend fun deleteMediaItem(item: MediaItem): DeleteMediaResult = withContext(Dispatchers.IO) {
        try {
            val rows = context.contentResolver.delete(item.uri, null, null)
            if (rows > 0) {
                DeleteMediaResult.Deleted
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(item.uri)
                )
                DeleteMediaResult.RequiresConfirmation(pendingIntent.intentSender)
            } else {
                DeleteMediaResult.Failed("Item tidak dapat dihapus")
            }
        } catch (securityException: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(item.uri)
                )
                DeleteMediaResult.RequiresConfirmation(pendingIntent.intentSender)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                securityException is RecoverableSecurityException
            ) {
                DeleteMediaResult.RequiresConfirmation(
                    securityException.userAction.actionIntent.intentSender
                )
            } else {
                DeleteMediaResult.Failed(securityException.localizedMessage ?: "Izin hapus ditolak")
            }
        } catch (e: Exception) {
            DeleteMediaResult.Failed(e.localizedMessage ?: "Gagal menghapus media")
        }
    }

    suspend fun readExifDetails(item: MediaItem): MediaExifDetails = withContext(Dispatchers.IO) {
        val resolution = if (item.width > 0 && item.height > 0) {
            "${item.width} × ${item.height}"
        } else {
            "Tidak diketahui"
        }
        val formattedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            .format(Date(item.dateAddedSec * 1000L))

        if (item.isVideo) {
            return@withContext MediaExifDetails(
                resolution = resolution,
                fileSizeFormatted = CameraLogic.formatFileSize(item.sizeBytes),
                capturedAt = formattedDate
            )
        }

        return@withContext try {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)
                val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                val exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                    if (sec > 0.0 && sec < 1.0) "1/${(1.0 / sec).toInt()}s" else "${sec}s"
                }
                val aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { raw ->
                    val parts = raw.split("/")
                    if (parts.size == 2) {
                        val num = parts[0].toDoubleOrNull()
                        val den = parts[1].toDoubleOrNull()
                        if (num != null && den != null && den != 0.0) {
                            String.format(Locale.US, "%.1f mm", num / den)
                        } else {
                            null
                        }
                    } else {
                        "$raw mm"
                    }
                }
                MediaExifDetails(
                    resolution = resolution,
                    fileSizeFormatted = CameraLogic.formatFileSize(item.sizeBytes),
                    capturedAt = formattedDate,
                    deviceModel = model,
                    iso = iso?.let { "ISO $it" },
                    exposureTime = exposure,
                    aperture = aperture,
                    focalLength = focal
                )
            } ?: MediaExifDetails(
                resolution = resolution,
                fileSizeFormatted = CameraLogic.formatFileSize(item.sizeBytes),
                capturedAt = formattedDate
            )
        } catch (_: Exception) {
            MediaExifDetails(
                resolution = resolution,
                fileSizeFormatted = CameraLogic.formatFileSize(item.sizeBytes),
                capturedAt = formattedDate
            )
        }
    }
}
