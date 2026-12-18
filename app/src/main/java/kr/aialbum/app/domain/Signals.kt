package kr.aialbum.app.domain

/** 8-bit luminance image. Pure Kotlin so blur and duplicate tests run on the JVM. */
class GrayImage(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(width > 0 && height > 0 && pixels.size == width * height)
    }
}

object ImageSignals {
    /** Laplacian variance below this, on a ~160px gray image, is treated as blur. */
    const val BLUR_VARIANCE_MAX = 50.0
    const val HASH_DUP_THRESHOLD = 8

    fun isBlurry(variance: Double): Boolean = variance < BLUR_VARIANCE_MAX

    fun laplacianVariance(image: GrayImage): Double {
        if (image.width < 3 || image.height < 3) return 0.0
        val w = image.width
        val px = image.pixels
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until image.height - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val v = (-4 * px[i] + px[i - 1] + px[i + 1] + px[i - w] + px[i + w]).toDouble()
                sum += v
                sumSq += v * v
                n++
            }
        }
        if (n == 0) return 0.0
        val mean = sum / n
        return (sumSq / n) - mean * mean
    }

    /** 64-bit average hash. Identical frames share a hash; bursts land a few bits apart. */
    fun averageHash(image: GrayImage): Long {
        val cells = 8
        val values = DoubleArray(cells * cells)
        for (y in 0 until cells) {
            for (x in 0 until cells) {
                values[y * cells + x] = blockAverage(image, x, y, cells)
            }
        }
        val avg = values.average()
        var bits = 0L
        for (i in values.indices) {
            if (values[i] >= avg) bits = bits or (1L shl i)
        }
        return bits
    }

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun isScreenshotName(displayName: String, bucket: String, relativePath: String): Boolean {
        val blob = "$displayName $bucket $relativePath".lowercase()
        val keys = arrayOf(
            "screenshot",
            "screen_shot",
            "screen-shot",
            "screencapture",
            "screen capture",
            "스크린샷",
            "화면 캡처",
            "화면캡처",
        )
        return keys.any { blob.contains(it) }
    }

    fun looksLikePaper(whiteRatio: Float, colorfulness: Float): Boolean {
        return whiteRatio >= 0.80f && colorfulness < 14f
    }

    /**
     * Label-based document / screenshot decision.
     * Returns "screenshot", "document", or null. Confidence is 0..1.
     */
    fun labelExclusion(label: String, confidence: Float, whiteRatio: Float): String? {
        val n = label.trim().lowercase()
        if (n == "screenshot" && confidence >= 0.45f) return "screenshot"
        val doc = n == "document" || n == "paper" || n == "receipt" || n == "invoice" ||
            n == "whiteboard" || n == "passport" || n == "letter"
        if (doc && (confidence >= 0.90f || (confidence >= 0.72f && whiteRatio >= 0.45f))) {
            return "document"
        }
        if ((n == "text" || n == "menu" || n == "ticket" || n == "diagram") &&
            confidence >= 0.80f && whiteRatio >= 0.70f
        ) {
            return "document"
        }
        return null
    }

    private fun blockAverage(image: GrayImage, cellX: Int, cellY: Int, cells: Int): Double {
        val x0 = cellX * image.width / cells
        val x1 = ((cellX + 1) * image.width / cells).coerceAtLeast(x0 + 1).coerceAtMost(image.width)
        val y0 = cellY * image.height / cells
        val y1 = ((cellY + 1) * image.height / cells).coerceAtLeast(y0 + 1).coerceAtMost(image.height)
        var sum = 0.0
        var n = 0
        for (y in y0 until y1) {
            val row = y * image.width
            for (x in x0 until x1) {
                sum += image.pixels[row + x]
                n++
            }
        }
        return if (n == 0) 0.0 else sum / n
    }
}

object Score {
    fun of(a: Analysis): Float {
        if (a.screenshot || a.document) return 0f
        var s = 0.40f
        val sharp = (a.sharpness / 500.0).coerceIn(0.0, 1.0)
        s += (sharp * 0.30).toFloat()
        if (a.faceCount in 1..6) s += 0.10f
        if (a.smile >= 0.70f) s += 0.32f
        else if (a.smile >= 0.45f) s += 0.16f
        if (a.eyesClosed) s -= 0.65f
        if (a.blurry) s -= 0.45f
        if (a.duplicateOf != null) s -= 0.50f
        if (a.dark) s -= 0.04f
        val shortSide = minOf(a.photo.width, a.photo.height)
        if (shortSide in 1..599) s -= 0.08f
        return s
    }
}
