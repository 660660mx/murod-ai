package uz.m1.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Kichik JSON o'quvchi: Map, List, String, Double, Boolean, null. */
class JsonReader(private val s: String) {
    private var i = 0
    fun read(): Any? { val v = value(0); ws(); require(i == s.length) { "JSON oxirida ortiqcha belgi" }; return v }
    private fun ws() { while (i < s.length && s[i] <= ' ') i++ }
    private fun value(depth: Int): Any? {
        require(depth < 200) { "JSON juda chuqur" }
        ws(); require(i < s.length) { "JSON uzilgan" }
        return when (s[i]) {
            '{' -> { i++; val m = LinkedHashMap<String, Any?>(); ws()
                if (s[i] == '}') { i++; return m }
                while (true) { ws(); val k = string(); ws(); take(':'); m[k] = value(depth + 1); ws(); if (s[i] == ',') i++ else { take('}'); return m } } }
            '[' -> { i++; val l = ArrayList<Any?>(); ws()
                if (s[i] == ']') { i++; return l }
                while (true) { l += value(depth + 1); ws(); if (s[i] == ',') i++ else { take(']'); return l } } }
            '"' -> string()
            't' -> word("true", true); 'f' -> word("false", false); 'n' -> word("null", null)
            else -> { val a = i; while (i < s.length && s[i] in "+-0123456789.eE") i++; require(i > a) { "JSON: kutilmagan belgi" }; s.substring(a, i).toDouble() }
        }
    }
    private fun word(w: String, v: Any?): Any? { require(s.startsWith(w, i)) { "JSON xato" }; i += w.length; return v }
    private fun take(c: Char) { require(i < s.length && s[i] == c) { "JSON: '$c' kutilgan edi" }; i++ }
    private fun string(): String {
        take('"'); val b = StringBuilder()
        while (true) {
            require(i < s.length) { "JSON uzilgan" }
            val c = s[i++]
            if (c == '"') return b.toString()
            if (c != '\\') { b.append(c); continue }
            when (val e = s[i++]) { 'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r'); 'b' -> b.append('\b'); 'f' -> b.append('\u000c')
                'u' -> { b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }; else -> b.append(e) }
        }
    }
}

class GlbPart(
    val name: String, val vertices: FloatArray, val indices: IntArray, val color: FloatArray,
    val metal: Float, val rough: Float, val image: ByteArray?,
) {
    fun points() = List(vertices.size / Shape.STRIDE) { Vec3(vertices[it * 8], vertices[it * 8 + 1], vertices[it * 8 + 2]) }
}

/** glTF 2.0 ikkilik (.glb) fayl: to'rlar, ierarxiya, asosiy rang va tekstura. */
object Glb {
    const val MAX_VERTICES = 400_000

    fun isGlb(b: ByteArray) = b.size > 20 && b[0] == 'g'.code.toByte() && b[1] == 'l'.code.toByte() && b[2] == 'T'.code.toByte() && b[3] == 'F'.code.toByte()

    /** Tayyor bo'laklar; model [size] metrga sig'adigan qilib markazlashtiriladi. */
    @Suppress("UNCHECKED_CAST")
    fun parse(data: ByteArray, size: Float = 0.12f): List<GlbPart> {
        require(isGlb(data)) { "Bu GLB fayl emas" }
        val b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        require(b.getInt(4) == 2) { "Faqat glTF 2.0 qo‘llanadi" }
        val jl = b.getInt(12); require(jl in 2..data.size - 20) { "Fayl buzilgan" }
        val json = JsonReader(String(data, 20, jl, Charsets.UTF_8).trimEnd(' ', '\u0000')).read() as Map<String, Any?>
        val binAt = 20 + jl + 8
        fun list(k: String) = (json[k] as? List<Map<String, Any?>>).orEmpty()
        val needed = (json["extensionsRequired"] as? List<String>).orEmpty().filter { it !in setOf("KHR_materials_unlit", "KHR_texture_transform", "KHR_materials_specular", "KHR_materials_ior") }
        require(needed.isEmpty()) { "Siqilgan model qo‘llanmaydi (${needed.joinToString()})" }
        fun int(m: Map<String, Any?>, k: String, d: Int = 0) = (m[k] as? Double)?.toInt() ?: d
        fun floats(v: Any?) = (v as? List<Double>)?.map { it.toFloat() }
        val views = list("bufferViews"); val accessors = list("accessors")

        fun accessor(id: Int, comps: Int): FloatArray {
            val a = accessors[id]; val count = int(a, "count"); require(count in 1..MAX_VERTICES * 6) { "Model juda katta" }
            require("sparse" !in a && "bufferView" in a) { "Bu turdagi model qo‘llanmaydi" }
            val v = views[int(a, "bufferView")]; val type = int(a, "componentType")
            val sz = when (type) { 5120, 5121 -> 1; 5122, 5123 -> 2; else -> 4 }
            val stride = int(v, "byteStride", sz * comps); val at = binAt + int(v, "byteOffset") + int(a, "byteOffset")
            require(at >= 0 && at + (count - 1L) * stride + sz * comps <= data.size) { "Fayl buzilgan" }
            val norm = a["normalized"] == true
            return FloatArray(count * comps) { i ->
                val p = at + i / comps * stride + i % comps * sz
                when (type) {
                    5126 -> b.getFloat(p)
                    5125 -> (b.getInt(p).toLong() and 0xffffffffL).toFloat()
                    5123 -> (b.getShort(p).toInt() and 0xffff).let { if (norm) it / 65535f else it.toFloat() }
                    5122 -> b.getShort(p).let { if (norm) it / 32767f else it.toFloat() }
                    5121 -> (b.get(p).toInt() and 0xff).let { if (norm) it / 255f else it.toFloat() }
                    else -> b.get(p).let { if (norm) it / 127f else it.toFloat() }
                }
            }
        }
        val nodes = list("nodes"); val meshes = list("meshes"); val mats = list("materials"); val out = ArrayList<GlbPart>()
        fun image(tex: Int): ByteArray? {
            val src = (list("textures").getOrNull(tex)?.get("source") as? Double)?.toInt() ?: return null
            val v = views[(list("images")[src]["bufferView"] as? Double)?.toInt() ?: return null]
            val at = binAt + int(v, "byteOffset"); val n = int(v, "byteLength")
            return if (at + n <= data.size) data.copyOfRange(at, at + n) else null
        }
        fun local(n: Map<String, Any?>): FloatArray {
            floats(n["matrix"])?.let { if (it.size == 16) return it.toFloatArray() }
            val t = floats(n["translation"]) ?: listOf(0f, 0f, 0f); val r = floats(n["rotation"]) ?: listOf(0f, 0f, 0f, 1f); val s = floats(n["scale"]) ?: listOf(1f, 1f, 1f)
            return Mat4.trs(Vec3(t[0], t[1], t[2]), Quat(r[0], r[1], r[2], r[3]).normalized(), Vec3(s[0], s[1], s[2]))
        }
        var total = 0
        fun visit(id: Int, parent: FloatArray, depth: Int) {
            require(depth < 64) { "Model ierarxiyasi buzilgan" }
            val n = nodes[id]; val m = Mat4.mul(parent, local(n))
            (n["mesh"] as? Double)?.toInt()?.let { mi ->
                for (p in meshes[mi]["primitives"] as List<Map<String, Any?>>) {
                    if (int(p, "mode", 4) != 4) continue
                    val at = p["attributes"] as Map<String, Any?>
                    val pos = accessor(int(at, "POSITION"), 3); val count = pos.size / 3
                    total += count; require(total <= MAX_VERTICES) { "Model juda katta" }
                    val idx = (p["indices"] as? Double)?.let { accessor(it.toInt(), 1) }?.let { a -> IntArray(a.size) { a[it].toInt() } } ?: IntArray(count) { it }
                    require(idx.all { it in 0 until count }) { "Fayl buzilgan" }
                    val uv = (at["TEXCOORD_0"] as? Double)?.let { accessor(it.toInt(), 2) }
                    val wp = List(count) { Mat4.point(m, Vec3(pos[it * 3], pos[it * 3 + 1], pos[it * 3 + 2])) }
                    val nn = Array(count) { ZERO }
                    for (k in 0 until idx.size / 3) {
                        val f = (wp[idx[k * 3 + 1]] - wp[idx[k * 3]]).cross(wp[idx[k * 3 + 2]] - wp[idx[k * 3]])
                        for (e in 0..2) nn[idx[k * 3 + e]] = nn[idx[k * 3 + e]] + f
                    }
                    (at["NORMAL"] as? Double)?.let { a ->
                        val src = accessor(a.toInt(), 3)
                        val cx = Vec3(m[0], m[1], m[2]); val cy = Vec3(m[4], m[5], m[6]); val cz = Vec3(m[8], m[9], m[10])
                        val kx = cy.cross(cz); val ky = cz.cross(cx); val kz = cx.cross(cy); val sg = if (cx.dot(kx) < 0) -1f else 1f
                        for (i in 0 until count) nn[i] = (kx * src[i * 3] + ky * src[i * 3 + 1] + kz * src[i * 3 + 2]) * sg
                    }
                    val v = FloatArray(count * Shape.STRIDE)
                    for (i in 0 until count) {
                        val q = nn[i].normalized(); val o = i * 8
                        v[o] = wp[i].x; v[o + 1] = wp[i].y; v[o + 2] = wp[i].z; v[o + 3] = q.x; v[o + 4] = q.y; v[o + 5] = q.z
                        if (uv != null) { v[o + 6] = uv[i * 2]; v[o + 7] = uv[i * 2 + 1] }
                    }
                    val mat = (p["material"] as? Double)?.let { mats[it.toInt()] }
                    val pbr = mat?.get("pbrMetallicRoughness") as? Map<String, Any?>
                    val c = floats(pbr?.get("baseColorFactor")) ?: listOf(.8f, .8f, .8f, 1f)
                    val tex = (pbr?.get("baseColorTexture") as? Map<String, Any?>)?.let { int(it, "index") }
                    out += GlbPart(n["name"] as? String ?: "Qism ${out.size + 1}", v, idx, c.toFloatArray(),
                        (pbr?.get("metallicFactor") as? Double)?.toFloat() ?: if (pbr == null) 0f else 1f,
                        (pbr?.get("roughnessFactor") as? Double)?.toFloat() ?: .8f, tex?.let(::image))
                }
            }
            for (c in (n["children"] as? List<Double>).orEmpty()) visit(c.toInt(), m, depth + 1)
        }
        val roots = (list("scenes").getOrNull(int(json, "scene"))?.get("nodes") as? List<Double>)?.map { it.toInt() } ?: nodes.indices.toList()
        for (r in roots) visit(r, Mat4.identity(), 0)
        require(out.isNotEmpty()) { "Modelda ko‘rinadigan qism yo‘q" }
        // Umumiy o'lcham va markaz.
        var lo = Vec3(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE); var hi = -lo
        for (g in out) for (i in 0 until g.vertices.size / 8) {
            val x = g.vertices[i * 8]; val y = g.vertices[i * 8 + 1]; val z = g.vertices[i * 8 + 2]
            lo = Vec3(minOf(lo.x, x), minOf(lo.y, y), minOf(lo.z, z)); hi = Vec3(maxOf(hi.x, x), maxOf(hi.y, y), maxOf(hi.z, z))
        }
        val k = size / maxOf(hi.x - lo.x, hi.y - lo.y, hi.z - lo.z, 1e-6f); val c = (lo + hi) * .5f
        require(k.isFinite() && c.isFinite) { "Fayl buzilgan" }
        for (g in out) for (i in 0 until g.vertices.size / 8) {
            g.vertices[i * 8] = (g.vertices[i * 8] - c.x) * k; g.vertices[i * 8 + 1] = (g.vertices[i * 8 + 1] - c.y) * k; g.vertices[i * 8 + 2] = (g.vertices[i * 8 + 2] - c.z) * k
        }
        return out
    }
}
