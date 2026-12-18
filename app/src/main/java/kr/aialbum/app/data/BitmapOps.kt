package kr.aialbum.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kr.aialbum.app.domain.GrayImage
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.max

object BitmapOps {
    fun decode(resolver: ContentResolver, uri: Uri, target: Int): Bitmap? {
        return try {
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, target)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val degrees = ExifInterface(ByteArrayInputStream(bytes)).rotationDegrees
            rotate(decoded, degrees)
        } catch (_: Throwable) {
            null
        }
    }

    fun toGray(bitmap: Bitmap, maxSide: Int): GrayImage {
        val scale = maxSide.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val w = (bitmap.width * scale).toInt().coerceIn(8, bitmap.width.coerceAtLeast(8))
        val h = (bitmap.height * scale).toInt().coerceIn(8, bitmap.height.coerceAtLeast(8))
        val small = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h)
        for (i in pixels.indices) {
            val color = pixels[i]
            val r = (color shr 16) and 0xff
            val g = (color shr 8) and 0xff
            val b = color and 0xff
            gray[i] = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
        }
        if (small !== bitmap) small.recycle()
        return GrayImage(w, h, gray)
    }

    fun meanLuminance(image: GrayImage): Double {
        if (image.pixels.isEmpty()) return 0.0
        var sum = 0.0
        for (p in image.pixels) sum += p
        return sum / image.pixels.size
    }

    /** White pixel ratio and mean channel difference. Paper is white and nearly gray. */
    fun paperStats(bitmap: Bitmap): Pair<Float, Float> {
        val step = 4
        var white = 0
        var n = 0
        var color = 0.0
        val row = IntArray(bitmap.width)
        var y = 0
        while (y < bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            var x = 0
            while (x < bitmap.width) {
                val c = row[x]
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                if (r > 245 && g > 245 && b > 245) white++
                color += abs(r - g) + abs(g - b)
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return 0f to 0f
        return white.toFloat() / n to (color / n).toFloat()
    }

    /** Crush detail so the blur detector has a real negative sample. */
    fun softBlur(src: Bitmap): Bitmap {
        val tinyW = 12
        val tinyH = (src.height * tinyW / src.width.coerceAtLeast(1)).coerceAtLeast(16)
        val tiny = Bitmap.createScaledBitmap(src, tinyW, tinyH, true)
        val back = Bitmap.createScaledBitmap(tiny, src.width, src.height, true)
        if (tiny !== src) tiny.recycle()
        return back
    }

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        var size = 1
        val maxDim = max(width, height)
        while (maxDim / size > target) size *= 2
        return size.coerceAtLeast(1)
    }

    private fun rotate(src: Bitmap, degrees: Int): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return src
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (out !== src) src.recycle()
        return out
    }
}
