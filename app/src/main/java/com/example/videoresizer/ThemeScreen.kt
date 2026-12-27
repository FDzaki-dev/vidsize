package com.example.videoresizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.videoresizer.ui.theme.AppThemeStyle
import com.example.videoresizer.ui.theme.FitText
import com.example.videoresizer.ui.theme.VideoResizerTheme
import com.example.videoresizer.ui.theme.accentContent
import com.example.videoresizer.ui.theme.accentGradient
import com.example.videoresizer.ui.theme.drawHeroArt
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeBackdrop
import com.example.videoresizer.ui.theme.themeThumbnail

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
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { FitText("Tema", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = {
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.fillMaxSize().padding(padding).selectableGroup(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(options, key = { it.key }, contentType = { "theme" }) { option ->
                ThemeCard(option, selected = option.key == selectedKey) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(option.key)
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(option: ThemeOption, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val border = if (selected) BorderStroke(3.dp, colors.primary) else BorderStroke(1.dp, colors.outline)
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer)
            .border(border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        ThemePreview(option.style)
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                option.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Dipilih", tint = colors.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Miniatur Beranda dalam tema [style]; hiasan saja, jadi dikeluarkan dari semantics. */
@Composable
private fun ThemePreview(style: AppThemeStyle) {
    VideoResizerTheme(style = style, dynamicColor = false, applySystemBars = false) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 156.dp)
                .themeThumbnail(rememberThemeBackdrop())
                .clearAndSetSemantics {}
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Vidsize", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(accentGradient())
                    .drawBehind { drawHeroArt(style) }
                    .padding(10.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Text("Mulai", style = MaterialTheme.typography.labelMedium, color = accentContent())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewTile(colors.primary, Modifier.weight(1f))
                PreviewTile(colors.secondary, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PreviewTile(dot: Color, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier.clip(shape).background(colors.surface).border(1.dp, colors.outline, shape).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(14.dp).background(dot, CircleShape))
        Box(Modifier.fillMaxWidth().height(4.dp).background(colors.onSurfaceVariant, CircleShape))
    }
}
