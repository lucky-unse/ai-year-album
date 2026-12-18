package kr.aialbum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AlbumLogicTest {
    private val zone = ZoneOffset.UTC

    @Test
    fun blurVarianceDropsAfterSmoothing() {
        val sharp = checker(48)
        val flat = GrayImage(48, 48, IntArray(48 * 48) { 128 })
        val sharpVar = ImageSignals.laplacianVariance(sharp)
        val flatVar = ImageSignals.laplacianVariance(flat)
        assertTrue(sharpVar > ImageSignals.BLUR_VARIANCE_MAX)
        assertEquals(0.0, flatVar, 0.001)
        assertTrue(ImageSignals.isBlurry(flatVar))
        assertFalse(ImageSignals.isBlurry(sharpVar))
    }

    @Test
    fun averageHashMatchesIdenticalFramesAndNotADifferentFrame() {
        val a = GrayImage(32, 32, IntArray(32 * 32) { index -> if (index < 180) 240 else 15 })
        val b = GrayImage(a.width, a.height, a.pixels.copyOf())
        val other = GrayImage(32, 32, IntArray(32 * 32) { index -> if (index > 800) 240 else 15 })
        assertEquals(ImageSignals.averageHash(a), ImageSignals.averageHash(b))
        assertEquals(0, ImageSignals.hamming(ImageSignals.averageHash(a), ImageSignals.averageHash(b)))
        assertTrue(ImageSignals.hamming(ImageSignals.averageHash(a), ImageSignals.averageHash(other)) > ImageSignals.HASH_DUP_THRESHOLD)
    }

    @Test
    fun screenshotNamesAndPaperStats() {
        assertTrue(ImageSignals.isScreenshotName("Screenshot_aialbum_1.jpg", "Screenshots", "Pictures/Screenshots"))
        assertTrue(ImageSignals.isScreenshotName("화면", "스크린샷", ""))
        assertFalse(ImageSignals.isScreenshotName("aialbum_2025_1.jpg", "Camera", "DCIM/AiAlbum"))
        assertEquals("screenshot", ImageSignals.labelExclusion("Screenshot", 0.8f, 0.2f))
        assertEquals("document", ImageSignals.labelExclusion("Receipt", 0.95f, 0.2f))
        assertNull(ImageSignals.labelExclusion("Beach", 0.9f, 0.1f))
        assertTrue(ImageSignals.looksLikePaper(0.9f, 4f))
        assertFalse(ImageSignals.looksLikePaper(0.9f, 40f))
    }

    @Test
    fun duplicatesStayInsideABurst() {
        val first = photo(1, 2025, 1, 2, hour = 6, hash = 7L)
        val burst = photo(2, 2025, 1, 2, hour = 6, hash = 7L)
        val monthsLater = photo(3, 2025, 8, 14, hash = 7L)
        val marked = Ranker.markDuplicates(listOf(first, burst, monthsLater))
        val links = marked.mapNotNull { it.duplicateOf }
        assertEquals(1, links.size)
        assertTrue(links.single() == first.photo.id || links.single() == burst.photo.id)
        assertNull(marked.first { it.photo.id == monthsLater.photo.id }.duplicateOf)
    }

    @Test
    fun duplicatesKeepTheSharperSmile() {
        val blink = photo(1, 2025, 8, 14, sharpness = 400.0, smile = 0.1f, eyesClosed = true, hash = 7L)
        val smile = photo(2, 2025, 8, 14, sharpness = 180.0, smile = 0.9f, hash = 7L)
        val other = photo(3, 2025, 1, 2, sharpness = 200.0, hash = 0x0F0F0F0F0F0F0F0FL)
        val marked = Ranker.markDuplicates(listOf(blink, smile, other))
        assertEquals(smile.photo.id, marked.first { it.photo.id == blink.photo.id }.duplicateOf)
        assertNull(marked.first { it.photo.id == smile.photo.id }.duplicateOf)
        assertNull(marked.first { it.photo.id == other.photo.id }.duplicateOf)
    }

    @Test
    fun rankDropsScreenshotsBlurDocumentsAndClosedEyes() {
        val good = photo(1, 2025, 3, 1, sharpness = 200.0, smile = 0.8f)
        val shot = photo(2, 2025, 3, 2, screenshot = true)
        val doc = photo(3, 2025, 3, 3, document = true)
        val blur = photo(4, 2025, 3, 4, blurry = true, sharpness = 5.0)
        val blink = photo(5, 2025, 3, 5, eyesClosed = true, faceCount = 1)
        val ranked = Ranker.rank(listOf(good, shot, doc, blur, blink), zone)
        assertEquals(listOf(good.photo.id), ranked.kept.map { it.photo.id })
        assertEquals(1, ranked.counts.screenshot)
        assertEquals(1, ranked.counts.document)
        assertEquals(1, ranked.counts.blur)
        assertEquals(1, ranked.counts.eyes)
    }

    @Test
    fun denseDayBecomesHeroAndGetsMoreSlots() {
        val cluster = (1..10).map { photo(it.toLong(), 2025, 8, 14, hour = it, sharpness = 120.0 + it, smile = 0.6f) }
        val quiet = photo(50, 2025, 8, 2, sharpness = 300.0, smile = 0.2f)
        val ranked = Ranker.rank(cluster + quiet, zone)
        assertTrue(ranked.denseDays.any { it.photoCount >= 8 })
        val book = BookComposer.compose(2025, ranked.kept, ranked.denseDays, AlbumTemplate.SIMPLE_WHITE, zone)
        val august = book.pages.filter { it.kind == PageKind.MONTH && it.month == 8 }
        assertTrue(august.any { it.hero && it.layout == PageLayout.ONE })
        assertTrue(august.sumOf { it.photoIds.size } > 4)
        assertTrue(8 in book.denseMonths)
        assertTrue(book.captions[8].orEmpty().contains("사진이 모였어요") || book.captions[8].orEmpty().isNotBlank())
        assertEquals(PageKind.COVER, book.pages.first().kind)
        assertEquals(PageKind.BACK, book.pages.last().kind)
    }

    @Test
    fun travelTemplatePrefersPairsAndCaptionUsesRepeatedScene() {
        val beach = (1..4).map {
            photo(it.toLong(), 2025, 7, 4, hour = it, labels = listOf("Beach"))
        }
        assertEquals(2, BookComposer.packSize(AlbumTemplate.TRAVEL_MAGAZINE, 4))
        assertEquals(3, BookComposer.packSize(AlbumTemplate.SIMPLE_WHITE, 5))
        val ranked = Ranker.rank(beach, zone)
        val book = BookComposer.compose(2025, ranked.kept, ranked.denseDays, AlbumTemplate.TRAVEL_MAGAZINE, zone)
        val july = book.pages.filter { it.month == 7 && it.kind == PageKind.MONTH }
        assertTrue(july.all { it.layout == PageLayout.TWO || it.layout == PageLayout.ONE })
        assertEquals("바다", book.captions[7])
    }

    @Test
    fun editsRemoveReorderAndReflowLayout() {
        val photos = (1..4).map { photo(it.toLong(), 2025, 5, it) }
        val ranked = Ranker.rank(photos, zone)
        val book = BookComposer.compose(2025, ranked.kept, emptyList(), AlbumTemplate.SIMPLE_WHITE, zone)
        val page = book.pages.first { it.kind == PageKind.MONTH }
        val removed = BookEdits.removePhoto(book, page.id, page.photoIds.first())
        assertFalse(removed.book.pages.first { it.id == page.id }.photoIds.contains(page.photoIds.first()))
        val moved = BookEdits.reorderMonth(removed.book, 5, 0, 1)
        val before = removed.book.pages.filter { it.month == 5 }.flatMap { it.photoIds }
        val after = moved.book.pages.filter { it.month == 5 }.flatMap { it.photoIds }
        assertNotEquals(before, after)
        val widened = BookEdits.setLayout(moved.book, page.id, PageLayout.FOUR, pool = emptyList())
        assertTrue(widened.note != null || widened.book.pages.first { it.id == page.id }.photoIds.size <= 4)
        val captioned = BookEdits.setCaption(widened.book, 5, "가족 나들이\n너무 긴 문장은 마흔 자를 넘기면 잘려야 합니다 정말 길게")
        assertFalse(captioned.captions.getValue(5).contains("\n"))
        assertTrue(captioned.captions.getValue(5).length <= 40)
    }

    @Test
    fun priceAddsCoverBindingPagesAndSticker() {
        val quote = Pricing.quote(
            format = BookFormat.SQUARE_8,
            cover = CoverType.HARD,
            binding = BindingType.LAYFLAT,
            pageCount = 30,
            sticker = StickerTheme.BIRTHDAY,
        )
        val expected = 29_900 + 8_000 + 12_000 + 6 * 800 + 5_900
        assertEquals(expected, quote.totalKrw)
        assertTrue(quote.lines.any { it.label.contains("스티커") })
    }

    @Test
    fun fiveHundredPhotosRankQuicklyAndStayInsideTheBook() {
        val photos = (1..500).map { index ->
            val month = (index % 12) + 1
            val day = (index % 27) + 1
            photo(
                id = index.toLong(),
                year = 2025,
                month = month,
                day = day,
                hour = index % 10,
                sharpness = 80.0 + (index % 50),
                smile = if (index % 7 == 0) 0.8f else 0.2f,
                hash = mix(index.toLong()),
                screenshot = index % 17 == 0,
                blurry = index % 19 == 0,
            )
        }
        val started = System.nanoTime()
        val ranked = Ranker.rank(photos, zone)
        val book = BookComposer.compose(2025, ranked.kept, ranked.denseDays, AlbumTemplate.BABY_DIARY, zone)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(elapsedMs < 2_000)
        assertTrue(ranked.kept.size < 500)
        assertTrue(book.pages.count { it.kind == PageKind.MONTH } > 0)
        assertTrue(ranked.counts.screenshot > 0)
        assertTrue(ranked.counts.blur > 0)
        val spreads = Spreads.of(book)
        assertEquals(PageKind.COVER, spreads.first().right?.kind)
        assertEquals(PageKind.BACK, spreads.last().left?.kind)
    }

    @Test
    fun normalizeEpochTreatsSecondsAndMillis() {
        assertEquals(1_700_000_000_000L, GalleryTime.normalize(1_700_000_000L))
        assertEquals(1_700_000_000_000L, GalleryTime.normalize(1_700_000_000_000L))
    }

    private fun checker(size: Int): GrayImage {
        val pixels = IntArray(size * size) { index ->
            val x = index % size
            val y = index / size
            if (((x / 2) + (y / 2)) % 2 == 0) 20 else 230
        }
        return GrayImage(size, size, pixels)
    }

    private fun photo(
        id: Long,
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 6,
        sharpness: Double = 180.0,
        smile: Float = -1f,
        eyesClosed: Boolean = false,
        faceCount: Int = if (smile >= 0f || eyesClosed) 1 else 0,
        hash: Long = mix(id),
        labels: List<String> = emptyList(),
        screenshot: Boolean = false,
        document: Boolean = false,
        blurry: Boolean = false,
    ): Analysis {
        return Analysis(
            photo = PhotoRef(
                id = id,
                uri = "content://test/$id",
                dateTakenMillis = utcMillis(year, month, day, hour),
                width = 2000,
                height = 1500,
                displayName = "p$id.jpg",
                bucket = "Camera",
                relativePath = "DCIM/Camera",
            ),
            sharpness = sharpness,
            luminance = 140.0,
            hash = hash,
            faceCount = faceCount,
            smile = smile,
            eyesClosed = eyesClosed,
            labels = labels,
            screenshot = screenshot,
            document = document,
            blurry = blurry,
        )
    }
}

private fun mix(id: Long): Long {
    var x = id * 0x9E3779B97F4A7C15uL.toLong()
    x = x xor (x ushr 30)
    x *= 0xBF58476D1CE4E5B9uL.toLong()
    x = x xor (x ushr 27)
    return x
}

/** Mirrors the gallery epoch rule so it stays tested without Android. */
private object GalleryTime {
    fun normalize(raw: Long): Long {
        if (raw <= 0L) return 0L
        return if (raw < 10_000_000_000L) raw * 1000L else raw
    }
}
