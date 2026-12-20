package uz.m1.v5.kernel.konter

import kotlin.math.abs
import kotlin.random.Random

/**
 * Konter xaritalari: o'lchami har xil joy uchun.
 *  - Kvartira (10×15 m): kichik, tez to'qnashuv; xonada yurib + joystik bilan qulay.
 *  - Ombor (20×26 m): konteynerlar va javonlar, uzoq masofa.
 *  - Hovli (28×31 m): katta ochiq hovli.
 *  - Mening xonam: ARCore skanerlagan haqiqiy xonangiz — devorlaringiz to'siq bo'ladi (pastda [realRoom]).
 */
object Arena {
    private fun c(x0: Float, z0: Float, x1: Float, z1: Float) = Box(x0, z0, x1, z1, 1.1f, Box.Kind.CRATE)
    private fun w(x0: Float, z0: Float, x1: Float, z1: Float, h: Float = 2.4f) = Box(x0, z0, x1, z1, h, Box.Kind.WALL)
    private fun m(x0: Float, z0: Float, x1: Float, z1: Float) = Box(x0, z0, x1, z1, 2.6f, Box.Kind.METAL)

    val FLAT = MapDef(
        "Kvartira", -5f, 5f, -13f, 2f,
        boxes = listOf(
            w(-1.2f, -7.4f, 1.2f, -6.6f, 2.2f),                       // o'rtadagi devor: A va B ni ajratadi
            c(-4.2f, -8.6f, -3.2f, -7.6f), c(-2.4f, -6.2f, -1.6f, -5.4f), // A yashiklari
            c(3.2f, -8.6f, 4.2f, -7.6f), c(1.6f, -6.2f, 2.4f, -5.4f),     // B yashiklari
            c(-2.2f, -3.2f, -1.4f, -2.4f), c(1.4f, -3.2f, 2.2f, -2.4f),   // uy oldi
            w(-5f, -10.6f, -1f, -10f), w(1f, -10.6f, 5f, -10f),           // uzoq devor, o'rtada eshik
            c(-3f, -12f, -2.2f, -11.2f), c(2.2f, -12f, 3f, -11.2f),
        ),
        sites = listOf(Site("A", -3.2f, -7f, 1.6f), Site("B", 3.2f, -7f, 1.6f)),
        homeSpawns = listOf(0f to 0f, -1.5f to 0.8f, 1.5f to 0.8f, -3f to 1.2f, 3f to 1.2f),
        farSpawns = listOf(0f to -12.2f, -1.3f to -12.4f, 1.3f to -12.4f, -4f to -12.4f, 4f to -12.4f),
    )

    val WAREHOUSE = MapDef(
        "Ombor", -10f, 10f, -24f, 2f,
        boxes = listOf(
            m(-1.2f, -15f, 1.2f, -9f),                                        // o'rtadagi konteyner
            m(-10f, -18f, -4.5f, -16.6f), m(4.5f, -18f, 10f, -16.6f),         // A va B orqasi
            c(-7.6f, -13.4f, -6.4f, -12.2f), c(-5f, -11f, -3.8f, -9.8f), c(-8.8f, -10.4f, -7.8f, -9.4f),
            c(6.4f, -13.4f, 7.6f, -12.2f), c(3.8f, -11f, 5f, -9.8f), c(7.8f, -10.4f, 8.8f, -9.4f),
            c(-3.4f, -4.6f, -2.2f, -3.4f), c(2.2f, -4.6f, 3.4f, -3.4f),       // uy oldi
            m(-9f, -6.5f, -7.6f, -3.5f), m(7.6f, -6.5f, 9f, -3.5f),           // yon javonlar
            w(-10f, -20f, -2f, -19.2f), w(2f, -20f, 10f, -19.2f),             // uzoq devor
            c(-4f, -22f, -2.8f, -20.8f), c(2.8f, -22f, 4f, -20.8f),
        ),
        sites = listOf(Site("A", -6f, -12f, 2.2f), Site("B", 6f, -12f, 2.2f)),
        homeSpawns = listOf(0f to 0f, -1.5f to 1f, 1.5f to 1f, -3f to 1.5f, 3f to 1.5f),
        farSpawns = listOf(0f to -22.5f, -1.5f to -23f, 1.5f to -23f, -5.5f to -22.8f, 5.5f to -22.8f),
    )

    val ALL get() = listOf(FLAT, WAREHOUSE, MapDef.YARD)

    /**
     * Haqiqiy xona: [minX..maxX, minZ..maxZ] — skanerlangan pol (o'yin koordinatasi, o'yinchi (0,0) da −Z ga qarab).
     * [walls]: ARCore topgan tik tekisliklar (REAL turidagi Box). Yashiklar xonaning uzoq yarmida, devordan 0.8 m
     * uzoqda va o'rtadagi yurish yo'lagini to'smaydigan qilib qo'yiladi. Dushmanlar uzoq chetdagi "eshik"lardan chiqadi.
     */
    fun realRoom(minX: Float, maxX: Float, minZ: Float, maxZ: Float, walls: List<Box>, seed: Int = 1): MapDef {
        val x0 = minOf(minX, -1.5f); val x1 = maxOf(maxX, 1.5f)
        val z0 = minOf(minZ, -3f); val z1 = maxOf(maxZ, 1f)
        val rnd = Random(seed)
        val real = walls.map { it.copy(kind = Box.Kind.REAL) }
        fun freeAt(x: Float, z: Float) = real.none { it.contains(x, z, 0.45f) } && x in x0..x1 && z in z0..z1
        val mid = (z0 + z1) / 2
        val home = listOf(0f to 0f, -0.6f to 0.4f, 0.6f to 0.4f).filter { (x, z) -> freeAt(x, z) }.ifEmpty { listOf(0f to 0f) }
        // Faqat uydan yurib borsa bo'ladigan kataklar (burilgan xonada chegara to'rtburchagi devordan tashqariga chiqadi).
        val wallsOnly = MapDef(PROBE, x0, x1, z0, z1, real, emptyList(), home, home)
        val nav = NavGrid(wallsOnly)
        val (hx, hz) = home[0]
        val open = ArrayList<Pair<Float, Float>>()
        var gz = z0 + 0.5f
        while (gz <= z1 - 0.3f) {
            var gx = x0 + 0.5f
            while (gx <= x1 - 0.5f) {
                if (freeAt(gx, gz) && !wallsOnly.blocked(gx, gz, 0.4f) && nav.reachable(hx, hz, gx, gz)) open += gx to gz
                gx += 0.5f
            }
            gz += 0.5f
        }
        // Dushman chiqadigan joylar: uydan eng uzoq, bir-biridan kamida 1 m.
        val far = ArrayList<Pair<Float, Float>>()
        val farN = (open.size * 0.25f / 8f).toInt().coerceIn(2, 5)   // har katak 0.25 m²
        for (p in open.filter { it.second < mid }.sortedByDescending { (x, z) -> (x - hx) * (x - hx) + (z - hz) * (z - hz) }) {
            if (far.size >= farN) break
            if (far.all { (x, z) -> (x - p.first) * (x - p.first) + (z - p.second) * (z - p.second) >= 1f }) far += p
        }
        if (far.isEmpty()) far += (open.minByOrNull { it.second } ?: (0f to z0 + 0.6f))
        val spawns = home + far
        // Nuqta: o'rta chiziqda, uy bilan uzoq orasida.
        val (fx0, fz0) = far[0]
        val tx = (hx + fx0) / 2; val tz = (hz + fz0) / 2
        val sp = open.filter { (x, z) -> spawns.none { (sx, sz) -> (x - sx) * (x - sx) + (z - sz) * (z - sz) < 1f } }
            .minByOrNull { (x, z) -> (x - tx) * (x - tx) + (z - tz) * (z - tz) } ?: (tx to tz)
        val site = Site("A", sp.first, sp.second, 0.9f)
        val crates = ArrayList<Box>()
        val openArea = open.size * 0.25f
        val want = (openArea / 6f).toInt().coerceIn(1, 5)
        val half = if (openArea < 30f) 0.3f else 0.4f
        var tries = 0
        while (crates.size < want && tries++ < 300) {
            val cx = x0 + 0.8f + rnd.nextFloat() * (x1 - x0 - 1.6f)
            val cz = z0 + 0.8f + rnd.nextFloat() * (z1 - z0 - 1.6f).coerceAtLeast(0.1f)
            if (cx * cx + cz * cz < 1.44f) continue                         // o'yinchi yonida emas
            if (segDist(cx, cz, hx, hz, fx0, fz0) < 0.75f) continue        // uy va dushman orasidagi to'g'ri yo'lak bo'sh
            val b = Box(cx - half, cz - half, cx + half, cz + half, 1.0f, Box.Kind.CRATE)
            if (real.any { it.contains(cx, cz, half + 0.3f) } || crates.any { it.contains(cx, cz, 1.4f) }) continue
            if (spawns.any { (x, z) -> b.contains(x, z, 0.6f) } || b.contains(site.x, site.z, 0.3f)) continue
            if (open.none { (x, z) -> b.contains(x, z) }) continue           // xona ichida
            // Yashik yo'lni to'smasin: qo'yib ko'rib tekshiramiz.
            val test = MapDef(PROBE, x0, x1, z0, z1, real + crates + b, listOf(site), home, far)
            if (validate(test).isNotEmpty()) continue
            crates += b
        }
        return MapDef("Mening xonam", x0, x1, z0, z1, boxes = real + crates, sites = listOf(site), homeSpawns = home, farSpawns = far)
    }

    private const val PROBE = "sinov"

    /** Nuqtadan kesmagacha masofa. */
    fun segDist(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax; val dz = bz - az
        val l2 = dx * dx + dz * dz
        val t = if (l2 < 1e-6f) 0f else (((px - ax) * dx + (pz - az) * dz) / l2).coerceIn(0f, 1f)
        val qx = ax + dx * t - px; val qz = az + dz * t - pz
        return kotlin.math.sqrt(qx * qx + qz * qz)
    }

    /** Xarita to'g'ri qurilganini tekshirish: spawnlar ochiq, hamma nuqtaga yo'l bor. Xatolar ro'yxati (bo'sh — joyida). */
    fun validate(map: MapDef): List<String> {
        val errs = ArrayList<String>()
        val nav = NavGrid(map)
        for ((x, z) in map.homeSpawns + map.farSpawns) if (map.blocked(x, z, 0.3f)) errs += "${map.name}: spawn ($x,$z) to'siq ichida"
        val (hx, hz) = map.homeSpawns[0]; val (fx, fz) = map.farSpawns[0]
        if (!nav.reachable(hx, hz, fx, fz)) errs += "${map.name}: uy va uzoq tomon ulanmagan"
        for (s in map.sites) {
            if (!nav.reachable(hx, hz, s.x, s.z)) errs += "${map.name}: ${s.name} ga uydan yo'l yo'q"
            if (!nav.reachable(fx, fz, s.x, s.z)) errs += "${map.name}: ${s.name} ga uzoqdan yo'l yo'q"
        }
        if (map.name != PROBE && map.boxes.count { it.kind != Box.Kind.REAL } < 1) errs += "${map.name}: yashirinadigan joy yo'q"
        return errs
    }
}
