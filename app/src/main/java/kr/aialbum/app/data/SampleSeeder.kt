package kr.aialbum.app.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import kr.aialbum.app.domain.utcMillis
import java.util.Random
import kotlin.math.min

/**
 * Writes a small, labeled gallery so a phone with few photos can still walk the 6 steps.
 * Screenshots, documents, blur, duplicates and a dense August day are intentional.
 */
class SampleSeeder(private val context: Context) {
    fun seed(): Int {
        if (Build.VERSION.SDK_INT < 29) {
            error("샘플 사진은 Android 10 이상에서 넣을 수 있어요")
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val existing = countExisting(collection)
        if (existing >= 40) return 0
        var inserted = 0
        for (spec in catalog()) {
            val bitmap = render(spec)
            try {
                if (insert(collection, spec, bitmap)) inserted++
            } finally {
                bitmap.recycle()
            }
        }
        return inserted
    }

    private fun countExisting(collection: android.net.Uri): Int {
        val selection = "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Images.Media._ID),
            selection,
            arrayOf("%aialbum_%"),
            null,
        )?.use { return it.count }
        return 0
    }

    private fun insert(collection: android.net.Uri, spec: Seed, bitmap: Bitmap): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, spec.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, spec.taken)
            put(MediaStore.Images.Media.DATE_ADDED, spec.taken / 1000L)
            put(MediaStore.Images.Media.DATE_MODIFIED, spec.taken / 1000L)
            put(MediaStore.Images.Media.RELATIVE_PATH, spec.relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(collection, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
        } ?: return false
        val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        context.contentResolver.update(uri, done, null, null)
        return true
    }

    private fun render(spec: Seed): Bitmap {
        val source = when (spec.style) {
            Style.DOCUMENT -> drawDocument()
            Style.SCREENSHOT -> drawScreenshot(spec.hue)
            Style.NIGHT -> drawScene(spec.hue, night = true, salt = spec.salt)
            else -> drawScene(spec.hue, night = false, salt = spec.salt)
        }
        if (spec.style != Style.BLUR) return source
        val blurred = BitmapOps.softBlur(source)
        if (blurred !== source) source.recycle()
        return blurred
    }

    private fun drawScene(hue: Float, night: Boolean, salt: Int): Bitmap {
        val portrait = !night && salt % 2 == 0
        val width = if (portrait) 720 else 1080
        val height = if (portrait) 1080 else 720
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        if (night) {
            canvas.drawColor(Color.rgb(8, 12, 28))
            paint.color = Color.rgb(240, 236, 210)
            canvas.drawCircle(w * (0.18f + (salt % 4) * 0.16f), h * 0.2f, w * 0.035f, paint)
            paint.color = Color.rgb(255, 186, 72)
            repeat(5) { index ->
                val x = w * (0.1f + index * 0.17f)
                canvas.drawRect(x, h * 0.46f, x + w * 0.05f, h * 0.62f, paint)
            }
            paint.color = Color.rgb(16, 32, 24)
            canvas.drawRect(0f, h * 0.7f, w, h, paint)
            return bitmap
        }
        when (salt % 5) {
            0 -> {
                canvas.drawColor(Color.HSVToColor(floatArrayOf((190f + hue) % 360f, 0.22f, 0.98f)))
                paint.color = Color.rgb(255, 206, 84)
                canvas.drawCircle(w * 0.76f, h * 0.16f, min(w, h) * 0.07f, paint)
                paint.color = Color.rgb(64, 156, 196)
                canvas.drawRect(0f, h * 0.46f, w, h * 0.62f, paint)
                paint.color = Color.rgb(236, 214, 170)
                canvas.drawRect(0f, h * 0.6f, w, h, paint)
            }
            1 -> {
                canvas.drawColor(Color.HSVToColor(floatArrayOf(208f, 0.12f, 0.94f)))
                paint.color = Color.rgb(38, 46, 58)
                repeat(8) { index ->
                    val bar = h * (0.22f + ((salt * 3 + index * 5) % 9) * 0.07f)
                    val x = w * index / 8f
                    canvas.drawRect(x + 6f, h - bar, x + w / 8f - 6f, h, paint)
                }
            }
            2 -> {
                canvas.drawColor(Color.HSVToColor(floatArrayOf((28f + hue) % 360f, 0.16f, 0.97f)))
                paint.color = Color.rgb(32, 36, 44)
                val cx = w * (0.28f + (salt % 3) * 0.18f)
                canvas.drawCircle(cx, h * 0.36f, min(w, h) * 0.14f, paint)
                canvas.drawRoundRect(cx - w * 0.16f, h * 0.5f, cx + w * 0.16f, h, 48f, 48f, paint)
            }
            3 -> {
                canvas.drawColor(Color.rgb(42, 34, 28))
                paint.color = Color.rgb(255, 232, 196)
                val left = if (salt % 2 == 0) w * 0.08f else w * 0.5f
                canvas.drawRect(left, h * 0.08f, left + w * 0.38f, h * 0.52f, paint)
                paint.color = Color.rgb(92, 70, 52)
                canvas.drawRect(0f, h * 0.78f, w, h, paint)
            }
            else -> {
                canvas.drawColor(Color.HSVToColor(floatArrayOf((hue + 50f) % 360f, 0.42f, 0.32f)))
                paint.color = Color.HSVToColor(floatArrayOf(hue % 360f, 0.5f, 0.96f))
                val radius = min(w, h) * 0.32f
                canvas.drawCircle(w * 0.52f, h * 0.46f, radius, paint)
                paint.color = Color.rgb(255, 214, 72)
                canvas.drawCircle(w * 0.52f, h * 0.46f, radius * 0.28f, paint)
            }
        }
        return bitmap
    }

    private fun drawDocument(): Bitmap {
        val bitmap = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)
        paint.color = Color.rgb(176, 180, 186)
        var y = 160f
        repeat(6) {
            canvas.drawRect(88f, y, 460f, y + 7f, paint)
            y += 120f
        }
        return bitmap
    }

    private fun drawScreenshot(hue: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)
        paint.color = Color.rgb(24, 28, 36)
        canvas.drawRect(0f, 0f, 720f, 72f, paint)
        paint.color = Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.85f))
        canvas.drawRect(0f, 72f, 720f, 220f, paint)
        paint.color = Color.rgb(232, 235, 240)
        var y = 260f
        repeat(7) {
            canvas.drawRoundRect(36f, y, 684f, y + 110f, 24f, 24f, paint)
            paint.color = Color.rgb(190, 196, 206)
            canvas.drawCircle(100f, y + 55f, 28f, paint)
            canvas.drawRoundRect(150f, y + 36f, 480f, y + 56f, 8f, 8f, paint)
            paint.color = Color.rgb(232, 235, 240)
            y += 132f
        }
        return bitmap
    }

    private enum class Style { SCENE, NIGHT, DOCUMENT, SCREENSHOT, BLUR }

    private data class Seed(
        val name: String,
        val relativePath: String,
        val taken: Long,
        val style: Style,
        val hue: Float,
        val salt: Int,
    )

    private fun catalog(): List<Seed> {
        val items = mutableListOf<Seed>()
        fun add(name: String, path: String, year: Int, month: Int, day: Int, hour: Int, style: Style, hue: Float, salt: Int) {
            items += Seed(name, path, utcMillis(year, month, day, hour), style, hue, salt)
        }
        val camera = "DCIM/AiAlbum"
        var salt = 1
        for (month in intArrayOf(1, 3, 5, 8, 11, 12)) {
            add("aialbum_2024_${month}.jpg", camera, 2024, month, min(month, 27), 6, Style.SCENE, month * 18f, salt++)
        }
        for (month in intArrayOf(1, 2, 4, 6, 7, 9, 11, 12)) {
            add("aialbum_2026_${month}.jpg", camera, 2026, month, min(month + 3, 27), 7, Style.SCENE, 40f + month * 12f, salt++)
        }
        for (month in 1..12) {
            add("aialbum_2025_${month}a.jpg", camera, 2025, month, 4, 6, Style.SCENE, month * 21f, salt++)
            add("aialbum_2025_${month}b.jpg", camera, 2025, month, 18, 8, Style.SCENE, month * 21f + 15f, salt++)
        }
        repeat(12) { index ->
            add(
                "aialbum_2025_0814_${index + 1}.jpg",
                camera,
                2025,
                8,
                14,
                6 + (index % 8),
                Style.SCENE,
                20f + index * 18f,
                salt++,
            )
        }
        repeat(3) { index ->
            add("aialbum_night_${index + 1}.jpg", camera, 2025, 12, 20 + index, 11, Style.NIGHT, 220f, salt++)
        }
        repeat(4) { index ->
            add("aialbum_blur_${index + 1}.jpg", camera, 2025, 4, 8 + index, 9, Style.BLUR, 80f + index * 20f, salt++)
        }
        repeat(3) { index ->
            add(
                "aialbum_doc_${index + 1}.jpg",
                "Documents/AiAlbum",
                2025,
                2,
                10 + index,
                10,
                Style.DOCUMENT,
                0f,
                salt++,
            )
        }
        repeat(4) { index ->
            add(
                "Screenshot_aialbum_${index + 1}.jpg",
                "Pictures/Screenshots",
                2025,
                5,
                3 + index,
                12,
                Style.SCREENSHOT,
                210f,
                salt++,
            )
        }
        // Near-duplicates of the first August frame: same salt and hue, different file.
        val burst = items.first { it.name == "aialbum_2025_0814_1.jpg" }
        repeat(3) { index ->
            items += burst.copy(
                name = "aialbum_2025_0814_dup${index + 1}.jpg",
                taken = burst.taken + (index + 1) * 60_000L,
            )
        }
        return items
    }
}
