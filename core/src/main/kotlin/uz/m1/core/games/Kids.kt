package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Bolalar uchun matematika: sanash, qo'shish, ayirish, ko'paytirish va aralash poyga.
 * Har savolda to'rtta katta javob tugmasi bor: barmoq bilan bosiladi yoki qo'lni ko'rsatib chimchilanadi.
 * Raqib — bot (tezligi bosqichga qarab oshadi) yoki tarmoqdagi do'stlar: hammaga aynan bir xil savollar tushadi.
 */
class KidsMath(def: GameDef) : WallGame(def, 6.6f, 7.2f) {
    private class Ask(val text: String, val answer: Int, val options: List<Int>, val count: Int = 0, val left: Int = 0, val right: Int = 0)
    private var ask = Ask("", 0, emptyList()); private var right = 0; private var wrong = 0; private var bot = 0f; private var streak = 0
    private var flash = 0f; private var good = true; private var shownAnswer = -1; private var pause = 0f; private var asked = 0f
    private val target = 10
    /** Bot bitta savolga necha soniya sarflaydi. */
    private val botTime get() = listOf(7.5f, 6.2f, 5.6f, 5.2f, 4.2f)[stage] * listOf(1.35f, 1f, .78f)[hard.coerceIn(0, 2)] * coach
    /** Oflayn moslashuvchi murabbiy: bola ko'p adashsa bot sekinlashadi, ketma-ket to'g'ri topsa — tezlashadi. */
    private val coach get() = (1f + wrong * .10f - min(streak, 6) * .03f).coerceIn(.85f, 1.6f)
    override val magnet get() = 0f

    override fun build() { right = 0; wrong = 0; bot = 0f; streak = 0; flash = 0f; pause = 0f; ask() }

    private fun ask() {
        val r = rnd
        ask = when (stage) {
            0 -> { val n = 1 + r.nextInt(10); Ask("Nechta yulduz?", n, opts(n, 1, 12), count = n) }
            1 -> { val a = 1 + r.nextInt(if (right < 5) 5 else 9); val b = 1 + r.nextInt(if (right < 5) 5 else 10); Ask("$a + $b = ?", a + b, opts(a + b, 0, 20), left = a, right = b) }
            2 -> { val a = 5 + r.nextInt(16); val b = 1 + r.nextInt(a); Ask("$a − $b = ?", a - b, opts(a - b, 0, 20)) }
            3 -> { val a = 2 + r.nextInt(8); val b = 2 + r.nextInt(8); Ask("$a × $b = ?", a * b, opts(a * b, 4, 81)) }
            else -> when (r.nextInt(4)) {
                0 -> { val a = 10 + r.nextInt(40); val b = 5 + r.nextInt(40); Ask("$a + $b = ?", a + b, opts(a + b, 10, 99)) }
                1 -> { val a = 20 + r.nextInt(60); val b = 3 + r.nextInt(a - 10); Ask("$a − $b = ?", a - b, opts(a - b, 0, 99)) }
                2 -> { val a = 3 + r.nextInt(7); val b = 3 + r.nextInt(7); Ask("$a × $b = ?", a * b, opts(a * b, 9, 81)) }
                else -> { val b = 2 + r.nextInt(8); val q = 2 + r.nextInt(8); Ask("${b * q} : $b = ?", q, opts(q, 1, 12)) }
            }
        }
        asked = 0f; shownAnswer = -1
        goal = "Javobni bosing. 10 ta to‘g‘ri javob — g‘alaba"
    }

    /** To'g'ri javob va unga yaqin uchta noto'g'ri javob, aralash tartibda. */
    private fun opts(ok: Int, lo: Int, hi: Int): List<Int> {
        val s = LinkedHashSet<Int>(); s += ok; var guard = 0
        while (s.size < 4 && guard++ < 60) { val d = rnd.nextInt(-4, 5); val v = ok + if (d == 0) (if (rnd.nextBoolean()) 10 else -1) else d; if (v in lo..hi) s += v }
        var v = lo; while (s.size < 4) { if (v !in s) s += v; v++ }
        return s.toList().shuffled(rnd)
    }

    override fun tick(dt: Float) {
        flash = max(0f, flash - dt)
        if (state != State.PLAY) return
        if (pause > 0) { pause -= dt; if (pause <= 0) ask(); return }
        asked += dt
        // Tarmoqsiz o'ynalganda bot ham javob beradi; tarmoqda raqiblar haqiqiy odamlar.
        if (rivals.isEmpty()) { bot += dt / botTime; if (bot >= target) lose() } else if (best >= target) lose()
    }

    override fun targets() {
        if (pause > 0) return
        val cols = listOf(BLUE, GREEN, PURPLE, ORANGE)
        keyRow(ask.options.mapIndexed { i, v -> Triple("$v", "$v", cols[i]) }, Vec3(0f, -4.9f, 0f), 12.4f, 2.0f, 4)
    }

    override fun key(id: String) {
        val v = id.toIntOrNull() ?: return
        if (v == ask.answer) {
            right++; streak++; add(10 + max(0, 8 - asked.toInt()) + min(streak, 5) * 2); good = true; flash = .6f; play(Sound.PIN)
            if (right >= target) { send?.invoke("w"); win(right * 10); return }
        } else { wrong++; streak = 0; good = false; flash = .9f; shownAnswer = ask.answer; play(Sound.LOSE) }
        pause = if (good) .45f else 1.4f
    }

    /** Do'stlar bilan jonli poyga: har kimning to'g'ri javoblari soni hammaga ko'rinadi. */
    override val live get() = if (netSeats.size > 1) "$right" else null
    override fun receive(from: Int, data: String) { if (data == "w" && state == State.PLAY) lose() }
    private val best get() = rivals.values.maxOfOrNull { it.data.toIntOrNull() ?: 0 } ?: 0

    override fun pilot(v: View3): Pilot? {
        val k = keys.firstOrNull { it.id == "${ask.answer}" }
        if (pause > 0 || state != State.PLAY || k == null) return Pilot(0f, -.6f)
        val p = spot(v, k.at) ?: return Pilot(0f, -.6f); return Pilot(p.first, p.second, asked % .7f > .35f)
    }

    override fun paint(i: GameInput) {
        panel(13.2f, 14.4f)
        val tint = if (flash > 0) (if (good) GREEN else RED) else GOLD
        text(ask.text, Vec3(0f, 4.9f, .2f), 1.5f, if (flash > 0) tint else INKW, glow = .9f + flash, fit = 12f)
        if (ask.count > 0) { // sanash: yulduzlar ikki qatorda
            for (k in 0 until ask.count) { val row = k / 5; val col = k % 5; put(Kit.GEM, Vec3((col - 2) * 1.9f, 2.3f - row * 2.0f, .5f), GOLD, Vec3(1.1f, 1.1f, 1.1f), axisY(time * 1.2f + k) , .3f, .3f, .5f + .2f * sin(time * 3 + k)) }
        } else if (ask.left > 0 && ask.left + ask.right <= 10) { // qo'shishga ko'rgazma: ikki guruh olma
            for (k in 0 until ask.left) ball(Vec3(-5.2f + (k % 3) * 1.2f, 2.3f - (k / 3) * 1.2f, .5f), .95f, RED, .35f, .2f)
            text("+", Vec3(0f, 1.7f, .5f), 1.2f, INKW)
            for (k in 0 until ask.right) ball(Vec3(2.8f + (k % 3) * 1.2f, 2.3f - (k / 3) * 1.2f, .5f), .95f, GREEN, .35f, .2f)
        }
        if (shownAnswer >= 0) text("To‘g‘ri javob: $shownAnswer", Vec3(0f, -.2f, .4f), .9f, GOLD, glow = 1.2f)
        // Poyga: siz va raqib
        bar(Vec3(-3.3f, -2.4f, .3f), 5.0f, .32f, right / target.toFloat(), GREEN, Quat.IDENTITY)
        text("Siz $right", Vec3(-3.3f, -1.75f, .3f), .55f, INKW)
        val other = if (rivals.isEmpty()) bot else best.toFloat()
        bar(Vec3(3.3f, -2.4f, .3f), 5.0f, .32f, other / target, ORANGE, Quat.IDENTITY)
        text(if (rivals.isEmpty()) "Bot ${other.toInt()}" else "Do‘st ${other.toInt()}", Vec3(3.3f, -1.75f, .3f), .55f, INKW)
        if (pause <= 0) paintKeys()
    }
}
