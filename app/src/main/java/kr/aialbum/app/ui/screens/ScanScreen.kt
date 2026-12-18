package kr.aialbum.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.ai.Enhance
import kr.aialbum.app.data.BitmapOps
import kr.aialbum.app.domain.Analysis
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.components.AppCard
import kr.aialbum.app.ui.components.PhotoImage
import kr.aialbum.app.ui.components.Pill
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.components.QuietButton
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Ink3
import kr.aialbum.app.ui.theme.Line

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanScreen(state: AlbumState, vm: AlbumViewModel, onNext: () -> Unit) {
    val scan = state.scan
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-scan")
            .padding(horizontal = 20.dp),
    ) {
        if (scan.running || state.summary == null) {
            Spacer(Modifier.height(12.dp))
            Text(scan.phase.ifBlank { "사진을 살펴보고 있어요" }, style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("기기 안에서만 분석해요. 서버로 보내지 않아요.", style = MaterialTheme.typography.bodyMedium, color = Ink2)
            Spacer(Modifier.height(28.dp))
            Text(
                "${scan.current}",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
            )
            Text("/ ${scan.total}장", style = MaterialTheme.typography.bodyLarge, color = Ink3)
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { if (scan.total == 0) 0f else scan.current / scan.total.toFloat() },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                color = Blue,
                trackColor = Line,
            )
            if (scan.currentName.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(scan.currentName, style = MaterialTheme.typography.bodySmall, color = Ink3, maxLines = 1)
            }
            Spacer(Modifier.height(20.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("스크린샷 ${scan.screenshot}")
                Pill("문서 ${scan.document}")
                Pill("흔들림 ${scan.blur}")
                Pill("눈 감음 ${scan.eyes}")
            }
            Spacer(Modifier.weight(1f))
            QuietButton(text = "분석 멈추기", onClick = { vm.back() })
            Spacer(Modifier.height(16.dp))
        } else {
            val summary = state.summary
            Column(Modifier.weight(1f).clipToBounds().verticalScroll(rememberScrollState())) {
                Text(
                    if (summary.placed > 0) "책에 넣을 사진을 골랐어요" else "남길 사진이 적어요",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${summary.total}장 중 ${summary.kept}장을 남기고, ${summary.placed}장을 배치했어요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink2,
                )
                if (summary.smiles > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "미소가 분명한 사진 ${summary.smiles}장에 가중치를 줬어요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink2,
                    )
                }
                if (!summary.faceModel) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "얼굴 모델을 받지 못했어요. Play 서비스가 모델을 받은 뒤 다시 분석하면 미소와 눈을 봐요. 이번엔 선명도와 장면으로 골랐어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink3,
                    )
                }
                Spacer(Modifier.height(14.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("스크린샷 ${summary.screenshot}")
                    Pill("문서 ${summary.document}")
                    Pill("흔들림 ${summary.blur}")
                    Pill("중복 ${summary.duplicate}")
                    Pill("눈 감음 ${summary.eyes}")
                }
                if (summary.dense.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    AppCard {
                        Text("사진이 몰린 날", style = MaterialTheme.typography.titleMedium)
                        Text("그날은 더 크게 배치했어요.", style = MaterialTheme.typography.bodySmall, color = Ink2)
                        Spacer(Modifier.height(8.dp))
                        summary.dense.forEach { line ->
                            Text("${line.label} · ${line.count}장", style = MaterialTheme.typography.bodyMedium, color = Ink)
                        }
                    }
                }
                if (summary.excluded.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("뺀 사진", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.excluded.take(4).forEach { sample ->
                            val photo = vm.analysis(sample.photoId)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (photo != null) {
                                    PhotoImage(
                                        uri = photo.photo.uri,
                                        modifier = Modifier.size(72.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        description = sample.reason,
                                    )
                                }
                                Text(sample.reason, style = MaterialTheme.typography.bodySmall, color = Ink3)
                            }
                        }
                    }
                }
                val compare = summary.compareId?.let { vm.analysis(it) }
                if (compare != null) {
                    Spacer(Modifier.height(16.dp))
                    BeforeAfter(
                        analysis = compare,
                        enabled = state.enhance,
                        onToggle = vm::setEnhance,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            if (summary.placed == 0 && !summary.relaxed) {
                QuietButton(text = "기준을 조금 낮춰 다시 고르기", onClick = vm::relax)
                Spacer(Modifier.height(8.dp))
            }
            PrimaryButton(
                text = "크기와 템플릿 고르기",
                enabled = summary.placed > 0,
                onClick = onNext,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BeforeAfter(analysis: Analysis, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
    var original by remember(analysis.photo.id) { mutableStateOf<ImageBitmap?>(null) }
    var enhanced by remember(analysis.photo.id) { mutableStateOf<ImageBitmap?>(null) }
    var cut by remember(analysis.photo.id) { mutableFloatStateOf(0.5f) }
    LaunchedEffect(analysis.photo.id) {
        val bitmap = withContext(Dispatchers.IO) {
            BitmapOps.decode(context.contentResolver, Uri.parse(analysis.photo.uri), 900)
        } ?: return@LaunchedEffect
        original = bitmap.asImageBitmap()
        val next: Bitmap = withContext(Dispatchers.Default) { Enhance.apply(bitmap, analysis.dark) }
        enhanced = next.asImageBitmap()
    }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("인쇄용 자동 보정", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("어두운 사진은 밝기, 색, 선명도를 살려요.", style = MaterialTheme.typography.bodySmall, color = Ink2)
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.7f)
                .clip(RoundedCornerShape(14.dp))
                .background(Line),
        ) {
            val after = enhanced
            val before = original
            if (after != null) {
                Image(after, contentDescription = "보정 후", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (before != null) {
                Image(
                    before,
                    contentDescription = "보정 전",
                    modifier = Modifier.fillMaxSize().clip(LeftPortion(cut)),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 0.dp)
                    .fillMaxSize(),
            )
        }
        Slider(value = cut, onValueChange = { cut = it })
        Row {
            Text("보정 전", style = MaterialTheme.typography.bodySmall, color = Ink3)
            Spacer(Modifier.weight(1f))
            Text("보정 후", style = MaterialTheme.typography.bodySmall, color = Ink3)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton(text = "보정 전", modifier = Modifier.weight(1f), onClick = { cut = 1f })
            QuietButton(text = "보정 후", modifier = Modifier.weight(1f), onClick = { cut = 0f })
        }
    }
}

private class LeftPortion(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        return Outline.Rectangle(Rect(0f, 0f, size.width * fraction.coerceIn(0f, 1f), size.height))
    }
}
