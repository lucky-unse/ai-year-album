package kr.aialbum.app.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix

object Enhance {
    fun matrix(dark: Boolean): ColorMatrix {
        val contrast = if (dark) 1.16f else 1.06f
        val saturation = if (dark) 1.18f else 1.08f
        val brightness = if (dark) 22f else 6f
        val color = ColorMatrix()
        color.setSaturation(saturation)
        val translate = (1f - contrast) * 127.5f + brightness
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        color.postConcat(contrastMatrix)
        return color
    }

    fun composeMatrix(dark: Boolean): ComposeColorMatrix = ComposeColorMatrix(matrix(dark).array.copyOf())

    fun colorFilter(dark: Boolean): ColorFilter = ColorFilter.colorMatrix(composeMatrix(dark))

    /** Color, brightness, then a light unsharp mask. Used by the before/after compare. */
    fun apply(src: Bitmap, dark: Boolean): Bitmap {
        val colored = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(colored)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix(dark))
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        if (src.width < 3 || src.height < 3) return colored
        val sharp = sharpen(colored, amount = 0.38f)
        if (sharp !== colored) colored.recycle()
        return sharp
    }

    private fun sharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val input = IntArray(w * h)
        src.getPixels(input, 0, w, 0, 0, w, h)
        val output = input.copyOf()
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                output[i] = blend(input, w, i, amount)
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(output, 0, w, 0, 0, w, h)
        return out
    }

    private fun blend(pixels: IntArray, width: Int, index: Int, amount: Float): Int {
        val center = pixels[index]
        val left = pixels[index - 1]
        val right = pixels[index + 1]
        val up = pixels[index - width]
        val down = pixels[index + width]
        var mixed = 0xFF shl 24
        for (shift in intArrayOf(16, 8, 0)) {
            val c = (center shr shift) and 0xFF
            val sharp = (
                5 * c -
                    ((left shr shift) and 0xFF) -
                    ((right shr shift) and 0xFF) -
                    ((up shr shift) and 0xFF) -
                    ((down shr shift) and 0xFF)
                ).coerceIn(0, 255)
            val value = (c * (1f - amount) + sharp * amount).toInt().coerceIn(0, 255)
            mixed = mixed or (value shl shift)
        }
        return mixed
    }
}
