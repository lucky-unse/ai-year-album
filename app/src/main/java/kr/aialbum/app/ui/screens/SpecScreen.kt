package kr.aialbum.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.formatWon
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.components.AppCard
import kr.aialbum.app.ui.components.Pill
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.BlueSoft
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Ink3
import kr.aialbum.app.ui.theme.Line

@Composable
fun SpecScreen(state: AlbumState, vm: AlbumViewModel, onNext: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-spec")
            .padding(horizontal = 20.dp),
    ) {
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(rememberScrollState())) {
            Text("크기와 만듦새", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text("국내 포토북에서 많이 쓰는 판형이에요.", style = MaterialTheme.typography.bodyMedium, color = Ink2)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BookFormat.entries.toList().chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { format ->
                            FormatCard(
                                format = format,
                                selected = state.format == format,
                                modifier = Modifier.weight(1f),
                                onClick = { vm.setFormat(format) },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("표지", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoverType.entries.forEach { cover ->
                    ChoiceCard(
                        title = cover.title,
                        body = "${cover.blurb} · ${if (cover.extraKrw == 0) "포함" else "+${formatWon(cover.extraKrw)}"}",
                        selected = state.cover == cover,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.setCover(cover) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("제본", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BindingType.entries.forEach { binding ->
                    AppCard(selected = state.binding == binding, onClick = { vm.setBinding(binding) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(binding.title, style = MaterialTheme.typography.titleMedium)
                                Text(binding.blurb, style = MaterialTheme.typography.bodySmall, color = Ink2)
                            }
                            Text(
                                if (binding.extraKrw == 0) "기본" else "+${formatWon(binding.extraKrw)}",
                                color = if (state.binding == binding) Blue else Ink3,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("템플릿", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AlbumTemplate.entries.forEach { template ->
                    AppCard(selected = state.template == template, onClick = { vm.setTemplate(template) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TemplateSwatch(template)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(template.title, style = MaterialTheme.typography.titleMedium)
                                Text(template.blurb, style = MaterialTheme.typography.bodySmall, color = Ink2)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(text = "이 사양으로 책 만들기", onClick = onNext)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FormatCard(format: BookFormat, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier = modifier, selected = selected, onClick = onClick) {
        Box(
            Modifier
                .height(44.dp)
                .aspectRatio(format.pageWidth / format.pageHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(if (selected) BlueSoft else Line)
                .border(1.dp, if (selected) Blue else Line, RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(format.shortName, style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(format.styleLabel, style = MaterialTheme.typography.bodyMedium, color = Ink2)
        Text(format.sizeLabel, style = MaterialTheme.typography.bodySmall, color = Ink3)
        Spacer(Modifier.height(4.dp))
        Text(formatWon(format.basePriceKrw), style = MaterialTheme.typography.bodyMedium, color = Ink, fontWeight = FontWeight.SemiBold)
        if (format.recommended) {
            Spacer(Modifier.height(8.dp))
            Pill("추천", filled = true)
        }
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    body: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    AppCard(modifier = modifier, selected = selected, onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodySmall, color = Ink2)
    }
}

@Composable
private fun TemplateSwatch(template: AlbumTemplate) {
    val (bg, fg) = when (template) {
        AlbumTemplate.SIMPLE_WHITE -> androidx.compose.ui.graphics.Color.White to Line
        AlbumTemplate.BABY_DIARY -> androidx.compose.ui.graphics.Color(0xFFFFF6F1) to androidx.compose.ui.graphics.Color(0xFFE7C2B8)
        AlbumTemplate.TRAVEL_MAGAZINE -> androidx.compose.ui.graphics.Color(0xFF1A1A1A) to androidx.compose.ui.graphics.Color(0xFF3A3A3A)
        AlbumTemplate.CLASSIC_YEARBOOK -> androidx.compose.ui.graphics.Color(0xFFF7F4EC) to androidx.compose.ui.graphics.Color(0xFFC6B48A)
    }
    Box(
        Modifier
            .width(46.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg, RoundedCornerShape(6.dp))
            .padding(6.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(2.dp)).background(fg))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(2.dp)).background(fg))
            Box(Modifier.fillMaxWidth(0.6f).height(8.dp).clip(RoundedCornerShape(2.dp)).background(fg))
        }
    }
}
