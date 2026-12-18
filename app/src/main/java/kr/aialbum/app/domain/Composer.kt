package kr.aialbum.app.domain

import java.time.ZoneId

object BookComposer {
    fun compose(
        year: Int,
        kept: List<Analysis>,
        denseDays: List<DenseSpan>,
        template: AlbumTemplate,
        zone: ZoneId,
    ): PhotoBook {
        val byMonth = kept.groupBy { monthOf(it.photo.dateTakenMillis, zone) }
        val pages = mutableListOf<BookPage>()
        val captions = linkedMapOf<Int, String>()
        val denseMonths = mutableSetOf<Int>()
        var seq = 1
        fun nextId() = "p${seq++}"

        val coverPhoto = kept.maxWithOrNull(
            compareBy<Analysis> { Score.of(it) }.thenByDescending { it.photo.id },
        )
        pages += BookPage(
            id = nextId(),
            kind = PageKind.COVER,
            month = 0,
            layout = PageLayout.ONE,
            photoIds = listOfNotNull(coverPhoto?.photo?.id),
            hero = true,
        )

        for (month in 0..12) {
            val monthPhotos = byMonth[month].orEmpty()
            if (monthPhotos.isEmpty()) continue
            val selected = selectMonth(monthPhotos, denseDays, zone)
            if (selected.isEmpty()) continue
            val monthDense = selected.any { Ranker.dayInSpan(epochDay(it.photo.dateTakenMillis, zone), denseDays) }
            if (monthDense && month in 1..12) denseMonths += month
            captions[month] = suggestCaption(month, selected, monthDense)
            pages += layoutMonth(month, selected, denseDays, template, zone, ::nextId)
        }

        pages += BookPage(
            id = nextId(),
            kind = PageKind.BACK,
            month = 0,
            layout = PageLayout.ONE,
            photoIds = emptyList(),
            hero = false,
        )
        return PhotoBook(
            year = year,
            template = template,
            pages = pages,
            captions = captions,
            denseMonths = denseMonths,
        )
    }

    fun selectMonth(
        photos: List<Analysis>,
        denseDays: List<DenseSpan>,
        zone: ZoneId,
    ): List<Analysis> {
        if (photos.isEmpty()) return emptyList()
        val dayOf = { a: Analysis -> epochDay(a.photo.dateTakenMillis, zone) }
        val hasDense = photos.any { Ranker.dayInSpan(dayOf(it), denseDays) }
        val monthCap = if (hasDense) 8 else 5
        val byDay = photos.groupBy(dayOf)
        val picked = LinkedHashMap<Long, Analysis>()
        for (day in byDay.keys.sorted()) {
            val cap = if (Ranker.dayInSpan(day, denseDays)) 5 else 2
            val best = byDay.getValue(day).sortedWith(selectionOrder(day, denseDays)).take(cap)
            for (photo in best) picked.putIfAbsent(photo.photo.id, photo)
        }
        if (picked.size < monthCap) {
            for (photo in photos.sortedWith(selectionOrder(Long.MIN_VALUE, denseDays))) {
                if (picked.size >= monthCap) break
                picked.putIfAbsent(photo.photo.id, photo)
            }
        }
        val must = byDay
            .filterKeys { Ranker.dayInSpan(it, denseDays) }
            .map { (_, list) -> list.maxWith(selectionOrder(Long.MIN_VALUE, denseDays)).photo.id }
            .toSet()
        val ordered = picked.values.sortedWith(compareBy({ it.photo.dateTakenMillis }, { it.photo.id }))
        if (ordered.size <= monthCap) return ordered
        val drop = ordered
            .filter { it.photo.id !in must }
            .sortedWith(compareBy<Analysis> { Score.of(it) }.thenByDescending { it.photo.id })
            .map { it.photo.id }
            .toMutableList()
        val keep = ordered.map { it.photo.id }.toMutableSet()
        for (id in drop) {
            if (keep.size <= monthCap) break
            keep.remove(id)
        }
        return ordered.filter { it.photo.id in keep }
    }

    fun suggestCaption(month: Int, photos: List<Analysis>, dense: Boolean): String {
        val counts = photos
            .flatMap { it.labels }
            .mapNotNull { SceneLabels.korean(it) }
            .groupingBy { it }
            .eachCount()
        val top = counts.maxByOrNull { it.value }?.takeIf { it.value >= 2 }?.key
        return when {
            month == 0 -> ""
            dense && top != null -> "${month}월, $top"
            dense -> "${month}월에 사진이 모였어요"
            top != null -> top
            else -> ""
        }
    }

    private fun layoutMonth(
        month: Int,
        selected: List<Analysis>,
        denseDays: List<DenseSpan>,
        template: AlbumTemplate,
        zone: ZoneId,
        nextId: () -> String,
    ): List<BookPage> {
        val heroIds = selected
            .groupBy { epochDay(it.photo.dateTakenMillis, zone) }
            .filterKeys { Ranker.dayInSpan(it, denseDays) }
            .map { (_, list) -> list.maxWith(compareBy<Analysis> { Score.of(it) }.thenBy { it.photo.id }).photo.id }
            .toSet()
        val pages = mutableListOf<BookPage>()
        val buffer = mutableListOf<Analysis>()
        fun flush() {
            var index = 0
            while (index < buffer.size) {
                val remain = buffer.size - index
                val count = packSize(template, remain)
                val slice = buffer.subList(index, index + count)
                pages += BookPage(
                    id = nextId(),
                    kind = PageKind.MONTH,
                    month = month,
                    layout = PageLayout.forCount(count),
                    photoIds = slice.map { it.photo.id },
                    hero = false,
                )
                index += count
            }
            buffer.clear()
        }
        for (photo in selected) {
            if (photo.photo.id in heroIds) {
                flush()
                pages += BookPage(
                    id = nextId(),
                    kind = PageKind.MONTH,
                    month = month,
                    layout = PageLayout.ONE,
                    photoIds = listOf(photo.photo.id),
                    hero = true,
                )
            } else {
                buffer += photo
            }
        }
        flush()
        return pages
    }

    fun packSize(template: AlbumTemplate, remaining: Int): Int {
        val prefer = when (template) {
            AlbumTemplate.SIMPLE_WHITE -> 4
            AlbumTemplate.BABY_DIARY -> 3
            AlbumTemplate.TRAVEL_MAGAZINE -> 2
            AlbumTemplate.CLASSIC_YEARBOOK -> 2
        }
        if (remaining <= prefer) return remaining.coerceAtLeast(1)
        if (remaining - prefer == 1 && prefer >= 2) return prefer - 1
        return prefer
    }

    private fun selectionOrder(day: Long, denseDays: List<DenseSpan>): Comparator<Analysis> {
        val denseBoost = if (Ranker.dayInSpan(day, denseDays)) 0.10f else 0f
        return compareByDescending<Analysis> { Score.of(it) + denseBoost }
            .thenBy { it.photo.dateTakenMillis }
            .thenBy { it.photo.id }
    }
}

object Spreads {
    fun of(book: PhotoBook): List<Spread> {
        val cover = book.pages.firstOrNull { it.kind == PageKind.COVER }
        val back = book.pages.lastOrNull { it.kind == PageKind.BACK }
        val content = book.pages.filter { it.kind == PageKind.MONTH }
        val out = mutableListOf<Spread>()
        out += Spread(left = null, right = cover)
        var index = 0
        while (index < content.size) {
            val left = content[index]
            val right = content.getOrNull(index + 1)
            out += Spread(left, right)
            index += if (right == null) 1 else 2
        }
        out += Spread(left = back, right = null)
        return out
    }
}
