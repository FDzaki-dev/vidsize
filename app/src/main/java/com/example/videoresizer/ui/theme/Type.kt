package com.example.videoresizer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Typography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp)
)

/**
 * Synthwave Noir: judul besar sans geometris berjarak lebar (+0,14em; judul kartu/baris dirapatkan), data/kontrol `Monospace`. Keluarga generik bawaan (tanpa berkas
 * font Inter/JetBrains Mono). Ukuran `headline*`/`titleSmall` WAJIB eksplisit (tanpa `fontSize` jatuh ke 14sp).
 */
val SynthwaveTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 0.14.em),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = 0.14.em),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = 0.14.em),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.04.em),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.02.em),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
)

/**
 * Warm Paper's type scale: `FontFamily.Serif` (also built-in/generic, same
 * zero-new-assets guarantee as Monospace above) on titles only, for an
 * editorial/printed feel, while body and label text stay on the default
 * sans so long paragraphs of settings text remain easy to read.
 */
val PaperTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 23.sp, fontFamily = FontFamily.Serif),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, fontFamily = FontFamily.Serif),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp)
)

/**
 * Batch 94: Burgundy Old Money — judul/kartu memakai `FontFamily.Serif` (generik bawaan, tanpa berkas font -> tak bisa jadi
 * kegagalan resource) dengan jarak huruf lega seperti kop surat/mahkota percetakan klasik; label kecil dilebarkan (kapital
 * berjarak). Teks isi tetap sans supaya paragraf pengaturan mudah dibaca. Ukuran `headlineMedium`/`titleSmall` WAJIB eksplisit
 * (judul Beranda & label kartu memakainya; `TextStyle` tanpa `fontSize` jatuh ke 14sp).
 */
val BurgundyTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, fontFamily = FontFamily.Serif, letterSpacing = 0.4.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, fontFamily = FontFamily.Serif, letterSpacing = 0.3.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 23.sp, fontFamily = FontFamily.Serif, letterSpacing = 0.3.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, fontFamily = FontFamily.Serif, letterSpacing = 0.2.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, fontFamily = FontFamily.Serif, letterSpacing = 0.2.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
)

/**
 * Batch 98: Cosmic Orange — judul sans tebal berjarak lega (kesan panel instrumen antariksa) dan label kecil `Monospace`
 * berjarak (seperti keterangan peta bintang). Generik bawaan tanpa berkas font -> tak bisa jadi kegagalan resource. Ukuran
 * `headlineMedium`/`titleSmall` WAJIB eksplisit (judul Beranda & label kartu memakainya; tanpa `fontSize` jatuh ke 14sp).
 */
val CosmicTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = 0.8.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 0.6.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp, letterSpacing = 0.6.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = 0.4.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.4.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp)
)

/**
 * Midnight Blue Glass's type scale: tighter (slightly negative) letter
 * spacing and bolder titles for the dense, tracked-in look of iOS system
 * type, using the platform's default sans family (no bundled font files,
 * same zero-new-asset guarantee as Paper above).
 */
val GlassTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, letterSpacing = (-0.1).sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, letterSpacing = (-0.1).sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp)
)
