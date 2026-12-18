package kr.aialbum.app.domain

object BookEdits {
    fun removePhoto(book: PhotoBook, pageId: String, photoId: Long): EditResult {
        val pages = book.pages.mapNotNull { page ->
            if (page.id != pageId) return@mapNotNull page
            val ids = page.photoIds.filterNot { it == photoId }
            when {
                ids.isEmpty() && page.kind != PageKind.MONTH ->
                    page.copy(photoIds = emptyList(), layout = PageLayout.ONE, hero = page.kind == PageKind.COVER)
                ids.isEmpty() -> null
                else -> page.copy(
                    photoIds = ids,
                    layout = PageLayout.forCount(ids.size),
                    hero = page.hero && ids.size == 1,
                )
            }
        }
        return EditResult(book.copy(pages = pages))
    }

    fun addPhoto(book: PhotoBook, pageId: String, photoId: Long): EditResult {
        val page = book.pages.find { it.id == pageId }
            ?: return EditResult(book, "페이지를 찾지 못했어요")
        if (page.kind == PageKind.BACK) return EditResult(book, "뒷표지에는 사진을 넣지 않아요")
        if (photoId in page.photoIds) return EditResult(book, "이미 있는 사진이에요")
        if (page.photoIds.size >= 4) return EditResult(book, "한 페이지에는 4장까지예요")
        val ids = page.photoIds + photoId
        val pages = book.pages.map { current ->
            if (current.id != pageId) current
            else current.copy(photoIds = ids, layout = PageLayout.forCount(ids.size), hero = false)
        }
        return EditResult(book.copy(pages = pages))
    }

    fun replacePhoto(book: PhotoBook, pageId: String, fromId: Long, toId: Long): EditResult {
        if (fromId == toId) return EditResult(book)
        val page = book.pages.find { it.id == pageId } ?: return EditResult(book, "페이지를 찾지 못했어요")
        if (fromId !in page.photoIds) return EditResult(book, "바꿀 사진을 찾지 못했어요")
        val pages = book.pages.map { current ->
            if (current.id != pageId) current
            else current.copy(photoIds = current.photoIds.map { if (it == fromId) toId else it }.distinct())
        }
        return EditResult(book.copy(pages = pages))
    }

    fun setLayout(book: PhotoBook, pageId: String, layout: PageLayout, pool: List<Long>): EditResult {
        val page = book.pages.find { it.id == pageId } ?: return EditResult(book, "페이지를 찾지 못했어요")
        if (page.kind == PageKind.BACK) return EditResult(book, "뒷표지 레이아웃은 바꿀 수 없어요")
        val want = layout.slots
        val ids = page.photoIds.toMutableList()
        if (ids.size > want) {
            while (ids.size > want) ids.removeAt(ids.lastIndex)
        }
        var note: String? = null
        if (ids.size < want) {
            for (candidate in pool) {
                if (ids.size >= want) break
                if (candidate !in ids) ids += candidate
            }
            if (ids.size < want) {
                note = "후보는 ${ids.size}장뿐이라 그만큼만 배치했어요"
            }
        }
        if (ids.isEmpty()) return EditResult(book, "넣을 사진이 없어요")
        val actual = PageLayout.forCount(ids.size)
        val pages = book.pages.map { current ->
            if (current.id != pageId) current
            else current.copy(photoIds = ids.toList(), layout = actual, hero = page.hero && actual == PageLayout.ONE)
        }
        return EditResult(book.copy(pages = pages), note)
    }

    fun reorderMonth(book: PhotoBook, month: Int, from: Int, to: Int): EditResult {
        if (from == to) return EditResult(book)
        val indices = book.pages.indices.filter { book.pages[it].kind == PageKind.MONTH && book.pages[it].month == month }
        if (indices.isEmpty()) return EditResult(book)
        val pages = book.pages.toMutableList()
        val ids = indices.flatMap { pages[it].photoIds }.toMutableList()
        if (from !in ids.indices || to !in ids.indices) return EditResult(book)
        val moved = ids.removeAt(from)
        ids.add(to, moved)
        var cursor = 0
        for (index in indices) {
            val page = pages[index]
            val count = page.photoIds.size
            pages[index] = page.copy(photoIds = ids.subList(cursor, (cursor + count).coerceAtMost(ids.size)).toList())
            cursor += count
        }
        return EditResult(book.copy(pages = pages))
    }

    fun setCaption(book: PhotoBook, month: Int, text: String): PhotoBook {
        val cleaned = text.replace("\n", " ").take(40)
        return book.copy(captions = book.captions + (month to cleaned))
    }
}
