package kr.aialbum.app.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.domain.PageKind
import kr.aialbum.app.domain.PageLayout
import kr.aialbum.app.domain.Spreads
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.components.BookStage
import kr.aialbum.app.ui.components.PhotoImage
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.components.QuietButton
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Line

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProofScreen(state: AlbumState, vm: AlbumViewModel, onOrder: () -> Unit) {
    val book = state.book ?: return
    var editing by remember { mutableStateOf(false) }
    val spreads = remember(book) { Spreads.of(book) }
    val spread = spreads.getOrNull(state.proofIndex.coerceIn(0, spreads.lastIndex.coerceAtLeast(0)))
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-proof")
            .padding(horizontal = 12.dp),
    ) {
        Text(
            "교정",
            modifier = Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Text(
            "${state.format.title} · ${state.cover.title} · ${state.binding.title}",
            modifier = Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Ink2,
        )
        BookStage(
            book = book,
            format = state.format,
            cover = state.cover,
            binding = state.binding,
            enhance = state.enhance,
            lookup = vm::analysis,
            index = state.proofIndex,
            onIndex = vm::setProofIndex,
            modifier = Modifier.weight(1f).testTag("book-stage"),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuietButton(
                text = "편집",
                modifier = Modifier.weight(1f).testTag("edit-button"),
                onClick = { editing = true },
            )
            PrimaryButton(
                text = "이대로 주문하기",
                modifier = Modifier.weight(1.4f),
                onClick = onOrder,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
    if (editing && spread != null) {
        ModalBottomSheet(
            onDismissRequest = { editing = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = androidx.compose.ui.graphics.Color.White,
        ) {
            EditSheet(state, vm, spread)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSheet(
    state: AlbumState,
    vm: AlbumViewModel,
    spread: kr.aialbum.app.domain.Spread,
) {
    val editable = listOfNotNull(spread.left, spread.right).filter { it.kind != PageKind.BACK }
    var side by remember(spread) { mutableIntStateOf(if (editable.size == 1 && spread.left == null) 0 else 0) }
    val page = editable.getOrNull(side.coerceIn(0, editable.lastIndex.coerceAtLeast(0)))
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text("편집", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(Modifier.height(4.dp))
        Text("사진을 빼거나, 후보에서 넣거나, 장수를 바꿀 수 있어요.", style = MaterialTheme.typography.bodyMedium, color = Ink2)
        if (editable.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                editable.forEachIndexed { index, item ->
                    val label = if (item.kind == PageKind.COVER) "표지" else if (index == 0) "왼쪽" else "오른쪽"
                    FilterChip(selected = side == index, onClick = { side = index }, label = { Text(label) })
                }
            }
        }
        if (page == null) {
            Spacer(Modifier.height(12.dp))
            Text("이 면은 편집할 사진이 없어요.", color = Ink2)
            return
        }
        Spacer(Modifier.height(12.dp))
        if (page.kind == PageKind.MONTH) {
            Text("레이아웃", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = page.layout == layout,
                        onClick = { vm.changeLayout(page.id, layout) },
                        label = { Text(layout.label) },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("이 페이지", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (page.photoIds.isEmpty()) {
            Text("비어 있어요. 아래에서 넣어 주세요.", color = Ink2)
        }
        page.photoIds.forEach { id ->
            val photo = vm.analysis(id) ?: return@forEach
            val replacing = state.replaceTargetId == id
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhotoImage(
                    uri = photo.photo.uri,
                    dark = photo.dark,
                    enhance = state.enhance,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(if (replacing) 2.dp else 0.dp, if (replacing) Blue else Line, RoundedCornerShape(10.dp)),
                )
                Column(Modifier.weight(1f)) {
                    QuietButton(text = "빼기", onClick = { vm.removeFromPage(page.id, id) })
                    Spacer(Modifier.height(4.dp))
                    QuietButton(
                        text = if (replacing) "바꾸는 중" else "이 사진 바꾸기",
                        onClick = { vm.selectReplaceTarget(if (replacing) null else id) },
                    )
                }
            }
        }
        val candidates = vm.candidates(page.month)
        Spacer(Modifier.height(8.dp))
        Text("후보 사진", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (candidates.isEmpty()) {
            Text("더 넣을 후보가 없어요.", color = Ink2)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(candidates, key = { it.photoId }) { candidate ->
                    val photo = vm.analysis(candidate.photoId) ?: return@items
                    Column {
                        PhotoImage(
                            uri = photo.photo.uri,
                            dark = photo.dark,
                            enhance = false,
                            modifier = Modifier.size(84.dp),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        QuietButton(
                            text = if (state.replaceTargetId != null) "바꾸기" else "넣기",
                            onClick = {
                                val target = state.replaceTargetId
                                if (target != null) vm.replaceOnPage(page.id, target, candidate.photoId)
                                else vm.addToPage(page.id, candidate.photoId)
                            },
                        )
                    }
                }
            }
        }
    }
}
