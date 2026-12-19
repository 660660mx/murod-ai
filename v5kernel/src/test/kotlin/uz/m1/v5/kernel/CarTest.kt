package uz.m1.v5.kernel

import org.junit.Assert
import org.junit.Test
import uz.m1.v5.kernel.car.*
import java.io.File
import kotlin.math.*

private fun ok(c: Boolean, msg: String = "") = Assert.assertTrue(msg, c)

class CarTest {
    companion object {
        val city: CityData by lazy {
            val f = listOf("../v5/src/main/assets/city/tashkent.bin", "v5/src/main/assets/city/tashkent.bin", "/home/user/murod-ai/v5/src/main/assets/city/tashkent.bin").map { File(it) }.first { it.exists() }
            val t = System.currentTimeMillis()
            CityData.decode(f.readBytes()).also { println("Shahar yuklandi: ${System.currentTimeMillis() - t} ms, yo'l ${it.roads.size}, bino ${it.buildings.size}") }
        }
    }

    @Test fun cityLoadsAndCenterIsAmirTemur() {
        val c = city
        ok(c.roads.size > 20000 && c.buildings.size > 70000)
        val (x, z) = c.toLocal(41.3125, 69.2826) // O'zbekiston mehmonxonasi
        ok(abs(x - 243f) < 15f && abs(z + 155f) < 15f, "$x $z")
        val near = c.nearestRoad(0f, 0f, 120f)
        ok(near != null, "markaz yonida yo'l bor")
        ok(c.landmarks.any { c.name(it.name).contains("teleminora") })
        val hits = c.search("chorsu"); println("Qidiruv 'chorsu': ${hits.map { it.name }}")
        ok(hits.isNotEmpty())
        ok(c.search("навоий").isNotEmpty() || c.search("navoiy").isNotEmpty())
    }

    @Test fun graphConnectedAndRouteToChorsu() {
        val g = city.graph
        val big = g.largestComponent()
        println("Graf: ${g.nodeCount} tugun, ${g.edges.size} qirra, eng katta qism ${big}")
        ok(big > g.nodeCount * 0.8f)
        val from = g.nearestNode(0f, 0f)
        val target = city.search("Chorsu bozori").first()
        val to = g.nearestNode(target.x, target.z)
        val t = System.currentTimeMillis()
        val steps = g.route(from, to) ?: error("yo'l topilmadi")
        val r = Route(city, steps, target.name)
        val straight = hypot(target.x, target.z)
        println("Amir Temur → Chorsu: ${"%.1f".format(r.length / 1000)} km (to'g'ri chiziq ${"%.1f".format(straight / 1000)} km), ${r.turns.size} ko'rsatma, ${System.currentTimeMillis() - t} ms")
        println("  " + r.turns.take(4).joinToString(" | ") { r.instruction(it.at - 200f) })
        ok(r.length > straight && r.length < straight * 1.8f)
        val (done, off) = r.progress(r.xs[r.xs.size / 2], r.zs[r.zs.size / 2])
        ok(off < 0.5f && abs(done - r.cum[r.xs.size / 2]) < 1f)
    }

    private fun accelTo(c: CarPhysics, kmh: Float, maxT: Float = 40f): Float {
        var t = 0f
        while (c.kmh < kmh && t < maxT) { c.step(0.01f, 1f, 0f, 0f, false); t += 0.01f }
        return t
    }

    @Test fun accelerationTopSpeedBraking() {
        val c = CarPhysics()
        val t100 = accelTo(c, 100f)
        var t = 0f; while (t < 60f) { c.step(0.02f, 1f, 0f, 0f, false); t += 0.02f }
        val top = c.kmh
        fun brake(s: Surface): Float {
            val k = CarPhysics(); k.surface = s; accelTo(k, 100f)
            val x0 = k.x; val z0 = k.z
            var tt = 0f; while (k.speed > 0.1f && tt < 20f) { k.step(0.01f, 0f, 1f, 0f, false); tt += 0.01f }
            return hypot(k.x - x0, k.z - z0)
        }
        val dry = brake(Surface.DRY); val wet = brake(Surface.WET); val snow = brake(Surface.SNOW)
        println("0–100: ${"%.1f".format(t100)} s, eng yuqori ${top.toInt()} km/soat, tormoz 100→0: quruq ${dry.toInt()} m, ho'l ${wet.toInt()} m, qor ${snow.toInt()} m")
        ok(t100 in 7f..13f); ok(top in 170f..215f)
        ok(dry in 33f..50f); ok(wet > dry * 1.2f); ok(snow > wet * 1.4f)
    }

    @Test fun corneringStableAndHandbrakeDrifts() {
        val c = CarPhysics(); accelTo(c, 50f)
        var t = 0f; var maxR = 0f
        while (t < 6f) { c.step(0.01f, 0.3f, 0f, 1f, false); t += 0.01f; maxR = max(maxR, abs(c.r)) }
        ok(c.speed > 5f && !c.x.isNaN(), "barqaror burilish")
        ok(maxR < 2f)
        val slip = abs(atan2(c.vy, c.vx))
        // Qo'l tormozi bilan burilish — orqa sirpanadi
        val d = CarPhysics(); accelTo(d, 60f)
        var maxSlip = 0f; t = 0f
        while (t < 1.5f) { d.step(0.01f, 0f, 0f, 1f, t < 1f); t += 0.01f; maxSlip = max(maxSlip, abs(atan2(d.vy, d.vx))) }
        println("Burilish 50 km/soat: sirpanish ${"%.1f".format(Math.toDegrees(slip.toDouble()))}°, qo'l tormozi bilan ${"%.0f".format(Math.toDegrees(maxSlip.toDouble()))}°")
        ok(maxSlip > slip + 0.2f)
    }

    @Test fun reverseWorks() {
        val c = CarPhysics()
        var t = 0f; while (t < 3f) { c.step(0.01f, 0f, 1f, 0f, false); t += 0.01f }
        ok(c.vx < -1f, "tormozni bosib turganda orqaga yuradi: ${c.vx}")
    }

    @Test fun cannotDriveThroughBuildings() {
        val cityB = city
        // Katta bino topamiz va unga to'g'ri haydaymiz.
        val b = cityB.buildings.filter { (it.maxX - it.minX) > 30f && (it.maxZ - it.minZ) > 30f && abs(it.minX) < 2000 && abs(it.minZ) < 2000 }.first()
        val cx = (b.minX + b.maxX) / 2; val cz = (b.minZ + b.maxZ) / 2
        val car = CarPhysics()
        car.place(cx, b.maxZ + 25f, 0f) // janubdan, shimolga qarab
        var maxHit = 0f; var inside = 0
        var t = 0f
        while (t < 8f) { car.step(0.01f, 1f, 0f, 0f, false); maxHit = max(maxHit, CarCollision.resolve(car, cityB)); if (b.contains(car.x, car.z)) inside++; t += 0.01f }
        println("Binoga urilish: zarba ${"%.1f".format(maxHit)} m/s, ichkarida bo'lgan kadrlar: $inside")
        ok(maxHit > 3f); ok(inside == 0)
    }

    @Test fun trafficFlows() {
        val tr = Traffic(city, kotlin.random.Random(1))
        tr.maxCars = 40
        var t = 0f; var sumV = 0f; var n = 0; var overlaps = 0
        while (t < 120f) {
            tr.update(0.05f, 0f, 0f, 10000f, 10000f)
            if (t > 10f) {
                for (c in tr.cars) { sumV += c.speed; n++ }
                for (i in tr.cars.indices) for (j in i + 1 until tr.cars.size) { val a = tr.cars[i]; val b = tr.cars[j]; if (a.edge == b.edge && a.fwd == b.fwd && abs(a.s - b.s) < 2.5f) overlaps++ }
            }
            t += 0.05f
        }
        println("Transport: ${tr.cars.size} mashina, o'rtacha tezlik ${"%.1f".format(sumV / n * 3.6f)} km/soat, ustma-ust: $overlaps")
        ok(tr.cars.size >= 30); ok(sumV / n > 4f); ok(overlaps == 0)
    }

    @Test fun sunAndWeather() {
        val e = Environment()
        e.dayOfYear = 172; e.hour = 13f
        val noon = Math.toDegrees(e.sunElevation().toDouble())
        e.hour = 1f
        val night = Math.toDegrees(e.sunElevation().toDouble())
        e.dayOfYear = 355; e.hour = 13f
        val winter = Math.toDegrees(e.sunElevation().toDouble())
        println("Quyosh: yoz tushi ${noon.toInt()}°, qish tushi ${winter.toInt()}°, tun ${night.toInt()}°")
        ok(noon in 68.0..74.0); ok(winter in 22.0..28.0); ok(night < -10)
        e.hour = 23f; ok(e.streetLights)
        e.weather = Environment.Weather.RAIN; ok(e.surface == Surface.WET && e.fog > Environment().fog)
    }
}

class TriangulateTest {
    @Test fun roofsCoverArea() {
        var bad = 0; var n = 0
        for (b in CarTest.city.buildings.take(20000)) {
            val t = Triangulate.ear(b.xs, b.zs); n++
            var area = 0f
            for (i in 0 until b.xs.size) { val j = (i + 1) % b.xs.size; area += b.xs[i] * b.zs[j] - b.xs[j] * b.zs[i] }
            area = kotlin.math.abs(area) / 2
            var ta = 0f
            for (k in t.indices step 3) { val a = t[k]; val c = t[k + 1]; val d = t[k + 2]; ta += kotlin.math.abs((b.xs[c] - b.xs[a]) * (b.zs[d] - b.zs[a]) - (b.zs[c] - b.zs[a]) * (b.xs[d] - b.xs[a])) / 2 }
            if (t.size != (b.xs.size - 2) * 3 || kotlin.math.abs(ta - area) > area * 0.02f + 0.5f) bad++
        }
        println("Tomlar: $n binodan $bad tasida xato")
        Assert.assertTrue(bad < n / 200)
    }
}
