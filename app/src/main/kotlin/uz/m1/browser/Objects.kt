package uz.m1.browser

import android.graphics.BitmapFactory
import uz.m1.core.Body
import uz.m1.core.Glb
import uz.m1.core.GlbPart
import uz.m1.core.Material
import uz.m1.core.Physics
import uz.m1.core.Pose
import uz.m1.core.Quat
import uz.m1.core.Shape
import uz.m1.core.Vec3
import uz.m1.core.View3

/** Jismning bitta bo'lagi: o'z to'ri va rangi, model ichidagi joyi. */
class Part(val mesh: Int, val name: String, val shape: Shape, val at: Vec3)

/** Fazodagi 3D jism. Ajratilganda har bo'lak o'z fizikasiga ega bo'ladi. */
class Thing(val id: Int, val name: String, val parts: List<Part>, val material: Material, val mass: Float, val home: Vec3) {
    var bodies: List<Body> = emptyList()
    var scale = BASE
    val split get() = parts.size > 1 && bodies.size == parts.size
    var inspecting = false
}

/** Jismlar telefon ekraniga mos kattalikda paydo bo'ladi. */
private const val BASE = .62f

class Objects(private val physics: Physics, private val stage: GlStage) {
    val things = ArrayList<Thing>()
    private var nextMesh = 1
    private var nextBody = 1

    enum class Preset(val title: String) { BOX("Quti"), BALL("Sakraydigan to‘p"), JELLY("Yumshoq jele"), WEIGHT("Og‘ir silindr"), ROCKET("Ajraladigan raketa") }

    private fun part(name: String, s: Shape, color: FloatArray, metal: Float, rough: Float, at: Vec3 = Vec3(0f, 0f, 0f)): Part {
        val id = nextMesh++
        stage.addMesh(id, s.vertices, s.indices, color, metal, rough, null)
        return Part(id, name, s, at)
    }

    fun add(p: Preset, view: View3): Thing {
        val c = { r: Float, g: Float, b: Float -> floatArrayOf(r, g, b, 1f) }
        return when (p) {
            Preset.BOX -> put(p.title, listOf(part("Quti", Shape.box(.06f, .06f, .06f), c(.80f, .36f, .10f), 0f, .55f)), Material(friction = .6f), .12f, view)
            Preset.BALL -> put(p.title, listOf(part("To‘p", Shape.sphere(.034f), c(.10f, .34f, .72f), 0f, .28f)), Material(bounce = .78f, friction = .4f, drag = .05f), .05f, view)
            Preset.JELLY -> put(p.title, listOf(part("Jele", Shape.sphere(.042f, 36), c(.62f, .07f, .20f), 0f, .12f)), Material(stiffness = .10f, bounce = .25f, friction = .7f), .10f, view)
            Preset.WEIGHT -> put(p.title, listOf(part("Silindr", Shape.cylinder(.028f, .06f), c(.55f, .57f, .60f), 1f, .3f)), Material(friction = .7f, bounce = .05f), 1.4f, view)
            Preset.ROCKET -> put(p.title, listOf(
                part("Dvigatel", Shape.cylinder(.018f, .022f), c(.45f, .46f, .50f), 1f, .35f, Vec3(0f, -.053f, 0f)),
                part("Korpus", Shape.cylinder(.024f, .072f), c(.86f, .87f, .88f), 0f, .35f),
                part("Uchi", Shape.sphere(.0238f), c(.82f, .30f, .07f), 0f, .4f, Vec3(0f, .040f, 0f)),
                part("Chap qanot", Shape.box(.024f, .034f, .006f), c(.82f, .30f, .07f), 0f, .4f, Vec3(-.034f, -.034f, 0f)),
                part("O‘ng qanot", Shape.box(.024f, .034f, .006f), c(.82f, .30f, .07f), 0f, .4f, Vec3(.034f, -.034f, 0f)),
            ), Material(friction = .6f), .16f, view)
        }
    }

    /** Fon oqimida chaqiriladi: fayl tahlili og'ir. */
    class Loaded(val parts: List<GlbPart>, val shapes: List<Shape>, val images: List<android.graphics.Bitmap?>)
    fun decode(data: ByteArray, textureSize: Int): Loaded {
        val parts = Glb.parse(data)
        val images = parts.map { p ->
            p.image?.let { b ->
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(b, 0, b.size, o)
                var s = 1; while (maxOf(o.outWidth, o.outHeight) / s > textureSize) s *= 2
                BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s })
            }
        }
        val shapes = parts.map { p -> val (ps, r) = Shape.particlesFor(p.points()); Shape(p.vertices, p.indices, ps, r) }
        return Loaded(parts, shapes, images)
    }

    fun add(name: String, l: Loaded, view: View3): Thing {
        val parts = l.parts.mapIndexed { i, p ->
            val id = nextMesh++
            stage.addMesh(id, p.vertices, p.indices, p.color, p.metal, p.rough, l.images[i])
            Part(id, p.name, l.shapes[i], Vec3(0f, 0f, 0f))
        }
        return put(name, parts, Material(), .2f, view)
    }

    private fun put(name: String, parts: List<Part>, m: Material, mass: Float, view: View3): Thing {
        val n = things.size
        val at = view.camera.apply(Vec3((n % 3 - 1) * .062f, .03f, -.47f))
        val t = Thing(n + (things.maxOfOrNull { it.id } ?: 0) + 1, name, parts, m, mass, view.camera.inverse().apply(at))
        things += t
        join(t, Pose(at, upright(view)))
        return t
    }

    private fun upright(v: View3): Quat {
        val f = v.camera.rot.rotate(Vec3(0f, 0f, 1f))
        return Quat.axis(Vec3(0f, 1f, 0f), kotlin.math.atan2(f.x, f.z))
    }

    private fun body(parts: List<Part>, t: Thing, mass: Float, at: Pose): Body {
        val ps = parts.flatMap { p -> p.shape.particles.map { (it + p.at) * t.scale } }
        val r = parts.minOf { it.shape.particleRadius } * t.scale
        return Body(nextBody++, ps, r, mass, t.material, at).also { physics.bodies += it }
    }

    private fun clear(t: Thing) { physics.bodies.removeAll(t.bodies.toSet()); t.bodies = emptyList() }

    /** Hamma bo'lak bitta jism. */
    fun join(t: Thing, at: Pose) { clear(t); t.inspecting = false; t.bodies = listOf(body(t.parts, t, t.mass * (t.scale / BASE).let { it * it * it }, at)) }

    /** Bo'laklarga ajratadi: har biri joyida, orasi biroz ochilgan holda mustaqil bo'ladi. */
    fun separate(t: Thing) {
        val at = t.bodies.first().pose
        clear(t); t.inspecting = false
        t.bodies = t.parts.map { p ->
            val center = p.shape.particles.fold(Vec3(0f, 0f, 0f)) { a, b -> a + b } * (1f / p.shape.particles.size) + p.at
            body(listOf(p), t, t.mass / t.parts.size, Pose(at.apply(center * (.35f * t.scale)), at.rot))
        }
    }

    fun reset(t: Thing, view: View3) { t.scale = BASE; join(t, Pose(view.camera.apply(t.home), upright(view))) }

    fun remove(t: Thing) { clear(t); t.parts.forEach { stage.removeMesh(it.mesh) }; things -= t }

    fun thing(body: Body) = things.firstOrNull { t -> t.bodies.any { it === body } }

    /** Ikki qo'l bilan kattalashtirilgandan keyin fizika shakli ham shu o'lchamga keltiriladi. */
    fun rescale(b: Body, factor: Float): Body? {
        val t = thing(b) ?: return null
        if (t.split) return null
        t.scale = (t.scale * factor).coerceIn(.25f, 2f)
        join(t, b.pose)
        return t.bodies.first()
    }

    /** Ko'zdan kechirish: jism qarshimizda muallaq turadi va sekin aylanadi. */
    fun inspect(view: View3, timeMs: Long) {
        for (t in things) if (t.inspecting) for (b in t.bodies) {
            val spin = Quat.axis(Vec3(0f, 1f, 0f), timeMs % 12000 / 12000f * 2 * Math.PI.toFloat())
            physics.grab(b, Pose(view.camera.apply(Vec3(0f, .02f, -.34f)), upright(view) * spin))
        }
    }

    fun stopInspect(t: Thing) { t.inspecting = false; t.bodies.forEach { physics.release(it, Vec3(0f, 0f, 0f)) } }

    /** Rejim almashganda jismlar ko'z oldida qoladi. */
    fun rebase(change: Pose) { for (b in physics.bodies) b.place(change * b.pose) }

    fun draws(held: Set<Body>, live: (Body) -> Float): List<ObjectDraw> = things.flatMap { t ->
        t.bodies.flatMapIndexed { i, b ->
            val parts = if (t.split) listOf(t.parts[i]) else t.parts
            val m = b.matrix()
            val k = t.scale * live(b)
            parts.map { p ->
                val local = uz.m1.core.Mat4.trs(p.at * k, Quat.IDENTITY, Vec3(k, k, k))
                ObjectDraw(p.mesh, uz.m1.core.Mat4.mul(m, local), if (b in held) 1f else 0f)
            }
        }
    }
}
