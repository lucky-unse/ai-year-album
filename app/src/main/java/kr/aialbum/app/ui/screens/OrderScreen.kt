package kr.aialbum.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.domain.Pricing
import kr.aialbum.app.domain.StickerTheme
import kr.aialbum.app.domain.formatWon
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.components.AppCard
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.components.QuietButton
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.BlueSoft
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Ink3
import kr.aialbum.app.ui.theme.Success
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderScreen(state: AlbumState, vm: AlbumViewModel) {
    val receipt = state.receipt
    if (receipt != null) {
        Complete(state, vm)
        return
    }
    val book = state.book
    val quote = Pricing.quote(
        format = state.format,
        cover = state.cover,
        binding = state.binding,
        pageCount = book?.pages?.size ?: 0,
        sticker = state.sticker,
    )
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-order")
            .padding(horizontal = 20.dp),
    ) {
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(rememberScrollState())) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BlueSoft)
                    .padding(12.dp),
            ) {
                Text(
                    "테스트 모드 · 실제 결제와 제작 전송은 없어요",
                    color = Blue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("주문", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(10.dp))
            AppCard {
                SpecLine("판형", "${state.format.title} · ${state.format.sizeLabel}")
                SpecLine("표지", state.cover.title)
                SpecLine("제본", state.binding.title)
                SpecLine("템플릿", state.template.title)
                SpecLine("페이지", "${book?.pages?.size ?: 0}쪽")
                SpecLine("보정", if (state.enhance) "인쇄용 자동 보정" else "원본")
                state.draftNote?.let { SpecLine("제작 연동", it) }
            }
            Spacer(Modifier.height(14.dp))
            Text("스티커 시트", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("실물 스티커를 앨범과 함께 받는 옵션이에요.", style = MaterialTheme.typography.bodySmall, color = Ink2)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StickerTheme.entries.forEach { theme ->
                    AppCard(selected = state.sticker == theme, onClick = { vm.setSticker(theme) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(theme.title, style = MaterialTheme.typography.titleMedium)
                                Text(theme.blurb, style = MaterialTheme.typography.bodySmall, color = Ink2)
                            }
                            Text(
                                if (theme.priceKrw == 0) "0원" else formatWon(theme.priceKrw),
                                fontWeight = FontWeight.SemiBold,
                                color = Ink,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = state.buyerName,
                onValueChange = vm::setBuyerName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("받는 분 이름") },
                placeholder = { Text("선택") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(14.dp))
            AppCard {
                quote.lines.forEach { line ->
                    SpecLine(line.label, formatWon(line.amountKrw))
                }
                Spacer(Modifier.height(8.dp))
                SpecLine("합계", formatWon(quote.totalKrw))
            }
            Spacer(Modifier.height(12.dp))
            AppCard {
                Text("테스트 카드", style = MaterialTheme.typography.titleMedium)
                Text("0000-0000-0000-4242", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text("유효기간 12/30 · 실제 카드가 아니에요", style = MaterialTheme.typography.bodySmall, color = Ink3)
            }
            state.declineReason?.let { reason ->
                Spacer(Modifier.height(10.dp))
                Text(reason, color = kr.aialbum.app.ui.theme.Danger, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "제작은 Sweetbook 스텁, 결제는 PG 스텁이에요. 사진 파일은 전송하지 않아요.",
                style = MaterialTheme.typography.bodySmall,
                color = Ink3,
            )
            Spacer(Modifier.height(12.dp))
        }
        PrimaryButton(
            text = "테스트 결제 ${formatWon(quote.totalKrw)}",
            loading = state.paying,
            onClick = { vm.pay(decline = false) },
        )
        Spacer(Modifier.height(8.dp))
        QuietButton(text = "거절 테스트", enabled = !state.paying, onClick = { vm.pay(decline = true) })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Complete(state: AlbumState, vm: AlbumViewModel) {
    val receipt = state.receipt ?: return
    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-done")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(84.dp)) {
                drawCircle(color = Success.copy(alpha = 0.15f))
                drawCircle(color = Success, style = Stroke(width = 6f))
                drawLine(
                    color = Success,
                    start = Offset(size.width * 0.28f, size.height * 0.52f),
                    end = Offset(size.width * 0.44f, size.height * 0.68f),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Success,
                    start = Offset(size.width * 0.44f, size.height * 0.68f),
                    end = Offset(size.width * 0.74f, size.height * 0.36f),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("주문이 완료되었어요", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text("테스트 주문이라 실제 제작·청구는 없습니다.", style = MaterialTheme.typography.bodyMedium, color = Ink2)
        Spacer(Modifier.height(16.dp))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            SpecLine("주문번호", receipt.orderNo)
            SpecLine("결제번호", receipt.paymentTid)
            SpecLine("제작번호", receipt.producerOrderId)
            SpecLine("금액", formatWon(receipt.amountKrw))
            if (receipt.buyerName.isNotBlank()) SpecLine("받는 분", receipt.buyerName)
            val time = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(receipt.approvedAt))
            SpecLine("승인", time)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color.Transparent),
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(text = "처음으로", onClick = vm::restart)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = Ink2, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
