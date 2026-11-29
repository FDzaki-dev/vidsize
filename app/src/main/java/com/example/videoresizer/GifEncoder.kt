package com.example.videoresizer

import java.io.OutputStream
import java.util.Arrays
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService

/**
 * Encoder GIF89a mandiri tanpa dependensi (juga tanpa dependensi ke berkas proyek lain: aturan ArchUnit "mandiri").
 *
 * Berkas ini memuat seluruh mesin GIF murni (bisa diuji di JVM tanpa Android):
 * - [GifEncoder.encode]: API sederhana, semua frame penuh (dipakai tes dan pemanggil sederhana).
 * - [GifStreamWriter]: penulis streaming; frame ditulis satu per satu, boleh hanya sebagian area (sub-rect) dan boleh
 *   memakai satu indeks transparan, sehingga memori tidak bergantung pada jumlah frame (Batch 114).
 * - [GifColorHistogram]: palet global median-cut (meminimalkan galat kuadrat berbobot), bukan frekuensi 5-bit.
 * - [GifFrameQuantizer]: pemetaan piksel ke palet + dithering ordered (Bayer 4x4, pola tetap per posisi) + pengodean delta antar
 *   frame (piksel yang sudah cukup mirip dengan yang tampil diubah jadi transparan).
 * - [GifSizeGovernor]: pengendali toleransi delta agar ukuran file akhir tidak melewati anggaran.
 * - [GifQuality] / [GifQualityProfile]: pilihan kualitas (Tinggi/Standar/Rendah) + kompres opsional -> palet, dither, lantai toleransi (Batch 115).
 *
 * LZW GIF standar: lebar kode variabel mulai (bitPalet + 1), kode clear/end, kamus 12-bit (4096 entri) lalu clear.
 */
object GifEncoder {

    /**
     * Menulis GIF animasi dari frame berindeks penuh.
     *
     * @param palette RGB dikemas 0xRRGGBB, 1-256 entri.
     * @param frames buffer piksel berindeks (satu byte per piksel, baris demi baris, masing-masing width*height).
     * @param delayCentiseconds jeda per frame dalam 1/100 dtk, sama untuk semua frame.
     */
    fun encode(
        out: OutputStream,
        width: Int,
        height: Int,
        palette: IntArray,
        frames: List<ByteArray>,
        delayCentiseconds: Int,
        loopForever: Boolean = true
    ) {
        val writer = GifStreamWriter(out, width, height, palette, loopForever)
        for (frame in frames) {
            writer.writeFrame(frame, 0, 0, width, height, delayCentiseconds)
        }
        writer.finish()
    }
}

/**
 * Pilihan kualitas GIF (Batch 115). Menentukan LANTAI toleransi delta ([minLevel], indeks [GifSizeGovernor]: makin tinggi =
 * makin banyak piksel dianggap tak berubah = file lebih kecil, lebih banyak "ghosting"), ukuran palet, dan dithering.
 * [GifSizeGovernor] tetap boleh MENAIKKAN toleransi di atas lantai bila anggaran ukuran menuntut; tak pernah menurunkannya di
 * bawah lantai. TINGGI = perilaku Batch 114 (lantai 0, mulai level 3).
 */
enum class GifQuality(
    val label: String,
    val paletteColors: Int,
    val dither: Boolean,
    val minLevel: Int,
    val startLevel: Int
) {
    TINGGI("Tinggi", 255, true, 0, 3),
    STANDAR("Standar", 255, true, 4, 5),
    RENDAH("Rendah", 127, false, 7, 8)
}

/**
 * Parameter encoder hasil [GifQuality] + pilihan "Kompres" (Batch 115). Pemetaan persen kompres -> kekuatan `s = (100 - persen) / 90`
 * (100% = tanpa kompres tambahan, 10% = paling agresif): lantai toleransi naik 0..4 level, palet dibatasi 255/127/63/31 warna
 * (jumlah + 1 indeks transparan = pangkat dua, jadi kode LZW benar-benar lebih pendek), dithering mati bila `s >= 0,75`.
 */
class GifQualityProfile private constructor(
    val paletteColors: Int,
    val dither: Boolean,
    val minLevel: Int,
    val startLevel: Int
) {
    /** Profil darurat: dipakai SEBELUM memperkecil resolusi saat anggaran ukuran tak tercapai (palet 63, tanpa dither, toleransi maksimum). */
    fun emergency(): GifQualityProfile =
        GifQualityProfile(minOf(paletteColors, EMERGENCY_PALETTE), false, GifSizeGovernor.MAX_LEVEL, GifSizeGovernor.MAX_LEVEL)

    /** True bila profil ini sudah sekeras (atau lebih keras dari) [emergency]; mengulang dengan profil darurat tak ada gunanya. */
    fun isAtLeastEmergency(): Boolean =
        paletteColors <= EMERGENCY_PALETTE && !dither && minLevel >= GifSizeGovernor.MAX_LEVEL

    companion object {
        const val MIN_COMPRESS_PERCENT = 10
        const val MAX_COMPRESS_PERCENT = 100
        private const val COMPRESS_EXTRA_LEVELS = 4
        private const val EMERGENCY_PALETTE = 63

        /** [compressPercent] null = Kompres mati; selain itu dijepit ke 10..100. */
        fun of(quality: GifQuality, compressPercent: Int?): GifQualityProfile {
            val percent = compressPercent?.coerceIn(MIN_COMPRESS_PERCENT, MAX_COMPRESS_PERCENT)
            val strength = if (percent == null) 0.0 else (MAX_COMPRESS_PERCENT - percent) / (MAX_COMPRESS_PERCENT - MIN_COMPRESS_PERCENT).toDouble()
            val extraLevels = Math.round(strength * COMPRESS_EXTRA_LEVELS).toInt()
            val paletteCap = when {
                strength < 0.25 -> 255
                strength < 0.5 -> 127
                strength < 0.75 -> 63
                else -> 31
            }
            val floor = (quality.minLevel + extraLevels).coerceAtMost(GifSizeGovernor.MAX_LEVEL)
            val start = maxOf(quality.startLevel + extraLevels, floor).coerceAtMost(GifSizeGovernor.MAX_LEVEL)
            return GifQualityProfile(minOf(quality.paletteColors, paletteCap), quality.dither && strength < 0.75, floor, start)
        }
    }
}

/** Penghitung byte yang diteruskan ke [target]; dipakai [GifStreamWriter] untuk memantau ukuran file yang sedang tumbuh. */
private class CountingOutputStream(private val target: OutputStream) : OutputStream() {
    var count: Long = 0L
        private set

    override fun write(b: Int) {
        target.write(b)
        count++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        target.write(b, off, len)
        count += len
    }

    override fun flush() {
        target.flush()
    }
}

/**
 * Penulis GIF streaming. Urutan: konstruktor (header + tabel warna global + loop) -> [writeFrame] berkali-kali -> [finish].
 * Tidak menutup [out]; pemanggil yang menutupnya. Satu instance = satu berkas, tidak thread-safe.
 *
 * Frame memakai disposal 1 (jangan dihapus), jadi piksel berindeks [transparentIndex] membiarkan frame sebelumnya tampak.
 */
class GifStreamWriter(
    out: OutputStream,
    private val width: Int,
    private val height: Int,
    palette: IntArray,
    loopForever: Boolean = true
) {
    private val sink = CountingOutputStream(out)
    private val colorBits: Int

    // Tabel hash primitif dipakai ulang untuk semua frame (dikosongkan per frame di writeLzwImageData).
    private val hashKeys = IntArray(HASH_SIZE)
    private val hashValues = IntArray(HASH_SIZE)

    /** Jumlah byte yang sudah ditulis ke aliran (sama dengan ukuran file setelah [finish] dan flush). */
    val bytesWritten: Long
        get() = sink.count

    init {
        require(palette.isNotEmpty() && palette.size <= 256) { "palette must have 1-256 entries" }
        require(width > 0 && height > 0) { "width/height must be positive" }
        colorBits = bitsForPaletteSize(palette.size)
        writeAsciiHeader()
        writeLogicalScreenDescriptor()
        writeGlobalColorTable(palette, 1 shl colorBits)
        if (loopForever) writeNetscapeLoopExtension()
    }

    /**
     * Menulis satu frame berukuran [frameWidth] x [frameHeight] pada posisi ([left], [top]); [pixels] = indeks palet untuk
     * area itu saja (baris demi baris, minimal frameWidth*frameHeight byte). [transparentIndex] < 0 = tanpa transparansi.
     */
    fun writeFrame(
        pixels: ByteArray,
        left: Int,
        top: Int,
        frameWidth: Int,
        frameHeight: Int,
        delayCentiseconds: Int,
        transparentIndex: Int = -1
    ) {
        require(left >= 0 && top >= 0 && frameWidth > 0 && frameHeight > 0) { "frame rect must be positive" }
        require(left + frameWidth <= width && top + frameHeight <= height) { "frame rect exceeds the logical screen" }
        require(pixels.size >= frameWidth * frameHeight) { "pixel buffer smaller than frame rect" }
        writeGraphicControlExtension(delayCentiseconds, transparentIndex)
        writeImageDescriptor(left, top, frameWidth, frameHeight)
        writeLzwImageData(pixels, frameWidth * frameHeight)
    }

    /** Menulis trailer GIF dan mem-flush aliran. */
    fun finish() {
        sink.write(0x3B) // GIF trailer
        sink.flush()
    }

    /** GIF's minimum LZW root code size is 2 bits even for a <=4 color palette. */
    private fun bitsForPaletteSize(paletteSize: Int): Int {
        var bits = 2
        while ((1 shl bits) < paletteSize) bits++
        return bits.coerceIn(2, 8)
    }

    private fun writeAsciiHeader() {
        sink.write("GIF89a".toByteArray(Charsets.US_ASCII))
    }

    private fun writeLogicalScreenDescriptor() {
        writeShortLE(width)
        writeShortLE(height)
        // Packed byte: [global color table flag(1)][color resolution(3)][sort flag(1)][size of GCT(3)]
        val packed = 0x80 or ((colorBits - 1) shl 4) or (colorBits - 1)
        sink.write(packed)
        sink.write(0) // background color index
        sink.write(0) // pixel aspect ratio (unused)
    }

    private fun writeGlobalColorTable(palette: IntArray, tableSize: Int) {
        for (i in 0 until tableSize) {
            val rgb = if (i < palette.size) palette[i] else 0
            sink.write((rgb shr 16) and 0xFF)
            sink.write((rgb shr 8) and 0xFF)
            sink.write(rgb and 0xFF)
        }
    }

    /** Application extension telling every GIF viewer to loop the animation forever. */
    private fun writeNetscapeLoopExtension() {
        sink.write(0x21) // extension introducer
        sink.write(0xFF) // application extension label
        sink.write(11) // fixed block size for the identifier below
        sink.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        sink.write(3) // sub-block size
        sink.write(1) // loop sub-block id
        writeShortLE(0) // 0 = loop indefinitely
        sink.write(0) // block terminator
    }

    private fun writeGraphicControlExtension(delayCentiseconds: Int, transparentIndex: Int) {
        sink.write(0x21) // extension introducer
        sink.write(0xF9) // graphic control label
        sink.write(4) // block size
        // Packed byte: reserved(3) + disposal method(3)=1 "do not dispose" + user input(1) + transparent color flag(1)
        sink.write(if (transparentIndex >= 0) 0x05 else 0x04)
        writeShortLE(delayCentiseconds.coerceIn(1, 65535))
        sink.write(transparentIndex.coerceIn(0, 255)) // transparent color index (ignored when the flag is off)
        sink.write(0) // block terminator
    }

    private fun writeImageDescriptor(left: Int, top: Int, frameWidth: Int, frameHeight: Int) {
        sink.write(0x2C) // image separator
        writeShortLE(left)
        writeShortLE(top)
        writeShortLE(frameWidth)
        writeShortLE(frameHeight)
        sink.write(0x00) // no local color table, not interlaced
    }

    private fun writeShortLE(value: Int) {
        sink.write(value and 0xFF)
        sink.write((value shr 8) and 0xFF)
    }

    /**
     * Kompresi GIF/LZW standar satu frame berindeks warna.
     *
     * Lebar kode naik SETELAH entri berkode `2^codeSize` ditambahkan (`nextCode > 2^codeSize`): decoder GIF
     * menambah entri satu langkah di belakang encoder, jadi menaikkan lebar saat `nextCode > 2^codeSize - 1`
     * (satu kode terlalu cepat) membuat decoder membaca kode dengan lebar salah dan seluruh aliran piksel
     * rusak (Batch 113). JANGAN dikembalikan. Kamus memakai tabel hash terbuka berkunci Int (`prefix shl 8 or piksel`) tanpa
     * boxing; kamus penuh (4096 entri) mengirim kode clear lalu mengosongkan tabel.
     */
    private fun writeLzwImageData(pixels: ByteArray, pixelCount: Int) {
        val minCodeSize = colorBits.coerceIn(2, 8)
        sink.write(minCodeSize)

        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1

        var codeSize = minCodeSize + 1
        var nextCode = endCode + 1
        hashKeys.fill(-1)

        val bitWriter = GifLzwBitWriter(sink)
        bitWriter.writeCode(clearCode, codeSize)

        if (pixelCount > 0) {
            var prefixCode = pixels[0].toInt() and 0xFF
            for (i in 1 until pixelCount) {
                val k = pixels[i].toInt() and 0xFF
                val key = (prefixCode shl 8) or k
                var slot = (key * HASH_MULTIPLIER) ushr (32 - HASH_BITS)
                var existing = -1
                while (true) {
                    val stored = hashKeys[slot]
                    if (stored == key) {
                        existing = hashValues[slot]
                        break
                    }
                    if (stored < 0) break
                    slot = (slot + 1) and (HASH_SIZE - 1)
                }
                if (existing >= 0) {
                    prefixCode = existing
                    continue
                }
                bitWriter.writeCode(prefixCode, codeSize)
                if (nextCode < MAX_DICTIONARY_ENTRIES) {
                    // `slot` = slot kosong tempat probing berhenti.
                    hashKeys[slot] = key
                    hashValues[slot] = nextCode
                    nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < MAX_CODE_SIZE) codeSize++
                } else {
                    // Kamus penuh: kirim clear dan mulai ulang, sesuai konvensi LZW GIF.
                    bitWriter.writeCode(clearCode, codeSize)
                    hashKeys.fill(-1)
                    codeSize = minCodeSize + 1
                    nextCode = endCode + 1
                }
                prefixCode = k
            }
            bitWriter.writeCode(prefixCode, codeSize)
        }
        bitWriter.writeCode(endCode, codeSize)
        bitWriter.flush()

        sink.write(0) // terminates the image data's sub-block sequence
    }

    private companion object {
        /** Tabel hash kamus LZW: 8192 slot (> 2x batas 4096 entri GIF) agar probing linear tetap pendek. */
        const val HASH_BITS = 13
        const val HASH_SIZE = 1 shl HASH_BITS

        /** 0x9E3779B1 (hashing Fibonacci) sebagai Int bertanda. */
        const val HASH_MULTIPLIER = -1640531535

        const val MAX_DICTIONARY_ENTRIES = 4096
        const val MAX_CODE_SIZE = 12
    }
}

/**
 * Packs variable-width LZW codes into bytes LSB-first (per GIF spec), and
 * buffers the resulting bytes into GIF data sub-blocks — max 255 bytes
 * each, every sub-block preceded by its own length byte — flushing as they
 * fill up.
 */
private class GifLzwBitWriter(private val out: OutputStream) {
    private var bitBuffer = 0
    private var bitCount = 0
    private val subBlock = ByteArray(255)
    private var subBlockLength = 0

    fun writeCode(code: Int, codeSize: Int) {
        bitBuffer = bitBuffer or (code shl bitCount)
        bitCount += codeSize
        while (bitCount >= 8) {
            emitByte((bitBuffer and 0xFF).toByte())
            bitBuffer = bitBuffer ushr 8
            bitCount -= 8
        }
    }

    private fun emitByte(b: Byte) {
        subBlock[subBlockLength] = b
        subBlockLength++
        if (subBlockLength == 255) flushSubBlock()
    }

    private fun flushSubBlock() {
        if (subBlockLength > 0) {
            out.write(subBlockLength)
            out.write(subBlock, 0, subBlockLength)
            subBlockLength = 0
        }
    }

    /** Flushes any partial byte (zero-padded, per spec) and any pending sub-block. */
    fun flush() {
        if (bitCount > 0) {
            emitByte((bitBuffer and 0xFF).toByte())
            bitBuffer = 0
            bitCount = 0
        }
        flushSubBlock()
    }
}

/**
 * Jarak warna kuadrat berbobot (R:2, G:4, B:3 — mendekati kepekaan mata; jumlah bobot 9 = rata-rata 3 per kanal, jadi
 * toleransi euclid `t` setara `3 * t * t`). Satu definisi untuk pemetaan palet, pembangunan palet, dan toleransi delta.
 */
private fun weightedDistance(dr: Int, dg: Int, db: Int): Int = 2 * dr * dr + 4 * dg * dg + 3 * db * db

/**
 * Histogram warna (5-5-5 bit per kanal, 32768 keranjang, menyimpan jumlah + jumlah RGB asli) dan pembangun palet median-cut.
 *
 * Median-cut di sini membelah kotak dengan galat kuadrat berbobot (SSE) terbesar sepanjang kanal yang paling bervariasi,
 * pada median populasi, sampai [buildPalette] mencapai `maxColors` kotak. Warna palet = rata-rata berbobot populasi tiap
 * kotak dari RGB asli piksel (bukan pusat keranjang). Menggantikan palet "frekuensi 5-bit" lama yang membuang gradasi.
 */
class GifColorHistogram {
    private val counts = LongArray(HIST_SIZE)
    private val sumR = LongArray(HIST_SIZE)
    private val sumG = LongArray(HIST_SIZE)
    private val sumB = LongArray(HIST_SIZE)

    /** Menambah [length] piksel ARGB pertama dari [argb], melompat tiap [stride] piksel (stride <= 0 dianggap 1). */
    fun add(argb: IntArray, length: Int, stride: Int) {
        val step = if (stride < 1) 1 else stride
        var i = 0
        val end = minOf(length, argb.size)
        while (i < end) {
            val p = argb[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val bin = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            counts[bin]++
            sumR[bin] += r.toLong()
            sumG[bin] += g.toLong()
            sumB[bin] += b.toLong()
            i += step
        }
    }

    /** Palet 1..[maxColors] warna (0xRRGGBB); kosong -> satu warna hitam. */
    fun buildPalette(maxColors: Int): IntArray {
        require(maxColors in 1..256) { "maxColors must be 1-256" }
        var n = 0
        for (bin in 0 until HIST_SIZE) if (counts[bin] > 0) n++
        if (n == 0) return intArrayOf(0x000000)

        // Keranjang tak kosong dipadatkan: bobot (populasi) dan warna rata-rata per keranjang.
        val weight = LongArray(n)
        val meanR = IntArray(n)
        val meanG = IntArray(n)
        val meanB = IntArray(n)
        var k = 0
        for (bin in 0 until HIST_SIZE) {
            val c = counts[bin]
            if (c > 0) {
                weight[k] = c
                meanR[k] = ((sumR[bin] + c / 2) / c).toInt()
                meanG[k] = ((sumG[bin] + c / 2) / c).toInt()
                meanB[k] = ((sumB[bin] + c / 2) / c).toInt()
                k++
            }
        }
        if (n <= maxColors) {
            return IntArray(n) { (meanR[it] shl 16) or (meanG[it] shl 8) or meanB[it] }
        }

        return MedianCut(weight, meanR, meanG, meanB).palette(maxColors)
    }

    private companion object {
        const val HIST_SIZE = 1 shl 15
    }
}

/**
 * Median-cut pada keranjang histogram yang sudah dipadatkan: [weight] = populasi, [meanR]/[meanG]/[meanB] = warna rata-rata.
 * Dibuat per panggilan [GifColorHistogram.buildPalette]; tidak menyimpan referensi di luar masa pakainya.
 */
private class MedianCut(
    private val weight: LongArray,
    private val meanR: IntArray,
    private val meanG: IntArray,
    private val meanB: IntArray
) {
    private val order = IntArray(weight.size) { it }

    fun palette(maxColors: Int): IntArray {
        val boxLo = IntArray(maxColors)
        val boxHi = IntArray(maxColors)
        val boxSse = DoubleArray(maxColors)
        val boxAxis = IntArray(maxColors)
        boxLo[0] = 0
        boxHi[0] = weight.size
        boxSse[0] = stats(0, weight.size, boxAxis, 0)
        var boxCount = 1

        while (boxCount < maxColors) {
            var best = -1
            var bestSse = 0.0
            for (b in 0 until boxCount) {
                if (boxHi[b] - boxLo[b] >= 2 && boxSse[b] > bestSse) {
                    bestSse = boxSse[b]
                    best = b
                }
            }
            if (best < 0) break // semua kotak seragam / tinggal satu keranjang
            val lo = boxLo[best]
            val hi = boxHi[best]
            val mid = split(lo, hi, boxAxis[best])
            boxHi[best] = mid
            boxSse[best] = stats(lo, mid, boxAxis, best)
            boxLo[boxCount] = mid
            boxHi[boxCount] = hi
            boxSse[boxCount] = stats(mid, hi, boxAxis, boxCount)
            boxCount++
        }

        return IntArray(boxCount) { b -> boxColor(boxLo[b], boxHi[b]) }
    }

    /** Warna rata-rata berbobot populasi kotak [lo, hi), 0xRRGGBB. */
    private fun boxColor(lo: Int, hi: Int): Int {
        var total = 0L
        var r = 0L
        var g = 0L
        var bl = 0L
        for (j in lo until hi) {
            val idx = order[j]
            total += weight[idx]
            r += meanR[idx] * weight[idx]
            g += meanG[idx] * weight[idx]
            bl += meanB[idx] * weight[idx]
        }
        val t = total.coerceAtLeast(1L)
        return (((r + t / 2) / t).toInt() shl 16) or (((g + t / 2) / t).toInt() shl 8) or ((bl + t / 2) / t).toInt()
    }

    /** SSE berbobot kotak [lo, hi); kanal variasi terbesarnya (0=R, 1=G, 2=B) ditulis ke `axisOut[slot]`. */
    private fun stats(lo: Int, hi: Int, axisOut: IntArray, slot: Int): Double {
        var total = 0.0
        var sr = 0.0
        var sg = 0.0
        var sb = 0.0
        for (j in lo until hi) {
            val idx = order[j]
            val w = weight[idx].toDouble()
            total += w
            sr += w * meanR[idx]
            sg += w * meanG[idx]
            sb += w * meanB[idx]
        }
        if (total <= 0.0) return 0.0
        val mr = sr / total
        val mg = sg / total
        val mb = sb / total
        var vr = 0.0
        var vg = 0.0
        var vb = 0.0
        for (j in lo until hi) {
            val idx = order[j]
            val w = weight[idx].toDouble()
            val dr = meanR[idx] - mr
            val dg = meanG[idx] - mg
            val db = meanB[idx] - mb
            vr += w * dr * dr
            vg += w * dg * dg
            vb += w * db * db
        }
        vr *= 2.0
        vg *= 4.0
        vb *= 3.0
        axisOut[slot] = if (vg >= vr && vg >= vb) 1 else if (vr >= vb) 0 else 2
        return vr + vg + vb
    }

    /** Mengurutkan [lo, hi) menurut [axis] lalu mengembalikan titik belah pada median populasi (selalu di (lo, hi)). */
    private fun split(lo: Int, hi: Int, axis: Int): Int {
        val len = hi - lo
        val keys = LongArray(len)
        for (j in 0 until len) {
            val idx = order[lo + j]
            val v = when (axis) {
                0 -> meanR[idx]
                1 -> meanG[idx]
                else -> meanB[idx]
            }
            keys[j] = (v.toLong() shl 32) or idx.toLong()
        }
        Arrays.sort(keys)
        var total = 0L
        for (j in 0 until len) {
            val idx = (keys[j] and 0xFFFFFFFFL).toInt()
            order[lo + j] = idx
            total += weight[idx]
        }
        var cumulative = 0L
        var mid = lo + 1
        for (j in lo until hi - 1) {
            cumulative += weight[order[j]]
            mid = j + 1
            if (cumulative * 2 >= total) break
        }
        return mid.coerceIn(lo + 1, hi - 1)
    }
}

/**
 * Pemeta frame ARGB -> indeks palet dengan dithering + pengodean delta (Batch 114).
 *
 * - Palet = [palette] (1..255 warna); indeks [transparentIndex] (= jumlah warna) dicadangkan sebagai "transparan".
 * - Pemetaan warna terdekat lewat tabel 5-6-5 bit (65536 entri) yang dihitung sekali di konstruktor.
 * - Dithering Bayer 4x4 memakai pola TETAP per posisi piksel, jadi area diam tetap menghasilkan indeks yang sama antar frame
 *   (tidak ada derau temporal) dan delta tetap kecil.
 * - Delta: kanvas (apa yang sedang tampil) disimpan. Piksel diubah jadi transparan bila indeks targetnya sama dengan kanvas
 *   ATAU warna ASLI piksel masih dalam toleransi terhadap warna kanvas (mengabaikan derau sensor kamera). Hanya persegi
 *   panjang pembatas piksel yang berubah yang ditulis ([regionLeft], [regionTop], [regionWidth], [regionHeight]).
 */
class GifFrameQuantizer(palette: IntArray, private val width: Int, private val height: Int) {
    init {
        require(palette.isNotEmpty() && palette.size <= 255) { "palette must have 1-255 colors (one index is reserved)" }
        require(width > 0 && height > 0) { "width/height must be positive" }
    }

    /** Indeks transparan = jumlah warna palet; tulis ke [GifStreamWriter] sebagai indeks transparan. */
    val transparentIndex: Int = palette.size

    private val writerPaletteStore = IntArray(palette.size + 1) { if (it < palette.size) palette[it] else 0 }

    /** Palet untuk [GifStreamWriter]: warna + satu entri pengisi di [transparentIndex] (salinan; buffer internal tak dibagikan). */
    val writerPalette: IntArray
        get() = writerPaletteStore.copyOf()

    private val paletteR = IntArray(palette.size) { (palette[it] shr 16) and 0xFF }
    private val paletteG = IntArray(palette.size) { (palette[it] shr 8) and 0xFF }
    private val paletteB = IntArray(palette.size) { palette[it] and 0xFF }
    private val lut = buildLut()

    /** Indeks yang SEDANG tampil per piksel (== [transparentIndex] = belum pernah digambar). */
    private val canvas = ByteArray(width * height) { transparentIndex.toByte() }
    private val delta = ByteArray(width * height)

    /** Batas piksel berubah per pita (minX, maxX, minY, maxY) untuk [quantizeParallel]. */
    private val bandBounds = Array(MAX_BANDS) { IntArray(4) }

    /** Piksel persegi panjang berubah dari panggilan [quantize] terakhir (baris demi baris, lebar [regionWidth]). */
    private val regionBuffer = ByteArray(width * height)
    var regionLeft: Int = 0
        private set
    var regionTop: Int = 0
        private set
    var regionWidth: Int = 0
        private set
    var regionHeight: Int = 0
        private set

    /** Salinan indeks yang sedang tampil (untuk tes/verifikasi); tidak membagikan buffer internal. */
    fun copyCanvas(): ByteArray = canvas.copyOf()

    /** Menulis area berubah dari [quantize] terakhir sebagai satu frame ke [writer] (hanya bila [quantize] mengembalikan true). */
    fun writeRegion(writer: GifStreamWriter, delayCentiseconds: Int) {
        writer.writeFrame(regionBuffer, regionLeft, regionTop, regionWidth, regionHeight, delayCentiseconds, transparentIndex)
    }

    /**
     * Memetakan [argb] (width*height piksel) ke indeks, memperbarui kanvas, dan mengisi buffer area berubah.
     *
     * @param toleranceWeighted batas [weightedDistance] antara warna asli dan warna kanvas agar piksel dianggap tak berubah
     *        (0 = hanya indeks yang sama persis); lihat [GifSizeGovernor.toleranceWeighted].
     * @return false bila tidak ada piksel yang berubah (region tak valid); true bila ada.
     */
    fun quantize(argb: IntArray, toleranceWeighted: Int, dither: Boolean = true): Boolean =
        quantizeParallel(argb, toleranceWeighted, dither, null, 1)

    /**
     * Sama dengan [quantize] tetapi baris dibagi ke [bands] pita yang dikerjakan paralel oleh [executor] (Batch 115). Hasilnya
     * IDENTIK byte demi byte dgn jalur berurutan: tiap piksel hanya membaca/menulis posisinya sendiri (dithering = pola tetap per
     * posisi absolut, bukan difusi galat), jadi pita tak saling bergantung; persegi panjang berubah digabung dari batas tiap pita.
     * [executor] null atau [bands] <= 1 = jalur berurutan tanpa alokasi/thread.
     */
    fun quantizeParallel(
        argb: IntArray,
        toleranceWeighted: Int,
        dither: Boolean,
        executor: ExecutorService?,
        bands: Int
    ): Boolean {
        require(argb.size >= width * height) { "argb smaller than width*height" }
        val bandCount = if (executor == null) 1 else bands.coerceIn(1, minOf(MAX_BANDS, height))
        if (bandCount <= 1 || executor == null) {
            quantizeBand(argb, 0, height, toleranceWeighted, dither, bandBounds[0])
        } else {
            val tasks = ArrayList<Callable<Unit>>(bandCount)
            for (b in 0 until bandCount) {
                val y0 = height * b / bandCount
                val y1 = height * (b + 1) / bandCount
                val bounds = bandBounds[b]
                tasks.add(Callable { quantizeBand(argb, y0, y1, toleranceWeighted, dither, bounds) })
            }
            // get() meneruskan galat pita (ExecutionException) ke pemanggil dan menjamin visibilitas tulisan pita.
            for (f in executor.invokeAll(tasks)) f.get()
        }
        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        for (b in 0 until bandCount) {
            val bb = bandBounds[b]
            if (bb[BOUND_MAX_X] < 0) continue
            if (bb[BOUND_MIN_X] < minX) minX = bb[BOUND_MIN_X]
            if (bb[BOUND_MAX_X] > maxX) maxX = bb[BOUND_MAX_X]
            if (bb[BOUND_MIN_Y] < minY) minY = bb[BOUND_MIN_Y]
            if (bb[BOUND_MAX_Y] > maxY) maxY = bb[BOUND_MAX_Y]
        }
        if (maxX < 0) {
            regionWidth = 0
            regionHeight = 0
            return false
        }
        regionLeft = minX
        regionTop = minY
        regionWidth = maxX - minX + 1
        regionHeight = maxY - minY + 1
        for (row in 0 until regionHeight) {
            System.arraycopy(delta, (minY + row) * width + minX, regionBuffer, row * regionWidth, regionWidth)
        }
        return true
    }

    /** Memproses baris [y0, y1); batas piksel berubah ditulis ke [bounds] (minX, maxX, minY, maxY; maxX = -1 bila tak ada). */
    private fun quantizeBand(argb: IntArray, y0: Int, y1: Int, toleranceWeighted: Int, dither: Boolean, bounds: IntArray) {
        val unset = transparentIndex
        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        var i = y0 * width
        for (y in y0 until y1) {
            val rowBase = (y and 3) shl 2
            for (x in 0 until width) {
                val p = argb[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val d = if (dither) DITHER[rowBase or (x and 3)] else 0
                val rr = clamp255(r + d)
                val gg = clamp255(g + d)
                val bb = clamp255(b + d)
                val target = lut[((rr shr 3) shl 11) or ((gg shr 2) shl 5) or (bb shr 3)].toInt() and 0xFF
                val cur = canvas[i].toInt() and 0xFF
                var keep = cur == target
                if (!keep && cur != unset) {
                    keep = weightedDistance(r - paletteR[cur], g - paletteG[cur], b - paletteB[cur]) <= toleranceWeighted
                }
                if (keep) {
                    delta[i] = unset.toByte()
                } else {
                    delta[i] = target.toByte()
                    canvas[i] = target.toByte()
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                i++
            }
        }
        bounds[BOUND_MIN_X] = minX
        bounds[BOUND_MAX_X] = maxX
        bounds[BOUND_MIN_Y] = minY
        bounds[BOUND_MAX_Y] = maxY
    }

    /** Tabel warna 5-6-5 bit -> indeks palet terdekat (pusat sel), dihitung sekali. */
    private fun buildLut(): ByteArray {
        val table = ByteArray(LUT_SIZE)
        for (key in 0 until LUT_SIZE) {
            val r = (((key shr 11) and 0x1F) shl 3) or 4
            val g = (((key shr 5) and 0x3F) shl 2) or 2
            val b = ((key and 0x1F) shl 3) or 4
            var bestIdx = 0
            var bestDist = Int.MAX_VALUE
            for (j in paletteR.indices) {
                val dist = weightedDistance(r - paletteR[j], g - paletteG[j], b - paletteB[j])
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = j
                }
            }
            table[key] = bestIdx.toByte()
        }
        return table
    }

    private fun clamp255(v: Int): Int = if (v < 0) 0 else if (v > 255) 255 else v

    private companion object {
        const val LUT_SIZE = 1 shl 16

        /** Jumlah pita paralel maksimum untuk [quantizeParallel] (batas buffer batas pita). */
        const val MAX_BANDS = 8
        const val BOUND_MIN_X = 0
        const val BOUND_MAX_X = 1
        const val BOUND_MIN_Y = 2
        const val BOUND_MAX_Y = 3

        private val BAYER_4X4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

        /**
         * Matriks Bayer 4x4 dipusatkan (-7,5..+7,5) lalu diskalakan 0,7 => offset -5..+5 yang sama untuk R, G, B.
         * Dibangun dgn IntArray(n) { } (bukan map/toIntArray: bytecode inline-nya ditandai SpotBugs BC_BAD_CAST, run #55); `private`
         * agar tak ada pengakses publik yang membocorkan array (MS_EXPOSE_REP, run #55).
         */
        private val DITHER = IntArray(BAYER_4X4.size) { Math.round((BAYER_4X4[it] - 7.5) * 0.7).toInt() }
    }
}

/**
 * Pengendali anggaran ukuran: menaik-turunkan toleransi delta ([level]) selama encoding agar total ukuran file mendekati
 * [targetBytes] dan tidak melewati [hardLimitBytes]. Satu langkah level = toleransi lebih longgar (lebih banyak piksel
 * dianggap tak berubah => frame delta lebih kecil, tetapi lebih banyak "ghosting" tipis).
 *
 * Kontrol: rata-rata bergerak eksponensial ukuran frame delta (frame pertama = keyframe penuh, tak dihitung) dibanding jatah
 * per sisa frame; naik bila rata-rata > jatah, turun bila jauh di bawah. Cooldown mencegah osilasi.
 */
class GifSizeGovernor(
    private val totalFrames: Int,
    private val targetBytes: Long,
    private val hardLimitBytes: Long,
    minLevel: Int = 0,
    startLevel: Int = START_LEVEL
) {
    /** Lantai level (Batch 115, dari [GifQualityProfile]): pengendali tak pernah menurunkan toleransi di bawahnya. */
    private val floorLevel = minLevel.coerceIn(0, MAX_LEVEL)

    /** Indeks ke [TOLERANCES]; makin besar = makin longgar. */
    var level: Int = startLevel.coerceIn(floorLevel, MAX_LEVEL)
        private set

    private var ema = -1.0
    private var cooldown = 0
    private var framesAtMax = 0

    /** Toleransi untuk [GifFrameQuantizer.quantize] pada level sekarang. */
    fun toleranceWeighted(): Int {
        val t = TOLERANCES[level]
        return 3 * t * t
    }

    /** Dipanggil setelah tiap frame ditulis: [framesDone] frame sudah ditulis, [frameBytes] byte frame itu, [totalBytes] total. */
    fun record(framesDone: Int, frameBytes: Long, totalBytes: Long) {
        if (framesDone <= 1) return
        ema = if (ema < 0.0) frameBytes.toDouble() else ema * EMA_KEEP + frameBytes * (1.0 - EMA_KEEP)
        framesAtMax = if (level == MAX_LEVEL) framesAtMax + 1 else 0
        val remaining = totalFrames - framesDone
        if (remaining <= 0) return
        if (cooldown > 0) {
            cooldown--
            return
        }
        val allowed = (targetBytes - totalBytes).toDouble() / remaining
        if (ema > allowed * UP_RATIO && level < MAX_LEVEL) {
            level++
            cooldown = UP_COOLDOWN
        } else if (ema < allowed * DOWN_RATIO && level > floorLevel) {
            level--
            cooldown = DOWN_COOLDOWN
        }
    }

    /** Proyeksi ukuran akhir (byte) bila sisa frame sebesar rata-rata sekarang; null bila belum ada rata-rata. */
    fun projectedTotalBytes(framesDone: Int, totalBytes: Long): Long? {
        if (ema < 0.0) return null
        return totalBytes + (ema * (totalFrames - framesDone).coerceAtLeast(0)).toLong()
    }

    /**
     * True bila toleransi sudah di batas longgar terlama dan proyeksi masih jauh di atas batas keras: melanjutkan sia-sia,
     * pemanggil sebaiknya mengulang dengan resolusi lebih kecil.
     */
    fun isHopeless(framesDone: Int, totalBytes: Long): Boolean {
        if (framesDone < HOPELESS_MIN_FRAMES || level < MAX_LEVEL || framesAtMax < HOPELESS_MIN_AT_MAX) return false
        val projected = projectedTotalBytes(framesDone, totalBytes) ?: return false
        return projected > hardLimitBytes * HOPELESS_RATIO
    }

    companion object {
        /** Jumlah level toleransi (isi [TOLERANCES]). */
        const val LEVEL_COUNT = 12
        const val START_LEVEL = 3
        const val MAX_LEVEL = LEVEL_COUNT - 1

        /** Toleransi euclid RGB per level (derau kamera ~2-6; di atas ~30 ghosting mulai terlihat). */
        private val TOLERANCES = intArrayOf(2, 4, 6, 8, 10, 12, 15, 18, 22, 26, 30, 34)
        private const val EMA_KEEP = 0.85
        private const val UP_RATIO = 1.05
        private const val DOWN_RATIO = 0.55
        private const val UP_COOLDOWN = 3
        private const val DOWN_COOLDOWN = 6
        private const val HOPELESS_MIN_FRAMES = 15
        private const val HOPELESS_MIN_AT_MAX = 10
        private const val HOPELESS_RATIO = 1.08
    }
}
