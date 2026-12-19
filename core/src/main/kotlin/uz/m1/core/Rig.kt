package uz.m1.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Animatsiyali glTF (.glb) qahramon: suyaklar (skin), animatsiyalar va suyakka ilingan qurollar.
 * Har animatsiya oldindan kadrlarga "pishiriladi": har kadr — tayyor to'r. Chizishda faqat kerakli kadr tanlanadi,
 * shuning uchun telefon har kadrda suyak hisoblamaydi va qahramon silliq harakatlanadi.
 */
class Rig(data: ByteArray) {
    private class Node(val name: String, val t: FloatArray, val r: FloatArray, val s: FloatArray, val children: IntArray, val mesh: Int, val skin: Int)
    private class Prim(val pos: FloatArray, val nor: FloatArray, val uv: FloatArray?, val joints: FloatArray?, val weights: FloatArray?, val idx: IntArray)
    private class Channel(val node: Int, val path: Char, val times: FloatArray, val values: FloatArray, val step: Boolean)
    class Clip(val name: String, val length: Float, internal val channels: List<Any>)

    private val nodes: List<Node>; private val meshes: List<List<Prim>>; private val joints: IntArray; private val inverse: List<FloatArray>
    private val parent: IntArray; private val roots: List<Int>
    val clips: Map<String, Clip>
    /** Asosiy rang teksturasi (PNG baytlari) yoki null. */
    val texture: ByteArray?

    init {
        require(Glb.isGlb(data)) { "Bu GLB fayl emas" }
        val b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN); val jl = b.getInt(12)
        @Suppress("UNCHECKED_CAST") val json = JsonReader(String(data, 20, jl, Charsets.UTF_8).trimEnd(' ', '\u0000')).read() as Map<String, Any?>
        val binAt = 20 + jl + 8
        @Suppress("UNCHECKED_CAST") fun list(k: String) = (json[k] as? List<Map<String, Any?>>).orEmpty()
        fun int(m: Map<String, Any?>, k: String, d: Int = -1) = (m[k] as? Double)?.toInt() ?: d
        @Suppress("UNCHECKED_CAST") fun floats(v: Any?) = (v as? List<Double>)?.map { it.toFloat() }?.toFloatArray()
        val views = list("bufferViews"); val acc = list("accessors")
        fun comps(t: String) = when (t) { "SCALAR" -> 1; "VEC2" -> 2; "VEC3" -> 3; "VEC4" -> 4; "MAT4" -> 16; else -> 1 }
        fun read(id: Int): FloatArray {
            val a = acc[id]; val n = int(a, "count"); val c = comps(a["type"] as String); val v = views[int(a, "bufferView")]; val type = int(a, "componentType")
            val sz = when (type) { 5120, 5121 -> 1; 5122, 5123 -> 2; else -> 4 }; val stride = int(v, "byteStride", sz * c); val at = binAt + int(v, "byteOffset", 0) + int(a, "byteOffset", 0); val norm = a["normalized"] == true
            return FloatArray(n * c) { i -> val p = at + i / c * stride + i % c * sz
                when (type) { 5126 -> b.getFloat(p); 5125 -> (b.getInt(p).toLong() and 0xffffffffL).toFloat(); 5123 -> (b.getShort(p).toInt() and 0xffff).let { if (norm) it / 65535f else it.toFloat() }; 5121 -> (b.get(p).toInt() and 0xff).let { if (norm) it / 255f else it.toFloat() }; 5122 -> b.getShort(p).let { if (norm) it / 32767f else it.toFloat() }; else -> b.get(p).let { if (norm) it / 127f else it.toFloat() } } }
        }
        nodes = list("nodes").map { n -> Node(n["name"] as? String ?: "", floats(n["translation"]) ?: floatArrayOf(0f, 0f, 0f), floats(n["rotation"]) ?: floatArrayOf(0f, 0f, 0f, 1f), floats(n["scale"]) ?: floatArrayOf(1f, 1f, 1f), ((n["children"] as? List<*>) ?: emptyList<Any>()).map { (it as Double).toInt() }.toIntArray(), int(n, "mesh"), int(n, "skin")) }
        parent = IntArray(nodes.size) { -1 }; nodes.forEachIndexed { i, n -> n.children.forEach { parent[it] = i } }
        roots = nodes.indices.filter { parent[it] < 0 }
        @Suppress("UNCHECKED_CAST")
        meshes = list("meshes").map { m -> (m["primitives"] as List<Map<String, Any?>>).filter { int(it, "mode", 4) == 4 }.map { p -> val at = p["attributes"] as Map<String, Any?>
            val pos = read(int(at, "POSITION")); val count = pos.size / 3
            Prim(pos, int(at, "NORMAL").let { if (it >= 0) read(it) else FloatArray(count * 3) }, int(at, "TEXCOORD_0").let { if (it >= 0) read(it) else null }, int(at, "JOINTS_0").let { if (it >= 0) read(it) else null }, int(at, "WEIGHTS_0").let { if (it >= 0) read(it) else null },
                int(p, "indices").let { if (it >= 0) read(it).let { a -> IntArray(a.size) { k -> a[k].toInt() } } else IntArray(count) { it } }) } }
        val skin = list("skins").firstOrNull()
        @Suppress("UNCHECKED_CAST")
        joints = (skin?.get("joints") as? List<Double>)?.map { it.toInt() }?.toIntArray() ?: IntArray(0)
        inverse = if (skin != null && int(skin, "inverseBindMatrices") >= 0) read(int(skin, "inverseBindMatrices")).let { m -> List(joints.size) { m.copyOfRange(it * 16, it * 16 + 16) } } else List(joints.size) { Mat4.identity() }
        @Suppress("UNCHECKED_CAST")
        clips = list("animations").associate { a -> val samplers = a["samplers"] as List<Map<String, Any?>>
            val ch = (a["channels"] as List<Map<String, Any?>>).mapNotNull { c -> val tg = c["target"] as Map<String, Any?>; val s = samplers[int(c, "sampler")]; val path = (tg["path"] as String)
                if (path !in setOf("translation", "rotation", "scale")) null else Channel(int(tg, "node"), path[0], read(int(s, "input")), read(int(s, "output")), s["interpolation"] == "STEP") }
            val name = a["name"] as? String ?: "anim"; name to Clip(name, ch.maxOfOrNull { it.times.last() } ?: 0f, ch) }
        texture = run { val m = list("materials").firstOrNull() ?: return@run null
            @Suppress("UNCHECKED_CAST") val tex = ((m["pbrMetallicRoughness"] as? Map<String, Any?>)?.get("baseColorTexture") as? Map<String, Any?>)?.let { int(it, "index") } ?: return@run null
            val src = list("textures").getOrNull(tex)?.let { int(it, "source") } ?: return@run null; val v = views[int(list("images")[src], "bufferView")]
            val at = binAt + int(v, "byteOffset", 0); data.copyOfRange(at, at + int(v, "byteLength")) }
    }

    private fun sample(c: Channel, t: Float, out: FloatArray) {
        val n = if (c.path == 'r') 4 else 3; val ts = c.times; var k = 0
        while (k < ts.size - 2 && ts[k + 1] <= t) k++
        if (ts.size == 1 || t <= ts[0]) { System.arraycopy(c.values, 0, out, 0, n); return }
        if (t >= ts.last()) { System.arraycopy(c.values, (ts.size - 1) * n, out, 0, n); return }
        val f = if (c.step) 0f else ((t - ts[k]) / (ts[k + 1] - ts[k])).coerceIn(0f, 1f); val a = k * n; val b = (k + 1) * n
        if (n == 4) { val q = Quat.slerp(Quat(c.values[a], c.values[a + 1], c.values[a + 2], c.values[a + 3]), Quat(c.values[b], c.values[b + 1], c.values[b + 2], c.values[b + 3]), f); out[0] = q.x; out[1] = q.y; out[2] = q.z; out[3] = q.w }
        else for (i in 0 until 3) out[i] = c.values[a + i] + (c.values[b + i] - c.values[a + i]) * f
    }

    /** Animatsiyaning [t] soniyasidagi har tugunning umumiy matritsasi. */
    private fun pose(clip: Clip?, t: Float): Array<FloatArray> {
        val tr = Array(nodes.size) { nodes[it].t.copyOf() }; val ro = Array(nodes.size) { nodes[it].r.copyOf() }; val sc = Array(nodes.size) { nodes[it].s.copyOf() }
        clip?.channels?.forEach { a -> val c = a as Channel; if (c.node in nodes.indices) sample(c, t, when (c.path) { 't' -> tr[c.node]; 'r' -> ro[c.node]; else -> sc[c.node] }) }
        val g = Array(nodes.size) { Mat4.identity() }
        fun visit(i: Int, p: FloatArray) { g[i] = Mat4.mul(p, Mat4.trs(Vec3(tr[i][0], tr[i][1], tr[i][2]), Quat(ro[i][0], ro[i][1], ro[i][2], ro[i][3]).normalized(), Vec3(sc[i][0], sc[i][1], sc[i][2]))); nodes[i].children.forEach { visit(it, g[i]) } }
        roots.forEach { visit(it, Mat4.identity()) }
        return g
    }

    /**
     * Bitta kadr to'ri. [hide] — nomida shu so'zlar bo'lgan qismlar (masalan ortiqcha qurollar) chizilmaydi.
     * Natija: oyog'i y=0 da, bo'yi [height] metr, oldi −z tomonga qaragan.
     */
    fun frame(clip: String?, t: Float, height: Float, hide: (String) -> Boolean = { false }): Shape {
        val g = pose(clips[clip], t); val jm = Array(joints.size) { Mat4.mul(g[joints[it]], inverse[it]) }
        // Ibtidoiy massivlar: har kadrda minglab Float/Int qutilanmaydi — pishirish tez va xotira tejaladi.
        var nv = 0; var ni0 = 0
        for (n in nodes) { if (n.mesh < 0 || hide(n.name)) continue; for (p in meshes[n.mesh]) { nv += p.pos.size / 3; ni0 += p.idx.size } }
        val arr = FloatArray(nv * 8); val ix = cachedIndex ?: IntArray(ni0); var o = 0; var io = 0; val fill = cachedIndex == null
        for ((ni, n) in nodes.withIndex()) {
            if (n.mesh < 0 || hide(n.name)) continue
            for (p in meshes[n.mesh]) {
                val base = o / 8; val count = p.pos.size / 3
                for (i in 0 until count) {
                    var px = 0f; var py = 0f; var pz = 0f; var nx = 0f; var ny = 0f; var nz = 0f
                    val x = p.pos[i * 3]; val y = p.pos[i * 3 + 1]; val z = p.pos[i * 3 + 2]; val a = p.nor[i * 3]; val bb = p.nor[i * 3 + 1]; val c = p.nor[i * 3 + 2]
                    if (n.skin >= 0 && p.joints != null && p.weights != null) {
                        for (k in 0 until 4) { val w = p.weights[i * 4 + k]; if (w <= 0f) continue; val m = jm[p.joints[i * 4 + k].toInt().coerceIn(0, jm.size - 1)]
                            px += w * (m[0] * x + m[4] * y + m[8] * z + m[12]); py += w * (m[1] * x + m[5] * y + m[9] * z + m[13]); pz += w * (m[2] * x + m[6] * y + m[10] * z + m[14])
                            nx += w * (m[0] * a + m[4] * bb + m[8] * c); ny += w * (m[1] * a + m[5] * bb + m[9] * c); nz += w * (m[2] * a + m[6] * bb + m[10] * c) }
                    } else { val m = g[ni]; px = m[0] * x + m[4] * y + m[8] * z + m[12]; py = m[1] * x + m[5] * y + m[9] * z + m[13]; pz = m[2] * x + m[6] * y + m[10] * z + m[14]; nx = m[0] * a + m[4] * bb + m[8] * c; ny = m[1] * a + m[5] * bb + m[9] * c; nz = m[2] * a + m[6] * bb + m[10] * c }
                    val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
                    arr[o] = px; arr[o + 1] = py; arr[o + 2] = pz; arr[o + 3] = nx / l; arr[o + 4] = ny / l; arr[o + 5] = nz / l; arr[o + 6] = p.uv?.get(i * 2) ?: 0f; arr[o + 7] = p.uv?.get(i * 2 + 1) ?: 0f; o += 8
                }
                if (fill) for (k in p.idx) ix[io++] = base + k
            }
        }
        val scale = height / restHeight
        // glTF oldi +z; o'yinlarimizda qahramon −z ga qaraydi: 180° burish.
        for (i in 0 until arr.size / 8) { val o = i * 8; arr[o] = -arr[o] * scale; arr[o + 1] = arr[o + 1] * scale; arr[o + 2] = -arr[o + 2] * scale; arr[o + 3] = -arr[o + 3]; arr[o + 5] = -arr[o + 5] }
        return Shape(arr, ix, listOf(ZERO), height * .25f)
    }
    /** Animatsiyasiz model, berilgan masshtabda (masalan shahar bloklari va mashinalar). */
    fun model(scale: Float): Shape = frame(null, 0f, restHeight * scale)
    /** Dam olish holatidagi bo'y (animatsiyasiz). */
    val restHeight: Float by lazy { val s = frameRaw(); var top = 0f; for (i in 0 until s.size / 8) top = maxOf(top, s[i * 8 + 1]); top.coerceAtLeast(.01f) }
    private fun frameRaw(): FloatArray { val g = pose(null, 0f); val out = ArrayList<Float>(); for ((ni, n) in nodes.withIndex()) { if (n.mesh < 0) continue; for (p in meshes[n.mesh]) for (i in 0 until p.pos.size / 3) { val m = g[ni]; out += 0f; out += m[1] * p.pos[i * 3] + m[5] * p.pos[i * 3 + 1] + m[9] * p.pos[i * 3 + 2] + m[13]; repeat(6) { out += 0f } } }; return out.toFloatArray() }

    /** Animatsiyani [fps] tezlikda kadrlarga pishiradi. */
    fun bake(clip: String, fps: Float, height: Float, hide: (String) -> Boolean = { false }): List<Shape> {
        val c = clips[clip] ?: return listOf(frame(null, 0f, height, hide)); val n = (c.length * fps).toInt().coerceIn(1, 24)
        // Hamma kadrlarda uchlar tartibi bir xil: indekslar massivi bitta, umumiy.
        val first = frame(clip, 0f, height, hide); cachedIndex = first.indices
        try { return listOf(first) + List(n - 1) { frame(clip, c.length * (it + 1) / n, height, hide) } } finally { cachedIndex = null }
    }
    private var cachedIndex: IntArray? = null
}
