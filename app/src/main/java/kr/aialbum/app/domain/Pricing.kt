package kr.aialbum.app.domain

enum class StickerTheme(val title: String, val blurb: String, val priceKrw: Int) {
    NONE("선택 안 함", "스티커 없이 앨범만", 0),
    BIRTHDAY("생일", "생일 스티커 시트", 5_900),
    GRADUATION("졸업", "졸업 스티커 시트", 5_900),
    ANNIVERSARY("기념일", "기념일 스티커 시트", 5_900),
}

data class PriceLine(val label: String, val amountKrw: Int)

data class Quote(val lines: List<PriceLine>, val totalKrw: Int)

object Pricing {
    const val INCLUDED_PAGES = 24
    const val EXTRA_PAGE_KRW = 800

    fun quote(
        format: BookFormat,
        cover: CoverType,
        binding: BindingType,
        pageCount: Int,
        sticker: StickerTheme,
    ): Quote {
        val lines = mutableListOf<PriceLine>()
        lines += PriceLine("${format.title} · ${format.sizeLabel}", format.basePriceKrw)
        if (cover.extraKrw > 0) lines += PriceLine(cover.title, cover.extraKrw)
        if (binding.extraKrw > 0) lines += PriceLine(binding.title, binding.extraKrw)
        val extraPages = (pageCount - INCLUDED_PAGES).coerceAtLeast(0)
        if (extraPages > 0) {
            lines += PriceLine("추가 페이지 ${extraPages}장", extraPages * EXTRA_PAGE_KRW)
        }
        if (sticker != StickerTheme.NONE) {
            lines += PriceLine("스티커 시트 · ${sticker.title}", sticker.priceKrw)
        }
        return Quote(lines, lines.sumOf { it.amountKrw })
    }
}
