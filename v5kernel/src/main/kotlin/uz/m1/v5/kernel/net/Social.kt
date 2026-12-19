package uz.m1.v5.kernel.net

import kotlin.math.pow
import kotlin.math.roundToInt

/** O'yinchi statistikasi (R-303): har o'yin bo'yicha va umumiy reyting. */
data class GameStats(
    var wins: Int = 0, var losses: Int = 0, var draws: Int = 0,
    var streak: Int = 0, var bestStreak: Int = 0, var rating: Int = 1000,
    var withFriends: Int = 0,
) {
    val played get() = wins + losses + draws
}

enum class Outcome { WIN, LOSS, DRAW }

object Rating {
    /** Elo: kutilgan natija va yangilangan reyting. Botga qarshi K kichikroq. */
    fun expected(a: Int, b: Int) = 1.0 / (1.0 + 10.0.pow((b - a) / 400.0))

    fun update(s: GameStats, opponent: Int, o: Outcome, vsBot: Boolean, withFriend: Boolean) {
        val k = if (vsBot) 16 else 32
        val score = when (o) { Outcome.WIN -> 1.0; Outcome.DRAW -> 0.5; Outcome.LOSS -> 0.0 }
        s.rating = (s.rating + k * (score - expected(s.rating, opponent))).roundToInt().coerceAtLeast(100)
        when (o) {
            Outcome.WIN -> { s.wins++; s.streak++; s.bestStreak = maxOf(s.bestStreak, s.streak) }
            Outcome.LOSS -> { s.losses++; s.streak = 0 }
            Outcome.DRAW -> { s.draws++; s.streak = 0 }
        }
        if (withFriend) s.withFriends++
    }
}

/** Yutuqlar: statistikadan hisoblanadi, saqlash shart emas. */
object Achievements {
    data class Badge(val id: String, val title: String, val done: Boolean)

    fun of(s: GameStats) = listOf(
        Badge("first", "Birinchi g'alaba", s.wins >= 1),
        Badge("ten", "10 g'alaba", s.wins >= 10),
        Badge("streak3", "3 ketma-ket g'alaba", s.bestStreak >= 3),
        Badge("streak5", "5 ketma-ket g'alaba", s.bestStreak >= 5),
        Badge("friend", "Do'st bilan 5 o'yin", s.withFriends >= 5),
        Badge("veteran", "50 o'yin", s.played >= 50),
        Badge("master", "Reyting 1300+", s.rating >= 1300),
    )
}

/** Musobaqa: hamma hammaga qarshi (doira usuli). Juft bo'lmasa bitta o'yinchi dam oladi. */
object Tournament {
    fun roundRobin(players: List<String>): List<List<Pair<String, String>>> {
        val p = players.toMutableList()
        if (p.size < 2) return emptyList()
        if (p.size % 2 == 1) p += ""
        val n = p.size
        val rounds = ArrayList<List<Pair<String, String>>>()
        repeat(n - 1) {
            val pairs = ArrayList<Pair<String, String>>()
            for (i in 0 until n / 2) {
                val a = p[i]; val b = p[n - 1 - i]
                if (a.isNotEmpty() && b.isNotEmpty()) pairs += a to b
            }
            rounds += pairs
            p.add(1, p.removeAt(n - 1))
        }
        return rounds
    }
}

/**
 * O'yinchi topish (R-302): har kim "qidiryapman" deb e'lon qiladi; eng eski boshqa qidiruvchi juft bo'ladi.
 * Ikkala telefon bir xil qoida bilan hisoblaydi, shuning uchun kelishuvsiz bir xil juftga keladi.
 * Xona egasi (server) — identifikatori kichigi.
 */
object Matchmaker {
    data class Seeker(val id: String, val sinceMs: Long)
    data class Match(val partner: String, val iAmHost: Boolean, val roomCode: String)

    fun pick(me: Seeker, others: List<Seeker>, nowMs: Long, ttlMs: Long = 15_000): Match? {
        val live = (others.filter { it.id != me.id && nowMs - it.sinceMs <= ttlMs } + me)
            .sortedWith(compareBy({ it.sinceMs }, { it.id }))
        // Navbat bo'yicha juftlash: 1-2, 3-4, ...
        val i = live.indexOfFirst { it.id == me.id }
        val partnerIndex = if (i % 2 == 0) i + 1 else i - 1
        val partner = live.getOrNull(partnerIndex) ?: return null
        val host = minOf(me.id, partner.id)
        val code = Topics.hash("mm:${minOf(me.id, partner.id)}:${maxOf(me.id, partner.id)}").take(6).uppercase()
        return Match(partner.id, host == me.id, code)
    }
}
