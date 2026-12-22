package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.companion.FaceChip
import uz.m1.v5.kernel.companion.FaceNet
import uz.m1.v5.kernel.companion.Hamroh
import uz.m1.v5.kernel.companion.People
import uz.m1.v5.kernel.companion.UzFacts
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

class CompanionTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()

    // ---------- Yuz tarmog'i ----------

    private fun assets() = listOf(File("../v5/src/main/assets/face"), File("v5/src/main/assets/face")).first { it.isDirectory }

    @Test fun faceNetMatchesTfjsReference() {
        val dir = assets()
        val net = FaceNet.load(File(dir, "face_recognition_model-weights_manifest.json").readText(), File(dir, "face_recognition_model.bin").readBytes())
        val x = FloatArray(150 * 150 * 3) { ((it * 37) % 251).toFloat() }
        val e = net.embed(x)
        var maxd = 0f
        for (i in 0 until 128) maxd = maxOf(maxd, kotlin.math.abs(e[i] - REF[i]))
        assertTrue("tfjs natijasidan farq ", maxd < 1e-4f)
        // Ko'p oqimli hisob aynan bir xil.
        val pool = java.util.concurrent.Executors.newFixedThreadPool(3)
        val e3 = net.embed(x, pool, 3)
        pool.shutdown()
        assertEquals(0f, FaceNet.distance(e, e3), 1e-6f)
    }

    // ---------- Tekislash ----------

    /** 5 ta nuqta chizilgan sun'iy kadr: chipda nuqtalar andozadagi joyda bo'lishi kerak. */
    private fun dots(w: Int, h: Int, pts: FloatArray): IntArray {
        val px = IntArray(w * h) { 0xFF202020.toInt() }
        for (i in 0 until 5) {
            val cx = pts[i * 2]; val cy = pts[i * 2 + 1]
            for (y in (cy - 3).toInt()..(cy + 3).toInt()) for (x in (cx - 3).toInt()..(cx + 3).toInt())
                if (x in 0 until w && y in 0 until h && (x - cx) * (x - cx) + (y - cy) * (y - cy) <= 9f) px[y * w + x] = 0xFFFFFFFF.toInt()
        }
        return px
    }

    private fun brightCenter(rgb: FloatArray, u: Float, v: Float): Pair<Float, Float> {
        var sx = 0f; var sy = 0f; var n = 0f
        for (y in (v - 9).toInt()..(v + 9).toInt()) for (x in (u - 9).toInt()..(u + 9).toInt()) {
            if (x !in 0 until 150 || y !in 0 until 150) continue
            val l = rgb[(y * 150 + x) * 3]
            if (l > 128f) { sx += x * l; sy += y * l; n += l }
        }
        return (sx / n) to (sy / n)
    }

    @Test fun chipAlignsRotatedScaledAndMirroredFaces() {
        val tpl = floatArrayOf(0.8595674f, 0.2134981f, 0.6460604f, 0.2289674f, 0.1205750f, 0.2137274f, 0.3340850f, 0.2290642f, 0.4901123f, 0.6277975f)
        val expect = FloatArray(10) { i -> (0.25f + tpl[i]) / 1.5f * 150f }
        for ((angle, scale, mirror) in listOf(Triple(0.0, 1.0, false), Triple(25.0, 1.8, false), Triple(-35.0, 0.6, false), Triple(10.0, 1.2, true))) {
            val a = Math.toRadians(angle)
            val pts = FloatArray(10)
            for (i in 0 until 5) {
                var u = expect[i * 2] - 75f; val v = expect[i * 2 + 1] - 75f
                if (mirror) u = -u
                pts[i * 2] = (320 + scale * (u * cos(a) - v * sin(a))).toFloat()
                pts[i * 2 + 1] = (240 + scale * (u * sin(a) + v * cos(a))).toFloat()
            }
            val c = FaceChip.extract(dots(640, 480, pts), 640, 480, pts)
            assertNotNull(c)
            assertEquals(mirror, c!!.mirrored)
            for (i in 0 until 5) {
                val (bx, by) = brightCenter(c.rgb, expect[i * 2], expect[i * 2 + 1])
                assertEquals("nuqta $i x (burchak $angle)", expect[i * 2], bx, 1.5f)
                assertEquals("nuqta $i y (burchak $angle)", expect[i * 2 + 1], by, 1.5f)
            }
            assertEquals(Math.toRadians(angle).toFloat(), if (mirror) -c.roll else c.roll, 0.03f)
            assertEquals(0f, c.yaw, 0.02f)
            assertEquals(0f, c.pitch, 0.02f)
        }
    }

    // ---------- Matndan ma'lumot ----------

    private fun facts(s: String, asked: String? = null) = UzFacts.extract(s, asked).associate { it.key to it.value }

    @Test fun extractsUzbekFacts() {
        assertEquals("Alisher", UzFacts.name("Mening ismim Alisher"))
        assertEquals("Alisher Karimov", UzFacts.name("ismim alisher karimov"))
        assertEquals("Dilnoza", UzFacts.name("Dilnoza", asked = true))
        assertEquals("Sardor", UzFacts.name("men Sardorman", asked = true))
        assertEquals("Malika", UzFacts.name("Малика", asked = true))
        assertNull(UzFacts.name("ismim nima"))
        assertNull(UzFacts.name("men charchadim", asked = true))
        assertNull(UzFacts.name("aytmayman", asked = true))
        assertNull(UzFacts.name("men charchaganman"))
        assertNull(UzFacts.name("men xursandman", asked = true))
        assertNull(UzFacts.name("qayerdasan", asked = true))
        assertNull(UzFacts.name("men toshkentlikman", asked = true))
        assertEquals("Alisher", UzFacts.name("salom men alisherman"))
        assertTrue(facts("seni yaxshi ko'raman").isEmpty())
        assertTrue(facts("maktabdanman").isEmpty())

        assertEquals("25", facts("men 25 yoshdaman")["age"])
        assertEquals("31", facts("o'ttiz bir yoshdaman")["age"])
        assertEquals("40", facts("40", asked = "age")["age"])
        assertEquals("Toshkent", facts("Toshkentda yashayman")["city"])
        assertEquals("Samarqand", facts("men samarqandlikman")["from"])
        assertEquals("Buxoro", facts("Buxorodanman")["from"])
        assertEquals("Chilonzor", facts("chilonzorda", asked = "city")["city"])
        assertEquals("o'qituvchi", facts("men o'qituvchi bo'lib ishlayman")["job"])
        assertEquals("dasturchi", facts("dasturchiman")["job"])
        assertEquals("bank", facts("bankda ishlayman")["work"])
        assertEquals("talaba", facts("talabaman")["study"])
        assertEquals("universitet", facts("universitetda o'qiyman")["study"])
        assertEquals("7", facts("7-sinfda o'qiyman")["grade"])
        assertEquals("futbol", facts("futbolni yaxshi ko'raman")["like"])
        assertEquals("kitob o'qish", facts("men kitob o'qishni juda yaxshi ko'raman")["like"])
        assertEquals("shovqin", facts("shovqinni yoqtirmayman")["dislike"])
        assertEquals("palov", facts("sevimli taomim palov")["fav:taom"])
        assertEquals("real madrid", facts("sevimli jamoam Real Madrid")["fav:jamoa"])
        assertEquals("2", facts("ikki ta farzandim bor")["kids"])
        assertEquals("Bobur", facts("o'g'limning ismi Bobur")["family:o'g'il"])
        assertEquals("mushuk", facts("mushugim bor")["pet"])
        assertEquals("5-mart", facts("tug'ilgan kunim 5-mart")["birthday"])
        assertTrue(facts("qayerda yashayman?").isEmpty())
        assertTrue(facts("nimani yaxshi ko'raman").isEmpty())

        assertEquals("all", UzFacts.recall("men haqimda nima bilasan"))
        assertEquals("name", UzFacts.recall("meni taniysanmi"))
        assertEquals("city", UzFacts.recall("qayerda yashayman"))
        assertEquals("fav:taom", UzFacts.recall("sevimli taomim nima"))
        assertEquals("all", UzFacts.forget("meni unut"))
        assertEquals("age", UzFacts.forget("yoshimni unut"))
        assertEquals("Ali aka", UzFacts.call("menga Ali aka deb murojaat qil"))
        assertEquals("Vali", UzFacts.rename("ismim Ali emas Vali"))
        assertEquals(true, UzFacts.yesNo("ha, men"))
        assertEquals(false, UzFacts.yesNo("yo'q, kerak emas"))
        assertNull(UzFacts.yesNo("bilmadim"))
        assertEquals("tired", UzFacts.mood("bugun juda charchadim"))
        assertEquals(("ertaga imtihonim bor" to 1), UzFacts.remember("eslab qol, ertaga imtihonim bor"))
    }

    // ---------- Suhbat va tanish (sun'iy yuz belgilari) ----------

    /** Har odamga markaz; har kadr — markaz atrofida kichik shovqin (haqiqiy yuz belgilariga o'xshash masofalar). */
    private class Faces(seed: Long) {
        val r = Random(seed)
        val centers = HashMap<String, FloatArray>()
        fun of(who: String, noise: Float = 0.019f): FloatArray {
            val c = centers.getOrPut(who) { FloatArray(128) { (r.nextGaussian() * 0.056).toFloat() } }
            return FloatArray(128) { c[it] + (r.nextGaussian() * noise).toFloat() }
        }
    }

    @Test fun strangerIntroducesConsentsAndIsRememberedNextDay() {
        val book = People()
        val h = Hamroh(book, zone, seed = 3)
        val f = Faces(1)
        var t = at(20, 9)
        assertNull(h.face(f.of("alisher"), t))
        val hi = h.face(f.of("alisher"), t + 1000)!!
        assertTrue(hi.text, hi.text.contains("Ismingiz nima") || hi.text.contains("ismingiz nima"))
        assertTrue(h.heard("ismim Alisher", t + 3000).text.contains("murojaat"))
        assertTrue(h.heard("aka deb chaqiring", t + 6000).text.contains("saqlab qo'yaymi"))
        val ok = h.heard("ha, saqlab qo'y", t + 9000)
        assertTrue(ok.text, ok.text.startsWith("Eslab qoldim, Alisher aka"))
        val p = book.byName("Alisher")!!
        assertTrue(p.consent); assertTrue(p.faces.size >= 2)
        h.heard("Toshkentda yashayman", t + 12000)
        h.heard("futbolni yaxshi ko'raman", t + 15000)
        h.heard("eslab qol, ertaga imtihonim bor", t + 18000)
        assertEquals("Toshkent", p.facts["city"]); assertEquals(listOf("futbol"), p.likes)
        val sum = h.heard("men haqimda nima bilasan", t + 21000).text
        assertTrue(sum, sum.contains("Toshkent") && sum.contains("futbol") && sum.contains("Alisher"))

        // Saqlash va qayta ochish (ilova yopilib ochildi).
        val book2 = People().also { it.decode(book.encode()) }
        val p2 = book2.byName("Alisher")!!
        assertEquals("Alisher aka", p2.call); assertEquals(p.faces.size, p2.faces.size); assertEquals("Toshkent", p2.facts["city"])
        val h2 = Hamroh(book2, zone, seed = 4)
        t = at(21, 18)
        val r1 = h2.face(f.of("alisher"), t)
        val greet = r1 ?: h2.face(f.of("alisher"), t + 1200)
        assertNotNull(greet)
        assertTrue(greet!!.text, greet.text.contains("Alisher aka") && greet.text.startsWith("Xayrli kech"))
        assertTrue(greet.text, greet.text.contains("imtihonim bor"))
        assertEquals("p1", h2.person?.id)
    }

    @Test fun unsureFaceAsksAndLearnsOnYes() {
        val book = People(); val f = Faces(2)
        val p = book.add("Dilnoza", at(18, 10)).also { it.call = "Dilnoza opa"; it.consent = true; it.learnFace(f.of("dil")) }
        val h = Hamroh(book, zone, seed = 1)
        // Boshqacha yorug'lik: shovqin katta, masofa ~0.5.
        var r: Hamroh.Reply? = null
        var t = at(20, 12)
        for (i in 0 until 4) { r = h.face(f.of("dil", noise = 0.033f), t); t += 1000; if (r != null) break }
        assertNotNull(r)
        if (r!!.text.contains("misiz")) {
            val before = p.faces.size
            val yes = h.heard("ha", t)
            assertTrue(yes.text, yes.text.startsWith("Xush kelibsiz, Dilnoza opa"))
            assertTrue(p.faces.size > before)
        } else assertTrue(r.text, r.text.contains("Dilnoza opa"))
    }

    @Test fun differentPersonIsNotTakenForKnownOne() {
        val book = People(); val f = Faces(5)
        for (n in listOf("a", "b", "c", "d", "e")) book.add(n.uppercase(), 0).also { it.consent = true; repeat(4) { _ -> it.learnFace(f.of(n)) } }
        var wrong = 0; var asked = 0
        for (k in 0 until 40) {
            val h = Hamroh(book, zone, seed = k.toLong())
            var r: Hamroh.Reply? = null
            for (i in 0 until 4) { r = h.face(f.of("stranger$k"), at(20, 12) + i * 1000L); if (r != null) break }
            if (h.person != null) wrong++
            if (r?.text?.contains("misiz") == true) asked++
        }
        assertEquals(0, wrong)
        assertTrue("so'rashlar $asked", asked <= 2)
        // Tanishlarning hammasi tanilishi kerak.
        for (n in listOf("a", "b", "c", "d", "e")) {
            val h = Hamroh(book, zone, seed = 9)
            for (i in 0 until 3) { h.face(f.of(n), at(20, 12) + i * 1000L) }
            assertEquals(n.uppercase(), h.person?.name)
        }
    }

    @Test fun wrongRecognitionIsCorrectedAndForgetDeletesEverything() {
        val book = People(); val f = Faces(7)
        val a = book.add("Aziz", at(19, 9)).also { it.consent = true; it.learnFace(f.of("aziz")) }
        val h = Hamroh(book, zone, seed = 2)
        h.face(f.of("aziz"), at(20, 9)); h.face(f.of("aziz"), at(20, 9) + 1000)
        assertEquals("Aziz", h.person?.name)
        val n = a.faces.size
        assertTrue(h.heard("adashding, men Aziz emasman", at(20, 9) + 3000).text.contains("ismingiz nima"))
        assertTrue(a.faces.size <= n)
        h.heard("ismim Botir", at(20, 9) + 5000)
        h.heard("shunchaki Botir", at(20, 9) + 7000)
        h.heard("ha", at(20, 9) + 9000)
        assertEquals("Botir", h.person?.name)
        assertTrue(h.heard("meni unut", at(20, 9) + 12000).text.contains("o'chiraymi"))
        h.heard("ha", at(20, 9) + 14000)
        assertNull(book.byName("Botir"))
        assertNull(h.person)
    }

    @Test fun declinedConsentKeepsNoBiometricsOnDisk() {
        val book = People(); val f = Faces(8)
        val h = Hamroh(book, zone, seed = 5)
        h.face(f.of("x"), at(20, 15)); h.face(f.of("x"), at(20, 15) + 1000)
        h.heard("ismim Laylo", at(20, 15) + 2000)
        h.heard("Laylo opa deb", at(20, 15) + 4000)
        assertTrue(h.heard("yo'q, saqlama", at(20, 15) + 6000).text.contains("saqlamayman"))
        val enc = book.encode()
        assertTrue(enc.contains("Laylo"))
        assertFalse(enc.lines().any { it.startsWith("E|") || it.startsWith("V|") })
        // Keyingi safar ismini aytsa — suhbatni eslaydi.
        h.heard("Toshkentda yashayman", at(20, 15) + 8000)
        val book2 = People().also { it.decode(book.encode()) }
        val h2 = Hamroh(book2, zone, seed = 6)
        val r = h2.heard("salom, ismim Laylo", at(22, 10))
        assertTrue(r.text, r.text.contains("Laylo opa"))
    }

    @Test fun voiceAloneRecognizesKnownSpeaker() {
        val book = People(); val r = Random(11)
        fun vec(c: FloatArray, n: Double) = FloatArray(128) { c[it] + (r.nextGaussian() * n).toFloat() }
        val kamola = FloatArray(128) { r.nextGaussian().toFloat() }
        val other = FloatArray(128) { r.nextGaussian().toFloat() }
        book.add("Kamola", at(10, 10)).also { it.call = "Kamola opa"; it.consent = true; repeat(3) { _ -> it.learnVoice(vec(kamola, 0.4), 300f) } }
        val h = Hamroh(book, zone, seed = 1)
        assertNull(h.voice(vec(other, 0.4), 300, at(20, 11)))
        val g = h.voice(vec(kamola, 0.4), 300, at(20, 11) + 5000)
        assertNotNull(g)
        assertTrue(g!!.text, g.text.contains("Kamola opa"))
        assertNull(Hamroh(book, zone).voice(vec(kamola, 0.4), 30, at(20, 11)))  // juda qisqa gap
    }

    @Test fun anotherPersonSittingDownStartsNewIntroduction() {
        val book = People(); val f = Faces(12)
        book.add("Jasur", 0).also { it.consent = true; repeat(3) { _ -> it.learnFace(f.of("j")) } }
        val h = Hamroh(book, zone, seed = 1)
        h.face(f.of("j"), at(20, 10)); h.face(f.of("j"), at(20, 10) + 800)
        assertEquals("Jasur", h.person?.name)
        var r: Hamroh.Reply? = null
        for (i in 0 until 5) { r = h.face(f.of("new"), at(20, 10) + 2000 + i * 800L) ?: r }
        assertNull(h.person)
        assertTrue(r?.text ?: "", (r?.text ?: "").contains("ismingiz nima") || (r?.text ?: "").contains("Ismingiz nima"))
    }

    @Test fun smallTalkAndMoodNeverDeadEnd() {
        val h = Hamroh(People(), zone, seed = 1)
        val t = at(20, 20)
        assertTrue(h.heard("qalaysan", t).text.contains("yaxshiman"))
        assertTrue(h.heard("charchadim", t).text.contains("dam oling"))
        assertTrue(h.heard("latifa aytib ber", t).text.length > 40)
        val r = h.heard("bugun ob-havo g'alati", t)
        assertFalse(r.understood)
        assertFalse(r.text.contains("tushunmadim", ignoreCase = true))
    }

    companion object {
        private val REF = floatArrayOf(
            -0.057297f, 0.130975f, 0.076305f, -0.075686f, -0.159349f, -0.010465f, -0.083972f, -0.002097f, 0.144973f, -0.063718f, 0.219337f,
            -0.023903f, -0.245694f, 0.028362f, -0.054533f, 0.082424f, -0.155508f, -0.068259f, -0.112849f, -0.119315f, 0.030950f, 0.004022f,
            -0.023212f, 0.063745f, -0.117439f, -0.250377f, -0.022336f, -0.101872f, 0.081307f, -0.182061f, -0.022694f, -0.002063f,
            -0.174319f, -0.015417f, -0.032337f, 0.051435f, 0.013824f, -0.092681f, 0.105124f, -0.060591f, -0.148136f, -0.001205f, 0.025550f,
            0.242405f, 0.172517f, 0.069900f, 0.000856f, -0.076118f, 0.129941f, -0.262096f, 0.033478f, 0.165045f, 0.006987f, 0.109520f,
            0.072502f, -0.198052f, 0.026048f, 0.110880f, -0.123414f, 0.079563f, 0.030995f, -0.053672f, -0.045060f, -0.189238f, 0.228746f,
            0.071891f, -0.115937f, -0.150796f, 0.141347f, -0.183524f, -0.064044f, 0.124663f, -0.087385f, -0.146389f, -0.224673f, 0.079388f,
            0.367087f, 0.255617f, -0.164034f, 0.023109f, -0.106149f, -0.030956f, -0.002484f, 0.058769f, -0.038127f, 0.021133f, -0.087558f,
            0.053315f, 0.201903f, -0.051380f, 0.058090f, 0.253049f, 0.006495f, 0.010043f, -0.053283f, 0.034125f, -0.161357f, 0.019761f,
            -0.071683f, -0.001449f, 0.091674f, -0.114365f, 0.008612f, 0.089969f, -0.201657f, 0.136341f, -0.030014f, -0.003285f, 0.014948f,
            0.044329f, -0.031639f, -0.044773f, 0.215319f, -0.283901f, 0.233479f, 0.216543f, 0.114925f, 0.129882f, 0.029653f, 0.118272f,
            0.003124f, -0.057494f, -0.118083f, -0.089207f, -0.018072f, -0.086932f, -0.041523f, 0.043518f
        )
    }
}
