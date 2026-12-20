package uz.m1.v5.kernel.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.voice.uvi.Brain
import uz.m1.v5.kernel.voice.uvi.Calc
import uz.m1.v5.kernel.voice.uvi.Catalog
import uz.m1.v5.kernel.voice.uvi.Ctx
import uz.m1.v5.kernel.voice.uvi.Decision
import uz.m1.v5.kernel.voice.uvi.TimeParse
import kotlin.random.Random

class UviTest {
    private fun brain(inApp: Boolean = true, acc: Boolean = true) = Brain().apply {
        ctx = Ctx(inApp = inApp, accessibility = acc)
        matcher.apps = mapOf("Telegram" to "org.telegram.messenger", "YouTube" to "com.google.android.youtube",
            "Instagram" to "com.instagram.android", "Kamera" to "com.android.camera", "Click Up" to "uz.click.evo", "Payme" to "uz.dida.payme")
        matcher.sites = mapOf("youtube" to "https://m.youtube.com", "kun.uz" to "https://kun.uz", "google" to "https://www.google.com")
        matcher.games = mapOf("shaxmat" to "shaxmat", "shashka" to "shashka", "futbol" to "futbol", "tennis" to "tennis", "konter" to "konter", "mashina" to "mashina")
        matcher.contacts = mapOf("Onam" to "+998901112233", "Akmal aka" to "+998907778899")
    }

    private val cases = listOf(
        // (gap, kutilgan amal, ilova ichidami)
        Triple("bosh sahifaga qayt", "HOME", true),
        Triple("orqaga", "BACK", true),
        Triple("laboratoriyani och", "OPEN_LAB", true),
        Triple("qo'lni yoq", "HAND_ON", true),
        Triple("soat necha bo'ldi", "TIME", true),
        Triple("bugun nechanchi", "DATE", true),
        Triple("ovozni balandroq qil", "VOLUME_UP", true),
        Triple("ovozni kamaytir", "VOLUME_DOWN", true),
        Triple("chiroqni yoq", "sys.torch.on", false),
        Triple("fonarikni o'chir", "sys.torch.off", false),
        Triple("telegramni och", "sys.app.open", false),
        Triple("youtubeni och", "OPEN_SITE", true),
        Triple("shaxmat o'ynaymiz", "OPEN_GAME", true),
        Triple("skrinshot ol", "sys.nav.screenshot", false),
        Triple("ekranni qulfla", "sys.nav.lock", false),
        Triple("bildirishnomalarni och", "sys.nav.notifications", false),
        Triple("wifi sozlamalari", "sys.settings", false),
        Triple("parvoz rejimi", "sys.settings", false),
        Triple("onamga qo'ng'iroq qil", "sys.call.contact", false),
        Triple("ertalab 7 da uyg'ot", "sys.alarm.set", false),
        Triple("10 daqiqaga taymer qo'y", "sys.timer.set", false),
        Triple("chorsuga yo'l", "sys.map.navigate", false),
        Triple("12 ga 7 ni qo'shsa necha bo'ladi", "calc", false),
        Triple("batareya qancha", "sys.info.battery", false),
        Triple("kursorni ko'rsat", "sys.cursor.show", false),
        Triple("raqamlarni ko'rsat", "sys.labels.show", false),
        Triple("ekranni o'qi", "sys.screen.read", false),
        Triple("musiqa qo'y yulduz usmonova", "sys.app.music", false),
        Triple("kamerani och", "sys.app.camera", false),
        Triple("ob-havo qanday", "sys.weather", false),
        Triple("доброе утро открой телеграм", "sys.app.open", false),
        Triple("включи фонарик", "sys.torch.on", false),
        Triple("pegasus diktovka", "DICTATE_START", true),
        Triple("salom deb yoz", "TYPE", true),
    )

    @Test fun clearPhrasesExecute() {
        var ok = 0
        val fails = ArrayList<String>()
        for ((s, want, inApp) in cases) {
            val b = brain(inApp)
            val d = b.hear(s, 0)
            val got = when (d) {
                is Decision.Run -> d.c.def.action
                is Decision.Ask -> "ask:" + d.options.joinToString { it.def.action }
                else -> d.toString()
            }
            if (got == want || (d is Decision.Ask && d.options.size == 1 && d.options[0].def.action == want && d.options[0].def.confirm)) ok++
            else fails += "$s → $got"
        }
        println("Aniq gaplar: $ok / ${cases.size}\n" + fails.joinToString("\n"))
        assertTrue("aniq gaplarda xato: $fails", ok >= cases.size - 1)
    }

    /** Tanib olgich xatosi: bir so'zda bitta harf tushib qolgan/almashgan. Kutilgan buyruq bajariladi yoki taklif qilinadi. */
    @Test fun typosSuggestNotFail() {
        val rnd = Random(7)
        var exec = 0; var suggested = 0; var lost = 0; var total = 0
        for ((s, want, inApp) in cases) {
            repeat(6) {
                val words = s.split(' ').toMutableList()
                val k = rnd.nextInt(words.size)
                val w = words[k]
                if (w.length >= 5) {
                    val i = 1 + rnd.nextInt(w.length - 2)
                    words[k] = if (rnd.nextBoolean()) w.removeRange(i, i + 1) else w.substring(0, i) + "aeiouxkq"[rnd.nextInt(8)] + w.substring(i + 1)
                }
                val b = brain(inApp)
                total++
                when (val d = b.hear(words.joinToString(" "), 0)) {
                    is Decision.Run -> if (d.c.def.action == want) exec++ else lost++
                    is Decision.Ask -> if (d.options.any { it.def.action == want }) suggested++ else lost++
                    else -> lost++
                }
            }
        }
        println("Xatoli gaplar: bajarildi $exec, taklif qilindi $suggested, yo'qoldi $lost (jami $total)")
        assertTrue("yo'qolgan juda ko'p: $lost/$total", lost.toFloat() / total < 0.08f)
        assertTrue((exec + suggested).toFloat() / total > 0.92f)
    }

    @Test fun suggestsInsteadOfUnknownAndLearns() {
        val b = brain(inApp = false)
        // Katalogda yo'q ibora, lekin "chiroq" bor.
        val d = b.hear("yorug'likni chiroqdan ber", 0)
        assertTrue("taklif kutilgan: $d", d is Decision.Ask)
        val ask = d as Decision.Ask
        assertTrue(ask.text.contains("demoqchimisiz") || ask.text.contains("Qaysi") || ask.text.contains("Balki"))
        // "ha" → bajariladi va o'rganiladi.
        val yes = b.hear("ha", 1000)
        assertTrue(yes is Decision.Run && yes.learned)
        // Keyingi safar so'ramasdan bajaradi.
        val again = b.hear("yorug'likni chiroqdan ber", 5000)
        assertTrue("o'rganilgan gap bajarilishi kerak: $again", again is Decision.Run)
    }

    @Test fun riskyCommandAsksFirst() {
        val b = brain(inApp = false)
        val d = b.hear("onamga qo'ng'iroq qil", 0)
        assertTrue(d is Decision.Ask)
        val run = b.hear("ha", 500)
        assertTrue(run is Decision.Run)
        assertEquals("+998901112233", (run as Decision.Run).c.slotValue)
        val d2 = b.hear("akmal akaga qo'ng'iroq qil", 1000)
        assertTrue(d2 is Decision.Ask)
        assertTrue(b.hear("yo'q", 1500) is Decision.Say)
    }

    @Test fun teachNewCommandByVoice() {
        val b = brain(inApp = false)
        assertTrue(b.hear("yangi buyruq", 0) is Decision.Say)
        assertTrue(b.hear("kino vaqti", 100) is Decision.Say)
        val done = b.hear("youtubeni och", 200)
        assertTrue((done as Decision.Say).text.startsWith("O'rgandim"))
        val run = b.hear("kino vaqti", 300)
        assertTrue("o'rgatilgan buyruq: $run", run is Decision.Macro)
        assertEquals(listOf("youtubeni och"), (run as Decision.Macro).steps)
    }

    @Test fun catalogIsValid() {
        val defs = Catalog.builtins
        assertEquals(defs.size, defs.map { it.id }.toSet().size)
        assertTrue("buyruqlar: ${defs.size}", defs.size >= 180)
        for (d in defs) {
            assertTrue(d.id, d.phrases.isNotEmpty())
            if (d.slot != uz.m1.v5.kernel.voice.uvi.Slot.NONE && d.slot != uz.m1.v5.kernel.voice.uvi.Slot.NUMBER)
                assertTrue("${d.id} slotli, lekin {} yo'q", d.phrases.any { it.contains("{}") })
        }
        println("Katalog: ${defs.size} ta buyruq, ${defs.map { it.category }.toSet().size} toifa, ${defs.sumOf { it.phrases.size }} ibora")
    }

    @Test fun calcAndTime() {
        assertEquals(19.0, Calc.eval("12 ga 7 ni qo'sh")!!, 1e-9)
        assertEquals(30.0, Calc.eval("5 karra 6")!!, 1e-9)
        assertEquals(25.0, Calc.eval("100 ni 4 ga bo'l")!!, 1e-9)
        assertEquals(14.0, Calc.eval("2 plyus 3 karra 4")!!, 1e-9)
        assertEquals(30.0, Calc.eval("200 ning 15 foizi")!!, 1e-9)
        assertEquals(235.0, Calc.eval("ikki yuz o'ttiz besh qo'sh nol")!!, 1e-9)
        assertEquals(7.0, Calc.eval("o'n dan uchni ayir")!!, 1e-9)
        assertEquals(TimeParse.Clock(7, 0), TimeParse.clock("ertalab 7 da uyg'ot"))
        assertEquals(TimeParse.Clock(21, 30), TimeParse.clock("kechqurun 9 yarimda"))
        assertEquals(TimeParse.Clock(6, 45), TimeParse.clock("6:45 ga budilnik"))
        assertEquals(600, TimeParse.duration("10 daqiqaga taymer"))
        assertEquals(4500, TimeParse.duration("1 soat 15 daqiqa"))
        assertEquals(5400, TimeParse.duration("bir yarim soat"))
        assertEquals("non olishni", TimeParse.reminderText("10 daqiqadan keyin non olishni eslat"))
    }

    @Test fun speedIsFine() {
        val b = brain(false)
        val t0 = System.nanoTime()
        repeat(200) { b.hear(cases[it % cases.size].first, it * 20_000L) }
        val ms = (System.nanoTime() - t0) / 1e6 / 200
        println("O'rtacha tahlil vaqti: ${"%.2f".format(ms)} ms")
        assertNotNull(ms)
        assertTrue(ms < 25)
    }
}
