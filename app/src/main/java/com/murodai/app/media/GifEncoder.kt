package com.murodai.app.media

import java.io.OutputStream

/**
 * Animatsion GIF89a kodlovchi (sof Kotlin, tashqi kutubxonasiz).
 * Palitra: 6x7x6 = 252 rang + 4x4 Bayer dithering. LZW siqish.
 * @param pixels ARGB (Bitmap.getPixels formatida), uzunligi width*height
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    private val loopForever: Boolean = true,
) {
    private var started = false

    fun addFrame(pixels: IntArray, delayMs: Int) {
        require(pixels.size == width * height) { "Kadr o'lchami noto'g'ri" }
        if (!started) writeHeader()
        // Graphic Control Extension
        val delayCs = (delayMs / 10).coerceIn(2, 65535)
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x00))
        writeShort(delayCs)
        out.write(byteArrayOf(0x00, 0x00))
        // Image Descriptor
        out.write(0x2C)
        writeShort(0); writeShort(0); writeShort(width); writeShort(height)
        out.write(0x00)
        val indices = quantize(pixels)
        out.write(8) // LZW minimal kod o'lchami
        lzw(indices)
        out.write(0x00)
    }

    fun finish() {
        if (!started) writeHeader()
        out.write(0x3B)
        out.flush()
    }

    private fun writeHeader() {
        started = true
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(width); writeShort(height)
        out.write(0xF7) // global rang jadvali, 256 rang
        out.write(0); out.write(0)
        for (i in 0 until 256) {
            if (i < 252) {
                val r = i / 42; val g = (i / 6) % 7; val b = i % 6
                out.write(r * 255 / 5); out.write(g * 255 / 6); out.write(b * 255 / 5)
            } else { out.write(0); out.write(0); out.write(0) }
        }
        if (loopForever) {
            out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))
        }
    }

    private fun quantize(px: IntArray): ByteArray {
        val res = ByteArray(px.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val p = px[y * width + x]
                val d = BAYER[(y and 3) * 4 + (x and 3)] - 7.5f // -7.5..7.5
                val r = clamp(((p shr 16) and 0xFF) + d * 51f / 16f)
                val g = clamp(((p shr 8) and 0xFF) + d * 42.5f / 16f)
                val b = clamp((p and 0xFF) + d * 51f / 16f)
                val ri = (r * 5 + 127) / 255
                val gi = (g * 6 + 127) / 255
                val bi = (b * 5 + 127) / 255
                res[y * width + x] = (ri * 42 + gi * 6 + bi).toByte()
            }
        }
        return res
    }

    private fun clamp(v: Float): Int = v.toInt().coerceIn(0, 255)

    // ---------- LZW ----------
    private val block = ByteArray(255)
    private var blockLen = 0
    private var bitBuf = 0
    private var bitCount = 0

    private fun lzw(data: ByteArray) {
        val clear = 256
        val eoi = 257
        var codeSize = 9
        var next = 258
        val dict = HashMap<Int, Int>(8192)
        bitBuf = 0; bitCount = 0; blockLen = 0
        emit(clear, codeSize)
        if (data.isEmpty()) { emit(eoi, codeSize); flushBits(); return }
        var prefix = data[0].toInt() and 0xFF
        for (i in 1 until data.size) {
            val c = data[i].toInt() and 0xFF
            val key = (prefix shl 8) or c
            val found = dict[key]
            if (found != null) {
                prefix = found
            } else {
                emit(prefix, codeSize)
                if (next < 4096) {
                    dict[key] = next++
                    if (next > (1 shl codeSize) && codeSize < 12) codeSize++
                } else {
                    emit(clear, codeSize)
                    dict.clear(); next = 258; codeSize = 9
                }
                prefix = c
            }
        }
        emit(prefix, codeSize)
        emit(eoi, codeSize)
        flushBits()
    }

    private fun emit(code: Int, size: Int) {
        bitBuf = bitBuf or (code shl bitCount)
        bitCount += size
        while (bitCount >= 8) {
            addByte(bitBuf and 0xFF)
            bitBuf = bitBuf ushr 8
            bitCount -= 8
        }
    }

    private fun flushBits() {
        if (bitCount > 0) addByte(bitBuf and 0xFF)
        bitBuf = 0; bitCount = 0
        if (blockLen > 0) { out.write(blockLen); out.write(block, 0, blockLen); blockLen = 0 }
    }

    private fun addByte(b: Int) {
        block[blockLen++] = b.toByte()
        if (blockLen == 255) { out.write(255); out.write(block, 0, 255); blockLen = 0 }
    }

    private fun writeShort(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }

    companion object {
        private val BAYER = floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f)
    }
}
