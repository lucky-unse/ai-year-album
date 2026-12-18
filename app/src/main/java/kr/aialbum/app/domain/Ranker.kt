package kr.aialbum.app.domain

import java.time.ZoneId

object Ranker {
    /** Near-duplicates are a burst, not the same composition months apart. */
    private const val DUP_WINDOW_MILLIS = 36L * 60L * 60L * 1000L

    fun rank(
        raw: List<Analysis>,
        zone: ZoneId,
        mode: FilterMode = FilterMode(),
    ): RankedYear {
        val marked = markDuplicates(raw)
        val eligibleForDensity = marked.filter { !it.screenshot && !it.document && !it.blurry }
        val dense = denseSpans(eligibleForDensity, zone)
        val counts = countsOf(marked)
        val kept = marked
            .filter { !it.isExcluded(mode) }
            .sortedWith(compareByDescending<Analysis> { Score.of(it) }.thenBy { it.photo.id })
        return RankedYear(marked = marked, kept = kept, denseDays = dense, counts = counts)
    }

    fun markDuplicates(items: List<Analysis>, threshold: Int = ImageSignals.HASH_DUP_THRESHOLD): List<Analysis> {
        val n = items.size
        if (n < 2) return items
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var i = x
            while (parent[i] != i) {
                parent[i] = parent[parent[i]]
                i = parent[i]
            }
            return i
        }
        fun union(a: Int, b: Int) {
            val pa = find(a)
            val pb = find(b)
            if (pa != pb) parent[pb] = pa
        }
        for (i in 0 until n) {
            val hi = items[i].hash
            val ti = items[i].photo.dateTakenMillis
            for (j in i + 1 until n) {
                val gap = kotlin.math.abs(ti - items[j].photo.dateTakenMillis)
                if (gap <= DUP_WINDOW_MILLIS && ImageSignals.hamming(hi, items[j].hash) <= threshold) {
                    union(i, j)
                }
            }
        }
        val duplicateOf = HashMap<Long, Long>()
        for (group in (0 until n).groupBy { find(it) }.values) {
            if (group.size < 2) continue
            val winner = group.maxWith(
                compareBy<Int> { Score.of(items[it]) }
                    .thenBy { items[it].sharpness }
                    .thenByDescending { items[it].photo.id },
            )
            val winnerId = items[winner].photo.id
            for (idx in group) {
                if (idx == winner) continue
                duplicateOf[items[idx].photo.id] = winnerId
            }
        }
        if (duplicateOf.isEmpty()) return items
        return items.map { item ->
            val winner = duplicateOf[item.photo.id] ?: return@map item
            item.copy(duplicateOf = winner)
        }
    }

    fun denseSpans(photos: List<Analysis>, zone: ZoneId): List<DenseSpan> {
        val byDay = photos
            .mapNotNull { photo ->
                val day = epochDay(photo.photo.dateTakenMillis, zone)
                if (day == Long.MIN_VALUE) null else day to photo
            }
            .groupBy({ it.first }, { it.second })
        val days = byDay.keys.sorted()
        val covered = HashSet<Long>()
        val spans = mutableListOf<DenseSpan>()
        for (start in days) {
            val window = days.filter { it in start..start + 2 }
            if (window.size < 2) continue
            val count = window.sumOf { byDay.getValue(it).size }
            if (count >= 12 && window.none { it in covered }) {
                spans += DenseSpan(start, window.last(), count)
                covered += window
            }
        }
        for (day in days) {
            if (day in covered) continue
            val count = byDay.getValue(day).size
            if (count >= 8) {
                spans += DenseSpan(day, day, count)
                covered += day
            }
        }
        return spans.sortedBy { it.startDay }
    }

    fun dayInSpan(day: Long, spans: List<DenseSpan>): Boolean {
        if (day == Long.MIN_VALUE) return false
        return spans.any { day in it.startDay..it.endDay }
    }

    private fun countsOf(items: List<Analysis>): ExcludeCounts {
        var screenshot = 0
        var document = 0
        var blur = 0
        var duplicate = 0
        var eyes = 0
        for (item in items) {
            when {
                item.screenshot -> screenshot++
                item.document -> document++
                item.blurry -> blur++
                item.duplicateOf != null -> duplicate++
                item.eyesClosed -> eyes++
            }
        }
        return ExcludeCounts(screenshot, document, blur, duplicate, eyes)
    }
}
