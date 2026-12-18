package kr.aialbum.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

enum class BookFormat(
    val title: String,
    val sizeLabel: String,
    val blurb: String,
    val basePriceKrw: Int,
    val pageWidth: Float,
    val pageHeight: Float,
    val recommended: Boolean,
    val shortName: String,
    val styleLabel: String,
) {
    SQUARE_8("8×8 스퀘어", "20×20cm", "가장 많이 고르는 정사각", 29_900, 1f, 1f, true, "8×8", "스퀘어"),
    LARGE_10("10×10 라지", "25×25cm", "탁자 위에 두는 큰 판형", 42_900, 1f, 1f, false, "10×10", "라지"),
    A4("A4 포트레이트", "21×29.7cm", "세로로 긴 화보", 36_900, 210f, 297f, false, "A4", "포트레이트"),
    MINI_6("6×6 미니", "15×15cm", "가볍게 드는 한 권", 19_900, 1f, 1f, false, "6×6", "미니"),
}

enum class CoverType(val title: String, val extraKrw: Int, val blurb: String) {
    HARD("하드커버", 8_000, "단단한 표지"),
    SOFT("소프트커버", 0, "가벼운 표지"),
}

enum class BindingType(val title: String, val extraKrw: Int, val blurb: String) {
    PUR("일반 PUR", 0, "표준 제본"),
    LAYFLAT("180° 레이플랫", 12_000, "펼치면 가운데가 평평해요"),
}

enum class AlbumTemplate(val title: String, val blurb: String) {
    SIMPLE_WHITE("심플 화이트", "폴라로이드처럼 여백을 남긴 담백한 구성"),
    BABY_DIARY("성장 다이어리", "둥근 프레임과 날짜가 있는 기록"),
    TRAVEL_MAGAZINE("트래블 매거진", "풀블리드와 큰 글자의 화보"),
    CLASSIC_YEARBOOK("클래식 연감", "얇은 선과 단정한 연감"),
}

enum class PageLayout(val slots: Int, val label: String) {
    ONE(1, "1장"),
    TWO(2, "2장"),
    THREE(3, "3장"),
    FOUR(4, "4장"),
    ;

    companion object {
        fun forCount(count: Int): PageLayout = entries.first { it.slots == count.coerceIn(1, 4) }
    }
}

enum class PageKind { COVER, MONTH, BACK }

enum class AccessLevel { UNKNOWN, NONE, PARTIAL, FULL }

data class FilterMode(
    val dropBlur: Boolean = true,
    val dropClosedEyes: Boolean = true,
)

data class YearCount(val year: Int, val count: Int)

data class PhotoRef(
    val id: Long,
    val uri: String,
    val dateTakenMillis: Long,
    val width: Int,
    val height: Int,
    val displayName: String,
    val bucket: String,
    val relativePath: String,
    val mimeType: String = "image/jpeg",
)

data class Analysis(
    val photo: PhotoRef,
    val sharpness: Double,
    val luminance: Double,
    val hash: Long,
    val faceCount: Int = 0,
    val smile: Float = -1f,
    val eyesClosed: Boolean = false,
    val labels: List<String> = emptyList(),
    val screenshot: Boolean = false,
    val document: Boolean = false,
    val blurry: Boolean = false,
    val duplicateOf: Long? = null,
    val dark: Boolean = false,
) {
    fun isExcluded(mode: FilterMode): Boolean {
        if (screenshot || document || duplicateOf != null) return true
        if (mode.dropBlur && blurry) return true
        if (mode.dropClosedEyes && eyesClosed) return true
        return false
    }
}

data class DenseSpan(val startDay: Long, val endDay: Long, val photoCount: Int)

data class ExcludeCounts(
    val screenshot: Int,
    val document: Int,
    val blur: Int,
    val duplicate: Int,
    val eyes: Int,
)

data class RankedYear(
    val marked: List<Analysis>,
    val kept: List<Analysis>,
    val denseDays: List<DenseSpan>,
    val counts: ExcludeCounts,
)

data class BookPage(
    val id: String,
    val kind: PageKind,
    val month: Int,
    val layout: PageLayout,
    val photoIds: List<Long>,
    val hero: Boolean,
)

data class PhotoBook(
    val year: Int,
    val template: AlbumTemplate,
    val pages: List<BookPage>,
    val captions: Map<Int, String>,
    val denseMonths: Set<Int>,
)

data class EditResult(val book: PhotoBook, val note: String? = null)

data class Spread(val left: BookPage?, val right: BookPage?)

fun epochDay(millis: Long, zone: ZoneId): Long {
    if (millis <= 0L) return Long.MIN_VALUE
    return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
}

fun monthOf(millis: Long, zone: ZoneId): Int {
    if (millis <= 0L) return 0
    return Instant.ofEpochMilli(millis).atZone(zone).monthValue
}

fun yearOf(millis: Long, zone: ZoneId): Int {
    if (millis <= 0L) return 0
    return Instant.ofEpochMilli(millis).atZone(zone).year
}

fun formatDay(millis: Long, zone: ZoneId): String {
    if (millis <= 0L) return "날짜 없음"
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    return "${date.monthValue}월 ${date.dayOfMonth}일"
}

fun formatSpan(span: DenseSpan): String {
    val start = LocalDate.ofEpochDay(span.startDay)
    if (span.startDay == span.endDay) {
        return "${start.monthValue}월 ${start.dayOfMonth}일"
    }
    val end = LocalDate.ofEpochDay(span.endDay)
    return "${start.monthValue}월 ${start.dayOfMonth}일 – ${end.monthValue}월 ${end.dayOfMonth}일"
}

/** Midday UTC, so the calendar day is stable in Korea and in UTC. */
fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 6): Long =
    LocalDate.of(year, month, day).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

fun formatWon(amount: Int): String = "%,d".format(Locale.KOREA, amount) + "원"

object SceneLabels {
    private val ko = mapOf(
        "Beach" to "바다",
        "Sea" to "바다",
        "Ocean" to "바다",
        "Mountain" to "산",
        "Sky" to "하늘",
        "Food" to "음식",
        "Cake" to "케이크",
        "Flower" to "꽃",
        "Dog" to "반려견",
        "Cat" to "고양이",
        "Baby" to "아기",
        "Child" to "아이",
        "Smile" to "미소",
        "People" to "사람",
        "Snow" to "눈",
        "Wedding" to "특별한 날",
        "Building" to "거리",
        "City" to "도시",
        "Tree" to "나무",
        "Plant" to "식물",
        "Restaurant" to "식당",
        "Table" to "식탁",
        "Sunset" to "노을",
        "Lake" to "호수",
        "River" to "강",
        "Park" to "공원",
        "Garden" to "정원",
        "Bird" to "새",
        "Fruit" to "과일",
        "Dessert" to "디저트",
        "Coffee" to "커피",
        "Sport" to "운동",
        "Fireworks" to "불꽃",
        "Night" to "밤",
    )

    fun korean(label: String): String? = ko.entries.firstOrNull { it.key.equals(label, ignoreCase = true) }?.value

    fun isKnown(label: String): Boolean = korean(label) != null
}
