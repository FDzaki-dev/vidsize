package com.example.videoresizer

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 115 — tes PERILAKU bagian murni mesin decode sekuensial (JVM murni, tanpa Android/MediaCodec): pemilihan frame per target
 * waktu ([FrameTargetCursor]), konversi YUV -> ARGB + stretch + rotasi ([YuvFrameMath]) dan gerbang keamanan ([FrameCompare]).
 * Jalur MediaCodec sendiri TIDAK bisa diuji di JVM (NOT VERIFIED di perangkat).
 */
class VideoFrameDecoderTest {

    /** Oracle: frame terakhir ber-pts <= target + toleransi (frame pertama bila tak ada). */
    private fun oracle(pts: LongArray, targets: LongArray, tolerance: Long): IntArray = IntArray(targets.size) { k ->
        var chosen = 0
        for (i in pts.indices) if (pts[i] <= targets[k] + tolerance) chosen = i
        chosen
    }

    @Test
    fun pemilihanFrame_targetMilidetikTerbulatkan_tidakJatuhSatuFrameTerlaluAwal() {
        val pts = LongArray(5) { it * 33_333L }
        val targets = longArrayOf(0L, 33_000L, 66_000L, 99_000L) // 30 fps dibulatkan ke milidetik
        assertEquals(listOf(0, 1, 2, 3), FrameTargetCursor.simulate(pts, targets, 4_000L).toList())
        // Tanpa toleransi, target 33_000 < pts 33_333 salah memilih frame sebelumnya: itulah alasan toleransi ada.
        assertEquals(0, FrameTargetCursor.simulate(pts, targets, 0L)[1])
    }

    @Test
    fun pemilihanFrame_fpsKeluaranLebihRendahDariSumber_melompatiFrame() {
        val pts = LongArray(40) { it * 33_333L }
        val targets = LongArray(12) { it * 100_000L }
        val chosen = FrameTargetCursor.simulate(pts, targets, 4_000L)
        assertEquals(listOf(0, 3, 6, 9, 12, 15, 18, 21, 24, 27, 30, 33), chosen.toList())
    }

    @Test
    fun pemilihanFrame_fpsKeluaranLebihTinggiDariSumber_mengulangFrameSama() {
        val pts = LongArray(4) { it * 100_000L }
        val targets = LongArray(10) { it * 33_333L }
        val chosen = FrameTargetCursor.simulate(pts, targets, 4_000L)
        assertEquals(oracle(pts, targets, 4_000L).toList(), chosen.toList())
        assertEquals(0, chosen[0])
        assertEquals(0, chosen[2]) // 66_666 masih frame 0
        assertEquals(1, chosen[3]) // 99_999 + toleransi mencapai pts 100_000
        assertEquals(3, chosen[9]) // melewati frame terakhir = tetap frame terakhir
    }

    @Test
    fun pemilihanFrame_samaDenganOracle_untukDataAcak_dan_kasusTepi() {
        val rnd = Random(42)
        for (round in 0 until 200) {
            val frameCount = 1 + rnd.nextInt(60)
            val pts = LongArray(frameCount)
            var t = rnd.nextInt(20_000).toLong()
            for (i in 0 until frameCount) {
                pts[i] = t
                t += 1L + rnd.nextInt(80_000)
            }
            val targetCount = rnd.nextInt(40)
            val targets = LongArray(targetCount)
            var tt = rnd.nextInt(10_000).toLong()
            for (k in 0 until targetCount) {
                targets[k] = tt
                tt += rnd.nextInt(120_000).toLong()
            }
            val tolerance = rnd.nextInt(6_000).toLong()
            val chosen = FrameTargetCursor.simulate(pts, targets, tolerance)
            assertEquals("round $round", oracle(pts, targets, tolerance).toList(), chosen.toList())
            for (k in 1 until chosen.size) assertTrue("menaik round $round", chosen[k] >= chosen[k - 1])
        }
        assertEquals(0, FrameTargetCursor.simulate(longArrayOf(0L), LongArray(0), 4_000L).size)
        assertEquals(listOf(0, 0, 0), FrameTargetCursor.simulate(longArrayOf(500L), longArrayOf(0L, 10_000L, 900_000L), 4_000L).toList())
    }

    @Test
    fun penunjukTarget_dueBefore_dan_advance_konsisten() {
        val cursor = FrameTargetCursor(longArrayOf(0L, 50_000L, 100_000L), 4_000L)
        assertEquals(3, cursor.remaining)
        assertEquals(0, cursor.dueBefore(4_000L))
        assertEquals(1, cursor.dueBefore(4_001L))
        assertEquals(2, cursor.dueBefore(60_000L))
        cursor.advance()
        assertEquals(1, cursor.next)
        assertEquals(2, cursor.remaining)
        cursor.advance()
        cursor.advance()
        assertTrue(cursor.done)
        assertEquals(0, cursor.dueBefore(Long.MAX_VALUE))
    }

    // ---- YuvFrameMath ----

    @Test
    fun standarWarna_dikenalDipertahankan_takDikenalMengikutiAturanAndroid() {
        for (s in intArrayOf(1, 2, 4, 6)) assertEquals(s, YuvFrameMath.resolveStandard(s, 100, 100))
        assertEquals(YuvFrameMath.MEDIA_STANDARD_BT709, YuvFrameMath.resolveStandard(0, 1280, 720))
        assertEquals(YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, YuvFrameMath.resolveStandard(0, 640, 480))
        assertEquals(YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, YuvFrameMath.resolveStandard(0, 720, 576))
        assertEquals(YuvFrameMath.MEDIA_STANDARD_BT709, YuvFrameMath.resolveStandard(0, 721, 480))
        assertEquals(YuvFrameMath.MEDIA_STANDARD_BT709, YuvFrameMath.resolveStandard(0, 640, 577))
    }

    /** Plane datar tanpa padding: Y bernilai [luma] (x,y), kroma netral (128) -> RGB abu-abu = luma pada rentang penuh. */
    private fun grayPlanes(width: Int, height: Int, luma: (Int, Int) -> Int): YuvPlanes {
        val p = YuvPlanes()
        p.y = ByteArray(width * height) { luma(it % width, it / width).toByte() }
        val cw = (width + 1) / 2
        val ch = (height + 1) / 2
        p.u = ByteArray(cw * ch) { 128.toByte() }
        p.v = ByteArray(cw * ch) { 128.toByte() }
        p.yRowStride = width
        p.uRowStride = cw
        p.vRowStride = cw
        p.cropWidth = width
        p.cropHeight = height
        return p
    }

    private fun gray(v: Int): Int = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun konversi_abuAbuRentangPenuh_dan_rentangTerbatas() {
        val full = grayPlanes(4, 4) { x, y -> 10 + x * 20 + y * 50 }
        val out = IntArray(16)
        YuvFrameMath.convert(full, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, out, 4, 4)
        for (i in 0 until 16) assertEquals("penuh piksel $i", gray(10 + (i % 4) * 20 + (i / 4) * 50), out[i])

        val limited = grayPlanes(2, 2) { x, y -> if (x == 0 && y == 0) 16 else if (x == 1 && y == 0) 235 else 126 }
        val lo = IntArray(4)
        YuvFrameMath.convert(limited, 0, YuvFrameMath.MEDIA_STANDARD_BT709, false, lo, 2, 2)
        assertEquals(gray(0), lo[0])
        assertEquals(gray(255), lo[1])
        val mid = lo[2] and 0xFF
        assertTrue("tengah terbatas ~128 (was $mid)", Math.abs(mid - 128) <= 1)
    }

    /** Maju: RGB -> YCbCr rentang penuh dgn koefisien (kr, kb); dipakai tes untuk memeriksa konversi balik. */
    private fun forward(r: Int, g: Int, b: Int, kr: Double, kb: Double): IntArray {
        val kg = 1.0 - kr - kb
        val y = kr * r + kg * g + kb * b
        val cb = (b - y) / (2.0 * (1.0 - kb)) + 128.0
        val cr = (r - y) / (2.0 * (1.0 - kr)) + 128.0
        return intArrayOf(Math.round(y).toInt().coerceIn(0, 255), Math.round(cb).toInt().coerceIn(0, 255), Math.round(cr).toInt().coerceIn(0, 255))
    }

    @Test
    fun konversi_warnaMurni_standar601_709_2020_kembaliKeRgbAsli() {
        val colors = arrayOf(intArrayOf(255, 0, 0), intArrayOf(0, 255, 0), intArrayOf(0, 0, 255), intArrayOf(200, 120, 40), intArrayOf(10, 200, 230))
        val standards = arrayOf(
            Triple(YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, 0.299, 0.114),
            Triple(YuvFrameMath.MEDIA_STANDARD_BT709, 0.2126, 0.0722),
            Triple(YuvFrameMath.MEDIA_STANDARD_BT2020, 0.2627, 0.0593)
        )
        for ((standard, kr, kb) in standards) for (c in colors) {
            val yuv = forward(c[0], c[1], c[2], kr, kb)
            val p = YuvPlanes()
            p.y = ByteArray(4) { yuv[0].toByte() }
            p.u = byteArrayOf(yuv[1].toByte())
            p.v = byteArrayOf(yuv[2].toByte())
            p.yRowStride = 2
            p.uRowStride = 1
            p.vRowStride = 1
            p.cropWidth = 2
            p.cropHeight = 2
            val out = IntArray(4)
            YuvFrameMath.convert(p, 0, standard, true, out, 2, 2)
            val r = (out[0] shr 16) and 0xFF
            val g = (out[0] shr 8) and 0xFF
            val b = out[0] and 0xFF
            assertTrue("std $standard warna ${c.toList()} -> $r,$g,$b", Math.abs(r - c[0]) <= 3 && Math.abs(g - c[1]) <= 3 && Math.abs(b - c[2]) <= 3)
            assertEquals(0xFF, (out[0] shr 24) and 0xFF)
        }
    }

    @Test
    fun konversi_strideBesar_cropDanPixelStrideKroma_dibacaBenar() {
        // Gambar 8x8 berstride 16 (padding berisi sampah), crop 4x4 mulai (2,2); kroma berpixel-stride 2 (separuh isi = sampah).
        val rowStride = 16
        val p = YuvPlanes()
        p.y = ByteArray(rowStride * 8) { 77 }
        for (y in 0 until 8) for (x in 0 until 8) p.y[y * rowStride + x] = (20 + x * 10 + y * 25).toByte()
        val chromaRowStride = 16
        p.u = ByteArray(chromaRowStride * 4) { 3 }
        p.v = ByteArray(chromaRowStride * 4) { 250.toByte() }
        for (cy in 0 until 4) for (cx in 0 until 4) {
            p.u[cy * chromaRowStride + cx * 2] = 128.toByte()
            p.v[cy * chromaRowStride + cx * 2] = 128.toByte()
        }
        p.yRowStride = rowStride
        p.yPixelStride = 1
        p.uRowStride = chromaRowStride
        p.uPixelStride = 2
        p.vRowStride = chromaRowStride
        p.vPixelStride = 2
        p.cropLeft = 2
        p.cropTop = 2
        p.cropWidth = 4
        p.cropHeight = 4
        val out = IntArray(16)
        YuvFrameMath.convert(p, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, out, 4, 4)
        for (oy in 0 until 4) for (ox in 0 until 4) {
            val expected = 20 + (2 + ox) * 10 + (2 + oy) * 25
            assertEquals("($ox,$oy)", gray(expected), out[oy * 4 + ox])
        }
    }

    @Test
    fun konversi_rotasi_0_90_180_270_memetakanPikselSesuaiRotasiTampil() {
        val w = 4
        val h = 2
        fun src(x: Int, y: Int): Int = 20 + x * 20 + y * 100
        val planes = grayPlanes(w, h) { x, y -> src(x, y) }
        val std = YuvFrameMath.MEDIA_STANDARD_BT601_NTSC

        val r0 = IntArray(w * h)
        YuvFrameMath.convert(planes, 0, std, true, r0, w, h)
        for (oy in 0 until h) for (ox in 0 until w) assertEquals("0: ($ox,$oy)", gray(src(ox, oy)), r0[oy * w + ox])

        val r90 = IntArray(w * h) // keluaran 2 x 4
        YuvFrameMath.convert(planes, 90, std, true, r90, h, w)
        for (oy in 0 until w) for (ox in 0 until h) assertEquals("90: ($ox,$oy)", gray(src(oy, h - 1 - ox)), r90[oy * h + ox])

        val r180 = IntArray(w * h)
        YuvFrameMath.convert(planes, 180, std, true, r180, w, h)
        for (oy in 0 until h) for (ox in 0 until w) assertEquals("180: ($ox,$oy)", gray(src(w - 1 - ox, h - 1 - oy)), r180[oy * w + ox])

        val r270 = IntArray(w * h)
        YuvFrameMath.convert(planes, 270, std, true, r270, h, w)
        for (oy in 0 until w) for (ox in 0 until h) assertEquals("270: ($ox,$oy)", gray(src(w - 1 - oy, ox)), r270[oy * h + ox])

        val rNeg = IntArray(w * h)
        YuvFrameMath.convert(planes, -90, std, true, rNeg, h, w)
        assertTrue("-90 == 270", rNeg.contentEquals(r270))
        val r450 = IntArray(w * h)
        YuvFrameMath.convert(planes, 450, std, true, r450, h, w)
        assertTrue("450 == 90", r450.contentEquals(r90))
    }

    @Test
    fun konversi_stretch_seluruhFrameDiregangkanTepatKeUkuranKeluaran_tanpaCropAtauPita() {
        // Pengecilan 2x: tiap piksel keluaran = rata-rata blok 2x2 sumber (pembulatan (jumlah+2)>>2).
        val rnd = Random(7)
        val sw = 8
        val sh = 8
        val values = IntArray(sw * sh) { 30 + rnd.nextInt(180) }
        val planes = grayPlanes(sw, sh) { x, y -> values[y * sw + x] }
        val out = IntArray(16)
        YuvFrameMath.convert(planes, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, out, 4, 4)
        for (oy in 0 until 4) for (ox in 0 until 4) {
            val sum = values[(2 * oy) * sw + 2 * ox] + values[(2 * oy) * sw + 2 * ox + 1] +
                values[(2 * oy + 1) * sw + 2 * ox] + values[(2 * oy + 1) * sw + 2 * ox + 1]
            assertEquals("blok ($ox,$oy)", gray((sum + 2) shr 2), out[oy * 4 + ox])
        }
        // Rasio tak sama (16:9 -> 1:1): sudut kiri-atas dan kanan-bawah tetap sudut sumber; tak ada piksel hitam (pita) di tepi.
        val wide = grayPlanes(16, 9) { _, _ -> 200 }
        wide.y[0] = 40
        wide.y[16 * 9 - 1] = 90
        val square = IntArray(36)
        YuvFrameMath.convert(wide, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, square, 6, 6)
        for (i in square.indices) assertTrue("tak ada piksel hitam/transparan @$i", (square[i] and 0xFF) > 30 && (square[i] ushr 24) == 0xFF)
        // Keluaran lebih BESAR dari sumber (pembesaran) tetap menutup seluruh bingkai tanpa keluar batas indeks.
        val up = IntArray(30 * 20)
        YuvFrameMath.convert(wide, 90, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, up, 9, 16)
        assertEquals(0xFF, (up[0] ushr 24) and 0xFF)
    }

    @Test
    fun konversi_persegiDariPotret_seluruhFrameDiregangkan_bukanDicropAtauDipita() {
        // Sumber potret 4x8: separuh kiri gelap (50), separuh kanan terang (200), baris atas/bawah beda (10/240 di kolom 0 & 3).
        val planes = grayPlanes(4, 8) { x, y -> if (x < 2) 50 else 200 }
        val out = IntArray(36)
        YuvFrameMath.convert(planes, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, out, 6, 6) // 1:1 stretch ke persegi 6x6
        for (oy in 0 until 6) {
            for (ox in 0 until 3) assertEquals("kiri ($ox,$oy)", gray(50), out[oy * 6 + ox])
            for (ox in 3 until 6) assertEquals("kanan ($ox,$oy)", gray(200), out[oy * 6 + ox])
        }
        // Sumber lanskap 8x4 dgn atas gelap/bawah terang -> persegi 6x6: 3 baris gelap lalu 3 baris terang, tanpa pita.
        val wide = grayPlanes(8, 4) { _, y -> if (y < 2) 40 else 220 }
        val sq = IntArray(36)
        YuvFrameMath.convert(wide, 0, YuvFrameMath.MEDIA_STANDARD_BT601_NTSC, true, sq, 6, 6)
        for (oy in 0 until 6) for (ox in 0 until 6) assertEquals("lanskap ($ox,$oy)", gray(if (oy < 3) 40 else 220), sq[oy * 6 + ox])
    }

    @Test
    fun konversi_menolakMasukanTakValid() {
        val planes = grayPlanes(2, 2) { _, _ -> 100 }
        var failures = 0
        try {
            YuvFrameMath.convert(planes, 0, 4, true, IntArray(3), 2, 2)
        } catch (expected: IllegalArgumentException) {
            failures++
        }
        try {
            YuvFrameMath.convert(planes, 0, 4, true, IntArray(4), 0, 2)
        } catch (expected: IllegalArgumentException) {
            failures++
        }
        planes.cropWidth = 0
        try {
            YuvFrameMath.convert(planes, 0, 4, true, IntArray(4), 2, 2)
        } catch (expected: IllegalArgumentException) {
            failures++
        }
        assertEquals(3, failures)
    }

    // ---- FrameCompare (gerbang keamanan) ----

    private fun checker(width: Int, height: Int, a: Int, b: Int): IntArray =
        IntArray(width * height) { if (((it % width) / 16 + (it / width) / 16) % 2 == 0) a else b }

    @Test
    fun pembandingFrame_identikNol_noiseKecilDiBawahGerbang_kesalahanBesarDiAtasGerbang() {
        val width = 64
        val height = 48
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val img = IntArray(width * height) { if (it % width < width / 2) red else blue }
        assertEquals(0.0, FrameCompare.meanBlockDifference(img, img.copyOf(), width, height), 0.0)

        val rnd = Random(3)
        val noisy = IntArray(img.size) {
            val n = rnd.nextInt(5) - 2
            val p = img[it]
            (0xFF shl 24) or (((p shr 16 and 0xFF) + n).coerceIn(0, 255) shl 16) or (((p shr 8 and 0xFF) + n).coerceIn(0, 255) shl 8) or ((p and 0xFF) + n).coerceIn(0, 255)
        }
        assertTrue("derau kecil < gerbang", FrameCompare.meanBlockDifference(img, noisy, width, height) < 14.0)

        // R/B tertukar (kesalahan urutan kanal) harus jelas di atas gerbang.
        val swapped = IntArray(img.size) { val p = img[it]; (0xFF shl 24) or ((p and 0xFF) shl 16) or (p and 0xFF00) or ((p shr 16) and 0xFF) }
        assertTrue("R/B tertukar > gerbang", FrameCompare.meanBlockDifference(img, swapped, width, height) > 14.0)

        // Flip vertikal pada gradien vertikal (kesalahan rotasi/flip) harus terdeteksi.
        val gradient = IntArray(width * height) { val v = (it / width) * 255 / (height - 1); gray(v) }
        val flipped = IntArray(width * height) { val y = it / width; gradient[(height - 1 - y) * width + it % width] }
        assertTrue("flip vertikal > gerbang", FrameCompare.meanBlockDifference(gradient, flipped, width, height) > 14.0)

        // Pergeseran satu piksel pada papan catur berpetak 16 px tidak boleh dianggap salah (selisih satu frame/waktu diabaikan).
        val board = checker(width, height, gray(30), gray(220))
        val shifted = IntArray(board.size) { board[(it / width) * width + minOf((it % width) + 1, width - 1)] }
        assertTrue("geser 1 px < gerbang", FrameCompare.meanBlockDifference(board, shifted, width, height) < 14.0)
    }

    @Test
    fun pembandingFrame_ukuranKecil_takCrash_dan_masukanTakValidDitolak() {
        val tiny = IntArray(15) { gray(it * 10) }
        assertEquals(0.0, FrameCompare.meanBlockDifference(tiny, tiny.copyOf(), 5, 3), 0.0)
        var rejected = false
        try {
            FrameCompare.meanBlockDifference(IntArray(4), IntArray(4), 4, 4)
        } catch (expected: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }
}
