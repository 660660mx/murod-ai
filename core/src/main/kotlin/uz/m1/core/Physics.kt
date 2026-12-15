package uz.m1.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Jism materiali. [stiffness] 1 — qattiq, undan kichik — yumshoq jism. */
data class Material(
    val density: Float = 600f, val friction: Float = 0.5f, val bounce: Float = 0.2f,
    val stiffness: Float = 1f, val drag: Float = 0.12f,
)

/** Kinematik shar: barmoq bo'g'ini. U jismlarni suradi, o'zi esa faqat qo'lga bo'ysunadi. */
data class Pusher(val pos: Vec3, val radius: Float, val velocity: Vec3)

/** To'siq: markazi, burilishi va yarim o'lchamlari bo'lgan yupqa taxta (oyna). */
data class Slab(val pose: Pose, val halfW: Float, val halfH: Float)

/**
 * Jism sharchalardan iborat; shakli har qadamda "shape matching" (Müller va b., 2005) bilan tiklanadi.
 * Shu bitta usul qattiq va yumshoq jismlarni birday hisoblaydi.
 */
class Body(
    val id: Int, rest: List<Vec3>, val particleRadius: Float, val mass: Float, val material: Material, at: Pose,
) {
    val count = rest.size
    internal val rx: FloatArray; internal val ry: FloatArray; internal val rz: FloatArray
    internal val x = FloatArray(count); internal val y = FloatArray(count); internal val z = FloatArray(count)
    internal val px = FloatArray(count); internal val py = FloatArray(count); internal val pz = FloatArray(count)
    internal val vx = FloatArray(count); internal val vy = FloatArray(count); internal val vz = FloatArray(count)
    /** Jism markazidan eng uzoq nuqtagacha. */
    val reach: Float
    var pose = at; internal set
    var velocity = ZERO; internal set
    var contacts = 0; internal set
    var asleep = false; internal set
    internal var still = 0f
    internal var impact = 0f
    internal var impactNormal = ZERO
    internal var goal: Pose? = null
    val held get() = goal != null
    /** Yumshoq jismning cho'zilishi: model matritsasiga ko'paytiriladigan 3x3 (ustunlar bo'yicha). */
    val deform = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    internal val restInverse: FloatArray
    /** Sharchalar markazining model boshiga nisbatan o'rni. */
    val offset: Vec3

    init {
        var c = ZERO
        for (p in rest) c += p
        c *= 1f / count
        // Model koordinatalari o'zgarmasligi uchun markaz siljishi saqlanadi.
        offset = c
        rx = FloatArray(count) { rest[it].x - c.x }; ry = FloatArray(count) { rest[it].y - c.y }; rz = FloatArray(count) { rest[it].z - c.z }
        reach = rest.maxOf { (it - c).length() } + particleRadius
        val q = FloatArray(9)
        for (i in 0 until count) {
            val r = floatArrayOf(rx[i], ry[i], rz[i])
            for (a in 0..2) for (b in 0..2) q[b * 3 + a] += r[a] * r[b]
        }
        val e = 1e-7f * count
        q[0] += e; q[4] += e; q[8] += e
        restInverse = invert3(q)
        place(at)
    }

    fun place(p: Pose) {
        pose = p
        val c = p.apply(offset)
        for (i in 0 until count) {
            val r = p.rot.rotate(Vec3(rx[i], ry[i], rz[i])) + c
            x[i] = r.x; y[i] = r.y; z[i] = r.z; vx[i] = 0f; vy[i] = 0f; vz[i] = 0f
        }
        velocity = ZERO; asleep = false; still = 0f
    }

    val center get() = pose.apply(offset)

    fun matrix(scale: Float = 1f): FloatArray {
        val r = Mat4.trs(center, pose.rot, Vec3(1f, 1f, 1f))
        val d = FloatArray(16)
        for (c in 0..2) for (k in 0..2) d[c * 4 + k] = deform[c * 3 + k] * scale
        d[15] = 1f
        val o = Mat4.trs(-offset, Quat.IDENTITY, Vec3(1f, 1f, 1f))
        return Mat4.mul(Mat4.mul(r, d), o)
    }

    internal companion object {
        fun invert3(m: FloatArray): FloatArray {
            val (a, b, c) = Triple(Vec3(m[0], m[1], m[2]), Vec3(m[3], m[4], m[5]), Vec3(m[6], m[7], m[8]))
            val r0 = b.cross(c); val r1 = c.cross(a); val r2 = a.cross(b)
            val d = 1f / a.dot(r0)
            return floatArrayOf(r0.x * d, r1.x * d, r2.x * d, r0.y * d, r1.y * d, r2.y * d, r0.z * d, r1.z * d, r2.z * d)
        }
    }
}

class Physics {
    val bodies = ArrayList<Body>()
    var gravity = -5.5f
    var floorY = -0.22f
    var pushers: List<Pusher> = emptyList()
    var slabs: List<Slab> = emptyList()
    private var carry = 0f

    fun grab(b: Body, goal: Pose) { b.goal = goal; wake(b) }
    fun release(b: Body, throwVelocity: Vec3) {
        b.goal = null
        val v = throwVelocity.let { if (it.length() > 3f) it.normalized() * 3f else it }
        for (i in 0 until b.count) { b.vx[i] = lerp(b.vx[i], v.x, .5f); b.vy[i] = lerp(b.vy[i], v.y, .5f); b.vz[i] = lerp(b.vz[i], v.z, .5f) }
        wake(b)
    }
    private fun wake(b: Body) { b.asleep = false; b.still = 0f }

    /** Qat'iy qadam: FPS o'zgarsa ham harakat bir xil. */
    fun step(dt: Float) {
        carry = min(carry + dt, 0.05f)
        while (carry >= STEP) { sub(STEP); carry -= STEP }
    }

    private fun sub(h: Float) {
        for (b in bodies) {
            b.contacts = 0
            if (b.asleep && (b.goal != null || pushers.any { (it.pos - b.center).length() < b.reach + it.radius + 0.01f })) wake(b)
            if (b.asleep) continue
            val g = if (b.goal != null) 0f else gravity
            val k = (1 - b.material.drag * h * 4).coerceIn(0f, 1f)
            for (i in 0 until b.count) {
                b.vy[i] += g * h
                b.vx[i] *= k; b.vy[i] *= k; b.vz[i] *= k
                b.px[i] = b.x[i]; b.py[i] = b.y[i]; b.pz[i] = b.z[i]
                b.x[i] += b.vx[i] * h; b.y[i] += b.vy[i] * h; b.z[i] += b.vz[i] * h
            }
        }
        repeat(2) {
            for (i in bodies.indices) for (j in i + 1 until bodies.size) collide(bodies[i], bodies[j])
            for (b in bodies) if (!b.asleep) { static(b); match(b, h) }
        }
        for (b in bodies) {
            if (b.asleep) continue
            static(b)
            var sx = 0f; var sy = 0f; var sz = 0f
            for (i in 0 until b.count) {
                b.vx[i] = (b.x[i] - b.px[i]) / h; b.vy[i] = (b.y[i] - b.py[i]) / h; b.vz[i] = (b.z[i] - b.pz[i]) / h
                sx += b.vx[i]; sy += b.vy[i]; sz += b.vz[i]
            }
            b.velocity = Vec3(sx, sy, sz) * (1f / b.count)
            if (b.impact > 0f && b.goal == null) {
                val add = b.impact * b.material.bounce - b.velocity.dot(b.impactNormal)
                if (add > 0) {
                    val d = b.impactNormal * add
                    for (i in 0 until b.count) { b.vx[i] += d.x; b.vy[i] += d.y; b.vz[i] += d.z }
                    b.velocity += d
                }
            }
            b.impact = 0f
            var energy = 0f
            for (i in 0 until b.count) energy = max(energy, b.vx[i] * b.vx[i] + b.vy[i] * b.vy[i] + b.vz[i] * b.vz[i])
            b.still = if (energy < 0.0016f && b.goal == null && b.contacts > 0) b.still + h else 0f
            if (b.still > 0.6f) { b.asleep = true; b.vx.fill(0f); b.vy.fill(0f); b.vz.fill(0f); b.velocity = ZERO }
        }
    }

    private fun collide(a: Body, b: Body) {
        if (a.asleep && b.asleep) return
        if ((a.center - b.center).length() > a.reach + b.reach + 0.03f) return
        val r = a.particleRadius + b.particleRadius
        val total = a.mass + b.mass
        val wa = if (a.goal != null && b.goal == null) 0.1f else b.mass / total
        val wb = 1 - wa
        val mu = (a.material.friction + b.material.friction) / 2
        var hit = false
        for (i in 0 until a.count) for (j in 0 until b.count) {
            val dx = a.x[i] - b.x[j]; val dy = a.y[i] - b.y[j]; val dz = a.z[i] - b.z[j]
            val d2 = dx * dx + dy * dy + dz * dz
            if (d2 >= r * r || d2 < 1e-12f) continue
            hit = true
            val d = sqrt(d2); val push = (r - d) / d
            a.x[i] += dx * push * wa; a.y[i] += dy * push * wa; a.z[i] += dz * push * wa
            b.x[j] -= dx * push * wb; b.y[j] -= dy * push * wb; b.z[j] -= dz * push * wb
            val n = Vec3(dx / d, dy / d, dz / d)
            val rel = Vec3(a.x[i] - a.px[i] - b.x[j] + b.px[j], a.y[i] - a.py[i] - b.y[j] + b.py[j], a.z[i] - a.pz[i] - b.z[j] + b.pz[j])
            val t = rel - n * rel.dot(n)
            val tl = t.length()
            if (tl > 1e-7f) {
                val f = min(1f, mu * (r - d) / tl)
                a.x[i] -= t.x * f * wa; a.y[i] -= t.y * f * wa; a.z[i] -= t.z * f * wa
                b.x[j] += t.x * f * wb; b.y[j] += t.y * f * wb; b.z[j] += t.z * f * wb
            }
        }
        if (hit) {
            a.contacts++; b.contacts++
            if (a.asleep && b.velocity.length() > 0.06f) wake(a)
            if (b.asleep && a.velocity.length() > 0.06f) wake(b)
        }
    }

    private fun push(b: Body, i: Int, n: Vec3, depth: Float, surface: Vec3, h: Float) {
        b.contacts++
        b.x[i] += n.x * depth; b.y[i] += n.y * depth; b.z[i] += n.z * depth
        val dx = b.x[i] - b.px[i] - surface.x * h; val dy = b.y[i] - b.py[i] - surface.y * h; val dz = b.z[i] - b.pz[i] - surface.z * h
        val dn = dx * n.x + dy * n.y + dz * n.z
        val tx = dx - n.x * dn; val ty = dy - n.y * dn; val tz = dz - n.z * dn
        val tl = sqrt(tx * tx + ty * ty + tz * tz)
        if (tl > 1e-8f) {
            val f = min(1f, b.material.friction * (depth + 2e-5f) / tl)
            b.x[i] -= tx * f; b.y[i] -= ty * f; b.z[i] -= tz * f
        }
        // Sakrash butun jismga beriladi: zarba tezligi eslab qolinadi.
        val hit = -(b.velocity - surface).dot(n)
        if (hit > 0.25f && hit > b.impact) { b.impact = hit; b.impactNormal = n }
    }

    private fun static(b: Body) {
        val r = b.particleRadius
        for (i in 0 until b.count) {
            val d = floorY + r - b.y[i]
            if (d > 0) push(b, i, UP, d, ZERO, STEP)
        }
        val c = b.center
        for (p in pushers) {
            if ((p.pos - c).length() > b.reach + p.radius + 0.02f) continue
            for (i in 0 until b.count) {
                val q = Vec3(b.x[i], b.y[i], b.z[i]) - p.pos
                val l = q.length(); val depth = r + p.radius - l
                if (depth > 0 && l > 1e-6f && b.goal == null) push(b, i, q * (1 / l), min(depth, 0.012f), p.velocity, STEP)
            }
        }
        for (s in slabs) {
            if (abs(s.pose.inverse().apply(c).z) > b.reach + 0.02f) continue
            val inv = s.pose.inverse(); val n = s.pose.rot.rotate(Vec3(0f, 0f, 1f))
            for (i in 0 until b.count) {
                val q = inv.apply(Vec3(b.x[i], b.y[i], b.z[i]))
                if (abs(q.x) > s.halfW || abs(q.y) > s.halfH) continue
                val was = inv.apply(Vec3(b.px[i], b.py[i], b.pz[i])).z
                val sign = if (was >= 0) 1f else -1f
                val depth = r - q.z * sign
                if (depth > 0 && depth < 0.05f && b.goal == null) push(b, i, n * sign, depth, ZERO, STEP)
            }
        }
    }

    private fun match(b: Body, h: Float) {
        var cx = 0f; var cy = 0f; var cz = 0f
        for (i in 0 until b.count) { cx += b.x[i]; cy += b.y[i]; cz += b.z[i] }
        cx /= b.count; cy /= b.count; cz /= b.count
        val a = FloatArray(9)
        for (i in 0 until b.count) {
            val ex = b.x[i] - cx; val ey = b.y[i] - cy; val ez = b.z[i] - cz
            a[0] += ex * b.rx[i]; a[1] += ey * b.rx[i]; a[2] += ez * b.rx[i]
            a[3] += ex * b.ry[i]; a[4] += ey * b.ry[i]; a[5] += ez * b.ry[i]
            a[6] += ex * b.rz[i]; a[7] += ey * b.rz[i]; a[8] += ez * b.rz[i]
        }
        var q = rotation(a, b.pose.rot)
        var c = Vec3(cx, cy, cz)
        b.goal?.let { g ->
            // Qo'lga ergashish: massasi katta jism biroz kechroq yetib keladi.
            val k = (1 - Math.exp((-h / (0.018f + 0.02f * min(b.mass, 2f))).toDouble())).toFloat()
            c = lerp(c, g.apply(b.offset), k); q = Quat.slerp(q, g.rot, k)
        }
        val s = if (b.goal != null) max(b.material.stiffness, .35f) else b.material.stiffness
        // Yumshoq jism biroz chiziqli deformatsiyalanadi, lekin hajmi saqlanadi.
        if (b.material.stiffness < 1f) {
            val lin = FloatArray(9)
            for (col in 0..2) for (row in 0..2) for (k in 0..2) lin[col * 3 + row] += a[k * 3 + row] * b.restInverse[col * 3 + k]
            val inv = q.inverse()
            val cols = List(3) { inv.rotate(Vec3(lin[it * 3], lin[it * 3 + 1], lin[it * 3 + 2])) }
            val det = cols[0].dot(cols[1].cross(cols[2])).coerceIn(.3f, 3f)
            val v = Math.cbrt(1.0 / det).toFloat()
            for (col in 0..2) {
                val e = cols[col] * v
                val t = floatArrayOf(e.x, e.y, e.z)
                for (row in 0..2) b.deform[col * 3 + row] = lerp(b.deform[col * 3 + row], t[row].coerceIn(-1.6f, 1.6f), .5f)
            }
        }
        for (i in 0 until b.count) {
            var g = Vec3(b.rx[i], b.ry[i], b.rz[i])
            if (b.material.stiffness < 1f) {
                val d = b.deform; val f = .55f
                val m = Vec3(d[0] * g.x + d[3] * g.y + d[6] * g.z, d[1] * g.x + d[4] * g.y + d[7] * g.z, d[2] * g.x + d[5] * g.y + d[8] * g.z)
                g = lerp(g, m, f)
            }
            g = q.rotate(g) + c
            b.x[i] += (g.x - b.x[i]) * s; b.y[i] += (g.y - b.y[i]) * s; b.z[i] += (g.z - b.z[i]) * s
        }
        b.pose = Pose(c - q.rotate(b.offset), q)
    }

    /** Matritsadan burilish ajratish (Müller va b., 2016), oldingi qiymatdan boshlab. */
    private fun rotation(a: FloatArray, start: Quat): Quat {
        var q = start
        repeat(6) {
            val x = q.rotate(Vec3(1f, 0f, 0f)); val y = q.rotate(Vec3(0f, 1f, 0f)); val z = q.rotate(Vec3(0f, 0f, 1f))
            val ax = Vec3(a[0], a[1], a[2]); val ay = Vec3(a[3], a[4], a[5]); val az = Vec3(a[6], a[7], a[8])
            val w = (x.cross(ax) + y.cross(ay) + z.cross(az)) * (1f / (abs(x.dot(ax) + y.dot(ay) + z.dot(az)) + 1e-9f))
            val l = w.length()
            if (l < 1e-6f) return q
            q = (Quat.axis(w, l) * q).normalized()
        }
        return q
    }

    companion object {
        const val STEP = 1f / 120f
        private val UP = Vec3(0f, 1f, 0f)
    }
}

/** Jism shakllari: ko'rinadigan to'r va fizika uchun sharchalar. Tugun: joy(3), normal(3), uv(2). */
class Shape(val vertices: FloatArray, val indices: IntArray, val particles: List<Vec3>, val particleRadius: Float) {
    companion object {
        const val STRIDE = 8

        private class Builder {
            val v = ArrayList<Float>(); val i = ArrayList<Int>()
            fun vertex(p: Vec3, n: Vec3, u: Float, t: Float): Int { v += p.x; v += p.y; v += p.z; v += n.x; v += n.y; v += n.z; v += u; v += t; return v.size / STRIDE - 1 }
            fun tri(a: Int, b: Int, c: Int) { i += a; i += b; i += c }
            fun done(p: List<Vec3>, r: Float) = Shape(v.toFloatArray(), i.toIntArray(), p, r)
        }

        /** Qirralari yumaloqlangan quti. */
        fun box(w: Float, h: Float, d: Float, round: Float = min(w, min(h, d)) * .12f): Shape {
            val b = Builder(); val half = Vec3(w / 2, h / 2, d / 2); val n = 5
            val axes = listOf(Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f))
            for (f in 0..5) {
                val nrm = axes[f / 2] * (if (f % 2 == 0) 1f else -1f); val u = axes[(f / 2 + 1) % 3]; val t = nrm.cross(u)
                val ids = Array((n + 1) * (n + 1)) { 0 }
                for (y in 0..n) for (x in 0..n) {
                    // Chetga yaqin qatorlar zich: yumaloqlik silliq chiqadi.
                    fun grid(k: Int) = floatArrayOf(-1f, -.94f, -.8f, .8f, .94f, 1f)[k]
                    val q = nrm + u * grid(x) + t * grid(y)
                    val p = Vec3(q.x * half.x, q.y * half.y, q.z * half.z)
                    val inner = Vec3(p.x.coerceIn(-half.x + round, half.x - round), p.y.coerceIn(-half.y + round, half.y - round), p.z.coerceIn(-half.z + round, half.z - round))
                    val nn = (p - inner).normalized(nrm)
                    ids[y * (n + 1) + x] = b.vertex(inner + nn * round, nn, (grid(x) + 1) / 2, (grid(y) + 1) / 2)
                }
                for (y in 0 until n) for (x in 0 until n) {
                    val a = ids[y * (n + 1) + x]; val c = ids[(y + 1) * (n + 1) + x]
                    val e = ids[y * (n + 1) + x + 1]; val g = ids[(y + 1) * (n + 1) + x + 1]
                    b.tri(a, e, g); b.tri(a, g, c)
                }
            }
            val r = min(w, min(h, d)) / 6f
            val ps = ArrayList<Vec3>()
            fun steps(s: Float) = max(2, (s / (r * 2.6f)).toInt() + 1).coerceAtMost(5)
            val nx = steps(w); val ny = steps(h); val nz = steps(d)
            fun c(k: Int, m: Int, s: Float) = (k / (m - 1f) - .5f) * (s - 2 * r)
            for (x in 0 until nx) for (y in 0 until ny) for (z in 0 until nz) {
                if (x in 1 until nx - 1 && y in 1 until ny - 1 && z in 1 until nz - 1) continue
                ps += Vec3(c(x, nx, w), c(y, ny, h), c(z, nz, d))
            }
            return b.done(ps, r)
        }

        fun sphere(radius: Float, seg: Int = 28): Shape {
            val b = Builder(); val rings = seg / 2
            for (y in 0..rings) for (x in 0..seg) {
                val a = PI.toFloat() * y / rings; val p = 2 * PI.toFloat() * x / seg
                val n = Vec3(sin(a) * cos(p), cos(a), sin(a) * sin(p))
                b.vertex(n * radius, n, x / seg.toFloat(), y / rings.toFloat())
            }
            for (y in 0 until rings) for (x in 0 until seg) { val a = y * (seg + 1) + x; b.tri(a, a + 1, a + seg + 2); b.tri(a, a + seg + 2, a + seg + 1) }
            val r = radius * .34f
            return b.done(fibonacci(32).map { it * (radius - r) }, r)
        }

        fun cylinder(radius: Float, h: Float, seg: Int = 32): Shape {
            val b = Builder()
            for (x in 0..seg) {
                val p = 2 * PI.toFloat() * x / seg; val n = Vec3(cos(p), 0f, sin(p))
                b.vertex(n * radius + Vec3(0f, -h / 2, 0f), n, x / seg.toFloat(), 1f); b.vertex(n * radius + Vec3(0f, h / 2, 0f), n, x / seg.toFloat(), 0f)
            }
            for (x in 0 until seg) { val a = x * 2; b.tri(a, a + 1, a + 3); b.tri(a, a + 3, a + 2) }
            for (s in intArrayOf(-1, 1)) {
                val n = Vec3(0f, s.toFloat(), 0f); val c = b.vertex(n * (h / 2), n, .5f, .5f)
                for (x in 0..seg) { val p = 2 * PI.toFloat() * x / seg; b.vertex(Vec3(cos(p) * radius, s * h / 2, sin(p) * radius), n, cos(p) / 2 + .5f, sin(p) / 2 + .5f) }
                for (x in 0 until seg) if (s > 0) b.tri(c, c + x + 2, c + x + 1) else b.tri(c, c + x + 1, c + x + 2)
            }
            val r = min(radius, h / 2) * .4f
            val ps = ArrayList<Vec3>(); val layers = max(2, (h / (r * 2.6f)).toInt() + 1).coerceAtMost(5)
            for (l in 0 until layers) for (k in 0 until 10) {
                val p = 2 * PI.toFloat() * k / 10
                ps += Vec3(cos(p) * (radius - r), (l / (layers - 1f) - .5f) * (h - 2 * r), sin(p) * (radius - r))
            }
            return b.done(ps, r)
        }

        fun fibonacci(n: Int) = List(n) {
            val y = 1 - 2 * (it + .5f) / n; val r = sqrt(1 - y * y); val a = it * 2.399963f
            Vec3(cos(a) * r, y, sin(a) * r)
        }

        /** Ixtiyoriy to'r uchun fizika sharchalari: hajm kataklari ichida uchlar bor joylar. */
        fun particlesFor(points: List<Vec3>): Pair<List<Vec3>, Float> {
            val lo = Vec3(points.minOf { it.x }, points.minOf { it.y }, points.minOf { it.z })
            val hi = Vec3(points.maxOf { it.x }, points.maxOf { it.y }, points.maxOf { it.z })
            val size = hi - lo; val cell = max(size.x, max(size.y, size.z)) / 5f
            val cells = points.groupBy { Triple(((it.x - lo.x) / cell).toInt().coerceAtMost(4), ((it.y - lo.y) / cell).toInt().coerceAtMost(4), ((it.z - lo.z) / cell).toInt().coerceAtMost(4)) }
            val r = cell * .42f
            fun inset(v: Float, a: Float, b: Float) = if (b - a <= 2 * r) (a + b) / 2 else v.coerceIn(a + r, b - r)
            val ps = cells.values.map { g ->
                var s = ZERO; for (p in g) s += p
                s *= 1f / g.size
                Vec3(inset(s.x, lo.x, hi.x), inset(s.y, lo.y, hi.y), inset(s.z, lo.z, hi.z))
            }.toMutableList()
            // Juda kam nuqta bo'lsa burilish aniqlanmaydi: qutining burchaklari qo'shiladi.
            if (ps.size < 6) for (x in intArrayOf(0, 1)) for (y in intArrayOf(0, 1)) for (z in intArrayOf(0, 1))
                ps += Vec3(inset(lo.x + size.x * x, lo.x, hi.x), inset(lo.y + size.y * y, lo.y, hi.y), inset(lo.z + size.z * z, lo.z, hi.z))
            return ps to r
        }
    }
}
