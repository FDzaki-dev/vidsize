package com.example.videoresizer

import java.io.OutputStream
import java.util.Arrays
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.ln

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
 * - [GifTolerance]: tabel level toleransi delta (level dipilih user lewat [GifQuality]; TETAP selama encoding, Batch 117).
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
 * Pilihan kualitas GIF (Batch 115; Batch 117: level TETAP, tanpa penyesuaian otomatis). Menentukan [level] toleransi delta
 * (indeks [GifTolerance]: makin tinggi = makin banyak piksel dianggap tak berubah = file lebih kecil, lebih banyak "ghosting"),
 * ukuran palet, dan dithering. Encoder memakai level ini APA ADANYA sepanjang proses dan tak pernah menaikkannya demi ukuran
 * file (permintaan user: jangan menurunkan kualitas di bawah pilihan). TINGGI = toleransi terkecil.
 */
enum class GifQuality(
    val label: String,
    val paletteColors: Int,
    val dither: Boolean,
    val level: Int
) {
    TINGGI("Tinggi", 255, true, 0),
    STANDAR("Standar", 255, true, 4),
    RENDAH("Rendah", 127, false, 7)
}

/**
 * Parameter encoder hasil [GifQuality] + pilihan "Kompres" (Batch 115; dirombak Batch 118-120). Persen kompres `p` (10..100;
 * 100 = sama dengan Kompres mati) dipetakan ke tuas lossy yang menjaga kualitas TERLIHAT (diukur: PSNR/SSIM + perbandingan
 * visual terhadap sumber), SEMUANYA ditentukan pilihan user dan TETAP selama encoding (Batch 117):
 * 1. [level] toleransi delta antar frame naik `round(x)` langkah (x = (100 - p) / 10), dijumlah dgn level kualitas;
 * 2. [relaxed] (selalu true bila p < 100): toleransi mengikuti tekstur lokal (area rata diperketat -> tak ada bercak/pita,
 *    area bertekstur dilonggarkan) + perubahan terisolasi yang kecil ditahan ([GifFrameQuantizer.quantize]);
 * 3. [lossyTolerance] (euclid RGB) = batas penggantian indeks pada LZW lossy `min(16, 4 + 4 x)` ([GifStreamWriter.writeFrame]);
 * 4. dithering mati bila p < 100 (pola dither membuat tiap baris unik dan LZW nyaris tak memampatkannya; bercak yang muncul
 *    tanpa dither dicegah oleh [relaxed]); palet dibatasi 255 (p >= 85) / 127 (>= 65) / 63 (>= 35) / 31.
 * Resolusi dan FPS tak pernah disentuh Kompres: keduanya hanya berubah lewat pilihan user.
 */
class GifQualityProfile private constructor(
    val paletteColors: Int,
    val dither: Boolean,
    val level: Int,
    val relaxed: Boolean,
    val lossyTolerance: Int,
    /** Batas jarak terbobot toleransi delta (level pecahan diinterpolasi; sama dgn `GifTolerance.weighted(level)` di kelipatan 10%). */
    val toleranceWeighted: Int
) {
    /** Batas jarak terbobot LZW lossy untuk [GifStreamWriter.writeFrame] (0 = mati). */
    val lossyWeighted: Int get() = GifTolerance.lossyWeighted(lossyTolerance)

    companion object {
        const val MIN_COMPRESS_PERCENT = 10
        const val MAX_COMPRESS_PERCENT = 100

        /** Langkah persen per satuan kekuatan `x` (x = (100 - p) / 10). */
        private const val PERCENT_PER_STEP = 10.0
        private const val EXTRA_LEVELS_PER_STEP = 1.0
        private const val LOSSY_FIRST_STEP = 4.0
        private const val LOSSY_PER_STEP = 4.0
        private const val LOSSY_MAX = 16

        /** Ambang persen (inklusif) -> batas palet; di bawah semuanya 31 (palet kecil + toleransi lebih rendah = kualitas lebih baik pada ukuran sama). */
        private const val PALETTE_255_FROM = 85.0
        private const val PALETTE_127_FROM = 65.0
        private const val PALETTE_63_FROM = 35.0
        private const val PALETTE_MAX = 255
        private const val PALETTE_MIN = 31

        /** [compressPercent] null = Kompres mati; selain itu dijepit ke 10..100 (100 = tanpa kompres tambahan). */
        fun of(quality: GifQuality, compressPercent: Int?): GifQualityProfile =
            build(quality, compressPercent?.toDouble())

        /** Persen pecahan (mode Target ukuran, Batch 123): sama dgn [of] tetapi toleransi disetel halus; 100 = tanpa kompres. */
        fun ofExact(quality: GifQuality, percent: Double): GifQualityProfile = build(quality, percent)

        /**
         * Batas palet KONTINU terhadap persen (Batch 126): interpolasi linear antar titik 255 @ 85, 127 @ 65, 63 @ 35, 31 @ 10 (di atas 85 tetap
         * 255). Dulu bertingkat (255/127/63/31) dan lompatan ukuran ~20% di tiap ambang membuat pencarian Target ukuran tak bisa mendarat dekat
         * target (hasil user: 31,9% -> 12,9 MB tetapi 35,8% -> 15,9 MB).
         */
        fun paletteCap(percent: Double): Int {
            val cap = when {
                percent >= PALETTE_255_FROM -> PALETTE_MAX
                percent >= PALETTE_127_FROM -> lerp(percent, PALETTE_127_FROM, PALETTE_255_FROM, 127, PALETTE_MAX)
                percent >= PALETTE_63_FROM -> lerp(percent, PALETTE_63_FROM, PALETTE_127_FROM, 63, 127)
                else -> lerp(percent, MIN_COMPRESS_PERCENT.toDouble(), PALETTE_63_FROM, 31, 63)
            }
            return cap.coerceIn(PALETTE_MIN, PALETTE_MAX)
        }

        private fun lerp(percent: Double, fromPercent: Double, toPercent: Double, fromValue: Int, toValue: Int): Int =
            Math.round(fromValue + (toValue - fromValue) * (percent - fromPercent) / (toPercent - fromPercent)).toInt()

        private fun build(quality: GifQuality, compressPercent: Double?): GifQualityProfile {
            val percent = compressPercent?.coerceIn(MIN_COMPRESS_PERCENT.toDouble(), MAX_COMPRESS_PERCENT.toDouble())
            if (percent == null || percent >= MAX_COMPRESS_PERCENT) {
                return GifQualityProfile(quality.paletteColors, quality.dither, quality.level, false, 0, GifTolerance.weighted(quality.level))
            }
            val x = (MAX_COMPRESS_PERCENT - percent) / PERCENT_PER_STEP
            val extraLevels = EXTRA_LEVELS_PER_STEP * x
            val lossy = minOf(LOSSY_MAX, Math.round(LOSSY_FIRST_STEP + LOSSY_PER_STEP * x).toInt())
            val paletteCap = paletteCap(percent)
            val levelFraction = (quality.level + extraLevels).coerceAtMost(GifTolerance.MAX_LEVEL.toDouble())
            val level = Math.round(levelFraction).toInt()
            return GifQualityProfile(
                minOf(quality.paletteColors, paletteCap), false, level, true, lossy, GifTolerance.weightedFractional(levelFraction)
            )
        }
    }
}

/**
 * Pemilih persen Kompres untuk mode "Target ukuran" (Batch 121). Ukuran GIF baru diketahui setelah satu encoding penuh, jadi
 * persen dicari dgn sedikit percobaan (maks [MAX_PASSES]) memakai model ln(ukuran) ~ linear terhadap persen: interpolasi sekan dari dua
 * percobaan terdekat ke ukuran bidik, kemiringan bawaan [DEFAULT_SLOPE] (dari ukuran klip uji) bila baru satu percobaan. Tujuan: persen
 * TERTINGGI (kualitas terbaik) yang hasilnya <= target; selalu terjepit di antara persen layak tertinggi dan persen melebihi target
 * terendah yang sudah diketahui (konvergen). Bila 10% pun melebihi target, hasil terbaik = percobaan terkecil dan [reached] false.
 * Resolusi/FPS tak pernah disentuh. 100 = Kompres mati.
 */
class GifSizeTargetSearch(private val targetBytes: Long) {
    /** Satu percobaan encoding: persen Kompres (resolusi 0,1) yang dipakai dan ukuran berkas hasilnya. */
    class Probe(val percent: Double, val bytes: Long)

    private val probes = ArrayList<Probe>()

    /** Jumlah percobaan yang sudah dicatat. */
    val passes: Int get() = probes.size

    /** Catat hasil satu percobaan; mengembalikan [Probe]-nya (dipakai membandingkan dengan [best]). */
    fun record(percent: Double, bytes: Long): Probe {
        val probe = Probe(percent, bytes)
        probes.add(probe)
        return probe
    }

    /** Percobaan terbaik: persen tertinggi dgn ukuran <= target (seri: yang lebih besar); bila tak ada, ukuran terkecil. */
    fun best(): Probe? {
        var bestFeasible: Probe? = null
        var smallest: Probe? = null
        for (probe in probes) {
            if (smallest == null || probe.bytes < smallest.bytes) smallest = probe
            if (probe.bytes <= targetBytes) {
                val current = bestFeasible
                if (current == null || probe.percent > current.percent ||
                    (probe.percent == current.percent && probe.bytes > current.bytes)
                ) {
                    bestFeasible = probe
                }
            }
        }
        return bestFeasible ?: smallest
    }

    /** Ringkasan percobaan untuk UI/log, mis. `70.0% -> 20.4 MB; 47.3% -> 13.6 MB` (satu per percobaan, urut waktu). */
    fun summary(): String {
        val out = StringBuilder()
        for (probe in probes) {
            if (out.isNotEmpty()) out.append("; ")
            out.append(String.format(java.util.Locale.US, "%.1f", probe.percent)).append("% -> ")
                .append(String.format(java.util.Locale.US, "%.1f", probe.bytes / BYTES_PER_MB)).append(" MB")
        }
        return out.toString()
    }

    /** True bila hasil terbaik memenuhi target. */
    val reached: Boolean get() = best()?.let { it.bytes <= targetBytes } ?: false

    /** Persen untuk percobaan berikutnya, atau null bila pencarian selesai. */
    fun nextPercent(): Double? {
        if (probes.isEmpty()) return START_PERCENT
        val best = best() ?: return START_PERCENT
        val feasible = best.bytes <= targetBytes
        var triedMinimum = false
        var lo = MIN_PERCENT - STEP
        for (probe in probes) {
            if (probe.percent <= MIN_PERCENT) triedMinimum = true
            if (probe.bytes <= targetBytes && probe.percent > lo) lo = probe.percent
        }
        val finished = probes.size >= MAX_PASSES ||
            (feasible && (best.percent >= MAX_PERCENT || best.bytes >= targetBytes * CLOSE_ENOUGH)) ||
            (!feasible && triedMinimum)
        if (finished) return null
        // Percobaan terakhir yang diizinkan dan belum ada yang layak: coba kompres maksimum (hasil terbaik yang mungkin).
        if (!feasible && probes.size == MAX_PASSES - 1) return MIN_PERCENT
        var hi = MAX_PERCENT + STEP
        for (probe in probes) {
            if (probe.bytes > targetBytes && probe.percent > lo && probe.percent < hi) hi = probe.percent
        }
        // Tak ada persen di antara persen layak tertinggi dan persen gagal terendah (resolusi 0,1): selesai.
        if (hi - lo < 2 * STEP - EPSILON) return null
        return roundToStep(estimate()).coerceIn(roundToStep(lo + STEP), roundToStep(hi - STEP))
    }

    private fun roundToStep(value: Double): Double = Math.round(value / STEP) * STEP

    private fun estimate(): Double {
        val aim = ln(targetBytes * AIM_FRACTION)
        // Dua percobaan terdekat ke ukuran bidik (jarak di ln(ukuran)): rujukan + pembanding untuk kemiringan.
        var ref: Probe? = null
        var other: Probe? = null
        for (probe in probes) {
            val d = Math.abs(ln(probe.bytes.toDouble()) - aim)
            if (ref == null || d < Math.abs(ln(ref.bytes.toDouble()) - aim)) {
                other = ref
                ref = probe
            } else if (other == null || d < Math.abs(ln(other.bytes.toDouble()) - aim)) {
                other = probe
            }
        }
        val anchor = ref ?: return START_PERCENT
        var slope = DEFAULT_SLOPE
        if (other != null && other.percent != anchor.percent) {
            val measured = (ln(anchor.bytes.toDouble()) - ln(other.bytes.toDouble())) / (anchor.percent - other.percent)
            if (measured in MIN_SLOPE..MAX_SLOPE) slope = measured
        }
        return (anchor.percent + (aim - ln(anchor.bytes.toDouble())) / slope).coerceIn(MIN_PERCENT, MAX_PERCENT)
    }

    companion object {
        /** Percobaan terbanyak (tiap percobaan = satu encoding penuh). */
        const val MAX_PASSES = 5
        const val START_PERCENT = 70.0
        const val MIN_PERCENT = GifQualityProfile.MIN_COMPRESS_PERCENT.toDouble()
        const val MAX_PERCENT = GifQualityProfile.MAX_COMPRESS_PERCENT.toDouble()

        /** Resolusi persen yang dicari. */
        private const val STEP = 0.1
        private const val EPSILON = 1e-9

        /** Hasil layak berukuran >= bagian ini dari target dianggap cukup dekat (berhenti lebih awal; Batch 123: 85% -> 96%). */
        private const val CLOSE_ENOUGH = 0.96

        /** Bidik sedikit di bawah target supaya galat model tak membuat percobaan berikutnya melampaui target. */
        private const val AIM_FRACTION = 0.985

        /** Kemiringan ln(ukuran) per poin persen (klip uji: 0,010 - 0,036; klip user v125: 0,012 - 0,013); batas kewajaran kemiringan terukur. */
        private const val DEFAULT_SLOPE = 0.013
        private const val MIN_SLOPE = 0.004
        private const val MAX_SLOPE = 0.2
        private const val BYTES_PER_MB = 1_000_000.0
    }
}

/**
 * Rencana satu percobaan mode Target ukuran (Batch 125): "persen maya" v (10..100) yang dicari [GifSizeTargetSearch] dipetakan ke persen
 * Kompres nyata + skala lebar. Di atas [SHRINK_FROM] hanya Kompres yang bergerak (resolusi utuh). Bila [allowShrink] dan v < [SHRINK_FROM],
 * Kompres dikunci di [SHRINK_FROM] dan resolusi mengecil linear sampai [MIN_SCALE] pada v = 10: kompres jauh di bawah ~30% merusak gambar
 * lebih parah daripada resolusi sedikit lebih kecil, dan hanya inilah cara mencapai target pada klip yang berat. Tanpa [allowShrink],
 * v < [SHRINK_FROM] tetap persen Kompres biasa dan resolusi tak pernah disentuh.
 */
class GifTargetPlan private constructor(val compressPercent: Double, val widthScale: Double) {
    companion object {
        const val SHRINK_FROM = 30.0
        const val MIN_SCALE = 0.6

        fun of(virtualPercent: Double, allowShrink: Boolean): GifTargetPlan {
            if (!allowShrink || virtualPercent >= SHRINK_FROM) return GifTargetPlan(virtualPercent, 1.0)
            val t = ((SHRINK_FROM - virtualPercent) / (SHRINK_FROM - GifSizeTargetSearch.MIN_PERCENT)).coerceIn(0.0, 1.0)
            return GifTargetPlan(SHRINK_FROM, 1.0 - t * (1.0 - MIN_SCALE))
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

    // Warna palet untuk LZW lossy (Batch 118): tetangga warna per indeks dihitung SEKALI per (batas, indeks transparan).
    private val paletteR = IntArray(palette.size) { (palette[it] shr 16) and 0xFF }
    private val paletteG = IntArray(palette.size) { (palette[it] shr 8) and 0xFF }
    private val paletteB = IntArray(palette.size) { palette[it] and 0xFF }
    private val neighborStart = IntArray(palette.size + 1)
    private var neighborIndex = IntArray(0)
    private var neighborsFor = -1L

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
     *
     * [lossyWeighted] > 0 (Batch 118) = LZW lossy: bila pasangan (awalan, piksel) belum ada di kamus, piksel boleh diganti indeks
     * lain yang warnanya berjarak terbobot <= [lossyWeighted] dari warna aslinya JIKA pasangan itu SUDAH ada di kamus (rangkaian
     * cocok makin panjang -> kode lebih sedikit). Indeks transparan tak pernah diganti/dipakai pengganti. [pixels] DIUBAH di
     * tempat (indeks pengganti) agar pemanggil bisa menyelaraskan kanvasnya dgn yang benar-benar ditampilkan. 0 = LZW baku.
     */
    fun writeFrame(
        pixels: ByteArray,
        left: Int,
        top: Int,
        frameWidth: Int,
        frameHeight: Int,
        delayCentiseconds: Int,
        transparentIndex: Int = -1,
        lossyWeighted: Int = 0
    ) {
        require(left >= 0 && top >= 0 && frameWidth > 0 && frameHeight > 0) { "frame rect must be positive" }
        require(left + frameWidth <= width && top + frameHeight <= height) { "frame rect exceeds the logical screen" }
        require(pixels.size >= frameWidth * frameHeight) { "pixel buffer smaller than frame rect" }
        writeGraphicControlExtension(delayCentiseconds, transparentIndex)
        writeImageDescriptor(left, top, frameWidth, frameHeight)
        writeLzwImageData(pixels, frameWidth * frameHeight, lossyWeighted, transparentIndex)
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
    private fun writeLzwImageData(pixels: ByteArray, pixelCount: Int, lossyWeighted: Int, transparentIndex: Int) {
        val lossy = lossyWeighted > 0
        if (lossy) prepareNeighbors(lossyWeighted, transparentIndex)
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
                if (lossy && k < neighborStart.size - 1) {
                    var swapped = -1
                    var swappedCode = -1
                    var n = neighborStart[k]
                    val end = neighborStart[k + 1]
                    while (n < end) {
                        val candidate = neighborIndex[n]
                        val code = findCode((prefixCode shl 8) or candidate)
                        if (code >= 0) {
                            swapped = candidate
                            swappedCode = code
                            break
                        }
                        n++
                    }
                    if (swapped >= 0) {
                        pixels[i] = swapped.toByte()
                        prefixCode = swappedCode
                        continue
                    }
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

    /** Kode kamus untuk [key] (awalan shl 8 or piksel) atau -1 bila belum ada; tidak mengubah tabel. */
    private fun findCode(key: Int): Int {
        var slot = (key * HASH_MULTIPLIER) ushr (32 - HASH_BITS)
        while (true) {
            val stored = hashKeys[slot]
            if (stored == key) return hashValues[slot]
            if (stored < 0) return -1
            slot = (slot + 1) and (HASH_SIZE - 1)
        }
    }

    /**
     * Daftar tetangga warna per indeks (terdekat dulu, maks [MAX_NEIGHBORS]) untuk LZW lossy: indeks lain yang jarak terbobotnya
     * <= [threshold]. Indeks transparan tak punya tetangga dan bukan tetangga siapa pun. Dihitung ulang hanya bila parameter berubah.
     */
    private fun prepareNeighbors(threshold: Int, transparentIndex: Int) {
        val signature = (threshold.toLong() shl 32) or (transparentIndex + 1).toLong()
        if (signature == neighborsFor) return
        val size = paletteR.size
        val collected = ArrayList<Int>()
        val order = ArrayList<Pair<Int, Int>>()
        for (i in 0 until size) {
            neighborStart[i] = collected.size
            if (i != transparentIndex) {
                order.clear()
                for (j in 0 until size) {
                    if (j == i || j == transparentIndex) continue
                    val d = weightedDistance(paletteR[i] - paletteR[j], paletteG[i] - paletteG[j], paletteB[i] - paletteB[j])
                    if (d <= threshold) order.add(Pair(d, j))
                }
                order.sortWith(compareBy({ it.first }, { it.second }))
                for (n in 0 until minOf(MAX_NEIGHBORS, order.size)) collected.add(order[n].second)
            }
        }
        neighborStart[size] = collected.size
        neighborIndex = IntArray(collected.size) { collected[it] }
        neighborsFor = signature
    }

    private companion object {
        /** Batas tetangga warna yang dicoba per piksel pada LZW lossy (menjaga biaya per kode tetap kecil). */
        const val MAX_NEIGHBORS = 8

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
    fun writeRegion(writer: GifStreamWriter, delayCentiseconds: Int, lossyWeighted: Int = 0) {
        writer.writeFrame(regionBuffer, regionLeft, regionTop, regionWidth, regionHeight, delayCentiseconds, transparentIndex, lossyWeighted)
        if (lossyWeighted > 0) {
            // LZW lossy mengganti sebagian indeks di regionBuffer: selaraskan kanvas dgn yang BENAR-BENAR tampil (keputusan
            // "tak berubah" frame berikutnya dibandingkan terhadap warna yang tampil, jadi galat tak menumpuk).
            for (y in 0 until regionHeight) {
                val src = y * regionWidth
                val dst = (regionTop + y) * width + regionLeft
                for (x in 0 until regionWidth) {
                    val v = regionBuffer[src + x]
                    if ((v.toInt() and 0xFF) != transparentIndex) canvas[dst + x] = v
                }
            }
        }
    }

    /**
     * Memetakan [argb] (width*height piksel) ke indeks, memperbarui kanvas, dan mengisi buffer area berubah.
     *
     * @param toleranceWeighted batas [weightedDistance] antara warna asli dan warna kanvas agar piksel dianggap tak berubah
     *        (0 = hanya indeks yang sama persis); lihat [GifTolerance.weighted].
     * @param relaxed mode longgar (Kompres, Batch 118-119): toleransi diskalakan oleh keaktifan tekstur sumber (0,55x rata .. 1,5x
     *        bertekstur) dan perubahan TERISOLASI yang jaraknya <= 1,8x toleransi ditahan; hasil paralel tetap == berurutan.
     * @return false bila tidak ada piksel yang berubah (region tak valid); true bila ada.
     */
    fun quantize(argb: IntArray, toleranceWeighted: Int, dither: Boolean = true, relaxed: Boolean = false): Boolean =
        quantizeParallel(argb, toleranceWeighted, dither, null, 1, relaxed)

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
        bands: Int,
        relaxed: Boolean = false
    ): Boolean {
        require(argb.size >= width * height) { "argb smaller than width*height" }
        val bandCount = if (executor == null) 1 else bands.coerceIn(1, minOf(MAX_BANDS, height))
        if (bandCount <= 1 || executor == null) {
            quantizeBand(argb, 0, height, toleranceWeighted, dither, relaxed, bandBounds[0])
        } else {
            val tasks = ArrayList<Callable<Unit>>(bandCount)
            for (b in 0 until bandCount) {
                val y0 = height * b / bandCount
                val y1 = height * (b + 1) / bandCount
                val bounds = bandBounds[b]
                tasks.add(Callable { quantizeBand(argb, y0, y1, toleranceWeighted, dither, relaxed, bounds) })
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
    private fun quantizeBand(argb: IntArray, y0: Int, y1: Int, toleranceWeighted: Int, dither: Boolean, relaxed: Boolean, bounds: IntArray) {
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
                    val dist = weightedDistance(r - paletteR[cur], g - paletteG[cur], b - paletteB[cur])
                    // Mode longgar (Kompres, Batch 118): toleransi mengikuti keaktifan tekstur lokal (area rata diperketat agar tak
                    // ada bercak/pita, area bertekstur dilonggarkan karena galat tak terlihat) dari piksel SUMBER (tak berubah antar
                    // pita => hasil paralel == berurutan).
                    val tol = if (relaxed) maskedTolerance(argb, i, x, y, toleranceWeighted) else toleranceWeighted
                    keep = dist <= tol
                    if (relaxed && !keep && dist <= tol * ISOLATED_NUM / ISOLATED_DEN && x > 0 && x < width - 1 &&
                        (delta[i - 1].toInt() and 0xFF) == unset && staysWithin(argb[i + 1], canvas[i + 1], tol)
                    ) {
                        // Perubahan TERISOLASI (kiri ditahan, kanan akan ditahan) dan kecil: ditahan juga, sehingga barisan
                        // transparan tak terpotong satu piksel (hanya baris yang sama => pita tetap bebas).
                        keep = true
                    }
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

    /** Toleransi [base] diskalakan oleh keaktifan tekstur piksel ke-[i] (selisih ke kanan + bawah pada piksel sumber). */
    private fun maskedTolerance(argb: IntArray, i: Int, x: Int, y: Int, base: Int): Int {
        val p = argb[i]
        var act = 0
        if (x < width - 1) act += channelDifference(p, argb[i + 1])
        if (y < height - 1) act += channelDifference(p, argb[i + width])
        val index = if (act > MASK_ACTIVITY_MAX) MASK_ACTIVITY_MAX else act
        return (base.toLong() * MASK_SCALE[index] shr MASK_SHIFT).toInt()
    }

    private fun channelDifference(a: Int, b: Int): Int =
        Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
            Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) +
            Math.abs((a and 0xFF) - (b and 0xFF))

    /** True bila warna asli [argbPixel] masih dalam [toleranceWeighted] terhadap warna kanvas [canvasIndex] (bukan piksel belum tergambar). */
    private fun staysWithin(argbPixel: Int, canvasIndex: Byte, toleranceWeighted: Int): Boolean {
        val c = canvasIndex.toInt() and 0xFF
        if (c == transparentIndex) return false
        return weightedDistance(
            ((argbPixel shr 16) and 0xFF) - paletteR[c],
            ((argbPixel shr 8) and 0xFF) - paletteG[c],
            (argbPixel and 0xFF) - paletteB[c]
        ) <= toleranceWeighted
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

        /** Keaktifan tekstur (jumlah selisih kanal ke kanan + bawah) dijepit ke 0..40; skala toleransi 0,55 (rata) .. 1,50 (bertekstur). */
        const val MASK_ACTIVITY_MAX = 40
        const val MASK_SHIFT = 8
        private const val MASK_SCALE_FLAT = 0.55
        private const val MASK_SCALE_RANGE = 0.95

        /** Pengali toleransi TERBOBOT (jarak kuadrat) per keaktifan, titik tetap 8 bit: (0,55 + 0,95 a/40)^2 * 256. */
        private val MASK_SCALE = IntArray(MASK_ACTIVITY_MAX + 1) {
            val scale = MASK_SCALE_FLAT + MASK_SCALE_RANGE * it / MASK_ACTIVITY_MAX
            Math.round(scale * scale * (1 shl MASK_SHIFT)).toInt()
        }

        /** Perubahan terisolasi ditahan bila jaraknya <= toleransi * 13/4 (= (1,8)^2 dalam jarak kuadrat). */
        const val ISOLATED_NUM = 13
        const val ISOLATED_DEN = 4
    }
}

/**
 * Tabel toleransi delta (Batch 117; menggantikan `GifSizeGovernor` yang menaik-turunkan level otomatis demi batas ukuran 13 MB).
 * Satu langkah level = toleransi lebih longgar (lebih banyak piksel dianggap tak berubah => frame delta lebih kecil, tetapi lebih
 * banyak "ghosting" tipis). Level dipilih user lewat [GifQuality]/[GifQualityProfile] dan tidak berubah selama encoding.
 */
object GifTolerance {
    /** Jumlah level toleransi (isi [TOLERANCES]). */
    const val LEVEL_COUNT = 16
    const val MAX_LEVEL = LEVEL_COUNT - 1

    /**
     * Toleransi euclid RGB per level (derau kamera ~2-6; di atas ~30 ghosting mulai terlihat). Level 12-15 (Batch 118) hanya
     * dicapai lewat Kompres kuat atau Kualitas Rendah + Kompres; ghosting jelas = harga yang dipilih user.
     */
    private val TOLERANCES = intArrayOf(2, 4, 6, 8, 10, 12, 15, 18, 22, 26, 30, 34, 40, 46, 52, 60)

    /** Toleransi terbobot (3 x euclid^2) untuk [GifFrameQuantizer.quantize]; [level] dijepit ke 0..[MAX_LEVEL]. */
    fun weighted(level: Int): Int {
        val t = TOLERANCES[level.coerceIn(0, MAX_LEVEL)]
        return 3 * t * t
    }

    /**
     * Seperti [weighted] tetapi untuk level PECAHAN (Batch 123): interpolasi linear toleransi euclid antara dua level bertetangga,
     * sehingga kekuatan Kompres bisa disetel halus (mode Target ukuran mendekati target tanpa lompatan per level).
     */
    fun weightedFractional(level: Double): Int {
        val clamped = level.coerceIn(0.0, MAX_LEVEL.toDouble())
        val low = clamped.toInt().coerceAtMost(MAX_LEVEL)
        val high = (low + 1).coerceAtMost(MAX_LEVEL)
        val t = TOLERANCES[low] + (TOLERANCES[high] - TOLERANCES[low]) * (clamped - low)
        return Math.round(3 * t * t).toInt()
    }

    /** Batas jarak terbobot LZW lossy untuk selisih euclid [euclid] (<= 0 -> 0 = mati). */
    fun lossyWeighted(euclid: Int): Int = if (euclid <= 0) 0 else 3 * euclid * euclid
}
