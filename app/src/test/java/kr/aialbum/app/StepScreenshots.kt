package kr.aialbum.app

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kr.aialbum.app.data.BitmapOps
import kr.aialbum.app.data.GalleryRepository
import kr.aialbum.app.data.SampleSeeder
import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.Analysis
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookComposer
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.FilterMode
import kr.aialbum.app.domain.ImageSignals
import kr.aialbum.app.domain.PageKind
import kr.aialbum.app.domain.PhotoRef
import kr.aialbum.app.domain.Ranker
import kr.aialbum.app.domain.StickerTheme
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.DenseLine
import kr.aialbum.app.ui.ExcludedSample
import kr.aialbum.app.ui.OrderReceipt
import kr.aialbum.app.ui.ScanProgress
import kr.aialbum.app.ui.ScanSummary
import kr.aialbum.app.ui.WizardStep
import kr.aialbum.app.ui.components.StepBar
import kr.aialbum.app.ui.screens.EditorScreen
import kr.aialbum.app.ui.screens.OrderScreen
import kr.aialbum.app.ui.screens.ProofScreen
import kr.aialbum.app.ui.screens.ScanScreen
import kr.aialbum.app.ui.screens.SpecScreen
import kr.aialbum.app.ui.screens.YearScreen
import kr.aialbum.app.ui.theme.AiAlbumTheme
import kr.aialbum.app.ui.theme.Paper
import kr.aialbum.app.domain.formatSpan
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w390dp-h844dp-mdpi")
class StepScreenshots {
    @get:Rule
    val rule = createAndroidComposeRule<ComposeHostActivity>()

    private val zone = ZoneId.of("Asia/Seoul")
    private lateinit var app: Application
    private lateinit var vm: AlbumViewModel

    @Before
    fun seedGallery() {
        app = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(app).grantPermissions(
            android.Manifest.permission.READ_MEDIA_IMAGES,
            android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        AlbumViewModel.startWithGallery = false
        SampleSeeder(app).seed()
        vm = AlbumViewModel(app)
    }

    @Test
    fun captureSixSteps() {
        val repo = GalleryRepository(app)
        val years = repo.yearCounts(zone)
        check(years.isNotEmpty()) { "샘플 사진이 갤러리에 들어가지 않았습니다" }
        val photos = repo.photosForYear(2025, zone)
        check(photos.size > 20) { "2025년 샘플이 부족합니다: ${photos.size}" }
        val analyzed = photos.map { analyze(it) }
        val ranked = Ranker.rank(analyzed, zone, FilterMode())
        val book = BookComposer.compose(
            year = 2025,
            kept = ranked.kept,
            denseDays = ranked.denseDays,
            template = AlbumTemplate.SIMPLE_WHITE,
            zone = zone,
        )
        check(ranked.kept.size >= 20) {
            "샘플이 너무 많이 빠졌어요. 남김 ${ranked.kept.size}, 중복 ${ranked.counts.duplicate}, 문서 ${ranked.counts.document}"
        }
        check(ranked.counts.document >= 1) { "문서 샘플이 빠지지 않았어요" }
        check(ranked.counts.screenshot >= 1) { "스크린샷 샘플이 빠지지 않았어요" }
        check(ranked.counts.blur >= 1) { "흐린 샘플이 빠지지 않았어요" }
        check(ranked.denseDays.isNotEmpty()) { "사진이 몰린 날이 없어요" }
        val summary = summaryOf(ranked, book)
        val base = AlbumState(
            access = kr.aialbum.app.domain.AccessLevel.FULL,
            years = years,
            selectedYear = 2025,
            summary = summary,
            format = BookFormat.SQUARE_8,
            cover = CoverType.HARD,
            binding = BindingType.LAYFLAT,
            template = AlbumTemplate.SIMPLE_WHITE,
            enhance = true,
            book = book,
            buyerName = "김민지",
            sticker = StickerTheme.BIRTHDAY,
            draftNote = "테스트 모드에서는 제작사로 전송하지 않아요",
        )

        install()
        present(base.copy(step = WizardStep.YEAR), analyzed)
        save("step-1-year.png")

        present(
            base.copy(
                step = WizardStep.SCAN,
                scan = ScanProgress(done = true, phase = "고르기가 끝났어요", current = analyzed.size, total = analyzed.size),
            ),
            analyzed,
        )
        save("step-2-scan.png")

        present(base.copy(step = WizardStep.SPEC), analyzed)
        save("step-3-spec.png")

        present(base.copy(step = WizardStep.EDITOR), analyzed)
        save("step-4-editor.png")

        present(base.copy(step = WizardStep.PROOF, proofIndex = 1), analyzed)
        save("step-5-proof.png")

        present(base.copy(step = WizardStep.ORDER), analyzed)
        save("step-6-order.png")

        present(
            base.copy(
                step = WizardStep.ORDER,
                receipt = OrderReceipt(
                    orderNo = "AB-20261215-4242",
                    producerOrderId = "SB-TEST-AB-20261215-4242",
                    draftId = "SB-DRAFT-2025",
                    paymentTid = "PGTEST-AB-20261215-4242",
                    amountKrw = 55_800,
                    approvedAt = 1_765_771_200_000L,
                    buyerName = "김민지",
                ),
            ),
            analyzed,
        )
        save("step-6-done.png")
    }

    private val shown = mutableStateOf(AlbumState())

    private fun install() {
        rule.activity.findViewById<ViewGroup>(android.R.id.content).removeAllViews()
        rule.setContent {
            val state = shown.value
            AiAlbumTheme {
                Box(Modifier.fillMaxSize().background(Paper)) {
                    Column(Modifier.fillMaxSize()) {
                        if (state.receipt == null) StepBar(state.step)
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            when (state.step) {
                                WizardStep.YEAR -> YearScreen(state, vm)
                                WizardStep.SCAN -> ScanScreen(state, vm, onNext = {})
                                WizardStep.SPEC -> SpecScreen(state, vm, onNext = {})
                                WizardStep.EDITOR -> EditorScreen(state, vm, onNext = {})
                                WizardStep.PROOF -> ProofScreen(state, vm, onOrder = {})
                                WizardStep.ORDER -> OrderScreen(state, vm)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun present(state: AlbumState, photos: List<Analysis>) {
        vm.adoptForTest(state, photos)
        shown.value = state
        rule.waitForIdle()
        Thread.sleep(800)
    }

    private fun analyze(photo: PhotoRef): Analysis {
        val bitmap = BitmapOps.decode(app.contentResolver, Uri.parse(photo.uri), 256)
        if (bitmap == null) {
            val shot = ImageSignals.isScreenshotName(photo.displayName, photo.bucket, photo.relativePath)
            return Analysis(photo = photo, sharpness = 0.0, luminance = 0.0, hash = photo.id, screenshot = shot)
        }
        val gray = BitmapOps.toGray(bitmap, 160)
        val sharp = ImageSignals.laplacianVariance(gray)
        val white = BitmapOps.paperStats(bitmap)
        val shot = ImageSignals.isScreenshotName(photo.displayName, photo.bucket, photo.relativePath)
        val document = !shot && ImageSignals.looksLikePaper(white.first, white.second)
        val analysis = Analysis(
            photo = photo,
            sharpness = sharp,
            luminance = BitmapOps.meanLuminance(gray),
            hash = ImageSignals.averageHash(gray),
            screenshot = shot,
            document = document,
            blurry = ImageSignals.isBlurry(sharp),
            dark = BitmapOps.meanLuminance(gray) < 82.0,
        )
        bitmap.recycle()
        return analysis
    }

    private fun summaryOf(ranked: kr.aialbum.app.domain.RankedYear, book: kr.aialbum.app.domain.PhotoBook): ScanSummary {
        fun reason(item: Analysis): String? = when {
            item.screenshot -> "스크린샷"
            item.document -> "문서"
            item.blurry -> "흔들림"
            item.duplicateOf != null -> "중복"
            else -> null
        }
        val excluded = ranked.marked.mapNotNull { item ->
            reason(item)?.let { ExcludedSample(item.photo.id, it) }
        }.distinctBy { it.reason }.take(4)
        return ScanSummary(
            total = ranked.marked.size,
            kept = ranked.kept.size,
            placed = book.pages.filter { it.kind != PageKind.BACK }.sumOf { it.photoIds.size },
            screenshot = ranked.counts.screenshot,
            document = ranked.counts.document,
            blur = ranked.counts.blur,
            duplicate = ranked.counts.duplicate,
            eyes = ranked.counts.eyes,
            smiles = 0,
            dense = ranked.denseDays.map { DenseLine(formatSpan(it), it.photoCount) },
            compareId = ranked.kept.minByOrNull { it.luminance }?.photo?.id,
            excluded = excluded,
            faceModel = true,
            labelModel = true,
            relaxed = false,
        )
    }

    private fun save(name: String) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(System.getProperty("screenshot.dir") ?: "/opt/cursor/artifacts")
        dir.mkdirs()
        File(dir, name).outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
