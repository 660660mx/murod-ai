package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.car.Arrow
import uz.m1.v5.kernel.car.Geo
import uz.m1.v5.kernel.car.LatLon
import uz.m1.v5.kernel.car.NavTracker
import uz.m1.v5.kernel.car.Nominatim
import uz.m1.v5.kernel.car.Osrm
import uz.m1.v5.kernel.car.TileMath
import uz.m1.v5.kernel.car.UzNav

class NavTest {
    // Toshkent: sharqqa 300 m, o'ngga (janubga) 400 m, aylanma (2-chiqish), sharqqa 200 m.
    private val p0 = LatLon(41.3111, 69.2797)
    private val p1 = LatLon(41.3111, 69.283289)
    private val p2 = LatLon(41.307483, 69.283289)
    private val p3 = LatLon(41.307483, 69.285681)

    private fun c(p: LatLon) = "[${p.lon},${p.lat}]"
    private fun mid(a: LatLon, b: LatLon, t: Double) = LatLon(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)

    private val sample = """{"code":"Ok","routes":[{"geometry":{"type":"LineString","coordinates":[
        ${c(p0)},${c(mid(p0, p1, 0.5))},${c(p1)},${c(mid(p1, p2, 0.5))},${c(p2)},${c(p3)}]},
      "legs":[{"steps":[
        {"distance":300.0,"duration":30.0,"name":"Amir Temur ko\u2018chasi","maneuver":{"type":"depart","bearing_after":90,"location":${c(p0)}}},
        {"distance":400.0,"duration":40.0,"name":"Buyuk Ipak Yo'li","maneuver":{"type":"turn","modifier":"right","location":${c(p1)}}},
        {"distance":200.0,"duration":25.0,"name":"Mustaqillik","maneuver":{"type":"roundabout","modifier":"straight","exit":2,"location":${c(p2)}}},
        {"distance":0,"duration":0,"name":"Mustaqillik","maneuver":{"type":"arrive","location":${c(p3)}}}
      ],"distance":900.0,"duration":95.0}],"distance":900.0,"duration":95.0,"weight":95}],"waypoints":[]}"""

    @Test fun parsesOsrm() {
        val r = Osrm.parse(sample)!!
        assertEquals(4, r.steps.size)
        assertEquals(listOf(0.0, 300.0, 700.0, 900.0), r.steps.map { it.at })
        assertEquals("Amir Temur ko\u2018chasi", r.steps[0].name)
        assertEquals(Arrow.RIGHT, r.steps[1].arrow)
        assertEquals(Arrow.ROUNDABOUT, r.steps[2].arrow)
        assertEquals(2, r.steps[2].exit)
        assertEquals(900.0, r.length, 8.0)
        assertTrue(Osrm.url(p0, p3).contains("69.279700,41.311100;69.285681,41.307483"))
        assertEquals(null, Osrm.parse("""{"code":"NoRoute","routes":[]}"""))
    }

    @Test fun tracksProgressAndSpeaksUzbek() {
        val tr = NavTracker(Osrm.parse(sample)!!)
        val a = tr.update(mid(p0, p1, 1.0 / 3), 0.0)
        assertEquals(100.0, a.along, 3.0)
        assertTrue(a.off < 1.0)
        assertEquals("turn", a.next!!.type)
        assertEquals(200.0, a.toNext, 3.0)
        assertEquals("200 m dan keyin o'ngga buriling — Buyuk Ipak Yo'li", a.instruction)
        assertEquals(85.0, a.remainingSec, 2.0)
        assertEquals(800.0, a.remaining, 3.0)
        // Burilishga 10 m qoldi, 8 m yon tomonda (GPS xatosi).
        val near = LatLon(p1.lat + 8 / 110574.0, p1.lon - 10 / 83600.0)
        val b = tr.update(near, 1.0)
        assertTrue(b.instruction, b.instruction.startsWith("Hozir o'ngga buriling"))
        assertFalse(b.reroute)
        // Burilishdan keyin: aylanma.
        val c2 = tr.update(mid(p1, p2, 0.5), 2.0)
        assertEquals("200 m dan keyin aylanma yo'lda 2-chiqishga chiqing — Mustaqillik", c2.instruction)
        // Manzil.
        val d = tr.update(mid(p2, p3, 0.95), 3.0)
        assertTrue(d.arrived)
    }

    @Test fun reroutesOnlyAfterThreeSecondsOff() {
        val tr = NavTracker(Osrm.parse(sample)!!)
        val off = LatLon(p1.lat + 100 / 110574.0, p1.lon)
        assertFalse(tr.update(off, 10.0).reroute)
        assertFalse(tr.update(off, 12.0).reroute)
        assertTrue(tr.update(off, 13.5).reroute)
        // Yo'lga qaytsa — yo'q.
        assertFalse(tr.update(p1, 14.0).reroute)
    }

    @Test fun uzbekFormats() {
        assertEquals("1,2 km", UzNav.distance(1234.0))
        assertEquals("40 m", UzNav.distance(41.0))
        assertEquals("450 m", UzNav.distance(430.0))
        assertEquals("15 km", UzNav.distance(15_200.0))
        assertEquals("1 soat 2 daq", UzNav.duration(3700.0))
        assertEquals("7 daq", UzNav.duration(420.0))
    }

    @Test fun nominatimAndTiles() {
        val js = """[{"place_id":1,"lat":"41.3111","lon":"69.2797","display_name":"Amir Temur xiyoboni, Toshkent","type":"park","name":"Amir Temur xiyoboni"},
                     {"place_id":2,"lat":"40.0","lon":"65.0","display_name":"Boshqa joy, Navoiy","type":"city"}]"""
        val ps = Nominatim.parse(js, LatLon(41.3, 69.28))
        assertEquals(2, ps.size)
        assertEquals("Amir Temur xiyoboni", ps[0].name)
        assertEquals("Boshqa joy", ps[1].name)
        assertTrue(Nominatim.url("Chorsu bozori", p0).contains("q=Chorsu+bozori"))
        for (z in listOf(3.0, 12.0, 17.5)) {
            val x = TileMath.x(p0.lon, z); val y = TileMath.y(p0.lat, z)
            assertEquals(p0.lon, TileMath.lon(x, z), 1e-7); assertEquals(p0.lat, TileMath.lat(y, z), 1e-7)
        }
        assertEquals(TileMath.worldPx(5.0) / 2, TileMath.x(0.0, 5.0), 1e-6)
        assertEquals(Geo.dist(p0, p1), 300.0, 2.0)
        assertEquals(90.0, Geo.bearing(p0, p1), 0.5)
    }

    @Test fun miniJson() {
        val v = MiniJson.obj(MiniJson.parse("""{"a":[1,2.5,-3e2],"b":"x\"y\u00e9\n","c":true,"d":null,"e":{}}"""))!!
        assertEquals(listOf(1.0, 2.5, -300.0), v["a"])
        assertEquals("x\"y\u00e9\n", v["b"])
        assertEquals(true, v["c"]); assertTrue(v.containsKey("d")); assertNotNull(v["e"])
    }
}
