package com.example.videoresizer

import com.example.videoresizer.ui.theme.ReliefIconButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import com.example.videoresizer.ui.theme.drawHistorySignature
import com.example.videoresizer.ui.theme.drawCompressSignature
import com.example.videoresizer.ui.theme.SectionRule
import com.example.videoresizer.ui.theme.RatioStrip
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.videoresizer.ui.theme.AppThemeStyle
import com.example.videoresizer.ui.theme.FitText
import com.example.videoresizer.ui.theme.VideoResizerTheme
import com.example.videoresizer.ui.theme.accentContent
import com.example.videoresizer.ui.theme.accentGradient
import com.example.videoresizer.ui.theme.drawHeroArt
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeThumbnail

private val PREVIEW_WIDTH = 360.dp
private val PREVIEW_HEIGHT = 420.dp
private val COLUMN_TARGET = 180.dp
private val SCREEN_PADDING = 16.dp
private val CARD_GAP = 14.dp

/** Satu pilihan di panel Tema. [key] = nilai yang disimpan; [style] = tampilan yang dipratinjau. */
@Immutable
data class ThemeOption(val key: String, val label: String, val style: AppThemeStyle)

/** Batch 140: panel tema layar penuh; tiap kartu memakai warna, bentuk, tipografi, dan latar tema aslinya. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeScreen(options: List<ThemeOption>, selectedKey: String, onSelect: (String) -> Unit, onBack: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    BackHandler(onBack = onBack)
    Scaffold(
        // Latar polos (bukan ornamen tema) supaya panel tak bersaing dengan kartu pratinjau.
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { FitText("Tema", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    ReliefIconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        // Kisi biasa (bukan lazy): hanya 9 kartu, dan lebar kartu dibutuhkan untuk menskala pratinjau.
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(padding)) {
            val columns = maxOf(2, (maxWidth / COLUMN_TARGET).toInt())
            val cardWidth = (maxWidth - SCREEN_PADDING * 2 - CARD_GAP * (columns - 1)) / columns
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
                    .padding(SCREEN_PADDING),
                verticalArrangement = Arrangement.spacedBy(CARD_GAP)
            ) {
                for (row in options.chunked(columns)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                        for (option in row) {
                            key(option.key) {
                                ThemeCard(option, selected = option.key == selectedKey, width = cardWidth) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(option.key)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(option: ThemeOption, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val border = if (selected) BorderStroke(3.dp, colors.primary) else BorderStroke(1.dp, colors.outline)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .width(width)
            .clip(shape)
            .background(colors.surfaceContainer)
            .border(border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        ThemePreview(option.style, width)
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                option.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = colors.onSurface,
                // Dua baris selalu disediakan supaya tinggi kartu seragam; nama panjang tak dipotong.
                minLines = 2,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Dipilih", tint = colors.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * Miniatur Beranda dalam tema [style]. Digambar pada kanvas rancangan [PREVIEW_WIDTH] x [PREVIEW_HEIGHT] lalu diperkecil
 * lewat densitas, sehingga teks, radius, dan ornamen menyusut seproporsi (skala huruf sistem tak berlaku pada gambar mini).
 * Hiasan saja, jadi dikeluarkan dari semantics.
 */
@Composable
private fun ThemePreview(style: AppThemeStyle, width: Dp) {
    val screen = LocalDensity.current
    val mini = Density(screen.density * (width / PREVIEW_WIDTH), fontScale = 1f)
    VideoResizerTheme(style = style, dynamicColor = false, applySystemBars = false) {
        CompositionLocalProvider(LocalDensity provides mini) {
            val colors = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .size(PREVIEW_WIDTH, PREVIEW_HEIGHT)
                    .themeThumbnail(rememberThemeBackdrop())
                    .clearAndSetSemantics {}
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PreviewHeader()
                PreviewHero(style)
                SectionRule("ALAT LAINNYA")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreviewTile(colors.primary, { drawCompressSignature(it) }, Modifier.weight(1f))
                    PreviewTile(colors.secondary, { drawHistorySignature(it) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "STUDIO VIDEO",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp,
                color = colors.primary
            )
            Text("Vidsize", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.onBackground)
        }
        repeat(2) { Box(Modifier.size(40.dp).background(colors.surface, CircleShape).border(1.dp, colors.outline, CircleShape)) }
    }
}

@Composable
private fun PreviewHero(style: AppThemeStyle) {
    val onAccent = accentContent()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(accentGradient())
            .drawBehind { drawHeroArt(style) }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RatioStrip(color = onAccent)
        Text("Resize / Edit Video", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onAccent)
        PreviewBar(onAccent.copy(alpha = 0.6f), 220.dp)
    }
}

@Composable
private fun PreviewTile(accent: Color, signature: DrawScope.(Color) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = modifier.height(100.dp).clip(shape).background(colors.surface).border(1.dp, colors.outline, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(32.dp).drawBehind { signature(accent) })
        PreviewBar(colors.onSurface, 90.dp)
        PreviewBar(colors.onSurfaceVariant, 60.dp)
    }
}

@Composable
private fun PreviewBar(color: Color, width: Dp) {
    Box(Modifier.size(width, 10.dp).background(color, CircleShape))
}
