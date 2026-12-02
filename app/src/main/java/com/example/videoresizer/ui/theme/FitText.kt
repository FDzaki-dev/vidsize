package com.example.videoresizer.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified

/** Batas terkecil ukuran huruf [FitText] relatif terhadap ukuran gaya aslinya. */
private const val FIT_MIN_SCALE = 0.72f

/** Faktor pengecilan per putaran ukur ulang [FitText]. */
private const val FIT_STEP = 0.9f

/**
 * Teks yang TIDAK pernah dipotong dengan "…" (Batch 134), untuk tempat bertinggi tetap (judul app bar, kartu alat, label aksi).
 * Mulai dari ukuran gaya aslinya; bila melebihi [maxLines] atau lebar, huruf dikecilkan bertahap sampai [FIT_MIN_SCALE]. Bila di
 * ukuran terkecil masih tak muat, batas baris dilepas supaya SELURUH teks tetap tampil (membungkus), bukan terpotong. Pengukuran
 * diulang hanya bila teks, gaya, skala font sistem, atau lebar layar berubah. Tinggi baris gaya (sp tetap) tidak ikut mengecil,
 * jadi tinggi tempat tampil seragam selama teks muat dalam [maxLines].
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1
) {
    val fontScale = LocalDensity.current.fontScale
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    var scale by remember(text, style, maxLines, fontScale, screenWidthDp) { mutableFloatStateOf(1f) }
    var unbounded by remember(text, style, maxLines, fontScale, screenWidthDp) { mutableStateOf(false) }
    val baseSize = style.fontSize
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        style = if (baseSize.isSpecified && scale < 1f) style.copy(fontSize = baseSize * scale) else style,
        maxLines = if (unbounded) Int.MAX_VALUE else maxLines,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && !unbounded) {
                if (baseSize.isSpecified && scale > FIT_MIN_SCALE) {
                    scale = (scale * FIT_STEP).coerceAtLeast(FIT_MIN_SCALE)
                } else {
                    unbounded = true
                }
            }
        }
    )
}
