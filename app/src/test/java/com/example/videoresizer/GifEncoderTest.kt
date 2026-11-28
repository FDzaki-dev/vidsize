package com.example.videoresizer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 113 — tes PERILAKU [GifEncoder]: GIF yang dihasilkan didekode ulang oleh pembaca GIF JDK (ImageIO) dan setiap
 * piksel harus sama dengan palet+indeks masukan. JVM murni (tanpa Android). Regresi yang dikunci: lebar kode LZW naik satu
 * kode terlalu cepat (decoder membaca bit salah -> GIF rusak/blank di semua penampil), termasuk jalur kamus penuh (clear).
 */
class GifEncoderTest {

    private fun encode(width: Int, height: Int, palette: IntArray, frames: List<ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        GifEncoder.encode(out, width, height, palette, frames, delayCentiseconds = 5)
        return out.toByteArray()
    }

    /** Dekode semua frame lalu hitung piksel yang berbeda dari palet[indeks] masukan; gagal dekode = galat tes. */
    private fun mismatchedPixels(bytes: ByteArray, width: Int, height: Int, palette: IntArray, frames: List<ByteArray>): Int {
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        try {
            reader.input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes))
            assertEquals("jumlah frame terdekode", frames.size, reader.getNumImages(true))
            var mismatched = 0
            for (f in frames.indices) {
                val image = reader.read(f)
                assertEquals(width, image.width)
                assertEquals(height, image.height)
                for (y in 0 until height) for (x in 0 until width) {
                    val expected = palette[frames[f][y * width + x].toInt() and 0xFF] and 0xFFFFFF
                    if ((image.getRGB(x, y) and 0xFFFFFF) != expected) mismatched++
                }
            }
            return mismatched
        } finally {
            reader.dispose()
        }
    }

    private fun noisyFrames(count: Int, width: Int, height: Int, colors: Int, seed: Long): List<ByteArray> {
        val rnd = Random(seed)
        return List(count) { f ->
            ByteArray(width * height) { i ->
                (((i % width) * 2 + (i / width) * 3 + f * 11 + rnd.nextInt(6)) % colors).toByte()
            }
        }
    }

    @Test
    fun roundTrip_256Warna_melewatiBatasLebarKode_dan_kamusPenuh() {
        // 200x150 berderau = puluhan ribu kode -> melewati 9/10/11/12 bit dan beberapa kali reset kamus (clear).
        val width = 200
        val height = 150
        val rnd = Random(42)
        val palette = IntArray(256) { rnd.nextInt(1 shl 24) }
        val frames = noisyFrames(3, width, height, 256, seed = 7)
        val bytes = encode(width, height, palette, frames)
        assertEquals(0, mismatchedPixels(bytes, width, height, palette, frames))
    }

    @Test
    fun roundTrip_paletKecil_4Warna_dan_2Warna() {
        val width = 64
        val height = 48
        for (colors in intArrayOf(2, 3, 4, 16)) {
            val rnd = Random(colors.toLong())
            val palette = IntArray(colors) { rnd.nextInt(1 shl 24) }
            val frames = noisyFrames(2, width, height, colors, seed = 3)
            val bytes = encode(width, height, palette, frames)
            assertEquals("palet $colors warna", 0, mismatchedPixels(bytes, width, height, palette, frames))
        }
    }

    @Test
    fun roundTrip_frameDatar_satuWarna_dan_satuPiksel() {
        val palette = intArrayOf(0x112233, 0xFFFFFF)
        val flat = listOf(ByteArray(120 * 80))
        assertEquals(0, mismatchedPixels(encode(120, 80, palette, flat), 120, 80, palette, flat))
        val one = listOf(byteArrayOf(1))
        assertEquals(0, mismatchedPixels(encode(1, 1, palette, one), 1, 1, palette, one))
    }

    @Test
    fun struktur_headerGIF89a_trailer3B_dan_ekstensiLoopNetscape() {
        val palette = intArrayOf(0x000000, 0xFFFFFF)
        val bytes = encode(4, 4, palette, listOf(ByteArray(16)))
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), bytes.last())
        assertTrue("ekstensi NETSCAPE2.0 (loop tanpa batas) harus ada", String(bytes, Charsets.ISO_8859_1).contains("NETSCAPE2.0"))
    }
}
