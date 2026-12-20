package uz.m1.v5.games

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.board.BoardRules
import uz.m1.v5.kernel.board.BoardVoice
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.net.GameNames
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import java.util.concurrent.Executors

/**
 * Shaxmat va shashka ekrani (R-403…). Bot alohida oqimda o'ylaydi — ekran hech qachon qotmaydi.
 *  - Bir telefonda 2 kishi: navbat bilan, ikkala tomon ham qo'l bilan yuradi.
 *  - Onlayn: hakam o'rinlarni belgilaydi (0-o'rin — oqlar). Xonada 2 dan ko'p odam bo'lsa, qolganlar
 *    tomosha qiladi va navbat kutadi: o'yin tugagach g'olib qoladi, navbatdagi kiradi.
 *    Har yurish "mv" xabari bilan; yurishni faqat navbati kelgan o'yinchidan qabul qilinadi.
 */
class BoardScreen(host: MainActivity, private val game: String, private val mode: PlayMode) : Screen(host) {
    override val title get() = GameNames.of(game)
    override val features = setOf(Feature.HAND)

    private val rules = BoardRules.create(game)
    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val local = mode is PlayMode.Local
    /** 1 — oqlar, -1 — qoralar, 0 — tomoshabin (yoki bir telefonda ikkala tomon). */
    private var mySide = sideOf(NetHub.myId)
    private val botLevel = (mode as? PlayMode.Bot)?.level ?: 0
    private var generation = 0
    private var thinking = false
    private var recorded = false
    private var resigned: Int = 0
    private var acked = true
    private var opponentGone = false

    private lateinit var view: BoardView
    private lateinit var status: TextView
    private lateinit var sub: TextView
    private lateinit var undoBtn: TextView
    private lateinit var hintBtn: TextView
    private lateinit var newBtn: TextView
    private lateinit var resignBtn: TextView

    private fun applySides() {
        view.humanSides = when {
            local -> setOf(1, -1)
            mySide == 0 -> emptySet()
            else -> setOf(mySide)
        }
        view.flipped = mySide == -1
        view.locked = spectator
    }

    private fun applyButtons() {
        if (!::undoBtn.isInitialized) return
        undoBtn.visibility = if (room == null) View.VISIBLE else View.GONE
        val playing = !spectator
        hintBtn.visibility = if (playing) View.VISIBLE else View.GONE
        resignBtn.visibility = if (playing) View.VISIBLE else View.GONE
        newBtn.visibility = if (playing) View.VISIBLE else View.GONE
    }

    private fun sideOf(id: String): Int {
        if (local) return 0
        val r = room ?: return 1
        val seats = r.seats ?: return if (r.isHost == (id == NetHub.myId)) 1 else -1
        return when (seats.seatOf(id)) { 0 -> 1; 1 -> -1; else -> 0 }
    }
    private fun idOfSide(side: Int): String? = room?.seats?.playing?.getOrNull(if (side == 1) 0 else 1)
        ?: room?.players?.keys?.firstOrNull { it != NetHub.myId }
    private val spectator get() = room != null && mySide == 0
    private val opponentId get() = if (spectator) null else idOfSide(-mySide)
    private val opponentName get() = opponentId?.let { room?.players?.get(it)?.name }

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Palette.bg) }
        col.addView(header(h, title))
        status = Ui.label(h, "", 20f, bold = true).apply { gravity = Gravity.CENTER }
        sub = Ui.label(h, "", 13f, Palette.textDim).apply { gravity = Gravity.CENTER }
        col.addView(status, LinearLayout.LayoutParams(-1, -2))
        col.addView(sub, LinearLayout.LayoutParams(-1, -2))
        view = BoardView(h, rules).apply {
            onMove = { f, t, p -> humanMove(f, t, p) }
        }
        applySides()
        col.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; setPadding(h.dp(10), h.dp(6), h.dp(10), h.dp(96)) }
        fun add(v: View) { row.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = h.dp(4); marginEnd = h.dp(4) }) }
        undoBtn = Ui.button(h, "Qaytarish", primary = false) { say(undo()) }
        add(undoBtn)
        hintBtn = Ui.button(h, "Maslahat", primary = false) { say(hint()) }
        add(hintBtn)
        newBtn = Ui.button(h, "Yangi", primary = false) { say(restart(true)) }
        add(newBtn)
        resignBtn = Ui.button(h, "Taslim", primary = false) { say(resign()) }
        add(resignBtn)
        col.addView(row)
        applyButtons()
        update()
        return col
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { m -> onNet(m) }
            r.onPlayers = { opponentGone = opponentId?.let { it !in r.players } ?: true; update() }
            r.onSeats = { old -> seatsChanged(old) }
            // Uzilib qolgan bo'lsak — raqibdan to'liq holatni so'raymiz.
            r.send(Msg("sync?", NetHub.myId, mapOf("n" to rules.moves.size.toString())))
        }
        maybeBot()
    }

    override fun onHidden() { generation++; thinking = false }

    private fun say(s: String?) { if (s != null) host.toast(s) }

    // ---------- Yurishlar ----------

    private fun humanMove(from: Int, to: Int, promo: Int) {
        val code = rules.play(from, to, promo) ?: return
        afterMove(code, animate = false)
    }

    private fun afterMove(code: String, animate: Boolean, fromNet: Boolean = false) {
        if (animate) view.animateLast() else view.refresh()
        if (room != null && !fromNet) {
            room.send(Msg("mv", NetHub.myId, mapOf("c" to code, "n" to rules.moves.size.toString())))
            acked = false
            val n = rules.moves.size
            // Raqib 5 s ichida "ko'rdim" demasa — ilovasi yopiq: "Navbat sizda" bildirishnomasi (R-304).
            main.postDelayed({ if (!acked && rules.moves.size == n) opponentId?.let { NetHub.notifyTurn(it, game) } }, 5000)
        }
        update()
        maybeBot()
    }

    private fun maybeBot() {
        if (botLevel == 0 || thinking || rules.side == mySide || finished()) return
        thinking = true
        val gen = ++generation
        val snapshot = rules.copy()
        view.locked = true
        update()
        worker.execute {
            val t0 = System.currentTimeMillis()
            val code = snapshot.botMove(botLevel)
            // Juda tez javob sun'iy ko'rinadi: kamida 350 ms "o'ylaydi".
            val wait = (350 - (System.currentTimeMillis() - t0)).coerceAtLeast(0)
            main.postDelayed({
                if (gen != generation) return@postDelayed
                thinking = false; view.locked = false
                if (code != null && rules.playCode(code)) afterMove(code, animate = true) else update()
            }, wait)
        }
    }

    private fun finished() = resigned != 0 || rules.result().outcome != BoardRules.Outcome.PLAYING

    private fun undo(): String {
        if (room != null) return "Onlayn o'yinda yurish qaytarilmaydi."
        generation++; thinking = false; view.locked = false
        // Bot bilan: o'zimizning oxirgi yurishimizgacha (2 ta yarim yurish).
        var n = if (botLevel > 0) (if (rules.side == mySide) 2 else 1) else 1
        var any = false
        while (n-- > 0 && rules.undo()) any = true
        resigned = 0; recorded = false
        view.hint = null; view.refresh(); update(); maybeBot()
        return if (any) "Yurish qaytarildi." else "Qaytaradigan yurish yo'q."
    }

    private fun hint(): String {
        if (finished()) return "O'yin tugagan."
        if (!local && rules.side != mySide) return "Hozir raqib navbati."
        val gen = generation
        val snapshot = rules.copy()
        worker.execute {
            val code = snapshot.botMove(2)
            main.post {
                if (gen != generation || code == null) return@post
                val probe = rules.copy()
                if (!probe.playCode(code)) return@post
                val cells = probe.lastCells()
                view.hint = cells.first() to cells.last(); view.invalidate()
                sub.text = "Maslahat: ${BoardRules.name(cells.first())} → ${BoardRules.name(cells.last())}"
            }
        }
        return "O'ylab ko'ryapman…"
    }

    private fun restart(byMe: Boolean): String {
        generation++; thinking = false; view.locked = spectator
        rules.reset(); resigned = 0; recorded = false
        if (room != null) {
            if (byMe) {
                if (room.isHost) { nextGame(winnerId()); return newGameText() }
                room.send(Msg("again?", NetHub.myId)); return "Yangi o'yin so'raldi."
            }
        } else if (botLevel > 0) {
            // Har yangi o'yinda rang almashadi: navbat bilan oq va qora.
            mySide = -mySide
            view.humanSides = setOf(mySide); view.flipped = mySide == -1
        }
        view.hint = null; view.refresh(); update(); maybeBot()
        return if (botLevel > 0) "Yangi o'yin: siz ${if (mySide == 1) "oqlar" else "qoralar"} bilan." else "Yangi o'yin."
    }

    // ---------- Navbat (xonada 2 dan ko'p odam) ----------

    private fun winnerId(): String? {
        val o = outcomeNow()
        return when (o) {
            BoardRules.Outcome.WHITE_WINS -> idOfSide(1)
            BoardRules.Outcome.BLACK_WINS -> idOfSide(-1)
            else -> null
        }
    }

    private fun outcomeNow() = when {
        resigned == 1 -> BoardRules.Outcome.BLACK_WINS
        resigned == -1 -> BoardRules.Outcome.WHITE_WINS
        else -> rules.result().outcome
    }

    /** Hakam: o'rinlarni aylantiradi (g'olib qoladi) va hammaga yangi o'yinni boshlatadi. */
    private fun nextGame(winner: String?) {
        val r = room ?: return
        if (!r.isHost) return
        r.rotate(winner)
        r.send(Msg("again", NetHub.myId))
        restart(false)
    }

    private fun newGameText(): String {
        val r = room ?: return "Yangi o'yin."
        return when (mySide) {
            1 -> "Yangi o'yin: siz oqlar bilan, raqib — ${opponentName ?: "?"}."
            -1 -> "Yangi o'yin: siz qoralar bilan, raqib — ${opponentName ?: "?"}."
            else -> "Yangi o'yin: ${r.name(idOfSide(1))} — ${r.name(idOfSide(-1))}. Navbatingiz: ${r.seats?.queue?.indexOf(NetHub.myId)?.plus(1) ?: "?"}."
        }
    }

    private var rotateScheduled = false

    private fun seatsChanged(old: uz.m1.v5.kernel.net.SeatPlan?) {
        mySide = sideOf(NetHub.myId)
        if (::view.isInitialized) { applySides(); applyButtons(); view.refresh() }
        val r = room ?: return
        // O'ynayotgan odam chiqib ketdi va o'rniga navbatdagi kirdi — o'yin qaytadan.
        val newSeats = r.seats ?: return
        if (old != null && old.playing.size == newSeats.playing.size && old.playing.toSet() != newSeats.playing.toSet() && !finished()) {
            restart(false)
            host.toast(newGameText())
        }
        update()
    }

    private fun resign(): String {
        if (finished()) return "O'yin allaqachon tugagan."
        resigned = if (local) rules.side else mySide
        room?.send(Msg("resign", NetHub.myId))
        generation++; thinking = false; view.locked = spectator
        update()
        return "Taslim bo'ldingiz."
    }

    // ---------- Tarmoq ----------

    private fun onNet(m: Msg) {
        when (m.type) {
            "mv" -> {
                val n = m["n"]?.toIntOrNull() ?: return
                val code = m["c"] ?: return
                // Faqat navbati kelgan o'yinchining yurishi (tomoshabin yoki eski o'yinchi emas).
                if (room?.seats != null && sideOf(m.from) != rules.side) return
                if (host.isActive) room?.send(Msg("ack", NetHub.myId))
                when {
                    n == rules.moves.size + 1 && rules.side != mySide && rules.playCode(code) -> afterMove(code, animate = true, fromNet = true)
                    n <= rules.moves.size -> Unit
                    n > rules.moves.size -> room?.send(Msg("sync?", NetHub.myId, mapOf("n" to rules.moves.size.toString())))
                }
            }
            "ack" -> acked = true
            "sync?" -> {
                val theirs = m["n"]?.toIntOrNull() ?: 0
                if (rules.moves.size > theirs) room?.send(Msg("sync", NetHub.myId, mapOf("m" to rules.moves.joinToString(","))))
            }
            "sync" -> {
                val list = m["m"].orEmpty().split(',').filter { it.isNotEmpty() }
                if (list.size > rules.moves.size && list.take(rules.moves.size) == rules.moves) {
                    for (code in list.drop(rules.moves.size)) if (!rules.playCode(code)) break
                    view.animateLast(); update()
                }
            }
            "resign" -> if (!finished()) {
                val side = sideOf(m.from)
                if (side == 0) return
                resigned = side; update(); host.toast("${room?.name(m.from)} taslim bo'ldi.")
            }
            "again?" -> if (room?.isHost == true) nextGame(winnerId())
            "again" -> { restart(false); host.toast(newGameText()) }
        }
    }

    // ---------- Holat ----------

    private fun update() {
        if (!::status.isInitialized) return
        val r = rules.result()
        val outcome = when {
            resigned == 1 -> BoardRules.Outcome.BLACK_WINS
            resigned == -1 -> BoardRules.Outcome.WHITE_WINS
            else -> r.outcome
        }
        status.text = when {
            spectator && outcome == BoardRules.Outcome.PLAYING -> "Tomosha: ${room?.name(idOfSide(rules.side))} yuradi"
            spectator -> r.text
            local && resigned != 0 -> if (resigned == 1) "Oqlar taslim — qoralar yutdi" else "Qoralar taslim — oqlar yutdi"
            local && outcome == BoardRules.Outcome.PLAYING -> "Navbat: ${if (rules.side == 1) "oqlar (1-o'yinchi)" else "qoralar (2-o'yinchi)"}"
            resigned != 0 -> if (resigned == mySide) "Siz taslim bo'ldingiz" else "Raqib taslim bo'ldi — siz yutdingiz!"
            outcome == BoardRules.Outcome.PLAYING && thinking -> "Bot o'ylayapti…"
            outcome == BoardRules.Outcome.PLAYING && rules.side == mySide -> "Sizning navbatingiz" + if (r.text.contains("—")) " —" + r.text.substringAfter("—") else ""
            outcome == BoardRules.Outcome.PLAYING -> if (room != null) "${opponentName ?: "Raqib"} o'ylayapti…" else r.text
            else -> r.text
        }
        status.setTextColor(when (outcome) {
            BoardRules.Outcome.PLAYING -> Palette.text
            BoardRules.Outcome.DRAW -> Palette.warn
            else -> if ((outcome == BoardRules.Outcome.WHITE_WINS) == (mySide == 1)) Palette.good else Palette.bad
        })
        val queue = room?.seats?.queue.orEmpty()
        val who = when {
            local -> "Bir telefonda 2 kishi"
            spectator -> "Navbatdasiz: ${queue.indexOf(NetHub.myId) + 1}-o'rin · ${room?.name(idOfSide(1))} (oq) — ${room?.name(idOfSide(-1))} (qora)"
            room != null -> "Onlayn: ${NetHub.myName} (${if (mySide == 1) "oq" else "qora"}) — ${opponentName ?: "kutilmoqda"}" +
                (if (opponentGone) " · raqib chiqib ketdi" else "") + (if (queue.isNotEmpty()) " · navbatda ${queue.size} kishi" else "")
            else -> "Bot: ${listOf("", "oson", "o'rta", "qiyin")[botLevel]} · siz ${if (mySide == 1) "oqlar" else "qoralar"}"
        }
        sub.text = "$who · yurish ${rules.moves.size / 2 + 1}"
        if (outcome != BoardRules.Outcome.PLAYING && room?.isHost == true && !rotateScheduled && room.seats?.queue?.isNotEmpty() == true) {
            // Navbatda odam bor: 5 s natijani ko'rsatib, keyingi juftlik avtomatik boshlanadi.
            rotateScheduled = true
            val w = winnerId()
            main.postDelayed({ rotateScheduled = false; if (finished()) nextGame(w) }, 5000)
        }
        if (outcome != BoardRules.Outcome.PLAYING && !recorded && !spectator && !local) {
            recorded = true
            val o = when {
                outcome == BoardRules.Outcome.DRAW -> Outcome.DRAW
                (outcome == BoardRules.Outcome.WHITE_WINS) == (mySide == 1) -> Outcome.WIN
                else -> Outcome.LOSS
            }
            val oppRating = if (room != null) opponentId?.let { NetHub.friends[it]?.stats?.get(game) } ?: 1000 else BOT_RATING[botLevel]
            NetHub.record(game, o, oppRating, vsBot = room == null, withFriend = opponentId?.let { NetHub.friends.containsKey(it) } == true)
        }
    }

    // ---------- Ovoz ----------

    override fun onCommand(c: Command): String? {
        when (c.intent) {
            Intent.UNDO -> return undo()
            Intent.RESTART -> return restart(true)
            Intent.RESIGN -> return resign()
            Intent.HINT -> return hint()
            else -> {}
        }
        // "e2 e4", "ye ikki ye to'rt": taxtadagi kataklar.
        val sq = BoardVoice.squares(c.heard.ifEmpty { c.text })
        if (sq.size >= 2) {
            if ((!local && rules.side != mySide) || finished() || thinking) return "Hozir sizning navbatingiz emas."
            val from = sq[sq.size - 2]; val to = sq.last()
            if (from !in rules.movable() || to !in rules.targets(from)) return "${BoardRules.name(from)} dan ${BoardRules.name(to)} ga yurib bo'lmaydi."
            val code = rules.play(from, to, 5) ?: return "Bu yurish qoidaga zid."
            afterMove(code, animate = true)
            return "${BoardRules.name(from)} — ${BoardRules.name(to)}."
        }
        return null
    }

    companion object {
        private val BOT_RATING = intArrayOf(1000, 800, 1200, 1700)
        private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "board-bot").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }

        fun register() {
            Games.register("shaxmat") { h, m -> BoardScreen(h, "shaxmat", m) }
            Games.register("shashka") { h, m -> BoardScreen(h, "shashka", m) }
        }
    }
}
