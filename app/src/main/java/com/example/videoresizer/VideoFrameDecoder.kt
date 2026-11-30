package com.example.videoresizer

import android.content.Context
import android.graphics.ImageFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.ByteBuffer

/**
 * Penerima frame hasil decode sekuensial ([VideoFrameDecoder.decode]).
 *
 * [index] = indeks target waktu (0 sampai jumlah target - 1, berurutan). [pixels] = buffer ARGB (dari penyedia buffer pemanggil)
 * untuk frame baru; null + [repeat] true = frame yang sama dgn target sebelumnya (tak perlu diproses ulang); null + [repeat] false
 * = frame hilang/gagal. Mengembalikan false = hentikan decode.
 */
fun interface DecodedFrameSink {
    fun onFrame(index: Int, pixels: IntArray?, repeat: Boolean): Boolean
}

/**
 * Penunjuk target waktu untuk decode sekuensial (Batch 115). Semantik = "frame yang SEDANG tampil pada waktu t": target t dilayani
 * frame terakhir ber-pts <= t + [toleranceUs] (toleransi menyerap pembulatan milidetik target, mis. 33,333 ms -> 33 ms, supaya
 * target tidak jatuh satu frame terlalu awal). Murni (tanpa Android), diuji JVM.
 */
class FrameTargetCursor(targetsUs: LongArray, private val toleranceUs: Long) {
    /** Salinan privat: array milik pemanggil tak tersimpan/terbagi (SpotBugs EI_EXPOSE_REP2, run #58). */
    private val targets: LongArray = targetsUs.copyOf()

    /** Indeks target berikutnya yang belum dilayani. */
    var next: Int = 0
        private set

    val remaining: Int
        get() = targets.size - next

    val done: Boolean
        get() = next >= targets.size

    /** Jumlah target (mulai dari [next]) yang dilayani frame SEBELUMNYA ketika frame ber-pts [arrivingPts] tiba. */
    fun dueBefore(arrivingPts: Long): Int {
        var n = 0
        while (next + n < targets.size && targets[next + n] + toleranceUs < arrivingPts) n++
        return n
    }

    fun advance() {
        next++
    }

    companion object {
        /**
         * Simulasi murni pemilihan frame: untuk tiap target, indeks (dalam [framePts], menaik) frame yang dipakai. Dipakai tes agar
         * logika pemilihan terkunci tanpa MediaCodec; loop decoder memakai [FrameTargetCursor] yang sama.
         */
        fun simulate(framePts: LongArray, targetsUs: LongArray, toleranceUs: Long): IntArray {
            val cursor = FrameTargetCursor(targetsUs, toleranceUs)
            val chosen = IntArray(targetsUs.size)
            for (f in 1 until framePts.size) {
                val due = cursor.dueBefore(framePts[f])
                for (k in 0 until due) {
                    chosen[cursor.next] = f - 1
                    cursor.advance()
                }
            }
            while (!cursor.done) {
                chosen[cursor.next] = framePts.size - 1
                cursor.advance()
            }
            return chosen
        }
    }
}

/** Salinan plane YUV_420_888 satu frame (array biasa, bukan ByteBuffer langsung: akses indeks jauh lebih cepat) + stride + area crop. */
class YuvPlanes {
    // @JvmField: penampung buffer yang DISENGAJA mutabel dan dipakai ulang tiap frame (jalur panas); tanpa getter/setter yang
    // "membocorkan" array (SpotBugs EI_EXPOSE_REP/REP2, run #58). Satu pemilik (decoder), tak dibagikan lintas thread.
    @JvmField var y: ByteArray = ByteArray(0)
    @JvmField var u: ByteArray = ByteArray(0)
    @JvmField var v: ByteArray = ByteArray(0)
    var yRowStride: Int = 0
    var yPixelStride: Int = 1
    var uRowStride: Int = 0
    var uPixelStride: Int = 1
    var vRowStride: Int = 0
    var vPixelStride: Int = 1
    var cropLeft: Int = 0
    var cropTop: Int = 0
    var cropWidth: Int = 0
    var cropHeight: Int = 0
    var ptsUs: Long = 0L
}

/**
 * Konversi YUV 4:2:0 -> ARGB dengan penskalaan + rotasi sekaligus (Batch 115; murni, tanpa Android, diuji JVM).
 *
 * Keluaran = SELURUH area crop frame diregangkan (stretch) tepat ke [outWidth] x [outHeight] pada orientasi tampil (rotasi searah
 * jarum jam yang harus diterapkan untuk menampilkan tegak, sama dgn `METADATA_KEY_VIDEO_ROTATION`): tanpa crop, tanpa pita hitam,
 * skala x/y masing-masing mengikuti rasio keluaran. Tiap piksel keluaran = rata-rata 2x2 sampel Y (kotak filter murah yang cukup
 * untuk pengecilan sampai ~2x) dan satu sampel kroma di tengahnya.
 */
object YuvFrameMath {
    /** Nilai mentah `MediaFormat.KEY_COLOR_STANDARD` / `KEY_COLOR_RANGE` (sama dgn konstanta MediaFormat). */
    const val MEDIA_STANDARD_BT709 = 1
    const val MEDIA_STANDARD_BT601_PAL = 2
    const val MEDIA_STANDARD_BT601_NTSC = 4
    const val MEDIA_STANDARD_BT2020 = 6
    const val MEDIA_RANGE_FULL = 1

    private const val FIXED_SHIFT = 16
    private const val FIXED_ONE = 1 shl FIXED_SHIFT
    private const val FIXED_HALF = FIXED_ONE shr 1
    private const val CHROMA_MID = 128
    private const val LIMITED_Y_OFFSET = 16
    private const val LIMITED_Y_SCALE = 255.0 / 219.0
    private const val LIMITED_C_SCALE = 255.0 / 224.0
    private const val SD_MAX_WIDTH = 720
    private const val SD_MAX_HEIGHT = 576
    private const val SAMPLE_LOW = 0.25
    private const val SAMPLE_HIGH = 0.75

    /** Koefisien luma (Kr, Kb) tiap standar warna. */
    private const val KR_601 = 0.299
    private const val KB_601 = 0.114
    private const val KR_709 = 0.2126
    private const val KB_709 = 0.0722
    private const val KR_2020 = 0.2627
    private const val KB_2020 = 0.0593

    /**
     * Standar warna yang dipakai: nilai [mediaStandard] bila dikenal; bila tak ditentukan, aturan bawaan Android (BT.709 untuk
     * HD = lebar > 720 atau tinggi > 576, selain itu BT.601).
     */
    fun resolveStandard(mediaStandard: Int, width: Int, height: Int): Int = when (mediaStandard) {
        MEDIA_STANDARD_BT709, MEDIA_STANDARD_BT601_PAL, MEDIA_STANDARD_BT601_NTSC, MEDIA_STANDARD_BT2020 -> mediaStandard
        else -> if (width > SD_MAX_WIDTH || height > SD_MAX_HEIGHT) MEDIA_STANDARD_BT709 else MEDIA_STANDARD_BT601_NTSC
    }

    /**
     * Mengisi [out] (minimal outWidth*outHeight, ARGB 0xFFRRGGBB, baris demi baris) dari [p].
     *
     * @param standard salah satu `MEDIA_STANDARD_*` (hasil [resolveStandard]).
     * @param fullRange true = rentang penuh 0..255; false = terbatas (Y 16..235, C 16..240).
     */
    fun convert(
        p: YuvPlanes,
        rotation: Int,
        standard: Int,
        fullRange: Boolean,
        out: IntArray,
        outWidth: Int,
        outHeight: Int
    ) {
        require(outWidth > 0 && outHeight > 0) { "ukuran keluaran harus positif" }
        require(out.size >= outWidth * outHeight) { "buffer keluaran terlalu kecil" }
        val cw = p.cropWidth
        val ch = p.cropHeight
        require(cw > 0 && ch > 0) { "area crop kosong" }
        val rot = ((rotation % 360) + 360) % 360
        val swap = rot == 90 || rot == 270
        // X tampil -> sumbu sumber (X bila tak ditukar, selain itu Y); dibalik untuk rotasi 90 dan 180.
        // Y tampil -> sumbu sumber (Y bila tak ditukar, selain itu X); dibalik untuk rotasi 180 dan 270.
        val colSpan = if (swap) ch else cw
        val rowSpan = if (swap) cw else ch
        val colFlip = rot == 90 || rot == 180
        val rowFlip = rot == 180 || rot == 270
        val colA = axisTable(outWidth, colSpan, colFlip, SAMPLE_LOW)
        val colB = axisTable(outWidth, colSpan, colFlip, SAMPLE_HIGH)
        val rowA = axisTable(outHeight, rowSpan, rowFlip, SAMPLE_LOW)
        val rowB = axisTable(outHeight, rowSpan, rowFlip, SAMPLE_HIGH)

        val kr: Double
        val kb: Double
        when (standard) {
            MEDIA_STANDARD_BT709 -> { kr = KR_709; kb = KB_709 }
            MEDIA_STANDARD_BT2020 -> { kr = KR_2020; kb = KB_2020 }
            else -> { kr = KR_601; kb = KB_601 }
        }
        val kg = 1.0 - kr - kb
        val yScale = if (fullRange) 1.0 else LIMITED_Y_SCALE
        val cScale = if (fullRange) 1.0 else LIMITED_C_SCALE
        val yOffset = if (fullRange) 0 else LIMITED_Y_OFFSET
        val yMul = fixed(yScale)
        val rV = fixed(2.0 * (1.0 - kr) * cScale)
        val bU = fixed(2.0 * (1.0 - kb) * cScale)
        val gU = fixed(2.0 * kb * (1.0 - kb) / kg * cScale)
        val gV = fixed(2.0 * kr * (1.0 - kr) / kg * cScale)

        val yPlane = p.y
        val uPlane = p.u
        val vPlane = p.v
        var o = 0
        for (oy in 0 until outHeight) {
            val rA = rowA[oy]
            val rB = rowB[oy]
            for (ox in 0 until outWidth) {
                val cA = colA[ox]
                val cB = colB[ox]
                val xa: Int
                val xb: Int
                val ya: Int
                val yb: Int
                if (swap) {
                    xa = rA; xb = rB; ya = cA; yb = cB
                } else {
                    xa = cA; xb = cB; ya = rA; yb = rB
                }
                val rowOffA = (p.cropTop + ya) * p.yRowStride
                val rowOffB = (p.cropTop + yb) * p.yRowStride
                val colOffA = (p.cropLeft + xa) * p.yPixelStride
                val colOffB = (p.cropLeft + xb) * p.yPixelStride
                val ySum = (yPlane[rowOffA + colOffA].toInt() and 0xFF) +
                    (yPlane[rowOffA + colOffB].toInt() and 0xFF) +
                    (yPlane[rowOffB + colOffA].toInt() and 0xFF) +
                    (yPlane[rowOffB + colOffB].toInt() and 0xFF)
                val luma = (ySum + 2) shr 2
                val chromaX = (p.cropLeft + ((xa + xb) shr 1)) shr 1
                val chromaY = (p.cropTop + ((ya + yb) shr 1)) shr 1
                val uv = (uPlane[chromaY * p.uRowStride + chromaX * p.uPixelStride].toInt() and 0xFF) - CHROMA_MID
                val vv = (vPlane[chromaY * p.vRowStride + chromaX * p.vPixelStride].toInt() and 0xFF) - CHROMA_MID
                val yy = (luma - yOffset) * yMul
                val r = clamp((yy + rV * vv + FIXED_HALF) shr FIXED_SHIFT)
                val g = clamp((yy - gU * uv - gV * vv + FIXED_HALF) shr FIXED_SHIFT)
                val b = clamp((yy + bU * uv + FIXED_HALF) shr FIXED_SHIFT)
                out[o++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    /** Tabel koordinat sumber (0 until [span]) untuk tiap posisi keluaran [0, length) pada posisi sub-piksel [subSample]. */
    private fun axisTable(length: Int, span: Int, flip: Boolean, subSample: Double): IntArray = IntArray(length) { o ->
        var fraction = (o + subSample) / length
        if (flip) fraction = 1.0 - fraction
        (fraction * span).toInt().coerceIn(0, span - 1)
    }

    private fun fixed(d: Double): Int = Math.round(d * FIXED_ONE).toInt()

    private fun clamp(v: Int): Int = if (v < 0) 0 else if (v > 255) 255 else v
}

/**
 * Pembanding kasar dua frame ARGB berukuran sama (Batch 115; murni, diuji JVM). Dipakai sebagai gerbang keamanan: frame hasil
 * decode sekuensial harus "mirip" dgn frame referensi `MediaMetadataRetriever` pada waktu yang sama, kalau tidak jalur cepat
 * ditolak (menangkap galat besar: kanal tertukar, rotasi/flip salah, stride salah, regangan salah). Perbedaan kecil (satu frame
 * waktu, pembulatan warna) sengaja diabaikan lewat rata-rata blok.
 */
object FrameCompare {
    private const val GRID = 8
    private const val SAMPLES_PER_BLOCK_AXIS = 8

    /** Rata-rata |selisih| (skala 0..255) antara rata-rata warna tiap blok GRID x GRID, dihitung rata atas kanal R, G, B. */
    fun meanBlockDifference(a: IntArray, b: IntArray, width: Int, height: Int): Double {
        require(width > 0 && height > 0) { "ukuran harus positif" }
        require(a.size >= width * height && b.size >= width * height) { "buffer terlalu kecil" }
        var total = 0.0
        var blocks = 0
        for (gy in 0 until GRID) {
            val y0 = height * gy / GRID
            val y1 = height * (gy + 1) / GRID
            for (gx in 0 until GRID) {
                val x0 = width * gx / GRID
                val x1 = width * (gx + 1) / GRID
                if (x1 <= x0 || y1 <= y0) continue
                val stepX = maxOf(1, (x1 - x0) / SAMPLES_PER_BLOCK_AXIS)
                val stepY = maxOf(1, (y1 - y0) / SAMPLES_PER_BLOCK_AXIS)
                var count = 0
                var ar = 0L
                var ag = 0L
                var ab = 0L
                var br = 0L
                var bg = 0L
                var bb = 0L
                var y = y0
                while (y < y1) {
                    var x = x0
                    while (x < x1) {
                        val pa = a[y * width + x]
                        val pb = b[y * width + x]
                        ar += (pa shr 16) and 0xFF
                        ag += (pa shr 8) and 0xFF
                        ab += pa and 0xFF
                        br += (pb shr 16) and 0xFF
                        bg += (pb shr 8) and 0xFF
                        bb += pb and 0xFF
                        count++
                        x += stepX
                    }
                    y += stepY
                }
                total += (Math.abs(ar - br) + Math.abs(ag - bg) + Math.abs(ab - bb)).toDouble() / (3.0 * count)
                blocks++
            }
        }
        return if (blocks == 0) 0.0 else total / blocks
    }
}

/**
 * Decode video SEKUENSIAL via [MediaExtractor] + [MediaCodec] (Batch 115), pengganti `getScaledFrameAtTime` per frame yang
 * memulai pencarian + decode dari keyframe tiap frame (kerja berulang ~separuh ukuran GOP per frame).
 *
 * Satu kali seek ke target pertama, lalu decode maju; tiap target waktu dilayani frame yang sedang tampil pada waktu itu
 * ([FrameTargetCursor]). Frame dikonversi/diregangkan ke ukuran keluaran HANYA bila dibutuhkan target ([YuvFrameMath]); frame
 * yang tak dipilih tak pernah dikonversi. Mesin ini sengaja KONSERVATIF: HDR, format Image bukan YUV_420_888, atau galat apa pun
 * -> [Outcome.Unsupported]/[Outcome.Failed] dan pemanggil jatuh ke jalur lama (`MediaMetadataRetriever`) untuk sisa target.
 *
 * Mandiri (tanpa dependensi ke berkas proyek lain). Panggil dari thread latar; fungsi memblokir sampai selesai.
 */
object VideoFrameDecoder {

    sealed class Outcome {
        object Completed : Outcome()

        object Aborted : Outcome()

        /** Jalur cepat tak bisa dipakai; [emitted] target sudah dilayani sebelumnya. */
        class Unsupported(val emitted: Int, val reason: String) : Outcome()

        /** Galat saat decode; [emitted] target sudah dilayani sebelumnya. */
        class Failed(val emitted: Int, cause: Throwable) : Outcome() {
            /** Stacktrace MENTAH penyebab sebagai teks: objek Throwable mutabel tak disimpan/dibocorkan (SpotBugs EI_EXPOSE_REP). */
            val rawStackTrace: String = StringWriter().also { cause.printStackTrace(PrintWriter(it)) }.toString()
        }
    }

    /** Toleransi pemilihan frame (lihat [FrameTargetCursor]): menyerap pembulatan milidetik target. */
    private const val TOLERANCE_US = 4_000L

    private const val DEQUEUE_TIMEOUT_US = 10_000L

    /** Ronde berturut-turut tanpa kemajuan (tak ada input diterima / output keluar) sebelum menyerah (~6 dtk). */
    private const val MAX_IDLE_ROUNDS = 300

    /** Input terus disuapkan sampai pts melewati target terakhir sebesar ini (urutan reorder + frame pemicu). */
    private const val FEED_MARGIN_US = 1_000_000L

    /**
     * Decode [uri] dan melayani [targetsUs] (menaik, mikrodetik pada garis waktu video) ke [sink]. [rotation] = derajat searah
     * jarum jam untuk tampil tegak. [bufferProvider] memberi buffer ARGB keluaran (null = hentikan); [isCancelled] dicek tiap ronde.
     */
    @Suppress("TooGenericExceptionCaught") // jalur cepat WAJIB terisolasi: galat MediaCodec apa pun harus jatuh ke jalur lama, bukan menjatuhkan app
    fun decode(
        context: Context,
        uri: Uri,
        targetsUs: LongArray,
        outWidth: Int,
        outHeight: Int,
        rotation: Int,
        isCancelled: () -> Boolean,
        bufferProvider: () -> IntArray?,
        sink: DecodedFrameSink
    ): Outcome {
        if (targetsUs.isEmpty()) return Outcome.Completed
        val cursor = FrameTargetCursor(targetsUs, TOLERANCE_US)
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = findVideoTrack(extractor)
            if (track < 0) return Outcome.Unsupported(0, "tidak ada trek video")
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return Outcome.Unsupported(0, "MIME trek kosong")
            if (isHdr(format)) return Outcome.Unsupported(0, "HDR (transfer ST2084/HLG)")
            extractor.selectTrack(track)
            extractor.seekTo(targetsUs[0], MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            decoder.configure(format, null, null, 0)
            decoder.start()
            return DecodePump(
                decoder, extractor, format, cursor, targetsUs, outWidth, outHeight, rotation, isCancelled, bufferProvider, sink
            ).run()
        } catch (e: Exception) {
            return Outcome.Failed(cursor.next, e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun findVideoTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) return i
        }
        return -1
    }

    private fun isHdr(format: MediaFormat): Boolean {
        if (!format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) return false
        val transfer = format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
        return transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG
    }

    /** Satu sesi decode: loop input/output [MediaCodec], salin plane frame, dan melayani target lewat [FrameTargetCursor]. */
    private class DecodePump(
        private val codec: MediaCodec,
        private val extractor: MediaExtractor,
        inputFormat: MediaFormat,
        private val cursor: FrameTargetCursor,
        private val targetsUs: LongArray,
        private val outWidth: Int,
        private val outHeight: Int,
        private val rotation: Int,
        private val isCancelled: () -> Boolean,
        private val bufferProvider: () -> IntArray?,
        private val sink: DecodedFrameSink
    ) {
        private var current = YuvPlanes()
        private var previous = YuvPlanes()
        private var previousValid = false
        private var mediaStandard = 0
        private var mediaRange = 0

        init {
            readColor(inputFormat)
        }

        fun run(): Outcome {
            val info = MediaCodec.BufferInfo()
            val feedLimitUs = targetsUs[targetsUs.size - 1] + FEED_MARGIN_US
            var inputDone = false
            var idleRounds = 0
            while (true) {
                if (isCancelled()) return Outcome.Aborted
                var progressed = false
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                    if (inIndex >= 0) {
                        progressed = true
                        inputDone = queueNextSample(inIndex, feedLimitUs)
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, DEQUEUE_TIMEOUT_US)
                if (outIndex >= 0) {
                    progressed = true
                    val ended = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val hasFrame = info.size > 0 || !ended
                    val unsupported = if (hasFrame) captureOutput(outIndex, info.presentationTimeUs) else null
                    codec.releaseOutputBuffer(outIndex, false)
                    if (unsupported != null) return Outcome.Unsupported(cursor.next, unsupported)
                    if (hasFrame) {
                        if (previousValid && !serve(cursor.dueBefore(current.ptsUs))) return Outcome.Aborted
                        val swap = previous
                        previous = current
                        current = swap
                        previousValid = true
                        if (cursor.done) return Outcome.Completed
                    }
                    if (ended) return finish()
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    progressed = true
                    readColor(codec.outputFormat)
                }
                if (progressed) {
                    idleRounds = 0
                } else {
                    idleRounds++
                    check(idleRounds <= MAX_IDLE_ROUNDS) { "decoder macet: tak ada kemajuan input/output" }
                }
            }
        }

        /** Menyuapkan satu sample ke buffer input [inIndex]; true bila input sudah habis (EOS terkirim). */
        private fun queueNextSample(inIndex: Int, feedLimitUs: Long): Boolean {
            val buffer = codec.getInputBuffer(inIndex)
            val size = if (buffer != null) extractor.readSampleData(buffer, 0) else -1
            val sampleTime = extractor.sampleTime
            if (size < 0 || sampleTime > feedLimitUs) {
                codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                return true
            }
            codec.queueInputBuffer(inIndex, 0, size, sampleTime, 0)
            extractor.advance()
            return false
        }

        /** Akhir aliran: sisa target dilayani frame terakhir. */
        private fun finish(): Outcome {
            if (!previousValid) return Outcome.Failed(cursor.next, IllegalStateException("decoder tidak menghasilkan frame"))
            return if (serve(cursor.remaining)) Outcome.Completed else Outcome.Aborted
        }

        /** Melayani [count] target berikutnya dgn frame [previous]: target pertama membawa piksel, sisanya penanda "sama". */
        private fun serve(count: Int): Boolean {
            if (count <= 0) return true
            val buffer = bufferProvider() ?: return false
            val standard = YuvFrameMath.resolveStandard(mediaStandard, previous.cropWidth, previous.cropHeight)
            YuvFrameMath.convert(previous, rotation, standard, mediaRange == YuvFrameMath.MEDIA_RANGE_FULL, buffer, outWidth, outHeight)
            if (!sink.onFrame(cursor.next, buffer, false)) return false
            cursor.advance()
            for (k in 1 until count) {
                if (!sink.onFrame(cursor.next, null, true)) return false
                cursor.advance()
            }
            return true
        }

        /** Menyalin frame keluaran ke [current]; mengembalikan alasan bila tak didukung, null bila sukses. */
        private fun captureOutput(outIndex: Int, ptsUs: Long): String? {
            val image = codec.getOutputImage(outIndex) ?: return "getOutputImage mengembalikan null"
            try {
                if (image.format != ImageFormat.YUV_420_888) return "format Image ${image.format} bukan YUV_420_888"
                capture(image, current, ptsUs)
            } finally {
                image.close()
            }
            return null
        }

        private fun capture(image: Image, into: YuvPlanes, ptsUs: Long) {
            val planes = image.planes
            check(planes.size >= 3) { "Image memiliki ${planes.size} plane" }
            into.y = copyPlane(planes[0].buffer, into.y)
            into.u = copyPlane(planes[1].buffer, into.u)
            into.v = copyPlane(planes[2].buffer, into.v)
            into.yRowStride = planes[0].rowStride
            into.yPixelStride = planes[0].pixelStride
            into.uRowStride = planes[1].rowStride
            into.uPixelStride = planes[1].pixelStride
            into.vRowStride = planes[2].rowStride
            into.vPixelStride = planes[2].pixelStride
            val crop = image.cropRect
            val usable = crop.width() > 0 && crop.height() > 0
            into.cropLeft = if (usable) crop.left else 0
            into.cropTop = if (usable) crop.top else 0
            into.cropWidth = if (usable) crop.width() else image.width
            into.cropHeight = if (usable) crop.height() else image.height
            into.ptsUs = ptsUs
        }

        /** Salinan massal plane ke [reuse] (dibesarkan bila perlu); buffer asli tak diubah (posisi/limit lewat duplicate). */
        private fun copyPlane(buffer: ByteBuffer, reuse: ByteArray): ByteArray {
            val source = buffer.duplicate()
            val size = source.remaining()
            val target = if (reuse.size >= size) reuse else ByteArray(size)
            source.get(target, 0, size)
            return target
        }

        private fun readColor(format: MediaFormat) {
            if (format.containsKey(MediaFormat.KEY_COLOR_STANDARD)) mediaStandard = format.getInteger(MediaFormat.KEY_COLOR_STANDARD)
            if (format.containsKey(MediaFormat.KEY_COLOR_RANGE)) mediaRange = format.getInteger(MediaFormat.KEY_COLOR_RANGE)
        }
    }
}
