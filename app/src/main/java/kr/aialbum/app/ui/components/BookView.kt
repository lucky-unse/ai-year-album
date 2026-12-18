package kr.aialbum.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.Analysis
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.BookPage
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.PageKind
import kr.aialbum.app.domain.PageLayout
import kr.aialbum.app.domain.PhotoBook
import kr.aialbum.app.domain.Spreads
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink3
import kotlin.math.min

private data class Skin(
    val page: Color,
    val ink: Color,
    val mute: Color,
    val radius: Dp,
    val gap: Dp,
    val inset: Dp,
    val fullBleed: Boolean,
)

private fun skinOf(template: AlbumTemplate) = when (template) {
    AlbumTemplate.SIMPLE_WHITE -> Skin(Color.White, Ink, Ink3, 2.dp, 8.dp, 12.dp, false)
    AlbumTemplate.BABY_DIARY -> Skin(Color(0xFFFFF6F1), Color(0xFF5C3A32), Color(0xFFC46B5A), 16.dp, 6.dp, 10.dp, false)
    AlbumTemplate.TRAVEL_MAGAZINE -> Skin(Color(0xFF141414), Color.White, Color(0xFFDDDDDD), 0.dp, 3.dp, 0.dp, true)
    AlbumTemplate.CLASSIC_YEARBOOK -> Skin(Color(0xFFF7F4EC), Color(0xFF2C2416), Color(0xFF8A7040), 2.dp, 6.dp, 10.dp, false)
}

@Composable
fun BookStage(
    book: PhotoBook,
    format: BookFormat,
    cover: CoverType,
    binding: BindingType,
    enhance: Boolean,
    lookup: (Long) -> Analysis?,
    index: Int,
    onIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spreads = remember(book) { Spreads.of(book) }
    val last = spreads.lastIndex.coerceAtLeast(0)
    var cursor by remember(book) { mutableIntStateOf(index.coerceIn(0, last)) }
    LaunchedEffect(index, book) { cursor = index.coerceIn(0, last) }
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    suspend fun go(forward: Boolean) {
        val target = cursor + if (forward) 1 else -1
        if (target !in 0..last) {
            rotation.animateTo(0f, tween(160))
            return
        }
        rotation.animateTo(if (forward) -90f else 90f, tween(200, easing = FastOutSlowInEasing))
        cursor = target
        onIndex(target)
        rotation.snapTo(if (forward) 90f else -90f)
        rotation.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
    }

    val spread = spreads.getOrNull(cursor)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .pointerInput(cursor, last) {
                detectTapGestures { offset ->
                    when {
                        offset.x < size.width * 0.28f -> scope.launch { go(false) }
                        offset.x > size.width * 0.72f -> scope.launch { go(true) }
                    }
                }
            }
            .pointerInput(cursor, last) {
                detectHorizontalDragGestures(
                    onDragStart = { scope.launch { rotation.stop() } },
                    onHorizontalDrag = { _, dx ->
                        val next = (rotation.value + dx / size.width * 100f).coerceIn(-90f, 90f)
                        scope.launch { rotation.snapTo(next) }
                    },
                    onDragEnd = {
                        scope.launch {
                            when {
                                rotation.value < -24f -> go(true)
                                rotation.value > 24f -> go(false)
                                else -> rotation.animateTo(0f, tween(160))
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (spread == null) return@BoxWithConstraints
        val spine = if (cover == CoverType.HARD) 12.dp else 5.dp
        val gutter = if (binding == BindingType.LAYFLAT) 8.dp else 3.dp
        val aspect = format.pageWidth / format.pageHeight
        var pageW = (maxWidth - 28.dp - spine - gutter) / 2f
        var pageH = pageW / aspect
        val maxH = min(maxHeight.value, 460f).dp
        if (pageH > maxH) {
            pageH = maxH
            pageW = pageH * aspect
        }
        val skin = skinOf(book.template)
        val turn = rotation.value
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(pageH + if (cover == CoverType.HARD) 10.dp else 4.dp)) {
                if (cover == CoverType.HARD) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .width(pageW * 2 + gutter + spine)
                            .height(8.dp)
                            .offset(y = 6.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFD5D8DE)),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .width(spine)
                            .height(pageH)
                            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF2A3038), Color(0xFF4B5563), Color(0xFF2A3038)),
                                ),
                            ),
                    )
                    PageFace(
                        page = spread.left,
                        book = book,
                        skin = skin,
                        enhance = enhance,
                        lookup = lookup,
                        blankLabel = if (cursor == 0) yearTitle(book) else "",
                        modifier = Modifier
                            .width(pageW)
                            .height(pageH)
                            .shadow(6.dp, RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
                            .graphicsLayer {
                                if (turn > 0f) {
                                    rotationY = turn
                                    transformOrigin = TransformOrigin(1f, 0.5f)
                                    cameraDistance = 18f * density.density
                                }
                            },
                    )
                    Box(
                        Modifier
                            .width(gutter)
                            .height(pageH)
                            .background(
                                Brush.horizontalGradient(
                                    if (binding == BindingType.LAYFLAT) {
                                        listOf(Color(0x22000000), Color(0x11000000), Color(0x22000000))
                                    } else {
                                        listOf(Color(0x66000000), Color(0x33000000), Color(0x66000000))
                                    },
                                ),
                            ),
                    )
                    PageFace(
                        page = spread.right,
                        book = book,
                        skin = skin,
                        enhance = enhance,
                        lookup = lookup,
                        blankLabel = "",
                        modifier = Modifier
                            .width(pageW)
                            .height(pageH)
                            .shadow(8.dp, RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                            .graphicsLayer {
                                if (turn < 0f) {
                                    rotationY = turn
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    cameraDistance = 18f * density.density
                                }
                            },
                    )
                }
            }
            Text(
                spreadLabel(spread),
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "${cursor + 1} / ${spreads.size}  ·  화면을 넘겨 보세요",
                style = MaterialTheme.typography.bodySmall,
                color = Ink3,
            )
        }
    }
}

@Composable
private fun PageFace(
    page: BookPage?,
    book: PhotoBook,
    skin: Skin,
    enhance: Boolean,
    lookup: (Long) -> Analysis?,
    blankLabel: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier
            .clip(shape)
            .background(skin.page),
    ) {
        when {
            page == null -> BlankPage(blankLabel, skin)
            page.kind == PageKind.COVER -> CoverPage(page, book, enhance, lookup)
            page.kind == PageKind.BACK -> BackPage()
            else -> MonthPage(page, book, skin, enhance, lookup)
        }
    }
}

@Composable
private fun BlankPage(label: String, skin: Skin) {
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
        Text(
            label.ifBlank { " " },
            color = skin.mute,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CoverPage(
    page: BookPage,
    book: PhotoBook,
    enhance: Boolean,
    lookup: (Long) -> Analysis?,
) {
    val photo = page.photoIds.firstOrNull()?.let(lookup)
    Box(Modifier.fillMaxSize()) {
        if (photo != null) {
            PhotoImage(
                uri = photo.photo.uri,
                dark = photo.dark,
                enhance = enhance,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                description = "표지 사진",
            )
        } else {
            Box(Modifier.fillMaxSize().background(Blue))
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC101418)),
                    ),
                ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(
                yearTitle(book),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text("올해의 기록", color = Color(0xFFD7DEE8), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BackPage() {
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ai올해앨범", style = MaterialTheme.typography.titleMedium, color = Ink, textAlign = TextAlign.Center)
        Text(
            "사진은 이 폰 안에만\n남아요",
            style = MaterialTheme.typography.bodySmall,
            color = Ink3,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MonthPage(
    page: BookPage,
    book: PhotoBook,
    skin: Skin,
    enhance: Boolean,
    lookup: (Long) -> Analysis?,
) {
    val caption = book.captions[page.month].orEmpty()
    val showCaption = caption.isNotBlank() &&
        book.pages.firstOrNull { it.kind == PageKind.MONTH && it.month == page.month }?.id == page.id
    Column(Modifier.fillMaxSize().padding(skin.inset)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PhotoGrid(page.layout, page.photoIds, skin, enhance, lookup)
        }
        if (showCaption) {
            Text(
                caption,
                modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
                color = skin.ink,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (skin.fullBleed) TextAlign.Start else TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhotoGrid(
    layout: PageLayout,
    ids: List<Long>,
    skin: Skin,
    enhance: Boolean,
    lookup: (Long) -> Analysis?,
) {
    val shape = RoundedCornerShape(skin.radius)
    @Composable
    fun cell(id: Long?, modifier: Modifier) {
        val photo = id?.let(lookup)
        if (photo == null) {
            Box(modifier.clip(shape).background(Color(0xFFE8EBEE)))
        } else {
            PhotoImage(
                uri = photo.photo.uri,
                dark = photo.dark,
                enhance = enhance,
                modifier = modifier,
                shape = shape,
            )
        }
    }
    when (layout) {
        PageLayout.ONE -> cell(ids.getOrNull(0), Modifier.fillMaxSize())
        PageLayout.TWO -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(skin.gap)) {
            cell(ids.getOrNull(0), Modifier.weight(1f).fillMaxWidth())
            cell(ids.getOrNull(1), Modifier.weight(1f).fillMaxWidth())
        }
        PageLayout.THREE -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(skin.gap)) {
            cell(ids.getOrNull(0), Modifier.weight(1.35f).fillMaxWidth())
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(skin.gap)) {
                cell(ids.getOrNull(1), Modifier.weight(1f).fillMaxHeight())
                cell(ids.getOrNull(2), Modifier.weight(1f).fillMaxHeight())
            }
        }
        PageLayout.FOUR -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(skin.gap)) {
            repeat(2) { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(skin.gap)) {
                    cell(ids.getOrNull(row * 2), Modifier.weight(1f).fillMaxHeight())
                    cell(ids.getOrNull(row * 2 + 1), Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

private fun yearTitle(book: PhotoBook): String = if (book.year <= 0) "우리의 기록" else book.year.toString()

private fun spreadLabel(spread: kr.aialbum.app.domain.Spread): String {
    fun label(page: BookPage?): String? = when (page?.kind) {
        PageKind.COVER -> "표지"
        PageKind.BACK -> "뒷표지"
        PageKind.MONTH -> if (page.month == 0) "날짜 없음" else "${page.month}월"
        null -> null
    }
    val left = label(spread.left)
    val right = label(spread.right)
    return when {
        left != null && right != null && left != right -> "$left · $right"
        right != null -> right
        left != null -> left
        else -> "속지"
    }
}
