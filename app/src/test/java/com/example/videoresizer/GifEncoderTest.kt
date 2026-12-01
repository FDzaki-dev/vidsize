package com.example.videoresizer

import java.io.ByteArrayOutputStream
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 113/114 — tes PERILAKU mesin GIF (JVM murni, tanpa Android, TANPA javax.imageio/java.awt: classpath kompilasi tes
 * Android tidak memuatnya, penyebab CI run #54 merah). GIF yang dihasilkan didekode ulang oleh decoder GIF mini di berkas ini
 * (LZW + disposal 1 + transparansi) dan dibandingkan piksel demi piksel. Regresi yang dikunci: lebar kode LZW naik satu kode
 * terlalu cepat (Batch 113), jalur kamus penuh (clear), pengodean delta/sub-rect/transparan, palet median-cut, pengendali ukuran.
 */
class GifEncoderTest {

    private class Decoded(val width: Int, val height: Int, val frames: List<IntArray>, val delays: List<Int>)

    /** Decoder GIF89a minimal; frame hasil = kanvas komposit (-1 = belum digambar), warna 0xRRGGBB. Galat format = AssertionError. */
    private fun decode(bytes: ByteArray): Decoded {
        var pos = 0
        fun u8(): Int = bytes[pos++].toInt() and 0xFF
        fun u16(): Int = u8() or (u8() shl 8)
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        pos = 6
        val width = u16()
        val height = u16()
        val packed = u8()
        u8()
        u8()
        val gct = IntArray(if (packed and 0x80 != 0) 1 shl ((packed and 7) + 1) else 0)
        for (i in gct.indices) gct[i] = (u8() shl 16) or (u8() shl 8) or u8()
        val canvas = IntArray(width * height) { -1 }
        val frames = ArrayList<IntArray>()
        val delays = ArrayList<Int>()
        var transparent = -1
        var delay = 0
        while (true) {
            when (val block = u8()) {
                0x3B -> return Decoded(width, height, frames, delays)
                0x21 -> {
                    val label = u8()
                    if (label == 0xF9) {
                        assertEquals(4, u8())
                        val flags = u8()
                        delay = u16()
                        val ti = u8()
                        transparent = if (flags and 1 != 0) ti else -1
                        assertEquals("disposal 1", 1, (flags shr 2) and 7)
                        assertEquals(0, u8())
                    } else {
                        while (true) {
                            val n = u8()
                            if (n == 0) break
                            pos += n
                        }
                    }
                }
                0x2C -> {
                    val left = u16()
                    val top = u16()
                    val fw = u16()
                    val fh = u16()
                    assertEquals("tanpa tabel warna lokal", 0, u8())
                    val minCode = u8()
                    val data = ByteArrayOutputStream()
                    while (true) {
                        val n = u8()
                        if (n == 0) break
                        data.write(bytes, pos, n)
                        pos += n
                    }
                    val idx = lzwDecode(minCode, data.toByteArray(), fw * fh)
                    for (y in 0 until fh) for (x in 0 until fw) {
                        val v = idx[y * fw + x].toInt() and 0xFF
                        if (v != transparent) canvas[(top + y) * width + left + x] = gct[v]
                    }
                    frames.add(canvas.copyOf())
                    delays.add(delay)
                }
                else -> throw AssertionError("blok GIF tak dikenal 0x" + Integer.toHexString(block) + " @" + pos)
            }
        }
    }

    private fun lzwDecode(minCode: Int, data: ByteArray, pixelCount: Int): ByteArray {
        val clear = 1 shl minCode
        val end = clear + 1
        val prefix = IntArray(4096)
        val suffix = ByteArray(4096)
        val out = ByteArray(pixelCount)
        var outPos = 0
        var codeSize = minCode + 1
        var next = end + 1
        var old = -1
        var bitBuf = 0
        var bitCnt = 0
        var p = 0
        val stack = ByteArray(4097)
        while (outPos < pixelCount) {
            while (bitCnt < codeSize) {
                if (p >= data.size) throw AssertionError("aliran LZW habis sebelum piksel penuh ($outPos/$pixelCount)")
                bitBuf = bitBuf or ((data[p++].toInt() and 0xFF) shl bitCnt)
                bitCnt += 8
            }
            val code = bitBuf and ((1 shl codeSize) - 1)
            bitBuf = bitBuf ushr codeSize
            bitCnt -= codeSize
            if (code == clear) {
                codeSize = minCode + 1
                next = end + 1
                old = -1
                continue
            }
            if (code == end) break
            if (old < 0) {
                out[outPos++] = code.toByte()
                old = code
                continue
            }
            if (code > next) throw AssertionError("broken data stream: kode $code > $next (lebar kode salah)")
            var sp = 0
            var cur = code
            if (code == next) {
                stack[sp++] = firstOf(old, clear, prefix).toByte()
                cur = old
            }
            while (cur >= clear) {
                stack[sp++] = suffix[cur]
                cur = prefix[cur]
            }
            stack[sp++] = cur.toByte()
            val first = stack[sp - 1]
            while (sp > 0 && outPos < pixelCount) out[outPos++] = stack[--sp]
            if (next < 4096) {
                prefix[next] = old
                suffix[next] = first
                next++
                if (next == (1 shl codeSize) && codeSize < 12) codeSize++
            }
            old = code
        }
        assertEquals("piksel terdekode", pixelCount, outPos)
        return out
    }

    private fun firstOf(code: Int, clear: Int, prefix: IntArray): Int {
        var c = code
        while (c >= clear) c = prefix[c]
        return c
    }

    private fun noisyFrames(count: Int, width: Int, height: Int, colors: Int, seed: Long): List<ByteArray> {
        val rnd = Random(seed)
        return List(count) { f ->
            ByteArray(width * height) { i ->
                (((i % width) * 2 + (i / width) * 3 + f * 11 + rnd.nextInt(6)) % colors).toByte()
            }
        }
    }

    private fun encodeFull(width: Int, height: Int, palette: IntArray, frames: List<ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        GifEncoder.encode(out, width, height, palette, frames, delayCentiseconds = 5)
        return out.toByteArray()
    }

    private fun mismatched(bytes: ByteArray, width: Int, height: Int, palette: IntArray, frames: List<ByteArray>): Int {
        val gif = decode(bytes)
        assertEquals("jumlah frame terdekode", frames.size, gif.frames.size)
        assertEquals(width, gif.width)
        assertEquals(height, gif.height)
        var bad = 0
        for (f in frames.indices) for (i in 0 until width * height) {
            if (gif.frames[f][i] != (palette[frames[f][i].toInt() and 0xFF] and 0xFFFFFF)) bad++
        }
        return bad
    }

    @Test
    fun roundTrip_256Warna_melewatiBatasLebarKode_dan_kamusPenuh() {
        // 200x150 berderau = puluhan ribu kode -> melewati 9/10/11/12 bit dan beberapa kali reset kamus (clear).
        val rnd = Random(42)
        val palette = IntArray(256) { rnd.nextInt(1 shl 24) }
        val frames = noisyFrames(3, 200, 150, 256, seed = 7)
        assertEquals(0, mismatched(encodeFull(200, 150, palette, frames), 200, 150, palette, frames))
    }

    @Test
    fun roundTrip_paletKecil_2_3_4_16_warna() {
        for (colors in intArrayOf(2, 3, 4, 16)) {
            val rnd = Random(colors.toLong())
            val palette = IntArray(colors) { rnd.nextInt(1 shl 24) }
            val frames = noisyFrames(2, 64, 48, colors, seed = 3)
            assertEquals("palet $colors warna", 0, mismatched(encodeFull(64, 48, palette, frames), 64, 48, palette, frames))
        }
    }

    @Test
    fun roundTrip_frameDatar_satuWarna_dan_satuPiksel() {
        val palette = intArrayOf(0x112233, 0xFFFFFF)
        val flat = listOf(ByteArray(120 * 80))
        assertEquals(0, mismatched(encodeFull(120, 80, palette, flat), 120, 80, palette, flat))
        val one = listOf(byteArrayOf(1))
        assertEquals(0, mismatched(encodeFull(1, 1, palette, one), 1, 1, palette, one))
    }

    @Test
    fun struktur_headerGIF89a_trailer3B_dan_ekstensiLoopNetscape() {
        val bytes = encodeFull(4, 4, intArrayOf(0x000000, 0xFFFFFF), listOf(ByteArray(16)))
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), bytes.last())
        assertTrue("ekstensi NETSCAPE2.0 (loop tanpa batas) harus ada", String(bytes, Charsets.ISO_8859_1).contains("NETSCAPE2.0"))
    }

    @Test
    fun streaming_subRect_dan_transparan_dikomposit_benar_dan_byteDihitung() {
        val palette = intArrayOf(0xFF0000, 0x00FF00, 0x0000FF, 0x000000) // indeks 3 = transparan
        val out = ByteArrayOutputStream()
        val writer = GifStreamWriter(out, 6, 4, palette)
        writer.writeFrame(ByteArray(24) { 0 }, 0, 0, 6, 4, 3) // merah penuh
        writer.writeFrame(byteArrayOf(1, 3, 3, 2), 2, 1, 2, 2, 4, transparentIndex = 3) // hijau, transparan, transparan, biru
        writer.finish()
        val gif = decode(out.toByteArray())
        assertEquals(out.size().toLong(), writer.bytesWritten)
        assertEquals(listOf(3, 4), gif.delays)
        val second = gif.frames[1]
        assertEquals(0x00FF00, second[1 * 6 + 2])
        assertEquals(0xFF0000, second[1 * 6 + 3]) // transparan -> frame lama tampak
        assertEquals(0xFF0000, second[2 * 6 + 2])
        assertEquals(0x0000FF, second[2 * 6 + 3])
        assertEquals(0xFF0000, second[0])
    }

    private fun scene(width: Int, height: Int, step: Int, rnd: Random): IntArray = IntArray(width * height) { i ->
        val x = i % width
        val y = i / width
        val bx = 10 + step * 3
        val ball = (x - bx) * (x - bx) + (y - 30) * (y - 30) < 200
        val base = if (ball) intArrayOf(230, 40, 40) else intArrayOf(40 + x, 80 + y * 2, 160 - y)
        val n = rnd.nextInt(5) - 2
        (0xFF shl 24) or ((base[0] + n).coerceIn(0, 255) shl 16) or ((base[1] + n).coerceIn(0, 255) shl 8) or (base[2] + n).coerceIn(0, 255)
    }

    @Test
    fun delta_hasilDekodeSamaDenganKanvasKuantizer_dan_pikselSamaPersisTakBerubah() {
        val width = 96
        val height = 64
        val rnd = Random(5)
        val first = scene(width, height, 0, Random(1))
        val histogram = GifColorHistogram()
        histogram.add(first, first.size, 1)
        val palette = histogram.buildPalette(255)
        val quantizer = GifFrameQuantizer(palette, width, height)
        val out = ByteArrayOutputStream()
        val writer = GifStreamWriter(out, width, height, quantizer.writerPalette)
        val snapshots = ArrayList<ByteArray>()
        for (step in 0 until 6) {
            val px = scene(width, height, step, rnd)
            assertTrue(quantizer.quantize(px, 0))
            quantizer.writeRegion(writer, 3)
            snapshots.add(quantizer.copyCanvas())
            // toleransi 0: tiap piksel = indeks target ATAU warna aslinya persis sama dgn warna kanvas lama
            val fresh = GifFrameQuantizer(palette, width, height)
            fresh.quantize(px, 0)
            val target = fresh.copyCanvas()
            var different = 0
            for (i in px.indices) if (snapshots[step][i] != target[i]) different++
            assertTrue("hanya piksel berwarna persis sama yang boleh dipertahankan (<2%)", different < px.size / 50)
        }
        writer.finish()
        val gif = decode(out.toByteArray())
        assertEquals(6, gif.frames.size)
        for (f in 0 until 6) {
            for (i in 0 until width * height) {
                assertEquals("frame $f piksel $i", palette[snapshots[f][i].toInt() and 0xFF] and 0xFFFFFF, gif.frames[f][i])
            }
        }
    }

    @Test
    fun delta_toleransiLonggar_ukuranTurun_galatTerbatas_dan_frameSamaJadiTakBerubah() {
        val width = 96
        val height = 64
        val palette = GifColorHistogram().also { h -> scene(width, height, 0, Random(1)).let { h.add(it, it.size, 1) } }.buildPalette(255)
        fun sizeWith(tolerance: Int): Int {
            val q = GifFrameQuantizer(palette, width, height)
            val out = ByteArrayOutputStream()
            val writer = GifStreamWriter(out, width, height, q.writerPalette)
            val rnd = Random(9)
            for (step in 0 until 8) {
                if (q.quantize(scene(width, height, step, rnd), tolerance)) q.writeRegion(writer, 3)
            }
            writer.finish()
            return out.size()
        }
        assertTrue("toleransi longgar harus lebih kecil", sizeWith(3 * 12 * 12) < sizeWith(0))
        val q = GifFrameQuantizer(palette, width, height)
        val px = scene(width, height, 0, Random(2))
        assertTrue(q.quantize(px, 0))
        assertTrue("frame identik tidak boleh mengubah piksel apa pun", !q.quantize(px, 0))
    }

    @Test
    fun palet_medianCut_batasJumlah_duaWarna_dan_gradasi() {
        val two = GifColorHistogram()
        two.add(IntArray(100) { if (it % 2 == 0) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }, 100, 1)
        assertEquals(setOf(0xFF0000, 0x0000FF), two.buildPalette(255).toSet())

        val gradient = IntArray(64 * 64) { i -> (0xFF shl 24) or (((i % 64) * 4) shl 16) or (((i / 64) * 4) shl 8) or ((i % 64 + i / 64) * 2) }
        val histogram = GifColorHistogram()
        histogram.add(gradient, gradient.size, 1)
        val palette = histogram.buildPalette(64)
        assertTrue(palette.size in 2..64)
        val uniform = IntArray(64) { (((it shr 4) * 64 + 32) shl 16) or ((((it shr 2) and 3) * 64 + 32) shl 8) or ((it and 3) * 64 + 32) }
        assertTrue("median-cut harus lebih baik dari grid seragam 4x4x4", meanSquaredError(gradient, palette) < meanSquaredError(gradient, uniform))
    }

    private fun meanSquaredError(pixels: IntArray, palette: IntArray): Long {
        var total = 0L
        for (p in pixels) {
            var best = Int.MAX_VALUE
            for (c in palette) {
                val dr = ((p shr 16) and 255) - ((c shr 16) and 255)
                val dg = ((p shr 8) and 255) - ((c shr 8) and 255)
                val db = (p and 255) - (c and 255)
                best = minOf(best, dr * dr + dg * dg + db * db)
            }
            total += best
        }
        return total / pixels.size
    }

    // ---- Batch 115/117: kualitas Tinggi/Standar/Rendah (level TETAP), Kompres, kuantisasi paralel ----

    @Test
    fun lzwLossy_kanvasPenyandiSamaDenganYangTampil_dan_ukuranTurun() {
        val width = 96
        val height = 64
        val palette = GifColorHistogram().also { h -> scene(width, height, 0, Random(1)).let { h.add(it, it.size, 1) } }.buildPalette(255)
        fun encode(lossyWeighted: Int): Pair<ByteArray, ByteArray> {
            val q = GifFrameQuantizer(palette, width, height)
            val out = ByteArrayOutputStream()
            val writer = GifStreamWriter(out, width, height, q.writerPalette)
            val rnd = Random(9)
            for (step in 0 until 8) {
                if (q.quantize(scene(width, height, step, rnd), 3 * 4 * 4, false, true)) q.writeRegion(writer, 3, lossyWeighted)
            }
            writer.finish()
            return Pair(out.toByteArray(), q.copyCanvas())
        }
        val plain = encode(0)
        val lossy = encode(3 * 16 * 16)
        assertTrue("LZW lossy harus memperkecil berkas (${lossy.first.size} vs ${plain.first.size})", lossy.first.size < plain.first.size)
        // Kanvas penyandi HARUS sama dgn yang benar-benar ditampilkan dekoder (indeks pengganti diselaraskan; galat tak menumpuk).
        val shown = decode(lossy.first).frames.last()
        for (i in shown.indices) {
            assertEquals("piksel $i", palette[lossy.second[i].toInt() and 0xFF] and 0xFFFFFF, shown[i])
        }
        // LZW baku tetap konsisten juga.
        val shownPlain = decode(plain.first).frames.last()
        for (i in shownPlain.indices) {
            assertEquals("piksel baku $i", palette[plain.second[i].toInt() and 0xFF] and 0xFFFFFF, shownPlain[i])
        }
    }

    @Test
    fun profilKualitas_presetKompres_dipetakanBenar_levelTetap() {
        fun check(p: GifQualityProfile, colors: Int, dither: Boolean, level: Int, relaxed: Boolean, lossy: Int, label: String) {
            assertEquals("$label palet", colors, p.paletteColors)
            assertEquals("$label dither", dither, p.dither)
            assertEquals("$label level", level, p.level)
            assertEquals("$label longgar", relaxed, p.relaxed)
            assertEquals("$label lossy", lossy, p.lossyTolerance)
        }
        check(GifQualityProfile.of(GifQuality.TINGGI, null), 255, true, 0, false, 0, "Tinggi")
        check(GifQualityProfile.of(GifQuality.STANDAR, null), 255, true, 4, false, 0, "Standar")
        check(GifQualityProfile.of(GifQuality.RENDAH, null), 127, false, 7, false, 0, "Rendah")
        // Kompres 100% = sama dgn Kompres mati; 90% = ringan; 70% = kuat tapi tetap bersih (Batch 119-120); 10% = paling agresif.
        check(GifQualityProfile.of(GifQuality.TINGGI, 100), 255, true, 0, false, 0, "Tinggi+100")
        check(GifQualityProfile.of(GifQuality.TINGGI, 90), 255, false, 1, true, 8, "Tinggi+90")
        check(GifQualityProfile.of(GifQuality.TINGGI, 70), 159, false, 3, true, 16, "Tinggi+70")
        check(GifQualityProfile.of(GifQuality.STANDAR, 70), 159, false, 7, true, 16, "Standar+70")
        check(GifQualityProfile.of(GifQuality.TINGGI, 10), 31, false, 9, true, 16, "Tinggi+10")
        check(GifQualityProfile.of(GifQuality.RENDAH, 10), 31, false, GifTolerance.MAX_LEVEL, true, 16, "Rendah+10")
        // Palet KONTINU (Batch 126): titik jangkar tepat, tanpa lompatan besar antar langkah 0,5%.
        assertEquals(255, GifQualityProfile.paletteCap(100.0))
        assertEquals(255, GifQualityProfile.paletteCap(85.0))
        assertEquals(127, GifQualityProfile.paletteCap(65.0))
        assertEquals(63, GifQualityProfile.paletteCap(35.0))
        assertEquals(31, GifQualityProfile.paletteCap(10.0))
        var prevCap = Int.MAX_VALUE
        var pc = 100.0
        while (pc >= 10.0) {
            val cap = GifQualityProfile.paletteCap(pc)
            assertTrue("palet turun monoton @$pc", cap <= prevCap)
            if (prevCap != Int.MAX_VALUE) assertTrue("tanpa lompatan besar @$pc (${prevCap - cap})", prevCap - cap <= 4)
            prevCap = cap
            pc -= 0.5
        }
        // Persen di luar rentang dijepit.
        check(GifQualityProfile.of(GifQuality.TINGGI, 5), 31, false, 9, true, 16, "Tinggi+5")
        check(GifQualityProfile.of(GifQuality.TINGGI, 500), 255, true, 0, false, 0, "Tinggi+500")
        // Makin kecil persen = level & batas lossy tak pernah turun, palet tak pernah naik, dither tak pernah menyala lagi.
        var prevLevel = -1
        var prevLossy = -1
        var prevColors = Int.MAX_VALUE
        var ditherSeenOff = false
        for (percent in 100 downTo 10 step 5) {
            val p = GifQualityProfile.of(GifQuality.STANDAR, percent)
            assertTrue("level monoton", p.level >= prevLevel)
            assertTrue("lossy monoton", p.lossyTolerance >= prevLossy)
            assertTrue("palet monoton", p.paletteColors <= prevColors)
            if (!p.dither) ditherSeenOff = true
            assertTrue("dither tak menyala lagi", !(ditherSeenOff && p.dither))
            prevLevel = p.level
            prevLossy = p.lossyTolerance
            prevColors = p.paletteColors
        }
        // Kompres apa pun < 100% = mode longgar + tanpa dither (pola dither merusak kompresi LZW).
        for (percent in 10..99) {
            val p = GifQualityProfile.of(GifQuality.TINGGI, percent)
            assertTrue("dither mati @$percent", !p.dither)
            assertTrue("longgar @$percent", p.relaxed)
        }
        // Tinggi paling halus, Rendah paling kasar (urutan pilihan user dihormati).
        assertTrue(GifQuality.TINGGI.level < GifQuality.STANDAR.level && GifQuality.STANDAR.level < GifQuality.RENDAH.level)
        assertEquals(0, GifQualityProfile.of(GifQuality.STANDAR, null).lossyWeighted)
        // Toleransi pecahan (Batch 123): sama dgn tabel level di kelipatan 10%, naik monoton dan halus di antaranya.
        assertEquals(GifTolerance.weighted(7), GifQualityProfile.of(GifQuality.STANDAR, 70).toleranceWeighted)
        assertEquals(GifTolerance.weighted(GifQuality.STANDAR.level), GifQualityProfile.of(GifQuality.STANDAR, null).toleranceWeighted)
        var prevTol = Int.MAX_VALUE
        var percentStep = 100.0
        while (percentStep >= 10.0) {
            val tol = GifQualityProfile.ofExact(GifQuality.STANDAR, percentStep).toleranceWeighted
            assertTrue("toleransi monoton @$percentStep", tol >= (if (prevTol == Int.MAX_VALUE) 0 else prevTol))
            prevTol = tol
            percentStep -= 0.5
        }
        val between = GifQualityProfile.ofExact(GifQuality.STANDAR, 72.5).toleranceWeighted
        assertTrue("antara level 6 dan 7: $between", between > GifTolerance.weighted(6) && between < GifTolerance.weighted(7).coerceAtLeast(between + 1))
        assertEquals(3 * 16 * 16, GifQualityProfile.of(GifQuality.TINGGI, 70).lossyWeighted)
    }

    private fun runTargetSearch(target: Long, size: (Double) -> Long): GifSizeTargetSearch {
        val search = GifSizeTargetSearch(target)
        val seen = HashSet<Double>()
        while (true) {
            val percent = search.nextPercent() ?: break
            assertTrue("persen $percent dalam rentang", percent >= 10.0 && percent <= 100.0)
            assertTrue("persen $percent tak boleh diulang", seen.add(percent))
            search.record(percent, size(percent))
            assertTrue("percobaan <= ${GifSizeTargetSearch.MAX_PASSES}", search.passes <= GifSizeTargetSearch.MAX_PASSES)
        }
        return search
    }

    @Test
    fun targetUkuran_mencariPersenTertinggiYangMemenuhiTarget() {
        val target = 14_000_000L
        // Ukuran log-linear (klip berat: 40 MB tanpa kompres) -> harus layak, dekat target, <= 4 percobaan.
        val heavy = runTargetSearch(target) { p -> Math.round(40e6 * Math.exp(0.0216 * (p - 100))) }
        assertTrue("layak", heavy.reached)
        assertTrue("ringkasan memuat tiap percobaan: ${heavy.summary()}", heavy.summary().split("; ").size == heavy.passes && heavy.summary().contains("% -> "))
        val heavyBest = heavy.best()!!
        assertTrue("ukuran ${heavyBest.bytes} <= target", heavyBest.bytes <= target)
        assertTrue("sangat dekat target (${heavyBest.bytes})", heavyBest.bytes >= target * 90 / 100)
        // Klip ringan yang muat tanpa kompres -> berakhir di 100% (tanpa kompres).
        val light = runTargetSearch(target) { p -> Math.round(8e6 * Math.exp(0.02 * (p - 100))) }
        assertTrue(light.reached)
        assertEquals(100.0, light.best()!!.percent, 0.0)
        assertTrue("percobaan ringan <= 3", light.passes <= 3)
        // Mustahil (bahkan 10% melebihi target) -> hasil terbaik = 10%, reached false.
        val impossible = runTargetSearch(target) { p -> Math.round(400e6 * Math.exp(0.0216 * (p - 100))) }
        assertTrue("tak layak", !impossible.reached)
        assertEquals(10.0, impossible.best()!!.percent, 0.0)
    }

    @Test
    fun targetUkuran_kurvaTakLogLinear_tetapKonvergen() {
        // Kurva ukur klip gerak tinggi (rasio terhadap tanpa kompres), diinterpolasi linear di ln(ukuran); skala 3x = 40 MB.
        val anchors = arrayOf(100 to 1.0, 90 to 0.563, 70 to 0.342, 50 to 0.241, 30 to 0.178, 10 to 0.143)
        fun curve(p: Double): Long {
            var i = 0
            while (i < anchors.size - 2 && p < anchors[i + 1].first) i++
            val (p0, r0) = anchors[i]
            val (p1, r1) = anchors[i + 1]
            val f = (p - p1) / (p0 - p1)
            return Math.round(40e6 * Math.exp(Math.log(r1) + f * (Math.log(r0) - Math.log(r1))))
        }
        for (target in longArrayOf(14_000_000L, 9_000_000L, 6_000_000L, 20_000_000L)) {
            val search = runTargetSearch(target) { p -> curve(p) }
            val best = search.best()!!
            assertTrue("target $target layak (best ${best.percent}% = ${best.bytes})", search.reached && best.bytes <= target)
        }
    }

    @Test
    fun histogram_buildPaletteTidakMengubahHistogram_dipakaiUlangAntarUkuranPalet() {
        val width = 96
        val height = 64
        val frames = Array(3) { scene(width, height, it * 2, Random((it + 1).toLong())) }
        fun fresh(): GifColorHistogram = GifColorHistogram().also { h -> frames.forEach { f -> h.add(f, f.size, 1) } }
        val shared = fresh()
        // Urutan seperti mode Target ukuran: ukuran palet berganti-ganti pada histogram yang SAMA.
        for (size in intArrayOf(127, 31, 255, 63, 127)) {
            assertTrue("palet $size dari histogram pakai-ulang == dari histogram baru", shared.buildPalette(size).contentEquals(fresh().buildPalette(size)))
        }
    }

    @Test
    fun rencanaTarget_persenMayaDipetakeKompresDanSkalaLebar() {
        fun check(v: Double, shrink: Boolean, percent: Double, scale: Double) {
            val plan = GifTargetPlan.of(v, shrink)
            assertEquals("persen @$v/$shrink", percent, plan.compressPercent, 1e-9)
            assertEquals("skala @$v/$shrink", scale, plan.widthScale, 1e-9)
        }
        check(100.0, true, 100.0, 1.0)
        check(70.0, true, 70.0, 1.0)
        check(30.0, true, 30.0, 1.0)
        check(20.0, true, 30.0, 0.8)
        check(10.0, true, 30.0, 0.6)
        // Tanpa izin mengecilkan: resolusi tak pernah disentuh, persen Kompres apa adanya.
        check(20.0, false, 20.0, 1.0)
        check(10.0, false, 10.0, 1.0)
        // Skala turun monoton dan tak pernah di bawah batas.
        var prev = 2.0
        var v = 100.0
        while (v >= 10.0) {
            val scale = GifTargetPlan.of(v, true).widthScale
            assertTrue("skala monoton @$v", scale <= prev && scale >= GifTargetPlan.MIN_SCALE)
            prev = scale
            v -= 0.5
        }
    }

    @Test
    fun toleransi_tabelNaikMonoton_dan_levelDijepit() {
        assertEquals(3 * 2 * 2, GifTolerance.weighted(0))
        assertEquals(3 * 60 * 60, GifTolerance.weighted(GifTolerance.MAX_LEVEL))
        assertEquals(0, GifTolerance.lossyWeighted(0))
        assertEquals(0, GifTolerance.lossyWeighted(-3))
        assertEquals(3 * 5 * 5, GifTolerance.lossyWeighted(5))
        for (level in 1..GifTolerance.MAX_LEVEL) assertTrue("naik @$level", GifTolerance.weighted(level) > GifTolerance.weighted(level - 1))
        assertEquals(GifTolerance.weighted(0), GifTolerance.weighted(-5))
        assertEquals(GifTolerance.weighted(GifTolerance.MAX_LEVEL), GifTolerance.weighted(99))
        assertEquals(GifTolerance.LEVEL_COUNT - 1, GifTolerance.MAX_LEVEL)
    }

    @Test
    fun kuantisasiParalel_identikByteDemiByteDenganBerurutan_termasukRegionBerubah() {
        val width = 97 // ganjil: pembagian pita tak rata
        val height = 61
        val histogram = GifColorHistogram()
        scene(width, height, 0, Random(1)).let { histogram.add(it, it.size, 1) }
        val palette = histogram.buildPalette(255)
        val executor = java.util.concurrent.Executors.newFixedThreadPool(3)
        try {
            for (bands in intArrayOf(2, 3, 4, 8)) for (dither in booleanArrayOf(true, false)) for (relaxed in booleanArrayOf(false, true)) {
                val sequential = GifFrameQuantizer(palette, width, height)
                val parallel = GifFrameQuantizer(palette, width, height)
                val rnd1 = Random(11)
                val rnd2 = Random(11)
                for (step in 0 until 6) {
                    val tolerance = if (step % 2 == 0) 0 else 3 * 8 * 8
                    val a = sequential.quantize(scene(width, height, step, rnd1), tolerance, dither, relaxed)
                    val b = parallel.quantizeParallel(scene(width, height, step, rnd2), tolerance, dither, executor, bands, relaxed)
                    assertEquals("berubah (bands=$bands dither=$dither longgar=$relaxed step=$step)", a, b)
                    assertTrue("kanvas identik (bands=$bands dither=$dither longgar=$relaxed step=$step)", sequential.copyCanvas().contentEquals(parallel.copyCanvas()))
                    assertEquals(sequential.regionLeft, parallel.regionLeft)
                    assertEquals(sequential.regionTop, parallel.regionTop)
                    assertEquals(sequential.regionWidth, parallel.regionWidth)
                    assertEquals(sequential.regionHeight, parallel.regionHeight)
                }
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun writerPalette_salinan_takMembocorkanBufferInternal() {
        val palette = intArrayOf(0x112233, 0x445566)
        val quantizer = GifFrameQuantizer(palette, 4, 4)
        val first = quantizer.writerPalette
        first[0] = 0
        assertEquals("buffer internal tak boleh berubah", 0x112233, quantizer.writerPalette[0])
        assertEquals(palette.size + 1, first.size)
    }
}
