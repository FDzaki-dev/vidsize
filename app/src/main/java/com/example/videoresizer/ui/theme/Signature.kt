package com.example.videoresizer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Batch 143: motif khas Vidsize (bingkai rasio, batang ukuran, tumpukan hasil). Statis, tanpa blur/animasi, dan hanya
 * memakai warna dari pemanggil sehingga berlaku di semua tema.
 */

/** Deret bingkai rasio (hiasan): fungsi inti aplikasi sebagai tanda pengenal kartu utama. */
@Composable
fun RatioStrip(color: Color, modifier: Modifier = Modifier) {
    val corner = LocalDepthSpec.current.hard?.corner ?: 5.dp
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        RatioFrame("9:16", 27.dp, 48.dp, corner, color, filled = true)
        RatioFrame("4:5", 32.dp, 40.dp, corner, color, filled = false)
        RatioFrame("1:1", 34.dp, 34.dp, corner, color, filled = false)
        RatioFrame("16:9", 48.dp, 27.dp, corner, color, filled = false)
    }
}

@Composable
private fun RatioFrame(label: String, width: Dp, height: Dp, corner: Dp, color: Color, filled: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier.size(width, height).drawBehind {
                val radius = CornerRadius(corner.toPx())
                if (filled) drawRoundRect(color.copy(alpha = 0.22f), cornerRadius = radius)
                drawRoundRect(color.copy(alpha = 0.75f), cornerRadius = radius, style = Stroke(width = 1.5.dp.toPx()))
            }
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f))
    }
}

/** Kepala seksi: label kecil diikuti garis rambut sampai tepi. */
@Composable
fun SectionRule(title: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        Box(Modifier.weight(1f).height(1.dp).background(colors.outline))
    }
}

/** Empat batang menurun: ukuran berkas yang menyusut. */
fun DrawScope.drawCompressSignature(color: Color) {
    val gap = 4.dp.toPx()
    val bar = (size.width - gap * 3f) / 4f
    val radius = CornerRadius(1.5.dp.toPx())
    drawSizeBar(0f, bar, 1f, color.copy(alpha = 0.30f), radius)
    drawSizeBar(bar + gap, bar, 0.74f, color.copy(alpha = 0.50f), radius)
    drawSizeBar((bar + gap) * 2f, bar, 0.50f, color.copy(alpha = 0.72f), radius)
    drawSizeBar((bar + gap) * 3f, bar, 0.30f, color, radius)
}

private fun DrawScope.drawSizeBar(x: Float, width: Float, fraction: Float, color: Color, radius: CornerRadius) {
    val barHeight = size.height * fraction
    drawRoundRect(color, Offset(x, size.height - barHeight), Size(width, barHeight), radius)
}

/** Tiga bingkai bertumpuk: hasil ekspor yang tersimpan. */
fun DrawScope.drawHistorySignature(color: Color) {
    val step = 5.dp.toPx()
    val frame = Size(size.width - step * 2f, size.height - step * 2f)
    val radius = CornerRadius(3.dp.toPx())
    val stroke = Stroke(width = 1.5.dp.toPx())
    drawRoundRect(color.copy(alpha = 0.30f), Offset(step * 2f, 0f), frame, radius, style = stroke)
    drawRoundRect(color.copy(alpha = 0.55f), Offset(step, step), frame, radius, style = stroke)
    drawRoundRect(color.copy(alpha = 0.16f), Offset(0f, step * 2f), frame, radius)
    drawRoundRect(color, Offset(0f, step * 2f), frame, radius, style = stroke)
}

/** Bingkai bidik: empat sudut siku + garis sepertiga yang samar, membingkai [content] di tengah. */
@Composable
fun Viewfinder(color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.drawBehind {
            val stroke = 2.dp.toPx()
            val arm = 22.dp.toPx()
            val inset = stroke / 2f
            val right = size.width - inset
            val bottom = size.height - inset
            drawThirds(color.copy(alpha = 0.12f), 1.dp.toPx())
            drawCorner(Offset(inset, inset), arm, arm, color, stroke)
            drawCorner(Offset(right, inset), -arm, arm, color, stroke)
            drawCorner(Offset(inset, bottom), arm, -arm, color, stroke)
            drawCorner(Offset(right, bottom), -arm, -arm, color, stroke)
        },
        contentAlignment = Alignment.Center
    ) { content() }
}

private fun DrawScope.drawThirds(color: Color, stroke: Float) {
    val w = size.width
    val h = size.height
    drawLine(color, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
    drawLine(color, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke)
    drawLine(color, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
    drawLine(color, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke)
}

private fun DrawScope.drawCorner(origin: Offset, dx: Float, dy: Float, color: Color, stroke: Float) {
    drawLine(color, origin, Offset(origin.x + dx, origin.y), stroke)
    drawLine(color, origin, Offset(origin.x, origin.y + dy), stroke)
}

/** Ringkasan satu baris di atas tombol aksi: kiri = apa yang dipotong, kanan = bentuk keluaran. Membungkus, tak dipotong. */
@Composable
fun SummaryLine(start: String, end: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(start, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(
            end,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
