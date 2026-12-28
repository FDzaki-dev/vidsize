package com.example.videoresizer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Batch 83: ornamen khas tiap tema. Semua digambar dengan Canvas (tanpa aset/PNG), deterministik (Random berbenih tetap,
 * jadi posisi tak "berkedip" saat rekomposisi) dan statis (tanpa animasi -> tanpa biaya baterai).
 *  - Latar layar penuh   : [themeBackdrop]   (aurora kaca / horizon grid Synthwave Noir / kertas bergaris / rasi bintang / blob pastel /
 *                          damask emas + bingkai berukir di atas burgundy [Batch 94] / senja orbital: galaksi, planet bercincin, lengkung atmosfer [Batch 158] /
 *                          muara bakau malam: pantulan bulan, kanopi, akar tunjang, riak air, bioluminesensi [Batch 155])
 *  - Motif di tiap kartu : [drawCardOrnament] (dipanggil otomatis oleh DepthCard & permukaan timbul bergaya)
 *  - Seni kartu hero     : [drawHeroArt]
 */

/** Data latar layar untuk satu tema; dibuat oleh [rememberThemeBackdrop]. */
@Immutable
class ThemeBackdrop(
    val style: AppThemeStyle,
    val bg: Color,
    val accent: Color,
    val accent2: Color
)

@Composable
fun rememberThemeBackdrop(): ThemeBackdrop {
    val style = LocalThemeStyle.current
    val cs = MaterialTheme.colorScheme
    return remember(style, cs.background, cs.primary, cs.secondary) {
        ThemeBackdrop(style = style, bg = cs.background, accent = cs.primary, accent2 = cs.secondary)
    }
}

private const val BACKDROP_MAX_BYTES = 24L * 1024L * 1024L

private data class BackdropKey(val style: AppThemeStyle, val bg: Color, val accent: Color, val accent2: Color, val w: Int, val h: Int)

private class BackdropBake(val style: AppThemeStyle, val bg: Color, val accent: Color, val accent2: Color, val w: Int, val h: Int, val slot: BakeSlot)

/** Satu entri aktif: dipakai ulang untuk semua layar selama tema sama dan ukuran yang diminta tidak lebih besar (~5%) dari hasil bake. */
private var activeBackdropBake: BackdropBake? = null

private fun obtainBackdropBake(b: ThemeBackdrop, w: Int, h: Int, density: Density): BackdropBake {
    val cur = activeBackdropBake
    if (cur != null && cur.style == b.style && cur.bg == b.bg && cur.accent == b.accent && cur.accent2 == b.accent2 &&
        w <= cur.w * 1.05f && h <= cur.h * 1.05f
    ) {
        return cur
    }
    val key = BackdropKey(b.style, b.bg, b.accent, b.accent2, w, h)
    val slot = DepthBakery.request(key, w.toLong() * h * 4L) { bakeBitmap(w, h, 0, density, opaque = true) { drawThemeBackdrop(b) } }
    return BackdropBake(b.style, b.bg, b.accent, b.accent2, w, h, slot).also { activeBackdropBake = it }
}

/**
 * Menggambar latar tema (warna/gradien dasar + ornamen) di belakang layar.
 * Batch 88: latar statis dirender SEKALI ke bitmap (utas latar) dan dipakai bersama semua layar -> 1 quad bertekstur per frame,
 * bukan 3 gradien radial layar-penuh + puluhan lingkaran/garis/titik yang digambar ulang tiap frame gulir/transisi.
 * Sebelum bitmap siap (atau bila terlalu besar) digambar langsung seperti sebelumnya.
 */
fun Modifier.themeBackdrop(backdrop: ThemeBackdrop): Modifier = this.drawWithCache {
    val wi = size.width.roundToInt()
    val hi = size.height.roundToInt()
    val baked = if (wi > 0 && hi > 0 && wi.toLong() * hi * 4L <= BACKDROP_MAX_BYTES) {
        obtainBackdropBake(backdrop, wi, hi, Density(this.density, this.fontScale))
    } else {
        null
    }
    onDrawBehind {
        val image = baked?.slot?.image
        if (image != null) {
            drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(wi, hi))
        } else {
            DepthBakery.noteDirectDraw()
            drawThemeBackdrop(backdrop)
        }
    }
}

private data class ThumbnailKey(val backdrop: BackdropKey)

/**
 * Batch 140: latar tema untuk pratinjau (pemanggil menskala lewat densitas), di-bake sekali per tema + ukuran. Tak memakai
 * [themeBackdrop] supaya `activeBackdropBake` layar penuh tak tergusur oleh banyak pratinjau.
 */
fun Modifier.themeThumbnail(backdrop: ThemeBackdrop): Modifier = this.drawWithCache {
    val wi = size.width.roundToInt()
    val hi = size.height.roundToInt()
    val density = Density(this.density, this.fontScale)
    val slot = if (wi > 0 && hi > 0) {
        val key = ThumbnailKey(BackdropKey(backdrop.style, backdrop.bg, backdrop.accent, backdrop.accent2, wi, hi))
        DepthBakery.request(key, wi.toLong() * hi * 4L) {
            bakeBitmap(wi, hi, 0, density, opaque = true) {
                drawThemeBackdrop(backdrop)
            }
        }
    } else {
        null
    }
    onDrawBehind {
        val image = slot?.image
        if (image != null) drawImage(image) else drawRect(backdrop.bg)
    }
}

private fun DrawScope.drawThemeBackdrop(b: ThemeBackdrop) {
    if (b.style == AppThemeStyle.MIDNIGHT_BLUE_GLASS) drawRect(MidnightBlueGlassGradient) else drawRect(b.bg)
    when (b.style) {
        AppThemeStyle.MIDNIGHT_BLUE_GLASS -> glassBackdrop()
        AppThemeStyle.MIDNIGHT_NEON -> synthwaveBackdrop()
        AppThemeStyle.WARM_PAPER -> paperBackdrop(b.accent, b.accent2)
        AppThemeStyle.DARK -> darkBackdrop(b.accent, b.accent2)
        AppThemeStyle.LIGHT -> lightBackdrop(b.accent)
        AppThemeStyle.BURGUNDY_OLD_MONEY -> burgundyBackdrop()
        AppThemeStyle.COSMIC_ORANGE -> duskBackdrop()
        AppThemeStyle.MIDNIGHT_FOREST -> mangroveBackdrop()
    }
}

private fun DrawScope.orb(center: Offset, radius: Float, color: Color, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = center, radius = radius),
        radius = radius,
        center = center
    )
}

private fun DrawScope.sparkle(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, color, style = Fill)
}

private fun DrawScope.roundDots(points: List<Offset>, color: Color, width: Float) =
    drawPoints(points, PointMode.Points, color, width, StrokeCap.Round)

private fun DrawScope.scatter(rnd: Random, count: Int, w: Float, h: Float): List<Offset> =
    List(count) { Offset(rnd.nextFloat() * w, rnd.nextFloat() * h) }

// ---------------------------------------------------------------------------------------------------------------------
// Midnight Blue Glass: aurora, gelembung kaca, kilau diagonal.
private fun DrawScope.glassBackdrop() {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    orb(Offset(w * 0.88f, h * 0.10f), w * 0.70f, Color(0xFF4C8DFF), 0.42f)
    orb(Offset(w * 0.02f, h * 0.48f), w * 0.60f, Color(0xFF64D2FF), 0.22f)
    orb(Offset(w * 0.92f, h * 0.88f), w * 0.75f, Color(0xFF8B6CFF), 0.30f)
    val rnd = Random(7)
    repeat(18) {
        val rad = (6f + rnd.nextFloat() * 26f) * u
        val c = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
        drawCircle(Color.White.copy(alpha = 0.04f), rad, c)
        drawCircle(Color.White.copy(alpha = 0.16f), rad, c, style = Stroke(width = u))
        drawCircle(Color.White.copy(alpha = 0.30f), rad * 0.16f, Offset(c.x - rad * 0.38f, c.y - rad * 0.38f))
    }
    rotate(-16f, pivot = Offset(w / 2f, h / 2f)) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.06f), Color.Transparent)),
            topLeft = Offset(-w * 0.2f, h * 0.30f),
            size = Size(w * 1.4f, h * 0.10f)
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Synthwave Noir: kisi horizon terukir (garis gelap + bibir rim). Cakram surya hanya di kartu utama. Statis, ikut di-bake.
private fun DrawScope.synthwaveBackdrop() {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    val horizon = h * 0.68f
    // Kisi kanvas di atas horizon: sangat samar supaya teks tetap dominan.
    var gy = horizon - 40f * u
    while (gy > 0f) {
        engravedLine(Offset(0f, gy), Offset(w, gy), 0.22f)
        gy -= 40f * u
    }
    var gx = 20f * u
    while (gx < w) {
        engravedLine(Offset(gx, 0f), Offset(gx, horizon), 0.22f)
        gx += 40f * u
    }
    drawRect(SynthwaveRecessed.copy(alpha = 0.70f), Offset(0f, horizon), Size(w, h - horizon))
    for (i in 1..9) {
        val t = i / 9f
        val y = horizon + (h - horizon) * t * t
        engravedLine(Offset(0f, y), Offset(w, y), 0.35f)
    }
    for (j in -12..12) {
        engravedLine(Offset(w / 2f + j * w * 0.035f, horizon), Offset(w / 2f + j * w * 0.22f, h), 0.35f)
    }
    drawLine(SynthwaveAccentHi.copy(alpha = 0.45f), Offset(0f, horizon), Offset(w, horizon), 1.5f * u)
}

/** Garis pahat: alur gelap 1dp diikuti bibir rim 1dp di kanan-bawahnya. */
private fun DrawScope.engravedLine(from: Offset, to: Offset, rimAlpha: Float) {
    val u = 1.dp.toPx()
    drawLine(SynthwaveRimDark, from, to, u)
    drawLine(SynthwaveRimLight.copy(alpha = rimAlpha), Offset(from.x + u, from.y + u), Offset(to.x + u, to.y + u), u)
}

/** Cakram surya: paruh atas utuh, paruh bawah terbelah celah horizontal yang makin lebar. */
private fun DrawScope.slicedDisc(center: Offset, radius: Float, color: Color) {
    val left = center.x - radius
    val right = center.x + radius
    val bottom = center.y + radius
    clipRect(left, center.y - radius, right, center.y) { drawCircle(color, radius, center) }
    var y = center.y
    var gap = radius * 0.04f
    var band = radius * 0.17f
    while (y + gap < bottom) {
        y += gap
        clipRect(left, y, right, minOf(y + band, bottom)) { drawCircle(color, radius, center) }
        y += band
        gap += radius * 0.022f
        band = (band - radius * 0.022f).coerceAtLeast(radius * 0.05f)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Warm Paper: serat kertas, garis buku tulis + garis margin, lubang kertas, selotip washi, cap pos.
private fun DrawScope.paperBackdrop(terracotta: Color, olive: Color) {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    val ink = Color(0xFF8A7860)
    val rnd = Random(3)
    roundDots(scatter(rnd, 260, w, h), ink.copy(alpha = 0.07f), 1.4f * u)
    roundDots(scatter(rnd, 90, w, h), ink.copy(alpha = 0.12f), 2.2f * u)
    var y = 96f * u
    while (y < h) {
        drawLine(Color(0xFF7A9BB8).copy(alpha = 0.16f), Offset(0f, y), Offset(w, y), u)
        y += 30f * u
    }
    drawLine(terracotta.copy(alpha = 0.22f), Offset(42f * u, 0f), Offset(42f * u, h), 1.5f * u)
    for (k in 1..3) drawCircle(ink.copy(alpha = 0.16f), 5f * u, Offset(16f * u, h * k / 4f))
    rotate(-7f, pivot = Offset(60f * u, 22f * u)) { tape(Offset(-14f * u, 8f * u), 130f * u, 26f * u, terracotta) }
    rotate(9f, pivot = Offset(w - 60f * u, 22f * u)) { tape(Offset(w - 126f * u, 8f * u), 130f * u, 26f * u, olive) }
    stamp(Offset(w - 62f * u, h * 0.80f), 40f * u, terracotta.copy(alpha = 0.20f))
}

private fun DrawScope.tape(topLeft: Offset, length: Float, width: Float, color: Color) {
    drawRect(color.copy(alpha = 0.30f), topLeft, Size(length, width))
    var x = 6f
    while (x < length) {
        drawLine(Color.White.copy(alpha = 0.30f), Offset(topLeft.x + x, topLeft.y), Offset(topLeft.x + x - width * 0.6f, topLeft.y + width), 2f)
        x += 12f
    }
}

private fun DrawScope.stamp(center: Offset, radius: Float, color: Color) {
    val u = 1.dp.toPx()
    drawCircle(color, radius, center, style = Stroke(width = 2f * u))
    drawCircle(color, radius * 0.82f, center, style = Stroke(width = 1.2f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * u, 3f * u))))
    sparkle(center, radius * 0.42f, color)
}

// ---------------------------------------------------------------------------------------------------------------------
// Dark: rasi bintang berhubung garis + cahaya aksen di sudut.
private fun DrawScope.darkBackdrop(accent: Color, accent2: Color) {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    orb(Offset(w * 0.90f, h * 0.05f), w * 0.70f, accent, 0.20f)
    orb(Offset(0f, h * 0.90f), w * 0.60f, accent2, 0.12f)
    val rnd = Random(5)
    val pts = scatter(rnd, 9, w, h * 0.62f)
    for (i in 0 until pts.size - 1) drawLine(accent.copy(alpha = 0.14f), pts[i], pts[i + 1], u)
    pts.forEach {
        drawCircle(accent2.copy(alpha = 0.55f), 2f * u, it)
        drawCircle(accent2.copy(alpha = 0.12f), 7f * u, it)
    }
    roundDots(scatter(rnd, 40, w, h), Color.White.copy(alpha = 0.22f), 1.6f * u)
    roundDots(scatter(rnd, 14, w, h), Color.White.copy(alpha = 0.40f), 2.6f * u)
}

// ---------------------------------------------------------------------------------------------------------------------
// Light: blob pastel, kisi titik, cincin konsentris.
private fun DrawScope.lightBackdrop(accent: Color) {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    orb(Offset(w * 0.92f, h * 0.06f), w * 0.75f, Color(0xFFB9A6FF), 0.55f)
    orb(Offset(0f, h * 0.50f), w * 0.60f, Color(0xFFFFC7A8), 0.45f)
    orb(Offset(w, h * 0.92f), w * 0.70f, Color(0xFFA6F0DC), 0.45f)
    val dots = ArrayList<Offset>()
    var gy = 14f * u
    while (gy < h) {
        var gx = 14f * u
        while (gx < w) {
            dots.add(Offset(gx, gy))
            gx += 22f * u
        }
        gy += 22f * u
    }
    roundDots(dots, Color(0xFF6B7488).copy(alpha = 0.16f), 1.6f * u)
    for (k in 1..3) drawCircle(accent.copy(alpha = 0.10f), (90f + 40f * k) * u, Offset(0f, 0f), style = Stroke(width = 1.5f * u))
}

// ---------------------------------------------------------------------------------------------------------------------
// ---------------------------------------------------------------------------------------------------------------------
// Batch 94 — Burgundy Old Money: kemewahan "perpustakaan tua". Semua vektor Canvas (tanpa aset), statis, deterministik.
//  - Latar    : gradien anggur + cahaya lilin emas + damask berlian (kisi + bintang emas) + vignette + medali tanda air +
//               bingkai emas ganda dengan ukiran sudut/tepi + debu emas.
//  - Kartu    : bingkai emas ganda + permata sudut + fleur-de-lis mini.
//  - Hero     : bingkai tinta ganda + permata sudut + medali heraldik (sinar, karangan laurel, mutiara, fleur-de-lis).
// Geometri bersama (kelopak, sinar, berlian, bintang) dibangun ke SATU Path per elemen -> 1 panggilan gambar per motif.
// Winding semua sub-path sama (searah jarum jam) supaya isi NonZero menyatu (tanpa lubang di titik tumpang tindih).

private val BurgundyGold = Color(0xFFD9B66A)
private val BurgundyGoldBright = Color(0xFFF3DDA0)
private const val DEG_TO_RAD = 0.017453292f
private const val TWO_PI = 6.2831855f

private fun Path.addDiamond(c: Offset, rx: Float, ry: Float) {
    moveTo(c.x, c.y - ry)
    lineTo(c.x + rx, c.y)
    lineTo(c.x, c.y + ry)
    lineTo(c.x - rx, c.y)
    close()
}

private fun Path.addStar4(c: Offset, r: Float) {
    moveTo(c.x, c.y - r)
    quadraticTo(c.x, c.y, c.x + r, c.y)
    quadraticTo(c.x, c.y, c.x, c.y + r)
    quadraticTo(c.x, c.y, c.x - r, c.y)
    quadraticTo(c.x, c.y, c.x, c.y - r)
    close()
}

private fun Path.addBox(x: Float, y: Float, w: Float, h: Float) {
    moveTo(x, y)
    lineTo(x + w, y)
    lineTo(x + w, y + h)
    lineTo(x, y + h)
    close()
}

/** Kelopak tetesan: pangkal di [base], menunjuk ke atas lalu diputar [angleDeg] derajat searah jarum jam di sekitar [base]. */
private fun Path.addPetal(base: Offset, length: Float, width: Float, angleDeg: Float) {
    val a = angleDeg * DEG_TO_RAD
    val ca = cos(a)
    val sa = sin(a)
    fun pt(x: Float, y: Float) = Offset(base.x + x * ca - y * sa, base.y + x * sa + y * ca)
    val tip = pt(0f, -length)
    val r1 = pt(width, -length * 0.62f)
    val r2 = pt(width * 0.9f, -length * 0.16f)
    val l1 = pt(-width * 0.9f, -length * 0.16f)
    val l2 = pt(-width, -length * 0.62f)
    moveTo(tip.x, tip.y)
    cubicTo(r1.x, r1.y, r2.x, r2.y, base.x, base.y)
    cubicTo(l1.x, l1.y, l2.x, l2.y, tip.x, tip.y)
    close()
}

/** Sinar segitiga dari radius [r0] ke [r1] pada sudut [angleDeg] (0 = kanan, searah jarum jam), lebar dasar 2 * [half]. */
private fun Path.addRay(c: Offset, angleDeg: Float, r0: Float, r1: Float, half: Float) {
    val a = angleDeg * DEG_TO_RAD
    val dx = cos(a)
    val dy = sin(a)
    moveTo(c.x + dx * r0 - dy * half, c.y + dy * r0 + dx * half)
    lineTo(c.x + dx * r1, c.y + dy * r1)
    lineTo(c.x + dx * r0 + dy * half, c.y + dy * r0 - dx * half)
    close()
}

/** Fleur-de-lis (lambang bunga lili): 3 kelopak + pita pengikat + 3 ekor; [s] = setengah tinggi total. */
private fun DrawScope.fleurDeLis(center: Offset, s: Float, color: Color) {
    val y0 = center.y + 0.28f * s
    val base = Offset(center.x, y0)
    val p = Path()
    p.addPetal(base, 1.28f * s, 0.26f * s, 0f)
    p.addPetal(base, 0.92f * s, 0.34f * s, -74f)
    p.addPetal(base, 0.92f * s, 0.34f * s, 74f)
    p.addBox(center.x - 0.52f * s, y0 - 0.02f * s, 1.04f * s, 0.17f * s)
    val tail = Offset(center.x, y0 + 0.15f * s)
    p.addPetal(tail, 0.56f * s, 0.18f * s, 180f)
    p.addPetal(tail, 0.52f * s, 0.17f * s, 128f)
    p.addPetal(tail, 0.52f * s, 0.17f * s, -128f)
    drawPath(p, color, style = Fill)
}

/**
 * Medali heraldik berjari-jari [r] di [c]: mahkota sinar, cincin, karangan laurel (2 cabang, daun berpasangan), permata atas-bawah,
 * cincin mutiara, cincin dalam, fleur-de-lis. [k] = pengali alfa seluruh motif (hero ~0.8, tanda air latar ~0.13).
 */
private fun DrawScope.heraldicMedallion(c: Offset, r: Float, color: Color, k: Float) {
    val u = 1.dp.toPx()
    val rays = Path()
    for (i in 0 until 32) rays.addRay(c, i * 11.25f, r * 0.88f, r * (if (i % 2 == 0) 1.0f else 0.94f), r * 0.028f)
    drawPath(rays, color.copy(alpha = 0.30f * k), style = Fill)
    drawCircle(color.copy(alpha = 0.55f * k), r * 0.84f, c, style = Stroke(width = 1.2f * u))
    val laurel = Path()
    val lr = r * 0.66f
    val n = 9
    for (i in 0 until n) {
        val t = i / (n - 1f)
        val sc = 1f - 0.25f * t
        val len = r * 0.16f * sc
        val wid = r * 0.055f * sc
        val thR = 88f - 150f * t
        val pR = Offset(c.x + lr * cos(thR * DEG_TO_RAD), c.y + lr * sin(thR * DEG_TO_RAD))
        laurel.addPetal(pR, len, wid, thR + 38f)
        laurel.addPetal(pR, len, wid, thR - 38f)
        val thL = 92f + 150f * t
        val pL = Offset(c.x + lr * cos(thL * DEG_TO_RAD), c.y + lr * sin(thL * DEG_TO_RAD))
        laurel.addPetal(pL, len, wid, thL + 142f)
        laurel.addPetal(pL, len, wid, thL + 218f)
    }
    drawPath(laurel, color.copy(alpha = 0.50f * k), style = Fill)
    val gems = Path()
    gems.addDiamond(Offset(c.x, c.y + lr), r * 0.06f, r * 0.085f)
    gems.addDiamond(Offset(c.x, c.y - lr), r * 0.045f, r * 0.06f)
    drawPath(gems, color.copy(alpha = 0.60f * k), style = Fill)
    val pearls = List(22) { i ->
        val a = i * TWO_PI / 22f
        Offset(c.x + r * 0.47f * cos(a), c.y + r * 0.47f * sin(a))
    }
    roundDots(pearls, color.copy(alpha = 0.50f * k), r * 0.05f)
    drawCircle(color.copy(alpha = 0.40f * k), r * 0.40f, c, style = Stroke(width = u))
    fleurDeLis(c, r * 0.30f, color.copy(alpha = 0.62f * k))
}

/** Satu gulungan (ikal) ukiran sudut; [pt] memetakan koordinat satuan (0..1) ke piksel — dipanggil normal & ditukar (x,y) utk cermin diagonal. */
private fun scrollCurl(pt: (Float, Float) -> Offset): Path = Path().apply {
    val p0 = pt(0.34f, 0.14f)
    moveTo(p0.x, p0.y)
    val a1 = pt(0.66f, 0.10f)
    val a2 = pt(0.86f, 0.30f)
    val a3 = pt(0.70f, 0.50f)
    cubicTo(a1.x, a1.y, a2.x, a2.y, a3.x, a3.y)
    val b1 = pt(0.58f, 0.64f)
    val b2 = pt(0.38f, 0.54f)
    val b3 = pt(0.46f, 0.40f)
    cubicTo(b1.x, b1.y, b2.x, b2.y, b3.x, b3.y)
}

/** Ukiran sudut bingkai: dua garis tepi, permata berlian, dan dua gulungan simetris diagonal. [sx]/[sy] = arah ke dalam (+1/-1). */
private fun DrawScope.cornerFlourish(o: Offset, sx: Float, sy: Float, size: Float, color: Color, u: Float) {
    fun pt(x: Float, y: Float) = Offset(o.x + sx * size * x, o.y + sy * size * y)
    drawLine(color, pt(0f, 0f), pt(1f, 0f), 1.4f * u, StrokeCap.Round)
    drawLine(color, pt(0f, 0f), pt(0f, 1f), 1.4f * u, StrokeCap.Round)
    val curlStroke = Stroke(width = 1.15f * u, cap = StrokeCap.Round)
    drawPath(scrollCurl { x, y -> pt(x, y) }, color, style = curlStroke)
    drawPath(scrollCurl { x, y -> pt(y, x) }, color, style = curlStroke)
    val gem = Path().apply { addDiamond(pt(0.17f, 0.17f), size * 0.085f, size * 0.085f) }
    drawPath(gem, color, style = Fill)
}

/** Gulungan horizontal simetris di tengah sisi bingkai; [dy] = +1 (tepi atas, melengkung ke bawah) atau -1 (tepi bawah). */
private fun DrawScope.edgeFlourish(cx: Float, y: Float, dy: Float, color: Color, u: Float) {
    for (sx in floatArrayOf(-1f, 1f)) {
        fun px(v: Float) = cx + sx * v * u
        fun py(v: Float) = y + dy * v * u
        val p = Path().apply {
            moveTo(px(10f), py(0f))
            lineTo(px(36f), py(0f))
            cubicTo(px(50f), py(0f), px(56f), py(12f), px(46f), py(15f))
            cubicTo(px(38f), py(17f), px(34f), py(8f), px(40f), py(6f))
        }
        drawPath(p, color, style = Stroke(width = 1.1f * u, cap = StrokeCap.Round))
        roundDots(listOf(Offset(px(60f), py(0f)), Offset(px(70f), py(0f))), color, 2.2f * u)
    }
    val gem = Path().apply { addDiamond(Offset(cx, y), 4.2f * u, 4.2f * u) }
    drawPath(gem, color.copy(alpha = 0.65f), style = Fill)
}

private fun DrawScope.burgundyBackdrop() {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    val gold = BurgundyGold
    drawRect(
        Brush.verticalGradient(0f to Color(0xFF55182B), 0.45f to Color(0xFF3A0F1B), 1f to Color(0xFF260811))
    )
    orb(Offset(w * 0.5f, -h * 0.02f), w * 1.05f, Color(0xFFE6B965), 0.20f)
    orb(Offset(w * 0.95f, h * 0.62f), w * 0.70f, Color(0xFF8C1E34), 0.30f)
    // Damask: kisi berlian (lereng dx/dy = 2/3) + bintang empat-arah di pusat tiap berlian (pola half-drop).
    val cell = 52f * u
    val slope = 2f / 3f
    val trellis = Path()
    var x0 = -slope * h
    while (x0 <= w) {
        trellis.moveTo(x0, 0f)
        trellis.lineTo(x0 + slope * h, h)
        x0 += cell
    }
    x0 = 0f
    while (x0 <= w + slope * h) {
        trellis.moveTo(x0, 0f)
        trellis.lineTo(x0 - slope * h, h)
        x0 += cell
    }
    drawPath(trellis, gold.copy(alpha = 0.09f), style = Stroke(width = u))
    val stars = Path()
    var q = 0
    while (q * 0.75f * cell < h + cell) {
        val y = 0.75f * cell * q
        val shift = 0.5f * cell * (q - 1)
        var x = (shift % cell) - cell
        while (x <= w + cell) {
            if (x >= -cell) stars.addStar4(Offset(x, y), 5.5f * u)
            x += cell
        }
        q++
    }
    drawPath(stars, gold.copy(alpha = 0.16f), style = Fill)
    drawRect(
        Brush.radialGradient(
            0f to Color.Transparent,
            0.30f to Color.Transparent,
            1f to Color(0xFF12030A).copy(alpha = 0.60f),
            center = Offset(w / 2f, h * 0.38f),
            radius = maxOf(w, h) * 0.85f
        )
    )
    heraldicMedallion(Offset(w * 0.5f, h * 0.95f), w * 0.38f, gold, 0.13f)
    // Bingkai emas ganda + ukiran.
    val inset = 9f * u
    drawRect(gold.copy(alpha = 0.34f), Offset(inset, inset), Size(w - 2f * inset, h - 2f * inset), style = Stroke(width = 1.2f * u))
    drawRect(
        gold.copy(alpha = 0.16f), Offset(inset + 4f * u, inset + 4f * u),
        Size(w - 2f * inset - 8f * u, h - 2f * inset - 8f * u), style = Stroke(width = 0.7f * u)
    )
    val corner = gold.copy(alpha = 0.62f)
    cornerFlourish(Offset(inset, inset), 1f, 1f, 40f * u, corner, u)
    cornerFlourish(Offset(w - inset, inset), -1f, 1f, 40f * u, corner, u)
    cornerFlourish(Offset(inset, h - inset), 1f, -1f, 40f * u, corner, u)
    cornerFlourish(Offset(w - inset, h - inset), -1f, -1f, 40f * u, corner, u)
    edgeFlourish(w / 2f, inset, 1f, gold.copy(alpha = 0.55f), u)
    edgeFlourish(w / 2f, h - inset, -1f, gold.copy(alpha = 0.55f), u)
    roundDots(scatter(Random(13), 34, w, h * 0.70f), BurgundyGoldBright.copy(alpha = 0.30f), 1.5f * u)
}

// ---------------------------------------------------------------------------------------------------------------------
// Batch 156/158 — Cosmic Dusk: "senja di dunia asing". Vektor Canvas statis (tanpa aset/animasi/blur), di-bake sekali.
//  - Latar : langit bertingkat + pita galaksi (nebula, lorong debu, gugus bintang) + rasi + bulan sabit + planet bercincin +
//            senja orbital (lengkung planet, pita atmosfer, bintang terbenam di horizon). Tanpa lanskap darat.
//  - Kartu : pelat obsidian (kilau atas), bingkai gradien senja 135 derajat, rim atas, dua kilau bintang.
//  - Hero  : lengkung planet, matahari senja, orbit, dan bintang di atas gradien nebula.

private val DuskSunCore = Color(0xFFFFE7BD)
private val DuskSunHalo = Color(0xFFFFD38A)
private val DuskSunRay = Color(0xFFFFC46B)

/** Cahaya elips berpusat [c], jari-jari [rx] x [ry], diputar [angle] derajat; alfa puncak = alfa [color]. */
private fun DrawScope.duskGlow(c: Offset, rx: Float, ry: Float, color: Color, angle: Float = 0f) {
    rotate(angle, pivot = c) {
        scale(1f, ry / rx, pivot = c) {
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = c, radius = rx), rx, c)
        }
    }
}

/** Titik di sumbu pita galaksi, [t] 0..1 dari kiri-bawah ke kanan-atas. */
private fun duskBand(t: Float, w: Float, h: Float): Offset =
    Offset(-0.1f * w + 1.2f * w * t, 0.66f * h - 0.34f * h * t + sin(t * 5f) * 0.018f * h)

private fun duskCluster(rnd: Random, count: Int, spread: Float, w: Float, h: Float): List<Offset> = List(count) {
    val p = duskBand(rnd.nextFloat(), w, h)
    val gx = (rnd.nextFloat() + rnd.nextFloat() + rnd.nextFloat() - 1.5f) / 1.5f
    val gy = (rnd.nextFloat() + rnd.nextFloat() + rnd.nextFloat() - 1.5f) / 1.5f
    Offset(p.x + gx * spread * 0.4f, p.y + gy * spread)
}

private fun DrawScope.duskGalaxy(rnd: Random, u: Float) {
    val w = size.width
    val h = size.height
    val angle = kotlin.math.atan2(-0.34f * h, 1.2f * w) / DEG_TO_RAD
    val clouds = listOf(
        DuskNebula, DuskHorizon, DuskNebula, Color(0xFF38BDF8), DuskNebula, DuskHorizon, DuskNebula, DuskAmber, DuskNebula
    )
    clouds.forEachIndexed { i, color ->
        val p = duskBand(i / 8f, w, h)
        val alpha = if (color == DuskNebula) 0.20f else 0.13f
        duskGlow(Offset(p.x, p.y + (rnd.nextFloat() - 0.5f) * 0.05f * h), 0.34f * w, 0.11f * w, color.copy(alpha = alpha), angle)
    }
    for (i in 0 until 6) {
        duskGlow(duskBand(0.08f + i * 0.17f, w, h), 0.22f * w, 0.035f * w, DuskNebulaGlow.copy(alpha = 0.16f), angle)
    }
    for (i in 0 until 7) {
        val p = duskBand(0.05f + i * 0.15f + rnd.nextFloat() * 0.05f, w, h)
        duskGlow(
            Offset(p.x + (rnd.nextFloat() - 0.5f) * 0.12f * w, p.y + 0.02f * w), 0.17f * w, 0.03f * w,
            DuskVoid.copy(alpha = 0.55f), angle + (rnd.nextFloat() - 0.5f) * 16f
        )
    }
    roundDots(duskCluster(rnd, 420, 0.16f * w, w, h), DuskText.copy(alpha = 0.38f), 1f * u)
    roundDots(duskCluster(rnd, 120, 0.09f * w, w, h), DuskNebulaGlow.copy(alpha = 0.75f), 1.5f * u)
}

private fun DrawScope.duskStars(rnd: Random, u: Float) {
    val w = size.width
    val h = size.height
    roundDots(scatter(rnd, 150, w, h * 0.85f), DuskText.copy(alpha = 0.24f), 1.2f * u)
    roundDots(scatter(rnd, 40, w, h * 0.80f), DuskText.copy(alpha = 0.55f), 1.9f * u)
    roundDots(scatter(rnd, 12, w, h * 0.75f), DuskAmber.copy(alpha = 0.70f), 2.2f * u)
    repeat(7) {
        val c = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.75f)
        val r = (4f + rnd.nextFloat() * 5f) * u
        duskGlow(c, r * 1.8f, r * 1.8f, DuskNebulaGlow.copy(alpha = 0.45f))
        drawPath(Path().apply { addStar4(c, r) }, DuskText.copy(alpha = 0.85f), style = Fill)
    }
}

private fun DrawScope.duskConstellation(u: Float) {
    val w = size.width
    val h = size.height
    val nodes = listOf(
        Offset(0.09f * w, 0.555f * h), Offset(0.19f * w, 0.515f * h), Offset(0.27f * w, 0.548f * h),
        Offset(0.36f * w, 0.505f * h), Offset(0.43f * w, 0.530f * h), Offset(0.27f * w, 0.548f * h),
        Offset(0.24f * w, 0.610f * h)
    )
    for (i in 0 until nodes.size - 1) drawLine(DuskNebulaGlow.copy(alpha = 0.30f), nodes[i], nodes[i + 1], u)
    nodes.forEach {
        duskGlow(it, 7f * u, 7f * u, DuskNebulaGlow.copy(alpha = 0.50f))
        drawCircle(DuskText.copy(alpha = 0.90f), 1.8f * u, it)
    }
}

private fun DrawScope.duskMoon() {
    val w = size.width
    val c = Offset(0.15f * w, 0.40f * size.height)
    val r = 0.045f * w
    duskGlow(c, r * 2.6f, r * 2.6f, DuskNebulaGlow.copy(alpha = 0.22f))
    val full = Path().apply { addOval(Rect(c, r)) }
    val shade = Path().apply { addOval(Rect(Offset(c.x + r * 0.42f, c.y - r * 0.30f), r * 0.94f)) }
    drawPath(Path.combine(PathOperation.Difference, full, shade), Color(0xFFC9BEF0), style = Fill)
}

/** Setengah cincin planet: [start] 0 = depan (bawah), 180 = belakang (atas). */
private fun DrawScope.duskRing(c: Offset, r: Float, start: Float, u: Float) {
    fun arc(scale: Float, width: Float, color: Color) {
        val rx = r * scale
        val ry = rx * 0.30f
        drawArc(color, start, 180f, false, Offset(c.x - rx, c.y - ry), Size(2f * rx, 2f * ry), style = Stroke(width = width * u))
    }
    rotate(-22f, pivot = c) {
        arc(1.55f, 7f, DuskNebulaGlow.copy(alpha = 0.34f))
        arc(1.78f, 11f, DuskNebula.copy(alpha = 0.30f))
        arc(2.02f, 2f, DuskAmber.copy(alpha = 0.45f))
        arc(2.16f, 1f, DuskText.copy(alpha = 0.18f))
    }
}

private fun DrawScope.duskPlanet(u: Float) {
    val w = size.width
    val c = Offset(0.76f * w, 0.625f * size.height)
    val r = 0.17f * w
    duskGlow(c, r * 1.9f, r * 1.9f, DuskNebula.copy(alpha = 0.24f))
    duskRing(c, r, 180f, u)
    val body = Brush.radialGradient(
        0f to Color(0xFFB794F6), 0.3f to Color(0xFF6D45C9), 0.62f to Color(0xFF2A1D57), 1f to Color(0xFF0C0A1C),
        center = Offset(c.x - 0.45f * r, c.y + 0.55f * r), radius = r * 1.9f
    )
    drawCircle(body, r, c)
    clipPath(Path().apply { addOval(Rect(c, r)) }) {
        rotate(-22f, pivot = c) {
            duskPlanetBand(c, r, -0.50f, 0.10f, 0.35f)
            duskPlanetBand(c, r, -0.18f, 0.05f, 0.26f)
            duskPlanetBand(c, r, 0.12f, 0.16f, 0.29f)
            duskPlanetBand(c, r, 0.48f, 0.06f, 0.32f)
        }
    }
    val rimTopLeft = Offset(c.x - r + u, c.y - r + u)
    val rimSize = Size(2f * (r - u), 2f * (r - u))
    val rim = Color(0xFFFFD9A0)
    drawArc(rim.copy(alpha = 0.35f), 65f, 135f, false, rimTopLeft, rimSize, style = Stroke(width = 3f * u, cap = StrokeCap.Round))
    drawArc(rim.copy(alpha = 0.85f), 90f, 85f, false, rimTopLeft, rimSize, style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))
    duskRing(c, r, 0f, u)
}

private fun DrawScope.duskPlanetBand(c: Offset, r: Float, at: Float, half: Float, alpha: Float) {
    val y = c.y + at * r
    val t = half * r
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, DuskVoid.copy(alpha = alpha), Color.Transparent), startY = y - t, endY = y + t
        ),
        topLeft = Offset(c.x - r * 1.2f, y - t),
        size = Size(r * 2.4f, 2f * t)
    )
}

/** Geometri lengkung planet latar depan: horizon miring halus, bintang senja duduk tepat di garisnya. */
private class DuskLimb(val center: Offset, val radius: Float, val starX: Float) {
    val star: Offset = run {
        val dx = starX - center.x
        Offset(starX, center.y - sqrt(radius * radius - dx * dx))
    }

    /** Kemiringan garis singgung di posisi bintang (derajat). */
    val tilt: Float = asin((starX - center.x) / radius) / DEG_TO_RAD
}

/** Cahaya atmosfer: kabut lebar di sekitar bintang + halo konsentris yang memudar ke ruang hampa. */
private fun DrawScope.duskAtmosphere(limb: DuskLimb) {
    val w = size.width
    val h = size.height
    duskGlow(limb.star, 0.95f * w, 0.17f * h, DuskNebula.copy(alpha = 0.30f), limb.tilt)
    duskGlow(limb.star, 0.66f * w, 0.078f * h, DuskHorizon.copy(alpha = 0.28f), limb.tilt)
    duskGlow(limb.star, 0.42f * w, 0.042f * h, DuskAmber.copy(alpha = 0.48f), limb.tilt)
    val outer = limb.radius * 1.075f
    val edge = limb.radius / outer
    val halo = Brush.radialGradient(
        0f to Color.Transparent,
        edge - 0.004f to Color.Transparent,
        edge to DuskNebulaGlow.copy(alpha = 0.55f),
        edge + (1f - edge) * 0.30f to DuskNebula.copy(alpha = 0.22f),
        1f to Color.Transparent,
        center = limb.center, radius = outer
    )
    drawCircle(halo, outer, limb.center)
}

/** Badan planet sisi malam: tepi indigo, pantulan senja di dekat bintang, dan alur awan tipis mengikuti lengkung. */
private fun DrawScope.duskWorld(limb: DuskLimb, u: Float) {
    val w = size.width
    val r = limb.radius
    val body = Brush.radialGradient(
        0f to DuskVoid, 0.86f to DuskVoid, 0.95f to Color(0xFF130D2B), 1f to Color(0xFF2C1C58),
        center = limb.center, radius = r
    )
    drawCircle(body, r, limb.center)
    clipPath(Path().apply { addOval(Rect(limb.center, r)) }) {
        duskGlow(limb.star, 0.52f * w, 0.060f * size.height, DuskHorizon.copy(alpha = 0.30f), limb.tilt)
        duskGlow(limb.star, 0.30f * w, 0.026f * size.height, DuskAmber.copy(alpha = 0.55f), limb.tilt)
        val rnd = Random(91)
        repeat(16) {
            val depth = (7f + rnd.nextFloat() * 92f) * u
            val start = 244f + rnd.nextFloat() * 44f
            val sweep = 5f + rnd.nextFloat() * 17f
            val color = if (rnd.nextFloat() < 0.3f) DuskSunRay else DuskNebulaGlow
            val inner = r - depth
            drawArc(
                color.copy(alpha = 0.03f + rnd.nextFloat() * 0.07f), start, sweep, false,
                Offset(limb.center.x - inner, limb.center.y - inner), Size(2f * inner, 2f * inner),
                style = Stroke(width = (0.6f + rnd.nextFloat() * 1.6f) * u, cap = StrokeCap.Round)
            )
        }
    }
}

/** Garis tepi planet: hangat di dekat bintang, ungu menjauh; plus satu lintasan orbit dengan satelit kecil. */
private fun DrawScope.duskRim(limb: DuskLimb, u: Float) {
    val w = size.width
    val at = limb.starX / w
    val light = Brush.horizontalGradient(
        0f to DuskHorizon,
        at to DuskSunCore,
        at + 0.20f to DuskSunRay,
        at + 0.45f to DuskNebulaGlow,
        1f to DuskNebula,
        startX = 0f, endX = w
    )
    drawCircle(light, limb.radius, limb.center, alpha = 0.24f, style = Stroke(width = 7f * u))
    drawCircle(light, limb.radius, limb.center, alpha = 0.90f, style = Stroke(width = 1.5f * u))
    val orbit = limb.radius + 46f * u
    drawCircle(DuskText.copy(alpha = 0.10f), orbit, limb.center, style = Stroke(width = u))
    val a = 279f * DEG_TO_RAD
    val craft = Offset(limb.center.x + orbit * cos(a), limb.center.y + orbit * sin(a))
    duskGlow(craft, 8f * u, 8f * u, DuskNebulaGlow.copy(alpha = 0.60f))
    drawCircle(DuskText, 1.8f * u, craft)
}

/** Bintang senja yang tenggelam di balik lengkung: inti kecil terang + suar lensa sejajar horizon. */
private fun DrawScope.duskSettingStar(limb: DuskLimb, u: Float) {
    val w = size.width
    val c = limb.star
    duskGlow(c, 0.15f * w, 0.15f * w, DuskSunHalo.copy(alpha = 0.55f))
    duskGlow(c, 0.40f * w, 1.8f * u, DuskSunCore.copy(alpha = 0.75f), limb.tilt)
    duskGlow(c, 34f * u, 34f * u, DuskSunHalo.copy(alpha = 0.95f))
    rotate(limb.tilt, pivot = c) {
        drawPath(Path().apply { addStar4(c, 22f * u) }, DuskSunCore, style = Fill)
    }
    drawCircle(Color.White, 4.5f * u, c)
}

private fun DrawScope.duskOrbitalDusk(u: Float) {
    val w = size.width
    val radius = 1.55f * w
    val limb = DuskLimb(Offset(0.70f * w, 0.858f * size.height + radius), radius, 0.24f * w)
    duskAtmosphere(limb)
    duskWorld(limb, u)
    duskRim(limb, u)
    duskSettingStar(limb, u)
}

private fun DrawScope.duskBackdrop() {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    drawRect(Brush.verticalGradient(0f to DuskVoid, 0.45f to Color(0xFF0A0818), 0.8f to Color(0xFF140D2A), 1f to DuskVoid))
    duskGlow(Offset(w * 0.50f, -h * 0.10f), w * 0.56f, h * 0.35f, DuskNebula.copy(alpha = 0.22f))
    duskGlow(Offset(w * 0.85f, h * 0.10f), w * 0.42f, h * 0.28f, DuskAmber.copy(alpha = 0.08f))
    duskGlow(Offset(w * 0.05f, h * 0.24f), w * 0.55f, h * 0.12f, DuskNebula.copy(alpha = 0.10f))
    val rnd = Random(56)
    duskGalaxy(rnd, u)
    duskStars(rnd, u)
    duskConstellation(u)
    duskMoon()
    duskPlanet(u)
    duskOrbitalDusk(u)
}

// Batch 155 — Nocturnal Mangrove: "muara bakau malam". Vektor Canvas statis (tanpa aset/animasi), di-bake sekali.
//  - Latar : gradien laut dalam + pantulan bulan + kanopi kiri-atas + akar bakau dua sudut bawah + riak air + bioluminesensi.
//  - Kartu : garis tepi gradien teal -> kabut -> daun + akar mungil kanan-bawah.
//  - Hero  : cincin bulan, akar tunjang, dan riak bertinta gelap di atas gradien teal.

/** Dua lengkung akar terisi di sudut bawah; [mirror] = sudut kanan. Koordinat relatif terhadap ukuran layar. */
private fun DrawScope.mangroveRoots(mirror: Boolean, rise: Float) {
    val w = size.width
    val h = size.height
    fun x(f: Float) = if (mirror) w * (1f - f) else w * f
    fun y(f: Float) = h * (1f - (1f - f) * rise)
    val roots = Path().apply {
        moveTo(x(0f), y(0.78f))
        cubicTo(x(0.12f), y(0.82f), x(0.18f), y(0.92f), x(0.22f), h)
        lineTo(x(0f), h)
        close()
        moveTo(x(0f), y(0.86f))
        cubicTo(x(0.20f), y(0.88f), x(0.30f), y(0.95f), x(0.36f), h)
        lineTo(x(0f), h)
        close()
    }
    drawPath(roots, MangroveRoot, style = Fill)
}

/** Akar tunjang: beberapa lengkung dari batang di ([x], [y]) turun ke [floor], selebar [spread]. */
private fun Path.addPropRoots(x: Float, y: Float, spread: Float, floor: Float) {
    for (k in -3..3) {
        if (k == 0) continue
        val end = x + spread * k / 3f
        moveTo(x, y + (floor - y) * 0.08f * kotlin.math.abs(k))
        quadraticTo(end, y, end + spread * 0.04f * k, floor)
    }
    moveTo(x, floor)
    lineTo(x, y - (floor - y) * 0.55f)
}

/** Riak air tenang: lengkung dangkal berpusat di ([cx], [y]) selebar [width]. */
private fun Path.addRipple(cx: Float, y: Float, width: Float) {
    moveTo(cx - width / 2f, y)
    quadraticTo(cx, y - width * 0.05f, cx + width / 2f, y)
}

/** Titik bioluminesensi: pendar radial berjari-jari [r] + inti kecil. */
private fun DrawScope.biolume(c: Offset, r: Float, color: Color, glow: Float) {
    orb(c, r, color, glow)
    drawCircle(MangroveFoam.copy(alpha = 0.70f), r * 0.12f, c)
}

private fun DrawScope.mangroveBackdrop() {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(MangroveAbyss, MangroveDeepTide, MangroveAbyss)))
    val moon = Offset(w * 0.85f, h * 0.15f)
    orb(moon, w * 0.70f, MangroveTeal, 0.08f)
    drawCircle(MangroveFoam.copy(alpha = 0.10f), w * 0.09f, moon, style = Stroke(width = u))
    // Kanopi: gugus daun di sudut kiri-atas, sangat redup supaya judul tetap terbaca.
    val leaves = Random(19)
    repeat(34) {
        val c = Offset(leaves.nextFloat() * w * 0.46f, leaves.nextFloat() * h * 0.07f)
        rotate(leaves.nextFloat() * 180f, pivot = c) {
            drawOval(MangroveLeaf.copy(alpha = 0.12f), Offset(c.x - 9f * u, c.y - 3.5f * u), Size(18f * u, 7f * u))
        }
    }
    val far = Path().apply {
        addPropRoots(w * 0.10f, h * 0.84f, w * 0.14f, h)
        addPropRoots(w * 0.93f, h * 0.87f, w * 0.12f, h)
    }
    drawPath(far, MangroveMist.copy(alpha = 0.55f), style = Stroke(width = 3f * u, cap = StrokeCap.Round))
    mangroveRoots(mirror = false, rise = 1f)
    mangroveRoots(mirror = true, rise = 0.55f)
    val ripples = Path().apply {
        addRipple(w * 0.65f, h * 0.92f, w * 0.40f)
        addRipple(w * 0.75f, h * 0.95f, w * 0.40f)
        addRipple(w * 0.52f, h * 0.975f, w * 0.26f)
    }
    drawPath(ripples, MangroveMist.copy(alpha = 0.60f), style = Stroke(width = 1.5f * u, cap = StrokeCap.Round))
    val glow = Random(68)
    repeat(12) {
        val c = Offset(glow.nextFloat() * w, h * (0.55f + glow.nextFloat() * 0.42f))
        biolume(c, (6f + glow.nextFloat() * 6f) * u, if (it % 3 == 0) MangroveTeal else MangroveMoss, 0.32f)
    }
}

/**
 * Motif kecil di permukaan kartu timbul (dipotong ke bentuk kartu): kilau kaca / cakram terbelah / jahitan kertas /
 * titik bintang / cincin pastel.
 */
internal fun DrawScope.drawCardOrnament(style: AppThemeStyle, accent: Color, r: Float, clip: Path) {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    clipPath(clip) {
        when (style) {
            AppThemeStyle.MIDNIGHT_BLUE_GLASS -> {
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), startY = 0f, endY = h * 0.5f),
                    size = Size(w, h * 0.5f)
                )
                drawCircle(Color.White.copy(alpha = 0.22f), 14f * u, Offset(w - 26f * u, 24f * u), style = Stroke(width = u))
                drawCircle(Color.White.copy(alpha = 0.18f), 7f * u, Offset(w - 52f * u, 40f * u), style = Stroke(width = u))
                drawCircle(Color.White.copy(alpha = 0.20f), 3.5f * u, Offset(w - 40f * u, 12f * u))
            }
            AppThemeStyle.MIDNIGHT_NEON -> {
                // Penanda tipis di tepi atas saja: sudut kanan-atas dan bawah milik isi kartu.
                drawLine(SynthwaveAccent, Offset(16f * u, 1.5f * u), Offset(minOf(w * 0.40f, 64f * u), 1.5f * u), 3f * u)
            }
            AppThemeStyle.WARM_PAPER -> {
                drawRoundRect(
                    color = Color(0xFF8A7860).copy(alpha = 0.32f),
                    topLeft = Offset(6f * u, 6f * u),
                    size = Size(w - 12f * u, h - 12f * u),
                    cornerRadius = CornerRadius((r - 6f * u).coerceAtLeast(2f * u)),
                    style = Stroke(width = 1.2f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * u, 4f * u)))
                )
            }
            AppThemeStyle.DARK -> {
                val dots = ArrayList<Offset>()
                for (i in 0..2) for (j in 0..2) dots.add(Offset(w - 14f * u - i * 8f * u, 14f * u + j * 8f * u))
                roundDots(dots, Color.White.copy(alpha = 0.22f), 2f * u)
                drawLine(Color.White.copy(alpha = 0.07f), Offset(r, 1f * u), Offset(w - r, 1f * u), u)
            }
            AppThemeStyle.LIGHT -> {
                drawCircle(accent.copy(alpha = 0.12f), 34f * u, Offset(w, 0f), style = Stroke(width = 1.5f * u))
                drawCircle(accent.copy(alpha = 0.10f), 54f * u, Offset(w, 0f), style = Stroke(width = 1.5f * u))
                drawCircle(accent.copy(alpha = 0.14f), 2.5f * u, Offset(w - 22f * u, h - 16f * u))
                drawCircle(accent.copy(alpha = 0.10f), 2.5f * u, Offset(w - 34f * u, h - 16f * u))
            }
            AppThemeStyle.BURGUNDY_OLD_MONEY -> {
                // Bingkai emas ganda + permata di tengah busur tiap sudut + fleur-de-lis mini kanan-atas.
                val gold = if (accent == Color.Unspecified) BurgundyGold else accent
                val i1 = 5.5f * u
                drawRoundRect(
                    gold.copy(alpha = 0.50f), Offset(i1, i1), Size(w - 2f * i1, h - 2f * i1),
                    CornerRadius((r - i1).coerceAtLeast(2f * u)), style = Stroke(width = 0.9f * u)
                )
                val i2 = 8.5f * u
                drawRoundRect(
                    gold.copy(alpha = 0.22f), Offset(i2, i2), Size(w - 2f * i2, h - 2f * i2),
                    CornerRadius((r - i2).coerceAtLeast(2f * u)), style = Stroke(width = 0.6f * u)
                )
                val k = (r - i1).coerceAtLeast(0f) * 0.7071f
                val gems = Path()
                gems.addDiamond(Offset(r - k, r - k), 2.8f * u, 2.8f * u)
                gems.addDiamond(Offset(w - r + k, r - k), 2.8f * u, 2.8f * u)
                gems.addDiamond(Offset(r - k, h - r + k), 2.8f * u, 2.8f * u)
                gems.addDiamond(Offset(w - r + k, h - r + k), 2.8f * u, 2.8f * u)
                drawPath(gems, gold.copy(alpha = 0.80f), style = Fill)
                fleurDeLis(Offset(w - 26f * u, 28f * u), 8f * u, gold.copy(alpha = 0.40f))
            }
            AppThemeStyle.COSMIC_ORANGE -> {
                val violet = if (accent == Color.Unspecified) DuskNebulaGlow else accent
                drawRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.04f), Color.Transparent), startY = 0f, endY = h),
                    size = size
                )
                val edge = Brush.linearGradient(
                    0f to violet.copy(alpha = 0.40f), 0.5f to DuskAmber.copy(alpha = 0.15f), 1f to Color.White.copy(alpha = 0.04f),
                    start = Offset.Zero, end = Offset(w, h)
                )
                drawRoundRect(edge, Offset(0.5f * u, 0.5f * u), Size(w - u, h - u), CornerRadius(r), style = Stroke(width = u))
                drawLine(Color.White.copy(alpha = 0.14f), Offset(r, 1.5f * u), Offset(w - r, 1.5f * u), u)
                val glints = Path()
                glints.addStar4(Offset(w - 20f * u, 20f * u), 4.5f * u)
                glints.addStar4(Offset(w - 34f * u, 31f * u), 2.4f * u)
                drawPath(glints, violet.copy(alpha = 0.45f), style = Fill)
            }
            AppThemeStyle.MIDNIGHT_FOREST -> {
                val teal = if (accent == Color.Unspecified) MangroveTeal else accent
                val edge = Brush.linearGradient(
                    listOf(teal.copy(alpha = 0.25f), MangroveMist.copy(alpha = 0.40f), MangroveLeaf.copy(alpha = 0.20f))
                )
                drawRoundRect(
                    edge, Offset(0.5f * u, 0.5f * u), Size(w - u, h - u), CornerRadius(r), style = Stroke(width = u)
                )
                val th = minOf(h * 0.42f, 34f * u)
                val roots = Path().apply { addPropRoots(w - 26f * u, h - th * 0.62f, 18f * u, h) }
                drawPath(roots, teal.copy(alpha = 0.14f), style = Stroke(width = 1.4f * u, cap = StrokeCap.Round))
            }
        }
    }
}

/** Seni dekoratif besar untuk kartu hero (digambar di atas gradien aksen dengan putih/alfa rendah). */
fun DrawScope.drawHeroArt(style: AppThemeStyle) {
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    val c = Color.White
    when (style) {
        AppThemeStyle.MIDNIGHT_BLUE_GLASS -> {
            drawCircle(c.copy(alpha = 0.10f), 62f * u, Offset(w * 0.84f, h * 0.30f))
            drawCircle(c.copy(alpha = 0.28f), 62f * u, Offset(w * 0.84f, h * 0.30f), style = Stroke(width = u))
            drawCircle(c.copy(alpha = 0.10f), 40f * u, Offset(w * 0.97f, h * 0.78f))
            drawCircle(c.copy(alpha = 0.24f), 24f * u, Offset(w * 0.66f, h * 0.90f), style = Stroke(width = u))
            sparkle(Offset(w * 0.62f, h * 0.16f), 9f * u, c.copy(alpha = 0.55f))
            sparkle(Offset(w * 0.92f, h * 0.60f), 6f * u, c.copy(alpha = 0.45f))
        }
        AppThemeStyle.MIDNIGHT_NEON -> {
            // Hero = blok aksen: satu cakram terbelah di kanan-atas + garis kunci orkid. Tanpa kisi (dulu menabrak baris aksi).
            slicedDisc(Offset(w - 56f * u, 62f * u), 36f * u, SynthwaveAccentLo)
            drawRoundRect(
                SynthwaveAccentHi, Offset(u, u), Size(w - 2f * u, h - 2f * u),
                CornerRadius(2f * u), style = Stroke(width = u)
            )
        }
        AppThemeStyle.WARM_PAPER -> {
            drawCircle(c.copy(alpha = 0.34f), 46f * u, Offset(w * 0.86f, h * 0.42f), style = Stroke(width = 2f * u))
            drawCircle(
                c.copy(alpha = 0.30f), 37f * u, Offset(w * 0.86f, h * 0.42f),
                style = Stroke(width = 1.2f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * u, 3f * u)))
            )
            sparkle(Offset(w * 0.86f, h * 0.42f), 16f * u, c.copy(alpha = 0.40f))
            for (k in 0..5) drawLine(c.copy(alpha = 0.14f), Offset(w * 0.60f + k * 12f * u, h), Offset(w * 0.60f + k * 12f * u + 24f * u, h - 24f * u), 1.5f * u)
        }
        AppThemeStyle.DARK -> {
            val pts = listOf(
                Offset(w * 0.58f, h * 0.22f), Offset(w * 0.70f, h * 0.55f), Offset(w * 0.82f, h * 0.28f),
                Offset(w * 0.92f, h * 0.62f), Offset(w * 0.76f, h * 0.86f)
            )
            for (i in 0 until pts.size - 1) drawLine(c.copy(alpha = 0.28f), pts[i], pts[i + 1], u)
            pts.forEach {
                drawCircle(c.copy(alpha = 0.60f), 2.5f * u, it)
                drawCircle(c.copy(alpha = 0.14f), 8f * u, it)
            }
        }
        AppThemeStyle.LIGHT -> {
            for (k in 1..4) drawCircle(c.copy(alpha = 0.22f), (24f + k * 20f) * u, Offset(w * 0.92f, h * 0.18f), style = Stroke(width = 1.5f * u))
            val dots = ArrayList<Offset>()
            for (i in 0..4) for (j in 0..3) dots.add(Offset(w * 0.60f + i * 14f * u, h * 0.62f + j * 14f * u))
            roundDots(dots, c.copy(alpha = 0.35f), 2.4f * u)
        }
        AppThemeStyle.BURGUNDY_OLD_MONEY -> {
            // Hero = emas (gradien aksen) -> seni digambar dgn TINTA burgundy (bukan putih): bingkai ganda, permata sudut, medali heraldik.
            val ink = BurgundyInk
            drawRoundRect(
                ink.copy(alpha = 0.34f), Offset(8f * u, 8f * u), Size(w - 16f * u, h - 16f * u),
                CornerRadius(18f * u), style = Stroke(width = 1.2f * u)
            )
            drawRoundRect(
                ink.copy(alpha = 0.18f), Offset(12f * u, 12f * u), Size(w - 24f * u, h - 24f * u),
                CornerRadius(14f * u), style = Stroke(width = 0.7f * u)
            )
            val k = 18f * u * 0.7071f
            val gems = Path()
            gems.addDiamond(Offset(26f * u - k, 26f * u - k), 3f * u, 3f * u)
            gems.addDiamond(Offset(w - 26f * u + k, 26f * u - k), 3f * u, 3f * u)
            gems.addDiamond(Offset(26f * u - k, h - 26f * u + k), 3f * u, 3f * u)
            gems.addDiamond(Offset(w - 26f * u + k, h - 26f * u + k), 3f * u, 3f * u)
            drawPath(gems, ink.copy(alpha = 0.45f), style = Fill)
            heraldicMedallion(Offset(w - 66f * u, 66f * u), 50f * u, ink, 0.80f)
            val glints = Path()
            glints.addStar4(Offset(w - 24f * u, h - 40f * u), 7f * u)
            glints.addStar4(Offset(w * 0.60f, 26f * u), 5f * u)
            drawPath(glints, ink.copy(alpha = 0.40f), style = Fill)
        }
        AppThemeStyle.COSMIC_ORANGE -> {
            val sun = Offset(w - 58f * u, 52f * u)
            duskGlow(sun, 40f * u, 40f * u, DuskAmber.copy(alpha = 0.60f))
            drawCircle(DuskAmber.copy(alpha = 0.90f), 13f * u, sun)
            rotate(-18f, pivot = sun) {
                drawOval(c.copy(alpha = 0.30f), Offset(sun.x - 44f * u, sun.y - 14f * u), Size(88f * u, 28f * u), style = Stroke(width = u))
                drawCircle(c.copy(alpha = 0.85f), 2.6f * u, Offset(sun.x - 44f * u, sun.y))
            }
            val planet = Offset(w * 0.86f, h + w * 0.34f - 30f * u)
            drawCircle(DuskInk.copy(alpha = 0.34f), w * 0.34f, planet)
            drawCircle(c.copy(alpha = 0.34f), w * 0.34f, planet, style = Stroke(width = 1.4f * u))
            drawCircle(c.copy(alpha = 0.14f), w * 0.34f + 9f * u, planet, style = Stroke(width = u))
            val glints = Path()
            glints.addStar4(Offset(w * 0.58f, 26f * u), 5f * u)
            glints.addStar4(Offset(w * 0.50f, h - 30f * u), 3.5f * u)
            drawPath(glints, c.copy(alpha = 0.55f), style = Fill)
            roundDots(listOf(Offset(w * 0.66f, h * 0.42f), Offset(w * 0.73f, 18f * u)), c.copy(alpha = 0.45f), 2f * u)
        }
        AppThemeStyle.MIDNIGHT_FOREST -> {
            val ink = MangroveInk
            val mc = Offset(w - 52f * u, 44f * u)
            drawCircle(ink.copy(alpha = 0.30f), 20f * u, mc, style = Stroke(width = 1.4f * u))
            drawCircle(ink.copy(alpha = 0.14f), 29f * u, mc, style = Stroke(width = u))
            val back = Path().apply { addPropRoots(w * 0.70f, h * 0.68f, w * 0.10f, h) }
            drawPath(back, ink.copy(alpha = 0.22f), style = Stroke(width = 2f * u, cap = StrokeCap.Round))
            val front = Path().apply { addPropRoots(w * 0.86f, h * 0.58f, w * 0.13f, h) }
            drawPath(front, ink.copy(alpha = 0.45f), style = Stroke(width = 3f * u, cap = StrokeCap.Round))
            val ripples = Path().apply {
                addRipple(w * 0.70f, h - 10f * u, w * 0.34f)
                addRipple(w * 0.82f, h - 18f * u, w * 0.20f)
            }
            drawPath(ripples, ink.copy(alpha = 0.35f), style = Stroke(width = 1.2f * u, cap = StrokeCap.Round))
            roundDots(
                listOf(Offset(w * 0.60f, 30f * u), Offset(w * 0.68f, h * 0.34f), Offset(w - 22f * u, h * 0.48f)),
                ink.copy(alpha = 0.40f), 2.4f * u
            )
        }
    }
}
