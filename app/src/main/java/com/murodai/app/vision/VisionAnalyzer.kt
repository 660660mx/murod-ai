package com.murodai.app.vision

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class VisionResult(val text: String, val blocks: Int, val labels: List<Pair<String, Float>>)

/**
 * To'liq offlayn ko'rish: ML Kit (modellar APK ichida, internet shart emas).
 * - OCR: lotin yozuvi (o'zbek lotin, ingliz, turk, nemis va h.k.)
 * - Rasm belgilari (image labeling): 400+ obyekt/sahna toifasi
 */
class VisionAnalyzer {
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)

    suspend fun recognizeText(bitmap: Bitmap): Pair<String, Int> {
        val result = textRecognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
        return Pair(result.text, result.textBlocks.size)
    }

    suspend fun labels(bitmap: Bitmap, minConfidence: Float = 0.55f): List<Pair<String, Float>> {
        val result = labeler.process(InputImage.fromBitmap(bitmap, 0)).await()
        return result.filter { it.confidence >= minConfidence }
            .sortedByDescending { it.confidence }
            .map { Pair(it.text, it.confidence) }
    }

    suspend fun analyze(bitmap: Bitmap): VisionResult {
        val (text, blocks) = recognizeText(bitmap)
        val labels = runCatching { labels(bitmap) }.getOrDefault(emptyList())
        return VisionResult(text, blocks, labels)
    }

    fun close() {
        textRecognizer.close()
        labeler.close()
    }

    companion object {
        /** AI uchun rasm tavsifi so'rovi (ko'rish natijalaridan). */
        fun describePrompt(r: VisionResult, userQuestion: String): String = buildString {
            append("Rasm tahlili natijalari.\n")
            if (r.labels.isNotEmpty()) {
                append("Aniqlangan obyekt va sahnalar (ishonch %): ")
                append(r.labels.joinToString { "${it.first} ${(it.second * 100).toInt()}%" })
                append('\n')
            } else append("Obyektlar aniq aniqlanmadi.\n")
            if (r.text.isNotBlank()) append("Rasmdagi matn:\n\"\"\"\n").append(r.text.take(4000)).append("\n\"\"\"\n")
            else append("Rasmda matn topilmadi.\n")
            append("\nVazifa: ").append(userQuestion.ifBlank { "Rasmni o'zbek tilida batafsil tasvirlab, tushuntirib ber." })
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
