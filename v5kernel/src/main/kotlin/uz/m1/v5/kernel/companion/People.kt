package uz.m1.v5.kernel.companion

import java.util.Base64
import kotlin.math.sqrt

/** Bir eslatma: "eslab qol, ertaga imtihonim bor" → matn va (bo'lsa) qachon so'rash kerakligi. */
class Note(val text: String, val at: Long, val due: Long = 0L, var asked: Boolean = false)

/**
 * Tanish odam: ismi, qanday murojaat qilish, u haqida bilganlarimiz, yuz va ovoz belgilari.
 * Hamma narsa faqat telefonda saqlanadi; "meni unut" desa butunlay o'chiriladi.
 */
class Person(val id: String, var name: String) {
    /** Murojaat: "Alisher", "Alisher aka", "ustoz" ... */
    var call: String = name
    var firstSeen = 0L
    var lastSeen = 0L
    var visits = 0
    var lastTopic = ""
    var lastMood = ""
    var lastMoodAt = 0L
    /** Bitta qiymatli ma'lumotlar: age, city, from, job, work, study, grade, birthday, kids, married, fav:taom ... */
    val facts = LinkedHashMap<String, String>()
    val likes = ArrayList<String>()
    val dislikes = ArrayList<String>()
    val notes = ArrayList<Note>()
    /** Yuz belgilari (har biri 128 son) — turli burchak va yorug'likdan. */
    val faces = ArrayList<FloatArray>()
    /** Ovoz belgilari (x-vektor) va har birining og'irligi (necha kadrdan olingani). */
    val voices = ArrayList<FloatArray>()
    val voiceWeights = ArrayList<Float>()
    /** Biometrik belgilarni saqlashga rozilik bergan. */
    var consent = false

    val knowsFace get() = faces.isNotEmpty()
    val knowsVoice get() = voices.isNotEmpty()

    fun faceDistance(e: FloatArray): Float = faces.minOfOrNull { FaceNet.distance(it, e) } ?: Float.MAX_VALUE

    fun voiceSimilarity(v: FloatArray): Float {
        if (voices.isEmpty()) return -1f
        var best = -1f
        val mean = FloatArray(v.size)
        var tw = 0f
        for ((i, s) in voices.withIndex()) {
            best = maxOf(best, Voice.cosine(s, v))
            val w = voiceWeights.getOrElse(i) { 1f }
            for (k in mean.indices) mean[k] += s[k] * w
            tw += w
        }
        if (tw > 0f) best = maxOf(best, Voice.cosine(mean, v))
        return best
    }

    /**
     * Yangi yuz belgisini qo'shish. Juda o'xshashi bo'lsa qo'shilmaydi (foydasiz); to'lsa — eng
     * ko'p takrorlanadigani (eng yaqin qo'shnisi bor) chiqarib tashlanadi: xilma-xillik saqlanadi.
     */
    fun learnFace(e: FloatArray, max: Int = MAX_FACES): Boolean {
        if (faces.isNotEmpty() && faceDistance(e) < 0.18f) return false
        faces += e.copyOf()
        if (faces.size > max) faces.removeAt(mostRedundant(faces))
        return true
    }

    fun learnVoice(v: FloatArray, weight: Float, max: Int = MAX_VOICES) {
        voices += v.copyOf(); voiceWeights += weight
        if (voices.size > max) { val i = mostRedundantVoice(); voices.removeAt(i); voiceWeights.removeAt(i) }
    }

    private fun mostRedundantVoice(): Int {
        var bi = 0; var bs = -2f
        for (i in voices.indices) for (j in voices.indices) if (i != j) {
            val s = Voice.cosine(voices[i], voices[j]) - voiceWeights[i] * 1e-4f
            if (s > bs) { bs = s; bi = if (voiceWeights[i] <= voiceWeights[j]) i else j }
        }
        return bi
    }

    fun like(x: String) { val v = x.trim(); if (v.isNotEmpty() && likes.none { it.equals(v, true) }) { likes += v; dislikes.removeAll { it.equals(v, true) } } }
    fun dislike(x: String) { val v = x.trim(); if (v.isNotEmpty() && dislikes.none { it.equals(v, true) }) { dislikes += v; likes.removeAll { it.equals(v, true) } } }

    companion object {
        const val MAX_FACES = 16
        const val MAX_VOICES = 10

        private fun mostRedundant(list: List<FloatArray>): Int {
            var bi = 0; var bd = Float.MAX_VALUE
            for (i in list.indices) {
                var nn = Float.MAX_VALUE
                for (j in list.indices) if (i != j) nn = minOf(nn, FaceNet.distance(list[i], list[j]))
                if (nn < bd) { bd = nn; bi = i }
            }
            return bi
        }
    }
}

/** Ovoz belgisi (Vosk x-vektori) bilan ishlash. */
object Voice {
    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return -1f
        var d = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { d += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        if (na <= 0.0 || nb <= 0.0) return -1f
        return (d / sqrt(na * nb)).toFloat()
    }
}

/** Tanish odamlar kitobi: qidirish, tanish, saqlash. */
class People {
    val all = ArrayList<Person>()
    private var seq = 0

    fun get(id: String) = all.firstOrNull { it.id == id }
    fun byName(name: String): Person? {
        val n = name.trim().lowercase()
        return all.firstOrNull { it.name.lowercase() == n } ?: all.firstOrNull { it.name.lowercase().substringBefore(' ') == n.substringBefore(' ') }
    }

    fun add(name: String, now: Long): Person {
        seq++
        var id = "p$seq"
        while (get(id) != null) { seq++; id = "p$seq" }
        return Person(id, name).also { it.firstSeen = now; it.lastSeen = now; all += it }
    }

    fun remove(id: String) { all.removeAll { it.id == id } }

    /** Yuz bo'yicha eng yaqin ikki odam (masofasi bilan). */
    fun nearestFaces(e: FloatArray): List<Pair<Person, Float>> =
        all.filter { it.knowsFace }.map { it to it.faceDistance(e) }.sortedBy { it.second }

    fun nearestVoices(v: FloatArray): List<Pair<Person, Float>> =
        all.filter { it.knowsVoice }.map { it to it.voiceSimilarity(v) }.sortedByDescending { it.second }

    // ---------- Saqlash: oddiy matn, qator boshida turi ----------

    fun encode(): String {
        val sb = StringBuilder("M1PEOPLE 1\n")
        for (p in all) {
            sb.append("P|").append(p.id).append('|').append(esc(p.name)).append('|').append(esc(p.call)).append('|')
                .append(p.firstSeen).append('|').append(p.lastSeen).append('|').append(p.visits).append('|')
                .append(esc(p.lastTopic)).append('|').append(esc(p.lastMood)).append('|').append(p.lastMoodAt).append('|')
                .append(if (p.consent) 1 else 0).append('\n')
            for ((k, v) in p.facts) sb.append("F|").append(esc(k)).append('|').append(esc(v)).append('\n')
            for (v in p.likes) sb.append("L|").append(esc(v)).append('\n')
            for (v in p.dislikes) sb.append("D|").append(esc(v)).append('\n')
            for (n in p.notes) sb.append("N|").append(n.at).append('|').append(n.due).append('|').append(if (n.asked) 1 else 0).append('|').append(esc(n.text)).append('\n')
            // Yuz va ovoz belgilari faqat rozilik bilan yoziladi.
            if (p.consent) {
                for (f in p.faces) sb.append("E|").append(b64(f)).append('\n')
                for ((i, v) in p.voices.withIndex()) sb.append("V|").append(p.voiceWeights.getOrElse(i) { 1f }).append('|').append(b64(v)).append('\n')
            }
        }
        return sb.toString()
    }

    fun decode(s: String) {
        all.clear(); seq = 0
        var p: Person? = null
        for (line in s.lineSequence()) {
            if (line.isEmpty() || line.startsWith("M1PEOPLE")) continue
            val f = line.split('|')
            runCatching {
                when (f[0]) {
                    "P" -> {
                        p = Person(f[1], unesc(f[2])).also { q ->
                            q.call = unesc(f[3]); q.firstSeen = f[4].toLong(); q.lastSeen = f[5].toLong(); q.visits = f[6].toInt()
                            q.lastTopic = unesc(f[7]); q.lastMood = unesc(f[8]); q.lastMoodAt = f[9].toLong(); q.consent = f.getOrNull(10) == "1"
                            all += q
                            f[1].removePrefix("p").toIntOrNull()?.let { n -> if (n > seq) seq = n }
                        }
                    }
                    "F" -> p?.facts?.put(unesc(f[1]), unesc(f[2]))
                    "L" -> p?.likes?.add(unesc(f[1]))
                    "D" -> p?.dislikes?.add(unesc(f[1]))
                    "N" -> p?.notes?.add(Note(unesc(f.subList(4, f.size).joinToString("|")), f[1].toLong(), f[2].toLong(), f[3] == "1"))
                    "E" -> p?.faces?.add(unb64(f[1]))
                    "V" -> { p?.voices?.add(unb64(f[2])); p?.voiceWeights?.add(f[1].toFloat()) }
                }
            }
        }
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n")
    private fun unesc(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) { 'p' -> sb.append('|'); 'n' -> sb.append('\n'); else -> sb.append(s[i + 1]) }
                i += 2
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }

    private fun b64(f: FloatArray): String {
        val b = java.nio.ByteBuffer.allocate(f.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (v in f) b.putFloat(v)
        return Base64.getEncoder().encodeToString(b.array())
    }

    private fun unb64(s: String): FloatArray {
        val b = java.nio.ByteBuffer.wrap(Base64.getDecoder().decode(s)).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        return FloatArray(b.remaining() / 4) { b.getFloat() }
    }
}
