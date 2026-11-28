package com.example.videoresizer

import java.io.OutputStream

/**
 * Minimal, dependency-free GIF89a encoder: writes a multi-frame animated
 * GIF using one global color table shared by every frame (a single palette
 * for the whole clip, computed by [GifExporter] before encoding starts).
 *
 * Implements the standard GIF LZW compression scheme directly against the
 * spec — variable code width starting at (paletteBits + 1), clear/end
 * control codes, a 12-bit/4096-entry dictionary ceiling with a clear-code
 * reset when it fills — rather than pulling in a third-party GIF library,
 * since this is the only place in the app that needs one.
 */
object GifEncoder {

    /** Tabel hash kamus LZW: 8192 slot (> 2x batas 4096 entri GIF) agar probing linear tetap pendek. */
    private const val HASH_BITS = 13
    private const val HASH_SIZE = 1 shl HASH_BITS

    /** 0x9E3779B1 (hashing Fibonacci) sebagai Int bertanda. */
    private const val HASH_MULTIPLIER = -1640531535

    /**
     * @param width/height pixel size shared by every frame.
     * @param palette RGB packed as 0xRRGGBB, 1-256 entries.
     * @param frames indexed-color pixel buffers (one byte per pixel, row-major,
     *        each sized width*height), values referring into [palette].
     * @param delayCentiseconds per-frame delay in 1/100s, same for every frame.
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
        require(palette.isNotEmpty() && palette.size <= 256) { "palette must have 1-256 entries" }
        require(width > 0 && height > 0) { "width/height must be positive" }

        val colorBits = bitsForPaletteSize(palette.size)
        val tableSize = 1 shl colorBits

        writeAsciiHeader(out)
        writeLogicalScreenDescriptor(out, width, height, colorBits)
        writeGlobalColorTable(out, palette, tableSize)
        if (loopForever) writeNetscapeLoopExtension(out)

        // Tabel hash primitif dipakai ulang untuk semua frame (dikosongkan per frame di writeLzwImageData).
        val hashKeys = IntArray(HASH_SIZE)
        val hashValues = IntArray(HASH_SIZE)
        for (i in frames.indices) {
            writeGraphicControlExtension(out, delayCentiseconds)
            writeImageDescriptor(out, width, height)
            writeLzwImageData(out, frames[i], colorBits, hashKeys, hashValues)
        }

        out.write(0x3B) // GIF trailer
    }

    /** GIF's minimum LZW root code size is 2 bits even for a <=4 color palette. */
    private fun bitsForPaletteSize(paletteSize: Int): Int {
        var bits = 2
        while ((1 shl bits) < paletteSize) bits++
        return bits.coerceIn(2, 8)
    }

    private fun writeAsciiHeader(out: OutputStream) {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
    }

    private fun writeLogicalScreenDescriptor(out: OutputStream, width: Int, height: Int, colorBits: Int) {
        writeShortLE(out, width)
        writeShortLE(out, height)
        // Packed byte: [global color table flag(1)][color resolution(3)][sort flag(1)][size of GCT(3)]
        val packed = 0x80 or ((colorBits - 1) shl 4) or (colorBits - 1)
        out.write(packed)
        out.write(0) // background color index
        out.write(0) // pixel aspect ratio (unused)
    }

    private fun writeGlobalColorTable(out: OutputStream, palette: IntArray, tableSize: Int) {
        for (i in 0 until tableSize) {
            val rgb = if (i < palette.size) palette[i] else 0
            out.write((rgb shr 16) and 0xFF)
            out.write((rgb shr 8) and 0xFF)
            out.write(rgb and 0xFF)
        }
    }

    /** Application extension telling every GIF viewer to loop the animation forever. */
    private fun writeNetscapeLoopExtension(out: OutputStream) {
        out.write(0x21) // extension introducer
        out.write(0xFF) // application extension label
        out.write(11)   // fixed block size for the identifier below
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3)    // sub-block size
        out.write(1)    // loop sub-block id
        writeShortLE(out, 0) // 0 = loop indefinitely
        out.write(0)    // block terminator
    }

    private fun writeGraphicControlExtension(out: OutputStream, delayCentiseconds: Int) {
        out.write(0x21) // extension introducer
        out.write(0xF9) // graphic control label
        out.write(4)    // block size
        // Packed byte: reserved(3) + disposal method(3)=1 "do not dispose" + user input(1) + transparent color(1)
        out.write(0x04)
        writeShortLE(out, delayCentiseconds.coerceIn(1, 65535))
        out.write(0) // transparent color index (unused, no transparency)
        out.write(0) // block terminator
    }

    private fun writeImageDescriptor(out: OutputStream, width: Int, height: Int) {
        out.write(0x2C) // image separator
        writeShortLE(out, 0) // left
        writeShortLE(out, 0) // top
        writeShortLE(out, width)
        writeShortLE(out, height)
        out.write(0x00) // no local color table, not interlaced
    }

    private fun writeShortLE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    /**
     * Kompresi GIF/LZW standar satu frame berindeks warna.
     *
     * Lebar kode naik SETELAH entri berkode `2^codeSize` ditambahkan (`nextCode > 2^codeSize`): decoder GIF
     * menambah entri satu langkah di belakang encoder, jadi menaikkan lebar saat `nextCode > 2^codeSize - 1`
     * (satu kode terlalu cepat) membuat decoder membaca kode dengan lebar salah dan seluruh aliran piksel
     * rusak (Batch 113). Kamus memakai tabel hash terbuka berkunci Int (`prefix shl 8 or piksel`) tanpa
     * boxing; kamus penuh (4096 entri) mengirim kode clear lalu mengosongkan tabel.
     */
    private fun writeLzwImageData(
        out: OutputStream,
        pixels: ByteArray,
        colorBits: Int,
        hashKeys: IntArray,
        hashValues: IntArray
    ) {
        val minCodeSize = colorBits.coerceIn(2, 8)
        out.write(minCodeSize)

        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1

        var codeSize = minCodeSize + 1
        var nextCode = endCode + 1
        hashKeys.fill(-1)

        val bitWriter = GifLzwBitWriter(out)
        bitWriter.writeCode(clearCode, codeSize)

        if (pixels.isNotEmpty()) {
            var prefixCode = pixels[0].toInt() and 0xFF
            for (i in 1 until pixels.size) {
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
                if (nextCode < 4096) {
                    // `slot` = slot kosong tempat probing berhenti.
                    hashKeys[slot] = key
                    hashValues[slot] = nextCode
                    nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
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

        out.write(0) // terminates the image data's sub-block sequence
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
