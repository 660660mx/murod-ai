package uz.m1.v5.kernel

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.net.Broker
import uz.m1.v5.kernel.net.GameStats
import uz.m1.v5.kernel.net.Matchmaker
import uz.m1.v5.kernel.net.MqttClient
import uz.m1.v5.kernel.net.MqttCodec
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.net.Rating
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.kernel.net.Topics
import uz.m1.v5.kernel.net.Tournament
import java.io.ByteArrayInputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class MqttCodecTest {
    @Test fun remainingLengthVarint() {
        assertArrayEquals(byteArrayOf(0), MqttCodec.remainingLength(0))
        assertArrayEquals(byteArrayOf(127), MqttCodec.remainingLength(127))
        assertArrayEquals(byteArrayOf(0x80.toByte(), 1), MqttCodec.remainingLength(128))
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0x7F), MqttCodec.remainingLength(16383))
    }

    @Test fun publishRoundTrip() {
        val payload = ByteArray(300) { it.toByte() }
        val bytes = MqttCodec.publish("m1v5/r/abc", payload, retain = true)
        val p = MqttCodec.read(ByteArrayInputStream(bytes))
        assertEquals(MqttCodec.PUBLISH, p.type)
        val m = MqttCodec.parsePublish(p)
        assertEquals("m1v5/r/abc", m.topic)
        assertArrayEquals(payload, m.payload)
        assertTrue(m.retain)
    }

    @Test fun topicFilters() {
        assertTrue(MqttCodec.matches("m1v5/p/+", "m1v5/p/abc"))
        assertTrue(MqttCodec.matches("m1v5/#", "m1v5/r/x/y"))
        assertFalse(MqttCodec.matches("m1v5/p/+", "m1v5/p/abc/d"))
        assertFalse(MqttCodec.matches("m1v5/u/a", "m1v5/u/b"))
    }

    @Test fun brokerParse() {
        assertEquals(Broker("my.host", 8883, true), Broker.parse("mqtts://my.host"))
        assertEquals(Broker("10.0.0.2", 1883, false), Broker.parse("10.0.0.2:1883"))
        assertNull(Broker.parse(":1883"))
    }

    /** Haqiqiy soket ustida mijozni sinash: kichik soxta broker CONNECT/SUBSCRIBE/PUBLISH ni qabul qiladi. */
    @Test fun clientTalksToBroker() {
        val server = ServerSocket(0)
        val got = CountDownLatch(1)
        var received: String? = null
        Thread {
            val s = server.accept()
            val input = s.getInputStream(); val out = s.getOutputStream()
            var topic = ""
            while (true) {
                val p = runCatching { MqttCodec.read(input) }.getOrNull() ?: break
                when (p.type) {
                    MqttCodec.CONNECT -> out.write(byteArrayOf(0x20, 2, 0, 0))
                    MqttCodec.SUBSCRIBE -> {
                        val tl = (p.body[2].toInt() shl 8) or (p.body[3].toInt() and 255)
                        topic = String(p.body, 4, tl)
                        out.write(byteArrayOf(0x90.toByte(), 3, p.body[0], p.body[1], 0))
                    }
                    // Kelgan xabarni obunachiga qaytarish (echo broker).
                    MqttCodec.PUBLISH -> { val m = MqttCodec.parsePublish(p); if (MqttCodec.matches(topic, m.topic)) out.write(MqttCodec.publish(m.topic, m.payload)) }
                    MqttCodec.PINGREQ -> out.write(byteArrayOf(0xD0.toByte(), 0))
                }
                out.flush()
            }
        }.apply { isDaemon = true; start() }
        val c = MqttClient("t1", { listOf(Broker("127.0.0.1", server.localPort, false)) }, connector = { b -> Socket(b.host, b.port) })
        val connected = CountDownLatch(1)
        c.listener = object : MqttClient.Listener {
            override fun onConnected(broker: Broker) = connected.countDown()
            override fun onDisconnected(reason: String) {}
            override fun onMessage(topic: String, payload: ByteArray, retained: Boolean) { received = String(payload); got.countDown() }
        }
        c.subscribe("m1v5/r/+")
        c.start()
        assertTrue(connected.await(5, TimeUnit.SECONDS))
        Thread.sleep(100)
        assertTrue(c.publish("m1v5/r/x", "salom".toByteArray()))
        assertTrue(got.await(5, TimeUnit.SECONDS))
        assertEquals("salom", received)
        c.stop(); server.close()
    }
}

class WireTest {
    @Test fun msgRoundTripWithSpecialChars() {
        val m = Msg("move", "ab12", mapOf("text" to "a=b\nc%d", "n" to "5"))
        assertEquals(m, Msg.decode(m.encode()))
    }

    @Test fun sealedBoxOnlyOpensWithSameCode() {
        val a = SealedBox("ROOM42")
        val box = a.seal("maxfiy".toByteArray())
        assertEquals("maxfiy", String(SealedBox("ROOM42").open(box)!!))
        assertNull(SealedBox("ROOM43").open(box))
        box[box.size - 1] = (box[box.size - 1] + 1).toByte()
        assertNull(a.open(box))
    }

    @Test fun codesAreReadable() {
        repeat(100) {
            val c = Topics.code()
            assertEquals(6, c.length)
            assertTrue(c.none { it in "01OI" })
        }
        assertEquals("ABC234", Topics.normalizeCode("abc-234 "))
        assertTrue(Topics.room("X") != Topics.room("Y"))
    }
}

class SocialTest {
    @Test fun eloMovesTowardResult() {
        val s = GameStats()
        Rating.update(s, 1000, Outcome.WIN, vsBot = false, withFriend = true)
        assertEquals(1016, s.rating)
        assertEquals(1, s.wins); assertEquals(1, s.withFriends)
        Rating.update(s, 1400, Outcome.LOSS, vsBot = false, withFriend = false)
        assertTrue(s.rating < 1016)
        assertEquals(0, s.streak); assertEquals(1, s.bestStreak)
    }

    @Test fun roundRobinEveryonePlaysEveryoneOnce() {
        val players = listOf("a", "b", "c", "d", "e")
        val games = Tournament.roundRobin(players).flatten().map { setOf(it.first, it.second) }
        assertEquals(10, games.size)
        assertEquals(10, games.toSet().size)
    }

    @Test fun matchmakingAgreesOnBothPhones() {
        val a = Matchmaker.Seeker("aaa", 1000); val b = Matchmaker.Seeker("bbb", 2000); val c = Matchmaker.Seeker("ccc", 3000)
        val ma = Matchmaker.pick(a, listOf(b, c), 4000)!!
        val mb = Matchmaker.pick(b, listOf(a, c), 4000)!!
        assertEquals("bbb", ma.partner); assertEquals("aaa", mb.partner)
        assertTrue(ma.iAmHost); assertFalse(mb.iAmHost)
        assertEquals(ma.roomCode, mb.roomCode)
        assertNull(Matchmaker.pick(c, listOf(a, b), 4000))
        assertNotNull(Matchmaker.pick(c, listOf(Matchmaker.Seeker("ddd", 3500)), 4000))
    }
}
