package uz.m1.v5.kernel.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LobbyTest {
    @Test fun everyGameOffersSoloAndOnline() {
        for (g in GameCatalog.all) {
            assertTrue("${g.id}: kamida 2 o'rin", g.seats >= 2)
            assertTrue("${g.id}: onlayn", g.online)
            assertTrue("${g.id}: xona o'rinlardan kichik emas", g.maxRoom >= g.seats)
        }
        assertEquals("1–2 kishi · navbat bilan 12 gacha · bir telefonda 2", GameCatalog.of("shaxmat").playersText())
    }

    @Test fun seatsPlanHostFirstAndQueue() {
        val p = Seats.plan("h", listOf("c", "h", "a", "b"), 2)
        assertEquals(listOf("h", "c"), p.playing)
        assertEquals(listOf("a", "b"), p.queue)
        assertEquals(p, SeatPlan.decode(p.encode()))
        assertEquals(-1, p.seatOf("a"))
    }

    @Test fun winnerStaysLoserQueues() {
        var p = SeatPlan(listOf("h", "c"), listOf("a", "b"))
        val all = setOf("h", "c", "a", "b")
        p = Seats.rotate(p, winner = "c", present = all)
        assertEquals(listOf("a", "c"), p.playing)       // yangi kelgan 0-o'rinda (birinchi yuradi)
        assertEquals(listOf("b", "h"), p.queue)
        p = Seats.rotate(p, winner = "a", present = all)
        assertEquals(listOf("b", "a"), p.playing)
        assertEquals(listOf("h", "c"), p.queue)
        // Durang: 0-o'rindagi chiqadi.
        p = Seats.rotate(p, winner = null, present = all)
        assertEquals(listOf("h", "a"), p.playing)
        // Hamma bir xil marta o'ynashi: 40 o'yinda farq 3 dan oshmaydi.
        val games = HashMap<String, Int>()
        val r = Random(3)
        repeat(40) {
            p.playing.forEach { games[it] = (games[it] ?: 0) + 1 }
            p = Seats.rotate(p, if (r.nextInt(5) == 0) null else p.playing[r.nextInt(2)], all)
        }
        assertTrue("adolatli navbat: $games", games.values.max() - games.values.min() <= 12)
        assertTrue(games.values.min() >= 10)
    }

    @Test fun twoPlayersSwapColours() {
        val p = Seats.rotate(SeatPlan(listOf("h", "c")), "h", setOf("h", "c"))
        assertEquals(listOf("c", "h"), p.playing)
    }

    @Test fun leaveAndJoin() {
        var p = SeatPlan(listOf("h", "c"), listOf("a"))
        p = Seats.leave(p, "c")
        assertEquals(listOf("h", "a"), p.playing); assertTrue(p.queue.isEmpty())
        p = Seats.join(p, "z", 2)
        assertEquals(listOf("z"), p.queue)
        p = Seats.join(SeatPlan(listOf("h")), "z", 10)
        assertEquals(listOf("h", "z"), p.playing)
        p = Seats.rotate(SeatPlan(listOf("h", "c"), listOf("gone")), "h", setOf("h", "c"))
        assertEquals(listOf("c", "h"), p.playing)
    }

    @Test fun autoStartRules() {
        val chess = GameCatalog.of("shaxmat"); val konter = GameCatalog.of("konter")
        assertFalse(AutoStart.ready(chess, setOf("h"), setOf("f"), false, 0))
        assertTrue(AutoStart.ready(chess, setOf("h", "f"), setOf("f"), false, 0))
        assertTrue(AutoStart.ready(chess, setOf("h", "x"), emptySet(), true, 0))
        assertFalse(AutoStart.ready(chess, setOf("h"), emptySet(), true, 99_000))
        // Konter: guruhdan 3 kishi chaqirildi, 2 tasi keldi — kutadi.
        assertFalse(AutoStart.ready(konter, setOf("h", "a", "b"), setOf("a", "b", "c"), false, 30_000))
        assertTrue(AutoStart.ready(konter, setOf("h", "a", "b", "c"), setOf("a", "b", "c"), false, 0))
        // Tez o'yin, ko'p kishilik: yangi odam kelmay 8 s o'tsa boshlaydi.
        assertFalse(AutoStart.ready(konter, setOf("h", "a"), emptySet(), true, 3_000))
        assertTrue(AutoStart.ready(konter, setOf("h", "a"), emptySet(), true, 8_000))
        // Oddiy xona: to'lmasa tugmani kutadi.
        assertFalse(AutoStart.ready(konter, setOf("h", "a"), emptySet(), false, 60_000))
    }

    @Test fun openRoomsGather() {
        val now = 100_000L
        val rooms = listOf(
            OpenRoom("AAA", "1", 1, 10, now - 1000),
            OpenRoom("BBB", "2", 4, 10, now - 500),
            OpenRoom("CCC", "3", 10, 10, now),          // to'la
            OpenRoom("DDD", "4", 7, 10, now - 9000),    // eskirgan
        )
        assertEquals("BBB", OpenRooms.pick(rooms, now)!!.code)
        assertNull(OpenRooms.pick(rooms.filter { it.players == 10 }, now))
        // Ikki kishi bir vaqtda xona ochdi: kodi kattarog'i kichigiga o'tadi, kichigi joyida qoladi.
        val a = OpenRoom("AAA", "1", 1, 10, now); val z = OpenRoom("ZZZ", "2", 1, 10, now)
        assertEquals("AAA", OpenRooms.shouldMove(z, listOf(a), now)?.code)
        assertNull(OpenRooms.shouldMove(a, listOf(z), now))
        assertNull(OpenRooms.shouldMove(a.copy(players = 3), listOf(rooms[1]), now))
    }

    @Test fun penaltyDuel() {
        // 5 tadan, 1-o'yinchi hammasini uradi, 2-chisi hammasini o'tkazadi: 3-raundda erta tugaydi.
        val d = TurnDuel(2)
        var shots = 0
        while (!d.finished) { d.record(d.turn == 0); shots++ }
        assertEquals(0, d.winner)
        assertTrue("erta tugashi kerak: $shots", shots < 10)
        // Teng: qo'shimcha zarbalar, faqat to'liq raunddan keyin hal bo'ladi.
        val e = TurnDuel(2, 2)
        repeat(4) { e.record(true) }
        assertFalse(e.finished); assertTrue(e.suddenDeath)
        e.record(true); assertFalse(e.finished)
        e.record(false); assertTrue(e.finished); assertEquals(0, e.winner)
        // 3 kishi.
        val t = TurnDuel(3, 3)
        val hits = listOf(true, false, true, true, false, false, false, false, true)
        for (h in hits) t.record(h)
        // 2:0:2 — teng, qo'shimcha raund.
        assertFalse(t.finished); assertTrue(t.suddenDeath)
        assertEquals(listOf(2, 0, 2), t.score.toList())
        t.record(true); t.record(false); t.record(false)
        assertTrue(t.finished); assertEquals(0, t.winner)
    }
}

/** Tez o'yin simulyatsiyasi: odamlar tasodifiy vaqtda "Tez o'yin" ni bosadi, tarmoq kechikishi bilan. */
class QuickMatchSimTest {
    private class Seeker(val id: String, val startMs: Long) {
        var room: String? = null      // qaysi xonada
        var hosting = false
    }

    @Test fun manyPlayersGatherInOneRoom() {
        val r = Random(11)
        var worstRooms = 0
        repeat(30) { trial ->
            val seekers = List(2 + r.nextInt(9)) { Seeker("p$it", r.nextLong(0, 15_000)) }
            val announced = HashMap<String, OpenRoom>()           // kod -> e'lon (serverda)
            val members = HashMap<String, MutableSet<String>>()
            var now = 0L
            while (now < 40_000) {
                for (s in seekers) {
                    if (now < s.startMs) continue
                    val seen = announced.values.filter { now - it.seenMs in 250..OpenRooms.TTL_MS } // 250 ms kechikish
                    val code = s.room
                    if (code == null) {
                        if (now - s.startMs < 2500) { OpenRooms.pick(seen, now)?.let { join(s, it.code, members) }; continue }
                        // Hech kim yo'q: o'zi ochadi.
                        val c = "R" + s.id + trial
                        s.room = c; s.hosting = true; members[c] = mutableSetOf(s.id)
                    } else if (s.hosting && members[code]!!.size == 1) {
                        val mine = OpenRoom(code, s.id, 1, 10, now)
                        OpenRooms.shouldMove(mine, seen, now)?.let { other ->
                            members.remove(code); announced.remove(code); s.hosting = false; s.room = null
                            join(s, other.code, members)
                        }
                    }
                    s.room?.let { c -> if (s.hosting && now % 2000 == 0L) announced[c] = OpenRoom(c, s.id, members[c]!!.size, 10, now) }
                }
                now += 100
            }
            val rooms = members.values.filter { it.isNotEmpty() }
            assertTrue("hamma biror xonada", seekers.all { it.room != null })
            assertTrue("xona to'lmagan", rooms.all { it.size <= 10 })
            worstRooms = maxOf(worstRooms, rooms.size)
            assertEquals("trial $trial: hamma bitta xonaga yig'ilishi kerak: $rooms", 1, rooms.size)
        }
        println("Tez o'yin (ko'p kishilik): 30 sinovda hamma bitta xonada, eng ko'p xona: $worstRooms")
    }

    private fun join(s: Seeker, code: String, members: HashMap<String, MutableSet<String>>) {
        val m = members[code] ?: return
        m += s.id; s.room = code
    }

    @Test fun pairsForTwoSeatGames() {
        val r = Random(5)
        repeat(50) {
            val n = 2 + r.nextInt(9)
            val t0 = 1_000_000L
            val seekers = List(n) { Matchmaker.Seeker("s$it", t0 + r.nextLong(0, 3000)) }
            val now = t0 + 4000
            val matches = seekers.mapNotNull { me -> Matchmaker.pick(me, seekers, now)?.let { me.id to it } }.toMap()
            // Juftlik ikki tomonlama bir xil: A ning sherigi B bo'lsa, B ning sherigi A, xona kodi bir xil, hakam bitta.
            for ((id, m) in matches) {
                val back = matches[m.partner]!!
                assertEquals(id, back.partner); assertEquals(m.roomCode, back.roomCode)
                assertTrue(m.iAmHost != back.iAmHost)
            }
            assertEquals(n / 2 * 2, matches.size)
        }
    }
}
