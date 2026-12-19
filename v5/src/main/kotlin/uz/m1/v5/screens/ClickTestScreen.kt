package uz.m1.v5.screens

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import kotlin.random.Random

/**
 * Bosish sinovi (PLAN M1 mezoni: 95%+ to'g'ri bosish).
 * 20 ta nishon, har biri avvalgisidan biroz kichikroq (72 dp → 40 dp), tasodifiy joyda.
 * Nishonga tegsa "tegdi", bo'sh joy bosilsa "o'tkazdi". Natija skrinshot qilib yuborishga qulay.
 */
class ClickTestScreen(host: MainActivity) : Screen(host) {
    override val title = "Bosish sinovi"
    override val features = setOf(Feature.HAND)

    private val total = 20
    private var round = 0
    private var hits = 0
    private var misses = 0
    private var handClicks = 0
    private var shownAt = 0L
    private val times = ArrayList<Long>()
    private val rnd = Random(SystemClock.uptimeMillis())

    private lateinit var arena: FrameLayout
    private lateinit var stats: TextView
    private var target: View? = null

    override fun createView(): View {
        val h = host
        if (!h.hasCamera) return FrameLayout(h).apply {
            addView(cameraNeeded(h, "Sinovda nishonlarni qo'l bilan bosasiz: old kamera qo'lingizni kuzatadi."))
        }
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        col.addView(header(h, title))
        stats = Ui.label(h, "", 14f, Palette.textDim).apply { setPadding(h.dp(20), 0, h.dp(20), h.dp(8)) }
        col.addView(stats)
        arena = FrameLayout(h).apply {
            background = rounded(Palette.surface, h.dp(24f))
            isClickable = true
            setOnClickListener { if (round in 1..total) { misses++; countSource(); update() } }
        }
        col.addView(arena, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            setMargins(h.dp(12), 0, h.dp(12), h.dp(12))
        })
        arena.post { start() }
        return col
    }

    private fun start() {
        round = 0; hits = 0; misses = 0; handClicks = 0; times.clear()
        arena.removeAllViews()
        intro()
    }

    private fun intro() {
        val h = host
        val box = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(h.dp(24), h.dp(24), h.dp(24), h.dp(24))
            addView(Ui.label(h, "Qanday bosiladi", 20f, bold = true).apply { gravity = Gravity.CENTER })
            addView(Ui.label(h,
                "1. Kaftingizni kameraga ko'rsating — kursor chiqadi.\n2. Kursorni nishonga olib boring.\n3. Bosh va ko'rsatkich barmoqni chimchilang.\n\nHalqa to'lib borsa — bosish yaqin.",
                15f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, h.dp(20)) })
            addView(Ui.button(h, "Boshlash") { next() })
        }
        arena.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        update()
    }

    private fun next() {
        arena.removeAllViews()
        round++
        if (round > total) { finish(); return }
        val h = host
        val sizeDp = 72 - (round - 1) * 32 / (total - 1)
        val size = h.dp(sizeDp)
        val pad = h.dp(12)
        val maxX = (arena.width - size - pad * 2).coerceAtLeast(1)
        val maxY = (arena.height - size - pad * 2).coerceAtLeast(1)
        val v = View(h).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Palette.accent)
                setStroke(h.dp(3), Color.WHITE)
            }
            isClickable = true
            setOnClickListener {
                hits++; countSource()
                times += SystemClock.uptimeMillis() - shownAt
                next()
            }
        }
        target = v
        arena.addView(v, FrameLayout.LayoutParams(size, size).apply {
            leftMargin = pad + rnd.nextInt(maxX); topMargin = pad + rnd.nextInt(maxY)
        })
        shownAt = SystemClock.uptimeMillis()
        update()
    }

    private fun countSource() {
        if (SystemClock.uptimeMillis() - host.hand.lastHandClickAt < 150) handClicks++
    }

    private fun accuracy() = if (hits + misses == 0) 0f else hits * 100f / (hits + misses)

    private fun update() {
        val r = round.coerceIn(0, total)
        stats.text = if (round == 0) "20 ta nishon · maqsad: 95% dan yuqori"
        else "Nishon $r/$total · tegdi $hits · o'tkazdi $misses · aniqlik ${"%.0f".format(accuracy())}%"
    }

    private fun finish() {
        val h = host
        val acc = accuracy()
        val avg = if (times.isEmpty()) 0 else times.average().toInt()
        val ok = acc >= 95f
        val box = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(h.dp(24), h.dp(24), h.dp(24), h.dp(24))
            addView(Ui.label(h, "${"%.0f".format(acc)}%", 56f, if (ok) Palette.good else Palette.warn, bold = true).apply { gravity = Gravity.CENTER })
            addView(Ui.label(h, if (ok) "Maqsad bajarildi (95%+)" else "Maqsad 95%: yana urinib ko'ring", 17f).apply { gravity = Gravity.CENTER })
            addView(Ui.label(h,
                "Tegdi $hits · o'tkazdi $misses\nO'rtacha vaqt ${avg} ms\nQo'l bilan bosildi $handClicks / ${hits + misses}",
                15f, Palette.textDim).apply { gravity = Gravity.CENTER; setPadding(0, h.dp(12), 0, h.dp(24)) })
            addView(Ui.button(h, "Qaytadan") { start() })
        }
        arena.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        round = total + 1
        stats.text = "Sinov tugadi: skrinshot qilib yuborishingiz mumkin"
    }
}
