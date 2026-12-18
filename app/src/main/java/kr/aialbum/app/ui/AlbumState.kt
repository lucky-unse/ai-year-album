package kr.aialbum.app.ui

import kr.aialbum.app.domain.AccessLevel
import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.PageLayout
import kr.aialbum.app.domain.PhotoBook
import kr.aialbum.app.domain.StickerTheme
import kr.aialbum.app.domain.YearCount

enum class WizardStep(val index: Int, val label: String) {
    YEAR(0, "연도"),
    SCAN(1, "분석"),
    SPEC(2, "사양"),
    EDITOR(3, "구성"),
    PROOF(4, "교정"),
    ORDER(5, "주문"),
}

enum class EditorMode { AUTO, CUSTOM }

data class ScanProgress(
    val running: Boolean = false,
    val done: Boolean = false,
    val phase: String = "",
    val current: Int = 0,
    val total: Int = 0,
    val currentName: String = "",
    val screenshot: Int = 0,
    val document: Int = 0,
    val blur: Int = 0,
    val eyes: Int = 0,
    val duplicate: Int = 0,
)

data class ExcludedSample(val photoId: Long, val reason: String)

data class DenseLine(val label: String, val count: Int)

data class ScanSummary(
    val total: Int,
    val kept: Int,
    val placed: Int,
    val screenshot: Int,
    val document: Int,
    val blur: Int,
    val duplicate: Int,
    val eyes: Int,
    val smiles: Int,
    val dense: List<DenseLine>,
    val compareId: Long?,
    val excluded: List<ExcludedSample>,
    val faceModel: Boolean,
    val labelModel: Boolean,
    val relaxed: Boolean,
)

data class OrderReceipt(
    val orderNo: String,
    val producerOrderId: String,
    val draftId: String,
    val paymentTid: String,
    val amountKrw: Int,
    val approvedAt: Long,
    val buyerName: String,
)

data class AlbumState(
    val step: WizardStep = WizardStep.YEAR,
    val access: AccessLevel = AccessLevel.UNKNOWN,
    val years: List<YearCount> = emptyList(),
    val yearsLoading: Boolean = false,
    val seeding: Boolean = false,
    val selectedYear: Int? = null,
    val manual: Boolean = false,
    val scan: ScanProgress = ScanProgress(),
    val summary: ScanSummary? = null,
    val format: BookFormat = BookFormat.SQUARE_8,
    val cover: CoverType = CoverType.HARD,
    val binding: BindingType = BindingType.PUR,
    val template: AlbumTemplate = AlbumTemplate.SIMPLE_WHITE,
    val enhance: Boolean = true,
    val book: PhotoBook? = null,
    val editorMode: EditorMode = EditorMode.AUTO,
    val proofIndex: Int = 0,
    val sticker: StickerTheme = StickerTheme.NONE,
    val buyerName: String = "",
    val draftNote: String? = null,
    val paying: Boolean = false,
    val declineReason: String? = null,
    val receipt: OrderReceipt? = null,
    val toast: String? = null,
    val editingPageId: String? = null,
    val replaceTargetId: Long? = null,
)

data class CandidatePhoto(val photoId: Long, val sameMonth: Boolean)

fun AlbumState.pageLayouts(): List<PageLayout> = PageLayout.entries
