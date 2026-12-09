package com.murodai.app

import com.murodai.app.media.GifEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class GifEncoderTest {
    @Test fun writesValidGifHeaderAndTrailer() {
        val out = ByteArrayOutputStream()
        val enc = GifEncoder(out, 4, 4)
        enc.addFrame(IntArray(16) { 0xFFFF0000.toInt() }, 100)
        enc.addFrame(IntArray(16) { 0xFF0000FF.toInt() }, 100)
        enc.finish()
        val bytes = out.toByteArray()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B, bytes.last().toInt())
        assertTrue(bytes.size > 800)
    }
}

class GifEncoderDecodeTest {
    /** JDK ImageIO bilan qayta o'qib, LZW to'g'riligini tekshiradi (katta, xilma-xil kadr: kod o'lchami 12 bitgacha o'sadi). */
    @Test fun decodesBackWithImageIO() {
        val w = 120; val h = 90
        val px = IntArray(w * h) { i -> val x = i % w; val y = i / w; (0xFF shl 24) or ((x * 2 and 0xFF) shl 16) or ((y * 3 and 0xFF) shl 8) or ((x * y) and 0xFF) }
        val out = ByteArrayOutputStream()
        GifEncoder(out, w, h).apply { addFrame(px, 200); addFrame(px.reversedArray(), 200); finish() }
        val reader = javax.imageio.ImageIO.getImageReadersByFormatName("gif").next()
        reader.input = javax.imageio.ImageIO.createImageInputStream(java.io.ByteArrayInputStream(out.toByteArray()))
        assertEquals(2, reader.getNumImages(true))
        val img = reader.read(0)
        assertEquals(w, img.width); assertEquals(h, img.height)
        var maxErr = 0
        for (y in 0 until h step 7) for (x in 0 until w step 5) {
            val a = px[y * w + x]; val b = img.getRGB(x, y)
            for (sh in intArrayOf(16, 8, 0)) maxErr = maxOf(maxErr, kotlin.math.abs(((a shr sh) and 0xFF) - ((b shr sh) and 0xFF)))
        }
        assertTrue("Rang xatosi juda katta: $maxErr", maxErr <= 80)
    }
}
