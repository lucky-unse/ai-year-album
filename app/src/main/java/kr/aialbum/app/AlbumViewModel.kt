package kr.aialbum.app

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.aialbum.app.ai.OnDeviceAnalyzer
import kr.aialbum.app.data.BitmapOps
import kr.aialbum.app.data.GalleryRepository
import kr.aialbum.app.data.SampleSeeder
import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.Analysis
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookComposer
import kr.aialbum.app.domain.BookEdits
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.FilterMode
import kr.aialbum.app.domain.PageKind
import kr.aialbum.app.domain.PageLayout
import kr.aialbum.app.domain.PhotoBook
import kr.aialbum.app.domain.PhotoRef
import kr.aialbum.app.domain.Pricing
import kr.aialbum.app.domain.Ranker
import kr.aialbum.app.domain.StickerTheme
import kr.aialbum.app.domain.formatSpan
import kr.aialbum.app.domain.monthOf
import kr.aialbum.app.domain.yearOf
import kr.aialbum.app.order.AlbumGraph
import kr.aialbum.app.order.PaymentApproval
import kr.aialbum.app.order.PaymentRequest
import kr.aialbum.app.order.PaymentResult
import kr.aialbum.app.order.PrintOrder
import kr.aialbum.app.order.PrintSpec
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.CandidatePhoto
import kr.aialbum.app.ui.DenseLine
import kr.aialbum.app.ui.EditorMode
import kr.aialbum.app.ui.ExcludedSample
import kr.aialbum.app.ui.OrderReceipt
import kr.aialbum.app.ui.ScanProgress
import kr.aialbum.app.ui.ScanSummary
import kr.aialbum.app.ui.WizardStep
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.coroutines.coroutineContext

class AlbumViewModel(app: Application) : AndroidViewModel(app) {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val gallery = GalleryRepository(app)
    private val seeder = SampleSeeder(app)
    private val analyzer = OnDeviceAnalyzer()
    private val producer = AlbumGraph.producer()
    private val payments = AlbumGraph.payments()

    private val _state = MutableStateFlow(AlbumState())
    val state: StateFlow<AlbumState> = _state.asStateFlow()

    private var library: Map<Long, Analysis> = emptyMap()
    private var marked: List<Analysis> = emptyList()
    private var filterMode = FilterMode()
    private var scanJob: Job? = null

    init {
        if (startWithGallery) refresh()
    }

    /** UI screenshot tests push a prepared book without starting a gallery scan. */
    internal fun adoptForTest(next: AlbumState, photos: List<Analysis>) {
        library = photos.associateBy { it.photo.id }
        marked = photos
        _state.value = next
    }

    fun analysis(id: Long): Analysis? = library[id]

    fun candidates(pageMonth: Int): List<CandidatePhoto> {
        val book = _state.value.book ?: return emptyList()
        val used = book.pages.flatMap { it.photoIds }.toSet()
        val kept = marked.filter { !it.isExcluded(filterMode) && it.photo.id !in used }
        val same = kept.filter { monthOf(it.photo.dateTakenMillis, zone) == pageMonth }
        val others = kept.filter { monthOf(it.photo.dateTakenMillis, zone) != pageMonth }
        return (same.map { CandidatePhoto(it.photo.id, true) } + others.map { CandidatePhoto(it.photo.id, false) })
            .take(24)
    }

    fun refresh() {
        viewModelScope.launch {
            val access = gallery.accessLevel()
            _state.update { it.copy(access = access, yearsLoading = access != kr.aialbum.app.domain.AccessLevel.NONE) }
            if (access == kr.aialbum.app.domain.AccessLevel.NONE) {
                _state.update { it.copy(years = emptyList(), yearsLoading = false) }
                return@launch
            }
            val years = withContext(Dispatchers.IO) { gallery.yearCounts(zone) }
            _state.update { it.copy(years = years, yearsLoading = false, access = gallery.accessLevel()) }
        }
    }

    fun selectYear(year: Int) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    selectedYear = year,
                    manual = false,
                    summary = null,
                    book = null,
                    receipt = null,
                    step = WizardStep.SCAN,
                    scan = ScanProgress(running = true, phase = "사진을 준비하고 있어요"),
                )
            }
            val photos = withContext(Dispatchers.IO) { gallery.photosForYear(year, zone) }
            scanList(photos, year, manual = false)
        }
    }

    fun onManualPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    manual = true,
                    summary = null,
                    book = null,
                    receipt = null,
                    step = WizardStep.SCAN,
                    scan = ScanProgress(running = true, phase = "고른 사진을 준비하고 있어요", total = uris.size),
                )
            }
            val photos = withContext(Dispatchers.IO) {
                uris.mapIndexed { index, uri ->
                    try {
                        getApplication<Application>().contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    } catch (_: SecurityException) {
                    }
                    gallery.photoFromUri(uri, MANUAL_ID_BASE + index, zone)
                }
            }
            val year = photos
                .groupingBy { yearOf(it.dateTakenMillis, zone) }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key ?: 0
            _state.update { it.copy(selectedYear = year) }
            scanList(photos, year, manual = true)
        }
    }

    fun seedSamples() {
        viewModelScope.launch {
            _state.update { it.copy(seeding = true) }
            val inserted = try {
                withContext(Dispatchers.IO) { seeder.seed() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "seed failed", error)
                _state.update { it.copy(seeding = false, toast = error.message ?: "샘플 사진을 넣지 못했어요") }
                return@launch
            }
            val years = withContext(Dispatchers.IO) { gallery.yearCounts(zone) }
            val toast = if (inserted == 0) "샘플 사진이 이미 갤러리에 있어요" else "샘플 사진 ${inserted}장을 갤러리에 넣었어요"
            _state.update {
                it.copy(seeding = false, years = years, access = gallery.accessLevel(), toast = toast)
            }
        }
    }

    fun relax() {
        filterMode = FilterMode(dropBlur = false, dropClosedEyes = false)
        publishBook(rebuild = true)
        _state.update { it.copy(toast = "흔들림과 눈 감은 사진도 후보에 넣었어요") }
    }

    fun setFormat(format: BookFormat) = _state.update { it.copy(format = format) }
    fun setCover(cover: CoverType) = _state.update { it.copy(cover = cover) }
    fun setBinding(binding: BindingType) = _state.update { it.copy(binding = binding) }
    fun setTemplate(template: AlbumTemplate) = _state.update { it.copy(template = template) }
    fun setEnhance(enabled: Boolean) = _state.update { it.copy(enhance = enabled) }
    fun setEditorMode(mode: EditorMode) = _state.update { it.copy(editorMode = mode) }
    fun setSticker(theme: StickerTheme) = _state.update { it.copy(sticker = theme) }
    fun setBuyerName(name: String) = _state.update { it.copy(buyerName = name.take(20)) }
    fun setProofIndex(index: Int) = _state.update { it.copy(proofIndex = index.coerceAtLeast(0)) }
    fun consumeToast() = _state.update { it.copy(toast = null) }

    fun openSpec() {
        val placed = _state.value.summary?.placed ?: 0
        if (placed <= 0) return
        _state.update { it.copy(step = WizardStep.SPEC) }
    }

    fun confirmSpec() {
        val current = _state.value
        val existing = current.book
        if (existing == null || existing.template != current.template) {
            publishBook(rebuild = true)
        }
        _state.update { it.copy(step = WizardStep.EDITOR, proofIndex = 0, editorMode = EditorMode.AUTO) }
    }

    fun openProof() {
        if (_state.value.book == null) return
        _state.update { it.copy(step = WizardStep.PROOF, proofIndex = 0) }
    }

    fun openOrder() {
        val snapshot = _state.value
        val book = snapshot.book ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(step = WizardStep.ORDER, paying = false, declineReason = null, receipt = null)
            }
            val spec = specOf(snapshot.copy(book = book))
            val draft = try {
                producer.createDraft(spec)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "draft failed", error)
                null
            }
            _state.update { it.copy(draftNote = draft?.note) }
        }
    }

    fun pay(decline: Boolean) {
        val snapshot = _state.value
        val book = snapshot.book ?: return
        if (snapshot.paying || snapshot.receipt != null) return
        viewModelScope.launch {
            _state.update { it.copy(paying = true, declineReason = null) }
            try {
                val spec = specOf(snapshot)
                val quote = Pricing.quote(spec.format, spec.cover, spec.binding, spec.pageCount, spec.sticker)
                val orderNo = nextOrderNo()
                val order = PrintOrder(
                    orderNo = orderNo,
                    spec = spec,
                    amountKrw = quote.totalKrw,
                    buyerName = snapshot.buyerName.trim(),
                )
                when (val result = payments.approve(
                    PaymentRequest(
                        orderNo = orderNo,
                        amountKrw = quote.totalKrw,
                        orderName = "Ai올해앨범 ${spec.year}",
                        simulateDecline = decline,
                    ),
                )) {
                    is PaymentResult.Declined -> _state.update {
                        it.copy(paying = false, declineReason = result.reason)
                    }
                    is PaymentResult.Approved -> {
                        val draftId = "SB-DRAFT-${spec.year}-${spec.pageCount}"
                        val placed = producer.placeOrder(
                            draftId = draftId,
                            payment = PaymentApproval(result.tid, result.amountKrw),
                            order = order,
                        )
                        _state.update {
                            it.copy(
                                paying = false,
                                receipt = OrderReceipt(
                                    orderNo = orderNo,
                                    producerOrderId = placed.producerOrderId,
                                    draftId = draftId,
                                    paymentTid = result.tid,
                                    amountKrw = result.amountKrw,
                                    approvedAt = result.approvedAtEpochMs,
                                    buyerName = order.buyerName,
                                ),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "pay failed", error)
                _state.update { it.copy(paying = false, toast = "결제 테스트에 실패했어요") }
            }
        }
    }

    fun setCaption(month: Int, text: String) {
        val book = _state.value.book ?: return
        _state.update { it.copy(book = BookEdits.setCaption(book, month, text)) }
    }

    fun movePhoto(month: Int, from: Int, to: Int) {
        val book = _state.value.book ?: return
        _state.update { it.copy(book = BookEdits.reorderMonth(book, month, from, to).book) }
    }

    fun removeFromPage(pageId: String, photoId: Long) {
        applyEdit { BookEdits.removePhoto(it, pageId, photoId) }
    }

    fun addToPage(pageId: String, photoId: Long) {
        applyEdit { BookEdits.addPhoto(it, pageId, photoId) }
    }

    fun replaceOnPage(pageId: String, fromId: Long, toId: Long) {
        applyEdit { BookEdits.replacePhoto(it, pageId, fromId, toId) }
        _state.update { it.copy(replaceTargetId = null) }
    }

    fun changeLayout(pageId: String, layout: PageLayout) {
        val book = _state.value.book ?: return
        val page = book.pages.find { it.id == pageId } ?: return
        val pool = candidates(page.month).map { it.photoId }
        applyEdit { BookEdits.setLayout(it, pageId, layout, pool) }
    }

    fun selectReplaceTarget(photoId: Long?) {
        _state.update { it.copy(replaceTargetId = photoId) }
    }

    fun back() {
        val snapshot = _state.value
        if (snapshot.receipt != null) {
            restart()
            return
        }
        if (snapshot.scan.running) {
            scanJob?.cancel()
            _state.update { it.copy(step = WizardStep.YEAR, scan = ScanProgress()) }
            return
        }
        val previous = when (snapshot.step) {
            WizardStep.YEAR -> return
            WizardStep.SCAN -> WizardStep.YEAR
            WizardStep.SPEC -> if (snapshot.summary != null) WizardStep.SCAN else WizardStep.YEAR
            WizardStep.EDITOR -> WizardStep.SPEC
            WizardStep.PROOF -> WizardStep.EDITOR
            WizardStep.ORDER -> WizardStep.PROOF
        }
        _state.update { it.copy(step = previous, declineReason = null) }
    }

    fun restart() {
        scanJob?.cancel()
        filterMode = FilterMode()
        library = emptyMap()
        marked = emptyList()
        _state.value = AlbumState(access = gallery.accessLevel())
        refresh()
    }

    override fun onCleared() {
        analyzer.close()
        super.onCleared()
    }

    private fun applyEdit(block: (PhotoBook) -> kr.aialbum.app.domain.EditResult) {
        val book = _state.value.book ?: return
        val result = block(book)
        _state.update { it.copy(book = result.book, toast = result.note ?: it.toast) }
        refreshSummaryCounts()
    }

    private suspend fun scanList(photos: List<PhotoRef>, year: Int, manual: Boolean) {
        filterMode = FilterMode()
        if (photos.isEmpty()) {
            _state.update {
                it.copy(
                    scan = ScanProgress(running = false, done = true, phase = "이 범위에는 사진이 없어요", total = 0),
                    summary = null,
                )
            }
            return
        }
        _state.update {
            it.copy(
                selectedYear = year,
                manual = manual,
                scan = ScanProgress(
                    running = true,
                    phase = "얼굴 모델을 준비하고 있어요",
                    total = photos.size,
                ),
            )
        }
        analyzer.prepare(getApplication())
        _state.update {
            it.copy(scan = it.scan.copy(phase = "얼굴과 장면을 보고 있어요"))
        }
        val results = ArrayList<Analysis>(photos.size)
        var screenshot = 0
        var document = 0
        var blur = 0
        var eyes = 0
        val iterator = photos.iterator()
        coroutineScope {
            val inFlight = ArrayDeque<kotlinx.coroutines.Deferred<Pair<PhotoRef, android.graphics.Bitmap?>>>()
            fun fill() {
                while (inFlight.size < 2 && iterator.hasNext()) {
                    val photo = iterator.next()
                    inFlight += async(Dispatchers.IO) {
                        photo to BitmapOps.decode(
                            getApplication<Application>().contentResolver,
                            Uri.parse(photo.uri),
                            256,
                        )
                    }
                }
            }
            fill()
            var done = 0
            while (inFlight.isNotEmpty()) {
                coroutineContext.ensureActive()
                val (photo, bitmap) = inFlight.removeFirst().await()
                fill()
                val analysis = if (bitmap == null) {
                    null
                } else {
                    try {
                        analyzer.analyze(photo, bitmap)
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                if (analysis != null) {
                    results += analysis
                    if (analysis.screenshot) screenshot++
                    else if (analysis.document) document++
                    else if (analysis.blurry) blur++
                    else if (analysis.eyesClosed) eyes++
                }
                done++
                if (done == photos.size || done % 2 == 0) {
                    _state.update {
                        it.copy(
                            scan = it.scan.copy(
                                current = done,
                                total = photos.size,
                                currentName = photo.displayName,
                                phase = "얼굴과 장면을 보고 있어요",
                                screenshot = screenshot,
                                document = document,
                                blur = blur,
                                eyes = eyes,
                            ),
                        )
                    }
                }
            }
        }
        marked = results
        library = results.associateBy { it.photo.id }
        publishBook(rebuild = true)
        _state.update {
            it.copy(
                scan = it.scan.copy(
                    running = false,
                    done = true,
                    current = photos.size,
                    phase = "고르기가 끝났어요",
                ),
            )
        }
    }

    private fun publishBook(rebuild: Boolean) {
        val clean = marked.map { item -> if (item.duplicateOf != null) item.copy(duplicateOf = null) else item }
        val ranked = Ranker.rank(clean, zone, filterMode)
        library = ranked.marked.associateBy { it.photo.id }
        marked = ranked.marked
        val year = _state.value.selectedYear ?: 0
        val template = _state.value.template
        val book = if (rebuild || _state.value.book == null) {
            BookComposer.compose(year, ranked.kept, ranked.denseDays, template, zone)
        } else {
            _state.value.book
        }
        val summary = summaryOf(ranked, book)
        _state.update { it.copy(summary = summary, book = book) }
    }

    private fun refreshSummaryCounts() {
        val book = _state.value.book ?: return
        val summary = _state.value.summary ?: return
        val placed = book.pages.filter { it.kind != PageKind.BACK }.sumOf { it.photoIds.size }
        _state.update { it.copy(summary = summary.copy(placed = placed)) }
    }

    private fun summaryOf(ranked: kr.aialbum.app.domain.RankedYear, book: PhotoBook?): ScanSummary {
        val placed = book?.pages?.filter { it.kind != PageKind.BACK }?.sumOf { it.photoIds.size } ?: 0
        val smiles = ranked.kept.count { it.smile >= 0.55f }
        val compare = ranked.kept.minByOrNull { it.luminance }?.photo?.id
        val excluded = excludedSamples(ranked.marked)
        val dense = ranked.denseDays.map { span ->
            DenseLine(formatSpan(span), span.photoCount)
        }
        return ScanSummary(
            total = ranked.marked.size,
            kept = ranked.kept.size,
            placed = placed,
            screenshot = ranked.counts.screenshot,
            document = ranked.counts.document,
            blur = ranked.counts.blur,
            duplicate = ranked.counts.duplicate,
            eyes = ranked.counts.eyes,
            smiles = smiles,
            dense = dense,
            compareId = compare,
            excluded = excluded,
            faceModel = analyzer.faceAvailable,
            labelModel = analyzer.labelAvailable,
            relaxed = !filterMode.dropBlur || !filterMode.dropClosedEyes,
        )
    }

    private fun excludedSamples(items: List<Analysis>): List<ExcludedSample> {
        fun reason(item: Analysis): String? = when {
            item.screenshot -> "스크린샷"
            item.document -> "문서"
            item.blurry -> "흔들림"
            item.duplicateOf != null -> "중복"
            item.eyesClosed -> "눈 감음"
            else -> null
        }
        val picked = LinkedHashMap<String, ExcludedSample>()
        val extras = mutableListOf<ExcludedSample>()
        for (item in items) {
            val label = reason(item) ?: continue
            val sample = ExcludedSample(item.photo.id, label)
            if (label !in picked) picked[label] = sample else extras += sample
        }
        return (picked.values + extras).take(8)
    }

    private fun specOf(snapshot: AlbumState): PrintSpec {
        val book = snapshot.book
        val photoCount = book?.pages?.flatMap { it.photoIds }?.distinct()?.size ?: 0
        return PrintSpec(
            format = snapshot.format,
            cover = snapshot.cover,
            binding = snapshot.binding,
            template = snapshot.template,
            year = snapshot.selectedYear ?: 0,
            pageCount = book?.pages?.size ?: 0,
            photoCount = photoCount,
            enhance = snapshot.enhance,
            sticker = snapshot.sticker,
        )
    }

    private fun nextOrderNo(): String {
        val day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val suffix = (1000..9999).random()
        return "AB-$day-$suffix"
    }

    companion object {
        private const val TAG = "AiAlbum"
        private const val MANUAL_ID_BASE = 9_000_000_000L

        /** Screenshot tests turn this off so a prepared book is not overwritten. */
        internal var startWithGallery = true
    }
}
