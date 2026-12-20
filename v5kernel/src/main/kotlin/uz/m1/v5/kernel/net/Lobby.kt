package uz.m1.v5.kernel.net

/**
 * O'yin necha kishi bilan va qanday o'ynalishi mumkin.
 *  - [seats]: bir vaqtda faol o'ynaydiganlar (shaxmat 2, futbol 10).
 *  - [maxRoom]: xonada jami odam: o'ynayotganlar + navbatdagilar (tomosha qiladi, keyin o'zi kiradi).
 *  - [sameDevice]: bitta telefonda navbat bilan necha kishi o'ynay oladi (1 = faqat bitta).
 *  - [online]: xona/do'st/tez o'yin ishlaydimi.
 */
data class GameInfo(
    val id: String,
    val name: String,
    val seats: Int,
    val maxRoom: Int,
    val sameDevice: Int,
    val online: Boolean = true,
    val bots: Boolean = true,
    val teams: Boolean = false,
) {
    /** Ikkidan ortiq kishi bir vaqtda o'ynaydi (jamoa, umumiy shahar). */
    val many get() = seats > 2
    val spectators get() = maxRoom > seats

    /** Lobbida ko'rsatiladigan qisqa yozuv: "1–2 kishi · navbat bilan 12 gacha". */
    fun playersText(): String = buildString {
        append(if (seats == 2) "1–2 kishi" else "1–$seats kishi")
        if (spectators) append(" · navbat bilan $maxRoom gacha")
        if (sameDevice > 1) append(" · bir telefonda $sameDevice")
    }
}

object GameCatalog {
    val all = listOf(
        GameInfo("shaxmat", "Shaxmat", seats = 2, maxRoom = 12, sameDevice = 2),
        GameInfo("shashka", "Shashka", seats = 2, maxRoom = 12, sameDevice = 2),
        GameInfo("tennis", "Stol tennisi", seats = 2, maxRoom = 12, sameDevice = 1),
        GameInfo("futbol", "Futbol AR", seats = 10, maxRoom = 10, sameDevice = 4, teams = true),
        GameInfo("konter", "Konter kamera", seats = 10, maxRoom = 10, sameDevice = 1, teams = true),
        GameInfo("mashina", "Mashina", seats = 16, maxRoom = 16, sameDevice = 1, bots = false),
        GameInfo("matematika", "Matematika", seats = 6, maxRoom = 6, sameDevice = 4),
        GameInfo("mushuk", "Mushuk", seats = 4, maxRoom = 4, sameDevice = 2, bots = false),
    )

    fun of(id: String): GameInfo = all.firstOrNull { it.id == id } ?: GameInfo(id, id.ifBlank { "O'yin" }, 2, 2, 1)
}

/**
 * Xonadagi o'rinlar: kim o'ynayapti ([playing], tartib muhim: 0-o'rin shaxmatda oqlar),
 * kim navbatda ([queue]). Faqat xona egasi (hakam) hisoblaydi va hammaga yuboradi —
 * shuning uchun telefonlarda o'yinchilar ro'yxati har xil tartibda bo'lsa ham o'rinlar bir xil.
 */
data class SeatPlan(val playing: List<String>, val queue: List<String> = emptyList()) {
    fun seatOf(id: String) = playing.indexOf(id)
    fun isPlaying(id: String) = id in playing
    val everyone get() = playing + queue

    fun encode() = playing.joinToString(",") + ";" + queue.joinToString(",")

    companion object {
        fun decode(s: String?): SeatPlan? {
            if (s.isNullOrBlank() || ';' !in s) return null
            val (a, b) = s.split(';', limit = 2)
            val p = a.split(',').filter { it.isNotBlank() }
            if (p.isEmpty()) return null
            return SeatPlan(p, b.split(',').filter { it.isNotBlank() && it !in p })
        }
    }
}

object Seats {
    /** Boshlang'ich reja: xona egasi birinchi, qolganlar kelish tartibida. */
    fun plan(hostId: String, present: List<String>, seats: Int): SeatPlan {
        val order = (listOf(hostId) + present.filter { it != hostId }).distinct()
        return SeatPlan(order.take(seats), order.drop(seats))
    }

    /**
     * O'yin tugadi. Navbat bo'sh bo'lsa — o'sha o'yinchilar, o'rinlar almashadi (rang navbat bilan).
     * Navbat bor bo'lsa — g'olib qoladi, yutqazgan(lar) navbat oxiriga, navbatdagilar kiradi
     * va yangi kelgan 0-o'rinni oladi (shaxmatda oqlar — birinchi yuradi).
     * Durangda eng uzoq o'ynagan (0-o'rindagi) chiqadi.
     */
    fun rotate(p: SeatPlan, winner: String?, present: Set<String>): SeatPlan {
        val playing = p.playing.filter { it in present }
        val queue = p.queue.filter { it in present && it !in playing }
        if (queue.isEmpty()) return SeatPlan(if (playing.size == 2) playing.reversed() else playing, emptyList())
        val stays = when {
            winner != null && winner in playing -> listOf(winner)
            playing.size > 1 -> playing.drop(1)
            else -> emptyList()
        }
        val leaves = playing.filter { it !in stays }
        val need = p.playing.size - stays.size
        val incoming = queue.take(need)
        return SeatPlan(incoming + stays, queue.drop(incoming.size) + leaves)
    }

    /** Kimdir chiqib ketdi: o'rniga navbatdagi birinchi kiradi (o'sha o'ringa). */
    fun leave(p: SeatPlan, id: String): SeatPlan {
        val i = p.playing.indexOf(id)
        if (i < 0) return p.copy(queue = p.queue - id)
        val next = p.queue.firstOrNull()
        val playing = p.playing.toMutableList()
        if (next != null) playing[i] = next else playing.removeAt(i)
        return SeatPlan(playing, p.queue.drop(if (next != null) 1 else 0))
    }

    /** Yangi kelgan: bo'sh o'rin bo'lsa o'ynaydi, bo'lmasa navbatga. */
    fun join(p: SeatPlan, id: String, seats: Int): SeatPlan = when {
        id in p.playing || id in p.queue -> p
        p.playing.size < seats -> p.copy(playing = p.playing + id)
        else -> p.copy(queue = p.queue + id)
    }
}

/**
 * Xona egasi o'yinni o'zi qachon boshlaydi (tugma bosmasdan):
 *  - do'st chaqirilgan bo'lsa — chaqirilganlarning hammasi kelganda yoki o'rinlar to'lganda;
 *  - tez o'yinda — ikki kishilik o'yinda raqib kelishi bilan, ko'p kishilikda ikkinchi odam kelib,
 *    [settleMs] davomida yangi odam qo'shilmasa yoki xona to'lsa;
 *  - oddiy xonada — o'rinlar to'lganda. Aks holda "Boshlash" tugmasi.
 */
object AutoStart {
    fun ready(
        info: GameInfo,
        presentIds: Set<String>,
        invited: Set<String>,
        quick: Boolean,
        msSinceLastJoin: Long,
        settleMs: Long = 8_000,
    ): Boolean {
        val n = presentIds.size
        if (n < 2) return false
        if (n >= info.seats) return true
        if (invited.isNotEmpty()) return invited.all { it in presentIds }
        if (quick) return info.seats == 2 || msSinceLastJoin >= settleMs
        return false
    }
}

/**
 * Ko'p kishilik o'yinlar uchun ochiq xonalar (tez o'yin): xona egasi har 2 s e'lon qiladi,
 * izlovchi eng to'la (lekin joyi bor) xonani tanlaydi — odamlar bitta xonaga yig'iladi.
 */
data class OpenRoom(val code: String, val host: String, val players: Int, val max: Int, val seenMs: Long)

object OpenRooms {
    const val TTL_MS = 6_000L

    fun pick(rooms: Collection<OpenRoom>, nowMs: Long, exclude: String? = null): OpenRoom? =
        rooms.filter { nowMs - it.seenMs <= TTL_MS && it.players < it.max && it.code != exclude }
            .sortedWith(compareByDescending<OpenRoom> { it.players }.thenBy { it.code })
            .firstOrNull()

    /**
     * Ikki izlovchi bir vaqtda xona ochib qo'yishi mumkin. Agar mening xonamda faqat o'zim bo'lsam va
     * boshqa ochiq xona bor bo'lsa (ko'proq odamli yoki teng bo'lsa kodi kichikroq), o'zimnikini yopib unga o'taman.
     */
    fun shouldMove(mine: OpenRoom, others: Collection<OpenRoom>, nowMs: Long): OpenRoom? {
        if (mine.players > 1) return null
        val best = pick(others.filter { it.code != mine.code }, nowMs) ?: return null
        return if (best.players > mine.players || best.code < mine.code) best else null
    }
}

/**
 * Bir telefonda navbat bilan o'ynash (penalti, misol yechish): har kim [roundsEach] marta,
 * keyin teng bo'lsa — bittadan qo'shimcha (oxirgi zarbagacha). Yetib ololmaydigan holatda erta tugaydi.
 */
class TurnDuel(val players: Int, val roundsEach: Int = 5) {
    init { require(players in 1..8) }
    val score = IntArray(players)
    val taken = IntArray(players)
    var turn = 0; private set
    var finished = false; private set

    fun record(success: Boolean) {
        if (finished) return
        if (success) score[turn]++
        taken[turn]++
        turn = (turn + 1) % players
        finished = decide()
    }

    private fun decide(): Boolean {
        if (players == 1) return taken[0] >= roundsEach
        val roundDone = turn == 0
        val regular = taken.all { it <= roundsEach }
        if (regular) {
            // Erta tugash: yetakchi qolgan zarbalarini o'tkazib yuborsa ham, hech kim unga yetolmaydi.
            val l = score.indices.maxByOrNull { score[it] }!!
            if (score.count { it == score[l] } == 1 &&
                score.indices.all { p -> p == l || score[p] + (roundsEach - taken[p]) < score[l] }) return true
        }
        if (!roundDone) return false
        if (taken[0] < roundsEach) return false
        return score.count { it == score.max() } == 1
    }

    val winner: Int? get() = if (!finished) null else score.indices.maxByOrNull { score[it] }
    val suddenDeath get() = taken.minOrNull()!! >= roundsEach && !finished
}
