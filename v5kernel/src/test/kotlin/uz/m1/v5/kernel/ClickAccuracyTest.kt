package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Bosish aniqligining "telefonsiz" sinovi: odamning qo'l harakati taqlid qilinadi
 * (minimal silkinishli yo'l, kuzatuv titrashi, nishonga yetmaslik xatosi va
 * chimchilaganda qo'lning siljishi), so'ng bosish nishonga tushgani sanaladi.
 * Maqsad (PLAN M1): 95%+ to'g'ri bosish, harakat paytida tasodifiy bosish yo'q.
 */
class ClickAccuracyTest {
    private val w = 1080f
    private val h = 2340f
    private val targetPx = 132f // 44 dp, 3x zichlikda

    private class Result(val hits: Int, val misses: Int, val falseDowns: Int)

    private fun simulate(seed: Int, assist: Boolean, jitter: Float, trials: Int = 300, targetPx: Float = this.targetPx, aimSigma: Float = 1 / 6f): Result {
        val r = Random(seed)
        fun gauss() = (r.nextFloat() + r.nextFloat() + r.nextFloat() + r.nextFloat() - 2f) * 1.732f
        val pc = PointerController()
        pc.setScreen(w.toInt(), h.toInt())
        val cfg = pc.cursor.config
        fun toImage(p: Vec2) = Vec2(
            cfg.regionLeft + p.x / w * (cfg.regionRight - cfg.regionLeft),
            cfg.regionTop + p.y / h * (cfg.regionBottom - cfg.regionTop),
        )
        var hits = 0; var misses = 0; var falseDowns = 0
        var t = 0L
        var pos = toImage(Vec2(w / 2, h / 2))
        repeat(trials) {
            val target = Rect(0f, 0f, targetPx, targetPx).let {
                val x = 80f + r.nextFloat() * (w - 160f - targetPx)
                val y = 120f + r.nextFloat() * (h - 240f - targetPx)
                Rect(x, y, x + targetPx, y + targetPx)
            }
            pc.assist.targets = if (assist) listOf(target) else emptyList()
            // Odam nishon markaziga aniq tushmaydi: xato ≈ nishonning 1/6 qismi.
            val aim = toImage(Vec2(target.cx + gauss() * targetPx * aimSigma, target.cy + gauss() * targetPx * aimSigma))
            val start = pos
            val events = mutableListOf<PointerEvent>()
            fun frame(anchor: Vec2, pinch: Float) {
                val noisy = Vec2(anchor.x + gauss() * jitter, anchor.y + gauss() * jitter)
                val hand = SynthHand.make(anchor = noisy, pinch = pinch.coerceIn(0f, 1f))
                events += pc.onFrame(TrackFrame(t, 20f, listOf(hand)))
                t += 33
            }
            // 1) Nishonga harakat, 600 ms, minimal silkinish profili.
            val moveFrames = 18
            for (i in 1..moveFrames) {
                val s = i / moveFrames.toFloat()
                val k = s * s * s * (10f - 15f * s + 6f * s * s)
                frame(start + (aim - start) * k, 0f)
            }
            repeat(4) { frame(aim, 0f) }
            falseDowns += events.count { it is PointerEvent.Down }
            events.clear()
            // 2) Chimchilash: qo'l biroz pastga-ichkariga siljiydi (odatiy xato).
            val drift = Vec2(0.006f, 0.010f)
            val pinchSeq = floatArrayOf(0.25f, 0.5f, 0.75f, 0.95f, 1f, 1f, 1f, 0.8f, 0.5f, 0.2f, 0f, 0f, 0f)
            pinchSeq.forEachIndexed { i, p ->
                val k = (i / 6f).coerceAtMost(1f)
                frame(aim + drift * k, p)
            }
            pos = aim + drift
            val down = events.filterIsInstance<PointerEvent.Down>()
            val up = events.filterIsInstance<PointerEvent.Up>()
            if (down.size == 1 && up.size == 1 && target.contains(down[0].pos) && up[0].click) hits++ else {
                misses++
                if (System.getenv("V5_DEBUG") != null && misses < 8) println("miss: downs=${down.size} ups=${up.size} cancels=${events.count { it is PointerEvent.Cancel }} pos=${down.firstOrNull()?.pos} target=$target pinches=${'$'}{pc.lastPose?.pinch}")
            }
        }
        return Result(hits, misses, falseDowns)
    }

    @Test fun clicksLandOnTargetWithAssist() {
        val res = simulate(seed = 7, assist = true, jitter = 0.003f)
        val acc = res.hits * 100f / (res.hits + res.misses)
        println("Bosish aniqligi (magnit bilan): $acc%")
        assertEquals(0, res.falseDowns)
        assertTrue("aniqlik $acc%", acc >= 97f)
    }

    @Test fun clicksLandOnTargetWithoutAssist() {
        val res = simulate(seed = 11, assist = false, jitter = 0.003f)
        val acc = res.hits * 100f / (res.hits + res.misses)
        println("Bosish aniqligi (magnitsiz): $acc%")
        assertEquals(0, res.falseDowns)
        assertTrue("aniqlik $acc%", acc >= 95f)
    }

    @Test fun smallTargetsSloppyAim() {
        // 32 dp tugma, nishonga yetmaslik xatosi katta (1/5), titrash 0.005.
        for (assist in listOf(false, true)) {
            val res = simulate(seed = 21, assist = assist, jitter = 0.005f, targetPx = 96f, aimSigma = 0.2f)
            val acc = res.hits * 100f / (res.hits + res.misses)
            println("Kichik nishon, magnit=$assist: $acc%")
            assertEquals(0, res.falseDowns)
            assertTrue("aniqlik $acc%", acc >= if (assist) 95f else 85f)
        }
    }

    @Test fun noisyTrackingStillAccurate() {
        // Kuchsizroq telefon yoki xira yorug'lik: titrash ikki baravar.
        val res = simulate(seed = 5, assist = true, jitter = 0.006f)
        val acc = res.hits * 100f / (res.hits + res.misses)
        println("Bosish aniqligi (kuchli titrash): $acc%")
        assertEquals(0, res.falseDowns)
        assertTrue("aniqlik $acc%", acc >= 95f)
    }
}
