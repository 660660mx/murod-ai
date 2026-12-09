package com.murodai.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Rasmlardan MP4 (H.264) slayd-shou video yasaydi: telefonning apparat kodlovchisi (MediaCodec) + MediaMuxer.
 * Internet va tashqi kutubxona kerak emas.
 */
object VideoEncoder {
    private const val MIME = "video/avc"
    private const val TIMEOUT_US = 10_000L

    suspend fun encodeSlideshow(
        images: List<Bitmap>,
        output: File,
        width: Int,
        height: Int,
        secondsPerImage: Float,
        fps: Int = 15,
        onProgress: (Float) -> Unit = {},
    ) = withContext(Dispatchers.Default) {
        require(images.isNotEmpty()) { "Kamida bitta rasm kerak" }
        val w = width and 0x7FFFFFF0 // 16 ga karrali
        val h = height and 0x7FFFFFF0
        val format = MediaFormat.createVideoFormat(MIME, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, w * h * 4)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MIME)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1
        var muxerStarted = false
        val info = MediaCodec.BufferInfo()
        val framesPerImage = (secondsPerImage * fps).toInt().coerceAtLeast(1)
        val total = framesPerImage * images.size
        var frameIndex = 0

        fun drain(endOfStream: Boolean) {
            while (true) {
                val outIdx = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val buf = codec.getOutputBuffer(outIdx)
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && buf != null && muxerStarted) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buf, info)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        }

        try {
            val yuv = YuvFrame(w, h)
            for (img in images) {
                yuv.setFrom(letterbox(img, w, h))
                repeat(framesPerImage) {
                    coroutineContext.ensureActive()
                    var queued = false
                    while (!queued) {
                        val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inIdx >= 0) {
                            val image = codec.getInputImage(inIdx) ?: throw IllegalStateException("Kodlovchi Image bermadi")
                            yuv.writeTo(image)
                            val pts = frameIndex * 1_000_000L / fps
                            codec.queueInputBuffer(inIdx, 0, w * h * 3 / 2, pts, 0)
                            queued = true
                        }
                        drain(false)
                    }
                    frameIndex++
                    onProgress(frameIndex.toFloat() / total)
                }
            }
            var eosQueued = false
            while (!eosQueued) {
                val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inIdx >= 0) {
                    codec.queueInputBuffer(inIdx, 0, 0, frameIndex * 1_000_000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosQueued = true
                } else drain(false)
            }
            drain(true)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    /** Rasmni qora fon ustida proporsiyani saqlab markazlashtiradi. */
    fun letterbox(src: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        val scale = minOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val dw = (src.width * scale).toInt()
        val dh = (src.height * scale).toInt()
        val left = (w - dw) / 2
        val top = (h - dh) / 2
        c.drawBitmap(src, null, Rect(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }
}

/** ARGB -> YUV420 (BT.601) va MediaCodec Image tekisliklariga (stride'larni hisobga olib) yozish. */
private class YuvFrame(private val w: Int, private val h: Int) {
    private val y = ByteArray(w * h)
    private val u = ByteArray(w * h / 4)
    private val v = ByteArray(w * h / 4)
    private val argb = IntArray(w * h)

    fun setFrom(bmp: Bitmap) {
        bmp.getPixels(argb, 0, w, 0, 0, w, h)
        for (j in 0 until h) for (i in 0 until w) {
            val p = argb[j * w + i]
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            y[j * w + i] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
            if (j % 2 == 0 && i % 2 == 0) {
                val ci = (j / 2) * (w / 2) + i / 2
                u[ci] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                v[ci] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
            }
        }
    }

    fun writeTo(image: android.media.Image) {
        val planes = image.planes
        writePlane(planes[0], y, w, h)
        writePlane(planes[1], u, w / 2, h / 2)
        writePlane(planes[2], v, w / 2, h / 2)
    }

    private fun writePlane(plane: android.media.Image.Plane, data: ByteArray, pw: Int, ph: Int) {
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        for (row in 0 until ph) {
            val base = row * rowStride
            if (pixelStride == 1) {
                buf.position(base)
                buf.put(data, row * pw, pw)
            } else {
                for (col in 0 until pw) {
                    val idx = base + col * pixelStride
                    if (idx < buf.capacity()) buf.put(idx, data[row * pw + col])
                }
            }
        }
    }
}
