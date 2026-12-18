package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.max

/** Skanerlangan bulutni ko'rish: qo'l yoki barmoq bilan surib aylantiriladi, chimchilab ikki qo'l bilan yaqinlashtirish shart emas. */
class ScanView(private val scan: Scan) : Game("3D skan", "Surib aylantiring. Nuqtalar — kamera chuqurligidan olingan haqiqiy shakl.") {
    override val meshes = Kit.meshes
    override val camera = look(Vec3(0f, .25f, .75f), Vec3(0f, 0f, 0f))
    override val needWide = .32f; override val needTall = .30f
    override val ground: Float? = null
    override val place = Place.SPACE
    private var yaw = 0f; private var pitch = 0f; private var last: Vec3? = null
    override fun reset() { yaw = 0f; pitch = 0f }
    override fun options() = listOf("Old tomondan" to { yaw = 0f; pitch = 0f }, "Yon tomondan" to { yaw = 1.57f; pitch = 0f })
    override fun step(i: GameInput) {
        val p = i.pointers.firstOrNull { it.down }
        if (p != null) { val at = p.ray.at(.6f); last?.let { o -> yaw += (at.x - o.x) * 9f; pitch = (pitch + (at.y - o.y) * 6f).coerceIn(-1.2f, 1.2f) }; last = at } else last = null
        if (p == null) yaw += i.dt * .25f
        val n = scan.count; status = if (n == 0) "Skan bo‘sh" else "$n nuqta"; if (n == 0) return
        val c = scan.center; var r = 0f; for (k in 0 until n step max(1, n / 400)) r = max(r, (scan.point(k) - c).length()); val s = .22f / r.coerceAtLeast(.05f)
        val q = axisX(pitch) * axisY(yaw); val step = max(1, (n + 5999) / 6000); val d = .006f * s / .22f * .9f
        for (k in 0 until n step step) { val col = scan.color(k); draw(Kit.BOX, Pose(q.rotate((scan.point(k) - c) * s)), rgb((col shr 16 and 255) / 255f, (col shr 8 and 255) / 255f, (col and 255) / 255f), rough = 1f, glow = .35f, scale = Vec3(d, d, d).let { if (it.x < .003f) Vec3(.003f, .003f, .003f) else it }) }
    }
}
