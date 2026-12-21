package uz.m1.v5.kids

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import uz.m1.v5.MainActivity
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.kids.Cat
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.net.NetHub
import android.os.Handler
import android.os.Looper
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * O'zimizning mushuk "Mosh" (R-406). Boqish, o'ynash (ip to'p), yuvintirish, uxlatish, silash,
 * baliq tutish mini-o'yini (tanga), do'kon (qalpoq, toj, do'ppi). Ehtiyojlar vaqt bilan kamayadi.
 *
 * Birga o'ynash: onlayn xonada hamma xona egasining mushugini birga boqadi (holatni xona egasi yuritadi va tarqatadi,
 * boshqalar harakatini unga yuboradi). Bir telefonda navbat bilan — baliq tutish musobaqasi.
 */
class CatScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Mushuk Mosh"
    private val prefs = host.getSharedPreferences("kids", 0)
    private val room = (mode as? PlayMode.Online)?.room
    /** Mehmon: mushuk xona egasiniki — o'zinikiga yozilmaydi. */
    private val guest = room != null && !room.isHost
    private val cat = Cat().apply { if (!guest) prefs.getString("cat", null)?.let { decode(it) } }
    private lateinit var view: CatView
    private var lastSave = 0L
    private val main = Handler(Looper.getMainLooper())
    private var dirty = false
    private var lastSync = 0L
    private val pend = HashMap<String, Float>()
    private var lastFlush = 0L
    /** Bir telefonda: navbatdagi o'yinchi va har birining baliqlari. */
    private val localPlayers = (mode as? PlayMode.Local)?.players ?: 1
    private var turn = 0
    private val fishScore = IntArray(localPlayers)
    private lateinit var who: android.widget.TextView

    override fun createView(): View {
        val h = host
        cat.tick(System.currentTimeMillis())
        val root = FrameLayout(h)
        view = CatView(h)
        root.addView(view)
        root.addView(header(h, title), FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        who = Ui.label(h, "", 13f, Color.WHITE).apply {
            setPadding(h.dp(12), h.dp(6), h.dp(12), h.dp(6)); background = uz.m1.v5.ui.rounded(0x99000000.toInt(), h.dp(14f))
            visibility = if (room != null || localPlayers > 1) View.VISIBLE else View.GONE
        }
        root.addView(who, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = h.dp(68); marginEnd = h.dp(12) })
        updateWho()
        val bar = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; setPadding(h.dp(10), h.dp(8), h.dp(10), h.dp(8)) }
        fun add(label: String, f: () -> Unit) { bar.addView(Ui.button(h, label, primary = false, onClick = f), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = h.dp(8) }) }
        add("🐟 Ovqat") { view.mode = CatMode.FOOD }
        add("🧶 O'ynash") { view.startYarn() }
        add("🫧 Yuvish") { view.mode = CatMode.WASH; view.say("Barmoq bilan ishqalang") }
        add(if (cat.sleeping) "☀ Uyg'otish" else "🌙 Uxlatish") { cat.toggleSleep(); act("sleep", if (cat.sleeping) 1f else 0f); save(); host.refreshScreen(this) }
        add("🎣 Baliq tutish") { view.startFishing() }
        add("🎩 Do'kon") { view.mode = CatMode.SHOP }
        root.addView(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(bar) },
            FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = h.dp(84) })
        return root
    }

    private fun save() { if (!guest) prefs.edit().putString("cat", cat.encode()).apply(); dirty = true }

    private fun updateWho() {
        if (!::who.isInitialized) return
        who.text = when {
            room != null -> "🌐 Birga: " + room.players.values.joinToString(", ") { it.name.take(8) }.ifEmpty { NetHub.myName }
            localPlayers > 1 -> "👥 Navbat: ${turn + 1}-o'yinchi" + if (fishScore.any { it > 0 }) "  ·  🐟 " + fishScore.joinToString(" : ") else ""
            else -> ""
        }
    }

    // ---------- Birga boqish ----------

    /** Bir martalik harakat: mehmon xona egasiga yuboradi (o'zida ham darhol ko'rinadi), egasi holatni tarqatadi. */
    private fun act(a: String, f: Float) {
        val r = room ?: return
        if (guest) r.send(Msg("cact", NetHub.myId, mapOf("a" to a, "f" to "$f"))) else dirty = true
    }

    /** Uzluksiz harakat (yuvish, silash, o'ynash): yig'ib, 0.4 s da bir yuboriladi. */
    private fun delta(a: String, f: Float) {
        if (room == null) return
        if (guest) pend[a] = (pend[a] ?: 0f) + f else dirty = true
    }

    /** Hamma ko'radigan effekt (yurakcha, sakrash, ovqat, gap). */
    private fun fx(k: String, text: String = "") { room?.send(Msg("cfx", NetHub.myId, mapOf("k" to k, "t" to text))) }

    private fun onNet(m: Msg) {
        val r = room ?: return
        if (m.from == NetHub.myId) return
        when (m.type) {
            "cat" -> if (guest && m.from == r.hostId) {
                val wasSleeping = cat.sleeping
                m["s"]?.let { cat.decode(it) }
                if (wasSleeping != cat.sleeping) host.refreshScreen(this)
            }
            "cact" -> if (!guest) {
                val f = m["f"]?.toFloatOrNull() ?: 0f
                when (m["a"]) {
                    "feed" -> cat.feed(f.toInt())?.let { fx("say", it) }
                    "hat" -> cat.buyHat(f.toInt())?.let { fx("say", it) }
                    "sleep" -> if (cat.sleeping != (f > 0.5f)) { cat.toggleSleep(); host.refreshScreen(this) }
                    "wash" -> cat.wash(f)
                    "play" -> cat.play(f)
                    "pet" -> repeat(f.toInt().coerceIn(0, 50)) { cat.pet() }
                    "earn" -> cat.earn(f.toInt().coerceIn(0, 60))
                }
                save()
            }
            "cfx" -> if (::view.isInitialized) {
                val name = r.name(m.from).take(10)
                when (m["k"]) {
                    "eat" -> { view.eat(); view.say("$name ovqat berdi") }
                    "jump" -> view.jump()
                    "heart" -> view.heart()
                    "say" -> view.say(m["t"].orEmpty())
                    "fish" -> view.say("$name ${m["t"]} ta baliq tutdi!")
                }
            }
        }
        updateWho()
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { m -> main.post { onNet(m) } }
            r.onPlayers = { main.post { updateWho() } }
        }
        dirty = true
    }

    override fun onVsync(nowMs: Long) {
        if (!guest && nowMs - lastSave > 5000) { lastSave = nowMs; cat.tick(System.currentTimeMillis()); save() }
        val r = room ?: return
        if (!guest && (dirty && nowMs - lastSync > 400 || nowMs - lastSync > 3000)) {
            lastSync = nowMs; dirty = false
            r.send(Msg("cat", NetHub.myId, mapOf("s" to cat.encode())))
        }
        if (guest && pend.isNotEmpty() && nowMs - lastFlush > 400) {
            lastFlush = nowMs
            for ((a, f) in pend) r.send(Msg("cact", NetHub.myId, mapOf("a" to a, "f" to "$f")))
            pend.clear()
        }
    }

    override fun onHidden() { save() }

    /** Baliq tutish tugadi: tangalar umumiy mushukka, navbat keyingisiga. */
    private fun fishDone(caught: Int) {
        cat.earn(caught); act("earn", caught.toFloat()); save()
        fx("fish", "$caught")
        if (localPlayers > 1) {
            fishScore[turn] += caught
            turn = (turn + 1) % localPlayers
            updateWho()
            view.say("$caught ta baliq! Endi ${turn + 1}-o'yinchi — 🎣 ni bosing")
        } else view.say("$caught ta baliq! +$caught 🪙")
    }

    override fun onCommand(c: Command): String? {
        val s = UzText.normalize(c.heard)
        fun has(vararg k: String) = k.any { s.contains(it) }
        return when {
            has("sakra") -> { view.jump(); fx("jump"); "${cat.name} sakradi!" }
            has("ovqat", "baliq ber", "och") -> { cat.feed(0) ?: run { act("feed", 0f); fx("eat"); view.eat(); save(); "Yam-yam!" } }
            has("uxla") -> { if (!cat.sleeping) cat.toggleSleep(); act("sleep", 1f); save(); "Xayrli tun, ${cat.name}." }
            has("uyg'on", "tur") -> { if (cat.sleeping) cat.toggleSleep(); act("sleep", 0f); save(); "${cat.name} uyg'ondi." }
            has("o'yna") -> { view.startYarn(); "Ip to'pni oling!" }
            else -> null
        }
    }

    @SuppressLint("ViewConstructor")
    inner class CatView(ctx: Context) : View(ctx) {
        var mode = CatMode.IDLE
            set(v) { field = v; invalidate() }
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        private val d = resources.displayMetrics.density
        private val path = Path()
        private var lookX = 0f; private var lookY = 0f
        private var blinkAt = 0L
        private var jumpAt = 0L; private var eatAt = 0L; private var purrUntil = 0L
        private val hearts = ArrayList<Triple<Float, Float, Long>>()
        private val bubbles = ArrayList<Triple<Float, Float, Long>>()
        private var bubble: String? = null; private var bubbleUntil = 0L
        private var catX = 0f
        // Ip to'p
        private var yx = 0f; private var yy = 0f; private var yvx = 0f; private var yvy = 0f
        private var dragging = false; private var lastTx = 0f; private var lastTy = 0f; private var lastTt = 0L
        // Baliq tutish
        private val fish = ArrayList<FloatArray>()  // x, y, vy
        private var fishUntil = 0L; private var caught = 0; private var lastFrame = 0L

        fun say(text: String) { bubble = text; bubbleUntil = System.currentTimeMillis() + 2200 }
        fun jump() { jumpAt = System.currentTimeMillis() }
        fun heart() { hearts += Triple(width / 2f + catX + (Random.nextFloat() - 0.5f) * 80 * d, floorY - 160 * catScale, System.currentTimeMillis()) }
        fun eat() { eatAt = System.currentTimeMillis(); say("Yam-yam!") }
        fun startYarn() { mode = CatMode.YARN; yx = width * 0.75f; yy = height * 0.5f; yvx = 0f; yvy = 0f; say("Ip to'pni otib yuboring!") }
        fun startFishing() { mode = CatMode.FISH; fish.clear(); caught = 0; fishUntil = System.currentTimeMillis() + 30_000; say("Mushukni suring, baliqlarni tuting!") }

        private val floorY get() = height * 0.72f
        private val catScale get() = width / 420f

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            val x = e.x; val y = e.y
            val now = System.currentTimeMillis()
            lookX = x; lookY = y
            when (mode) {
                CatMode.FOOD -> if (e.actionMasked == MotionEvent.ACTION_UP) {
                    val i = foodAt(x, y)
                    if (i >= 0) { val err = cat.feed(i); if (err != null) say(err) else { act("feed", i.toFloat()); fx("eat"); eat(); save() }; mode = CatMode.IDLE }
                    else mode = CatMode.IDLE
                }
                CatMode.SHOP -> if (e.actionMasked == MotionEvent.ACTION_UP) {
                    val i = hatAt(x, y)
                    if (i >= 0) { cat.buyHat(i)?.let { say(it) } ?: run { act("hat", i.toFloat()); say("Chiroyli!"); save() } } else mode = CatMode.IDLE
                }
                CatMode.WASH -> if (onCat(x, y) && e.actionMasked == MotionEvent.ACTION_MOVE) {
                    cat.wash(0.004f); delta("wash", 0.004f); bubbles += Triple(x, y, now); if (cat.clean >= 1f) { say("Toza bo'ldim!"); mode = CatMode.IDLE; save() }
                }
                CatMode.YARN -> when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> if (hypot(x - yx, y - yy) < 60 * d) { dragging = true; lastTx = x; lastTy = y; lastTt = now }
                    MotionEvent.ACTION_MOVE -> if (dragging) {
                        val dt = ((now - lastTt) / 1000f).coerceAtLeast(0.008f)
                        yvx = (x - lastTx) / dt; yvy = (y - lastTy) / dt; yx = x; yy = y; lastTx = x; lastTy = y; lastTt = now
                    }
                    MotionEvent.ACTION_UP -> dragging = false
                }
                CatMode.FISH -> catX = (x - width / 2f).coerceIn(-width * 0.4f, width * 0.4f)
                CatMode.IDLE -> if (onCat(x, y)) {
                    if (e.actionMasked == MotionEvent.ACTION_MOVE) { cat.pet(); delta("pet", 1f); purrUntil = now + 800; if (Random.nextInt(6) == 0) { hearts += Triple(x, y, now); fx("heart") } }
                    if (e.actionMasked == MotionEvent.ACTION_UP && purrUntil < now) { jump(); fx("jump") }
                }
            }
            return true
        }

        private fun onCat(x: Float, y: Float) = hypot(x - (width / 2f + catX), y - (floorY - 90 * catScale)) < 130 * catScale

        private fun foodAt(x: Float, y: Float): Int = Cat.FOODS.indices.firstOrNull { i -> hypot(x - menuX(i), y - height * 0.42f) < 56 * d } ?: -1
        private fun hatAt(x: Float, y: Float): Int = Cat.HATS.indices.firstOrNull { i -> hypot(x - menuX(i), y - height * 0.42f) < 56 * d } ?: -1
        private fun menuX(i: Int) = width * (0.22f + 0.28f * i)

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val now = System.currentTimeMillis()
            val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1000f).coerceAtMost(0.05f)
            lastFrame = now
            // Xona
            val night = cat.sleeping
            p.shader = LinearGradient(0f, 0f, 0f, floorY, if (night) 0xFF1A2340.toInt() else 0xFFFFF3E0.toInt(), if (night) 0xFF2B3560.toInt() else 0xFFFFE0B2.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, floorY, p)
            p.shader = LinearGradient(0f, floorY, 0f, h, if (night) 0xFF3E2F2A.toInt() else 0xFFBC8A5F.toInt(), if (night) 0xFF2A201C.toInt() else 0xFF8D6E4C.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, floorY, w, h, p); p.shader = null
            // Deraza
            p.color = if (night) 0xFF0D1330.toInt() else 0xFF90CAF9.toInt()
            c.drawRoundRect(w * 0.08f, h * 0.16f, w * 0.38f, h * 0.38f, 12 * d, 12 * d, p)
            if (night) { t.textSize = 28 * d; t.color = 0xFFFFF59D.toInt(); c.drawText("☾", w * 0.23f, h * 0.29f, t) }
            // Ehtiyoj chiziqlari
            val bars = listOf("🍗" to cat.hunger, "⚡" to cat.energy, "🎈" to cat.fun_, "🫧" to cat.clean)
            val top = paddingTop + 70 * d
            bars.forEachIndexed { i, (icon, v) ->
                val x = 16 * d + i * (w - 32 * d) / 4
                val bw = (w - 32 * d) / 4 - 10 * d
                t.textSize = 16 * d; t.color = Color.BLACK; t.textAlign = Paint.Align.LEFT
                c.drawText(icon, x, top + 14 * d, t)
                p.color = 0x33000000; c.drawRoundRect(x + 24 * d, top + 2 * d, x + bw, top + 16 * d, 7 * d, 7 * d, p)
                p.color = if (v > 0.5f) 0xFF66BB6A.toInt() else if (v > 0.25f) 0xFFFFA726.toInt() else 0xFFEF5350.toInt()
                c.drawRoundRect(x + 24 * d, top + 2 * d, x + 24 * d + (bw - 24 * d) * v, top + 16 * d, 7 * d, 7 * d, p)
            }
            t.textAlign = Paint.Align.CENTER; t.textSize = 14 * d; t.color = if (night) Color.WHITE else 0xFF5D4037.toInt()
            c.drawText("Daraja ${cat.level} · 🪙 ${cat.coins}", w / 2, top + 38 * d, t)

            // Ip to'p fizikasi va mushuk unga qaraydi
            if (mode == CatMode.YARN) {
                if (!dragging) {
                    yvy += 1800f * dt; yx += yvx * dt; yy += yvy * dt
                    if (yy > floorY + 20 * d) { yy = floorY + 20 * d; yvy = -yvy * 0.5f; yvx *= 0.85f }
                    if (yx < 20 * d || yx > w - 20 * d) { yvx = -yvx * 0.7f; yx = yx.coerceIn(20 * d, w - 20 * d) }
                    yvx *= 0.995f
                }
                lookX = yx; lookY = yy
                val target = (yx - w / 2).coerceIn(-w * 0.35f, w * 0.35f)
                catX += (target - catX) * (dt * 2.5f).coerceAtMost(1f)
                if (abs(yvx) > 200 || abs(yvy) > 200) { cat.play(0.002f); delta("play", 0.002f) }
                p.color = 0xFFE91E63.toInt(); c.drawCircle(yx, yy, 22 * d, p)
                s.color = 0xFFAD1457.toInt(); s.strokeWidth = 2 * d
                for (k in 0..3) c.drawArc(yx - 18 * d, yy - 18 * d, yx + 18 * d, yy + 18 * d, k * 45f, 160f, false, s)
            }
            if (mode == CatMode.FISH) drawFishing(c, w, h, now, dt)

            drawCat(c, w / 2 + catX, floorY, catScale, now)

            // Yuraklar va pufakchalar
            hearts.removeAll { now - it.third > 1200 }
            for ((x, y, at) in hearts) { val k = (now - at) / 1200f; t.textSize = 24 * d; t.color = Color.argb(((1 - k) * 255).toInt(), 233, 30, 99); c.drawText("❤", x, y - k * 120 * d, t) }
            bubbles.removeAll { now - it.third > 900 }
            for ((x, y, at) in bubbles) { val k = (now - at) / 900f; s.color = Color.argb(((1 - k) * 200).toInt(), 255, 255, 255); s.strokeWidth = 2 * d; c.drawCircle(x, y - k * 30 * d, (6 + k * 14) * d, s) }

            // Menyular
            if (mode == CatMode.FOOD) menu(c, Cat.FOODS.map { listOf("🐟", "🥛", "🧀")[Cat.FOODS.indexOf(it)] to "${it.first} · ${it.second}🪙" })
            if (mode == CatMode.SHOP) menu(c, Cat.HATS.mapIndexed { i, hh -> listOf("🧢", "👑", "🎓")[i] to (if (i in cat.ownedHats) (if (cat.hat == i) "Kiyilgan" else "Kiyish") else "${hh.first} · ${hh.second}🪙") })

            // Gap pufagi
            val wish = cat.wish()
            val msg = if (now < bubbleUntil) bubble else wish
            if (msg != null) {
                t.textSize = 16 * d
                val tw = t.measureText(msg) + 28 * d
                val bx = w / 2 + catX; val by = floorY - 250 * catScale
                p.color = Color.WHITE; c.drawRoundRect(bx - tw / 2, by - 30 * d, bx + tw / 2, by + 8 * d, 18 * d, 18 * d, p)
                t.color = 0xFF37474F.toInt(); c.drawText(msg, bx, by - 6 * d, t)
            }
            if (cat.sleeping) { t.textSize = 30 * d; t.color = 0xCCFFFFFF.toInt(); c.drawText("Z z z", w / 2 + catX + 90 * catScale, floorY - 200 * catScale - (now % 2000) / 2000f * 30 * d, t) }
            postInvalidateOnAnimation()
        }

        private fun menu(c: Canvas, items: List<Pair<String, String>>) {
            p.color = 0xCC000000.toInt(); c.drawRect(0f, height * 0.3f, width.toFloat(), height * 0.55f, p)
            items.forEachIndexed { i, (icon, label) ->
                val x = menuX(i); val y = height * 0.42f
                p.color = Color.WHITE; c.drawCircle(x, y, 48 * d, p)
                t.textSize = 44 * d; c.drawText(icon, x, y + 15 * d, t)
                t.textSize = 13 * d; t.color = Color.WHITE; c.drawText(label, x, y + 72 * d, t)
            }
        }

        private fun drawFishing(c: Canvas, w: Float, h: Float, now: Long, dt: Float) {
            if (now > fishUntil) {
                mode = CatMode.IDLE; fishDone(caught)
                return
            }
            if (Random.nextFloat() < dt * 1.6f) fish += floatArrayOf(Random.nextFloat() * w * 0.8f + w * 0.1f, -20f, 220f + Random.nextFloat() * 200f)
            val it = fish.iterator()
            val catCx = w / 2 + catX; val mouthY = floorY - 120 * catScale
            while (it.hasNext()) {
                val f = it.next()
                f[1] += f[2] * dt
                if (abs(f[0] - catCx) < 70 * catScale && abs(f[1] - mouthY) < 50 * catScale) { caught++; it.remove(); eatAt = now; continue }
                if (f[1] > h) { it.remove(); continue }
                t.textSize = 34 * d; t.color = Color.BLACK; c.drawText("🐟", f[0], f[1], t)
            }
            t.textSize = 18 * d; t.color = 0xFF263238.toInt()
            c.drawText("Baliq: $caught · ${(fishUntil - now) / 1000} s", w / 2, paddingTop + 140 * d, t)
        }

        /** Mushuk: o'zimizning dizayn — dumaloq, katta ko'z, to'q sariq, oq ko'krak. */
        private fun drawCat(c: Canvas, x: Float, floor: Float, k: Float, now: Long) {
            val jt = (now - jumpAt) / 600f
            val jump = if (jt in 0f..1f) sin(jt * PI).toFloat() * 90 * k else 0f
            val breathe = 1f + sin(now / 600.0).toFloat() * 0.02f
            val purr = if (now < purrUntil) sin(now / 25.0).toFloat() * 1.5f * k else 0f
            val y = floor - jump + purr
            val orange = 0xFFF4A340.toInt(); val dark = 0xFFC9752A.toInt(); val cream = 0xFFFFF1DC.toInt()
            // Soya
            p.color = 0x33000000; c.drawOval(x - 90 * k, floor - 8 * k, x + 90 * k, floor + 10 * k, p)
            // Dum
            val sw = sin(now / 400.0).toFloat() * (if (cat.sleeping) 0.2f else 1f)
            path.reset(); path.moveTo(x + 60 * k, y - 30 * k)
            path.cubicTo(x + 130 * k, y - 20 * k, x + 120 * k + sw * 20 * k, y - 120 * k, x + 150 * k + sw * 35 * k, y - 150 * k)
            s.color = orange; s.strokeWidth = 22 * k; c.drawPath(path, s)
            // Gavda
            p.color = orange; c.drawOval(x - 85 * k * breathe, y - 130 * k, x + 85 * k * breathe, y, p)
            p.color = cream; c.drawOval(x - 45 * k, y - 105 * k, x + 45 * k, y - 8 * k, p)
            // Panjalar
            p.color = cream
            c.drawOval(x - 60 * k, y - 18 * k, x - 20 * k, y + 2 * k, p); c.drawOval(x + 20 * k, y - 18 * k, x + 60 * k, y + 2 * k, p)
            // Bosh
            val et = (now - eatAt) / 1200f
            val bob = if (et in 0f..1f) sin(et * PI * 6).toFloat() * 8 * k else 0f
            val hy = y - 165 * k + bob
            p.color = orange
            path.reset(); path.moveTo(x - 70 * k, hy - 20 * k); path.lineTo(x - 55 * k, hy - 95 * k); path.lineTo(x - 15 * k, hy - 55 * k); path.close(); c.drawPath(path, p)
            path.reset(); path.moveTo(x + 70 * k, hy - 20 * k); path.lineTo(x + 55 * k, hy - 95 * k); path.lineTo(x + 15 * k, hy - 55 * k); path.close(); c.drawPath(path, p)
            p.color = 0xFFF8BBD0.toInt()
            path.reset(); path.moveTo(x - 60 * k, hy - 35 * k); path.lineTo(x - 54 * k, hy - 80 * k); path.lineTo(x - 28 * k, hy - 55 * k); path.close(); c.drawPath(path, p)
            path.reset(); path.moveTo(x + 60 * k, hy - 35 * k); path.lineTo(x + 54 * k, hy - 80 * k); path.lineTo(x + 28 * k, hy - 55 * k); path.close(); c.drawPath(path, p)
            p.color = orange; c.drawOval(x - 80 * k, hy - 70 * k, x + 80 * k, hy + 55 * k, p)
            // Chiziqlar
            s.color = dark; s.strokeWidth = 6 * k
            c.drawLine(x, hy - 68 * k, x, hy - 45 * k, s); c.drawLine(x - 18 * k, hy - 64 * k, x - 14 * k, hy - 44 * k, s); c.drawLine(x + 18 * k, hy - 64 * k, x + 14 * k, hy - 44 * k, s)
            p.color = cream; c.drawOval(x - 42 * k, hy - 2 * k, x + 42 * k, hy + 50 * k, p)
            // Ko'zlar
            if (now > blinkAt + 3500 + (now / 7) % 1500) blinkAt = now
            val blink = now - blinkAt < 140
            val happy = now < purrUntil || (et in 0f..1f)
            for (side in listOf(-1f, 1f)) {
                val ex = x + side * 32 * k; val ey = hy - 8 * k
                if (cat.sleeping || blink || happy) {
                    s.color = 0xFF3E2723.toInt(); s.strokeWidth = 5 * k
                    c.drawArc(ex - 16 * k, ey - 10 * k, ex + 16 * k, ey + 14 * k, if (happy) 200f else 20f, 140f, false, s)
                } else {
                    p.color = Color.WHITE; c.drawOval(ex - 19 * k, ey - 23 * k, ex + 19 * k, ey + 23 * k, p)
                    val dx = ((lookX - ex) / width).coerceIn(-1f, 1f) * 8 * k; val dy = ((lookY - ey) / height).coerceIn(-1f, 1f) * 10 * k
                    p.color = 0xFF2E7D32.toInt(); c.drawCircle(ex + dx, ey + dy, 13 * k, p)
                    p.color = Color.BLACK; c.drawCircle(ex + dx, ey + dy, 7 * k, p)
                    p.color = Color.WHITE; c.drawCircle(ex + dx - 4 * k, ey + dy - 5 * k, 3.5f * k, p)
                }
            }
            // Burun, og'iz, mo'ylov
            p.color = 0xFFEC407A.toInt()
            path.reset(); path.moveTo(x - 8 * k, hy + 14 * k); path.lineTo(x + 8 * k, hy + 14 * k); path.lineTo(x, hy + 23 * k); path.close(); c.drawPath(path, p)
            s.color = 0xFF5D4037.toInt(); s.strokeWidth = 3 * k
            c.drawArc(x - 14 * k, hy + 18 * k, x, hy + 32 * k, 0f, 180f, false, s); c.drawArc(x, hy + 18 * k, x + 14 * k, hy + 32 * k, 0f, 180f, false, s)
            s.strokeWidth = 2 * k; s.color = 0xAA5D4037.toInt()
            for (side in listOf(-1f, 1f)) for (j in -1..1) c.drawLine(x + side * 30 * k, hy + 22 * k + j * 6 * k, x + side * 80 * k, hy + 16 * k + j * 12 * k, s)
            // Qalpoq
            when (cat.hat) {
                0 -> { p.color = 0xFF1E88E5.toInt(); c.drawArc(x - 50 * k, hy - 100 * k, x + 50 * k, hy - 30 * k, 180f, 180f, true, p); c.drawRoundRect(x - 10 * k, hy - 68 * k, x + 75 * k, hy - 58 * k, 5 * k, 5 * k, p) }
                1 -> { p.color = 0xFFFFC107.toInt(); path.reset(); path.moveTo(x - 40 * k, hy - 62 * k); path.lineTo(x - 45 * k, hy - 110 * k); path.lineTo(x - 20 * k, hy - 85 * k); path.lineTo(x, hy - 118 * k); path.lineTo(x + 20 * k, hy - 85 * k); path.lineTo(x + 45 * k, hy - 110 * k); path.lineTo(x + 40 * k, hy - 62 * k); path.close(); c.drawPath(path, p) }
                2 -> { // Do'ppi: qora, oq qalampir naqsh
                    p.color = 0xFF212121.toInt(); c.drawRect(RectF(x - 42 * k, hy - 98 * k, x + 42 * k, hy - 60 * k), p)
                    p.color = Color.WHITE
                    for (j in 0..3) { val px = x - 30 * k + j * 20 * k; c.drawOval(px - 5 * k, hy - 90 * k, px + 5 * k, hy - 70 * k, p) }
                }
            }
        }
    }
}
enum class CatMode { IDLE, FOOD, WASH, SHOP, YARN, FISH }
