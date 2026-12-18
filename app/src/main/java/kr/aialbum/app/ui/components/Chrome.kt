package kr.aialbum.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.aialbum.app.ui.WizardStep
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.BlueSoft
import kr.aialbum.app.ui.theme.CardWhite
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink3
import kr.aialbum.app.ui.theme.Line

@Composable
fun StepBar(step: WizardStep, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Ai올해앨범",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${step.index + 1} / 6",
                style = MaterialTheme.typography.bodySmall,
                color = Ink3,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WizardStep.entries.forEach { item ->
                val active = item.index <= step.index
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (active) Blue else Line),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(step.label, style = MaterialTheme.typography.bodySmall, color = Blue, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(if (enabled && !loading) Blue else Blue.copy(alpha = 0.35f))
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun QuietButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .background(CardWhite)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Ink, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(CardWhite)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Blue else Line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
fun Pill(text: String, filled: Boolean = false) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (filled) BlueSoft else Color(0xFFF4F6F8))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (filled) Blue else Ink,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
fun ArrowButton(up: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0xCC191F28))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) {
            val path = Path()
            if (up) {
                path.moveTo(size.width / 2f, size.height * 0.15f)
                path.lineTo(size.width * 0.9f, size.height * 0.8f)
                path.lineTo(size.width * 0.1f, size.height * 0.8f)
            } else {
                path.moveTo(size.width * 0.1f, size.height * 0.2f)
                path.lineTo(size.width * 0.9f, size.height * 0.2f)
                path.lineTo(size.width / 2f, size.height * 0.85f)
            }
            path.close()
            drawPath(path, Color.White)
        }
    }
}

@Composable
fun BookGlyph(modifier: Modifier = Modifier, tint: Color = Blue) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint.copy(alpha = 0.12f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.28f, h * 0.22f),
            size = androidx.compose.ui.geometry.Size(w * 0.46f, h * 0.56f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
            style = Stroke(width = 3f),
        )
    }
}
