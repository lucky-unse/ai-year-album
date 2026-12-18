package kr.aialbum.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.domain.PageKind
import kr.aialbum.app.domain.formatDay
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.EditorMode
import kr.aialbum.app.ui.components.AppCard
import kr.aialbum.app.ui.components.ArrowButton
import kr.aialbum.app.ui.components.PhotoImage
import kr.aialbum.app.ui.components.Pill
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Ink3
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(state: AlbumState, vm: AlbumViewModel, onNext: () -> Unit) {
    val book = state.book
    val zone = ZoneId.systemDefault()
    val custom = state.editorMode == EditorMode.CUSTOM
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-editor")
            .padding(horizontal = 20.dp),
    ) {
        Text(
            if (custom) "직접 다듬기" else "한 권으로 묶었어요",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (custom) "순서와 한 줄을 바꿀 수 있어요." else "1월부터 12월까지 자동으로 채웠어요.",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink2,
        )
        Spacer(Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !custom,
                onClick = { vm.setEditorMode(EditorMode.AUTO) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) { Text("자동 완성") }
            SegmentedButton(
                selected = custom,
                onClick = { vm.setEditorMode(EditorMode.CUSTOM) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) { Text("직접 다듬기") }
        }
        Spacer(Modifier.height(10.dp))
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("인쇄용 자동 보정", style = MaterialTheme.typography.titleMedium)
                    Text(if (state.enhance) "켜짐" else "꺼짐", style = MaterialTheme.typography.bodySmall, color = Ink2)
                }
                Switch(checked = state.enhance, onCheckedChange = vm::setEnhance)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (book == null) {
            Text("아직 책이 없어요.", color = Ink2)
            Spacer(Modifier.weight(1f))
        } else {
            val months = (0..12).map { month ->
                month to book.pages
                    .filter { it.kind == PageKind.MONTH && it.month == month }
                    .flatMap { it.photoIds }
            }.filter { it.second.isNotEmpty() }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(months.size) { index ->
                    val (month, ids) = months[index]
                    MonthBlock(
                        title = if (month == 0) "날짜 없는 사진" else "${month}월",
                        dense = month in book.denseMonths,
                        caption = book.captions[month].orEmpty(),
                        custom = custom,
                        ids = ids,
                        zone = zone,
                        enhance = state.enhance,
                        vm = vm,
                        month = month,
                        onCaption = { vm.setCaption(month, it) },
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
        PrimaryButton(text = "교정지로 보기", enabled = book != null, onClick = onNext)
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthBlock(
    title: String,
    dense: Boolean,
    caption: String,
    custom: Boolean,
    ids: List<Long>,
    zone: ZoneId,
    enhance: Boolean,
    vm: AlbumViewModel,
    month: Int,
    onCaption: (String) -> Unit,
) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
            Spacer(Modifier.weight(1f))
            Text("${ids.size}장", style = MaterialTheme.typography.bodySmall, color = Ink3)
        }
        if (dense) {
            Spacer(Modifier.height(6.dp))
            Pill("사진이 몰린 달 · 크게 배치", filled = true)
        }
        Spacer(Modifier.height(10.dp))
        if (custom) {
            OutlinedTextField(
                value = caption,
                onValueChange = onCaption,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("이 달에 남길 한 줄") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
        } else if (caption.isNotBlank()) {
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = Ink2)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ids.forEachIndexed { index, id ->
                val photo = vm.analysis(id) ?: return@forEachIndexed
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        PhotoImage(
                            uri = photo.photo.uri,
                            dark = photo.dark,
                            enhance = enhance,
                            modifier = Modifier.fillMaxWidth(0.30f).aspectRatio(1f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        if (custom) {
                            Row(
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ArrowButton(up = true, onClick = { vm.movePhoto(month, index, index - 1) })
                                ArrowButton(up = false, onClick = { vm.movePhoto(month, index, index + 1) })
                            }
                        }
                    }
                    Text(
                        formatDay(photo.photo.dateTakenMillis, zone),
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink3,
                    )
                }
            }
        }
    }
}
