package kr.aialbum.app.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import kr.aialbum.app.domain.AccessLevel
import kr.aialbum.app.domain.PhotoRef
import kr.aialbum.app.domain.YearCount
import kr.aialbum.app.domain.yearOf
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class GalleryRepository(private val context: Context) {
    private val resolver get() = context.contentResolver

    fun accessLevel(): AccessLevel {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= 34 -> when {
                granted(android.Manifest.permission.READ_MEDIA_IMAGES) -> AccessLevel.FULL
                granted(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> AccessLevel.PARTIAL
                else -> AccessLevel.NONE
            }
            Build.VERSION.SDK_INT >= 33 ->
                if (granted(android.Manifest.permission.READ_MEDIA_IMAGES)) AccessLevel.FULL else AccessLevel.NONE
            else ->
                if (granted(android.Manifest.permission.READ_EXTERNAL_STORAGE)) AccessLevel.FULL else AccessLevel.NONE
        }
    }

    fun yearCounts(zone: ZoneId): List<YearCount> {
        val grouped = loadAll().groupBy { yearOf(it.dateTakenMillis, zone) }
        return grouped
            .map { (year, photos) -> YearCount(year, photos.size) }
            .sortedWith(compareBy<YearCount> { it.year == 0 }.thenByDescending { it.year })
    }

    fun photosForYear(year: Int, zone: ZoneId): List<PhotoRef> {
        return loadAll()
            .filter { yearOf(it.dateTakenMillis, zone) == year }
            .sortedBy { it.dateTakenMillis }
    }

    fun photoFromUri(uri: Uri, id: Long, zone: ZoneId): PhotoRef {
        var name = "사진"
        var width = 0
        var height = 0
        var mime = "image/jpeg"
        var taken = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                name = cursor.string(OpenableColumns.DISPLAY_NAME)
                    ?: cursor.string(MediaStore.Images.Media.DISPLAY_NAME)
                    ?: name
                width = cursor.int(MediaStore.Images.Media.WIDTH)
                height = cursor.int(MediaStore.Images.Media.HEIGHT)
                mime = cursor.string(MediaStore.Images.Media.MIME_TYPE) ?: mime
                val rawTaken = cursor.long(MediaStore.Images.Media.DATE_TAKEN)
                val added = cursor.long(MediaStore.Images.Media.DATE_ADDED)
                taken = when {
                    rawTaken > 0L -> normalizeEpoch(rawTaken)
                    added > 0L -> added * 1000L
                    else -> 0L
                }
            }
        }
        if (taken == 0L) {
            taken = exifTime(uri, zone)
        }
        return PhotoRef(
            id = id,
            uri = uri.toString(),
            dateTakenMillis = taken,
            width = width,
            height = height,
            displayName = name,
            bucket = "",
            relativePath = "",
            mimeType = mime,
        )
    }

    private fun loadAll(): List<PhotoRef> {
        if (accessLevel() == AccessLevel.NONE) return emptyList()
        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projection += MediaStore.Images.Media.RELATIVE_PATH
        }
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val result = ArrayList<PhotoRef>()
        resolver.query(uri, projection.toTypedArray(), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.long(MediaStore.Images.Media._ID)
                val rawTaken = cursor.long(MediaStore.Images.Media.DATE_TAKEN)
                val added = cursor.long(MediaStore.Images.Media.DATE_ADDED)
                val taken = when {
                    rawTaken > 0L -> normalizeEpoch(rawTaken)
                    added > 0L -> added * 1000L
                    else -> 0L
                }
                val contentUri = android.content.ContentUris.withAppendedId(uri, id)
                result += PhotoRef(
                    id = id,
                    uri = contentUri.toString(),
                    dateTakenMillis = taken,
                    width = cursor.int(MediaStore.Images.Media.WIDTH),
                    height = cursor.int(MediaStore.Images.Media.HEIGHT),
                    displayName = cursor.string(MediaStore.Images.Media.DISPLAY_NAME) ?: "사진",
                    bucket = cursor.string(MediaStore.Images.Media.BUCKET_DISPLAY_NAME) ?: "",
                    relativePath = if (Build.VERSION.SDK_INT >= 29) {
                        cursor.string(MediaStore.Images.Media.RELATIVE_PATH) ?: ""
                    } else {
                        ""
                    },
                    mimeType = cursor.string(MediaStore.Images.Media.MIME_TYPE) ?: "image/jpeg",
                )
            }
        }
        return result
    }

    private fun exifTime(uri: Uri, zone: ZoneId): Long {
        return try {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                parseExif(raw, zone)
            } ?: 0L
        } catch (_: Throwable) {
            0L
        }
    }

    private fun android.database.Cursor.string(column: String): String? {
        val index = getColumnIndex(column)
        if (index < 0 || isNull(index)) return null
        return getString(index)
    }

    private fun android.database.Cursor.long(column: String): Long {
        val index = getColumnIndex(column)
        if (index < 0 || isNull(index)) return 0L
        return getLong(index)
    }

    private fun android.database.Cursor.int(column: String): Int {
        val index = getColumnIndex(column)
        if (index < 0 || isNull(index)) return 0
        return getInt(index)
    }

    companion object {
        private val exifFormat = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

        fun normalizeEpoch(raw: Long): Long {
            if (raw <= 0L) return 0L
            return if (raw < 10_000_000_000L) raw * 1000L else raw
        }

        fun parseExif(raw: String?, zone: ZoneId): Long {
            if (raw.isNullOrBlank()) return 0L
            return try {
                LocalDateTime.parse(raw.trim(), exifFormat).atZone(zone).toInstant().toEpochMilli()
            } catch (_: Throwable) {
                0L
            }
        }
    }
}
