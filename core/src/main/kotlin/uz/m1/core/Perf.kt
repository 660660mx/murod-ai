package uz.m1.core

import kotlin.math.max
import kotlin.math.min

enum class Tier(
    val title: String, val shadowSize: Int, val shadowSamples: Int, val meshCell: Float,
    val renderScale: Float, val cameraHeight: Int, val inferenceFps: Int, val anisotropy: Boolean,
) {
    LITE("Lite", 0, 0, 0.0042f, 0.6f, 240, 20, false),
    STANDARD("Standard", 768, 6, 0.0032f, 0.8f, 480, 30, false),
    ADVANCED("Advanced", 1024, 10, 0.0026f, 1f, 480, 30, true),
    ULTRA("Ultra", 2048, 16, 0.0021f, 1f, 480, 60, true),
}

data class DeviceCaps(
    val cores: Int, val ramMb: Int, val lowRam: Boolean, val glMajor: Int, val glMinor: Int,
    val gpuName: String, val refreshRates: List<Float>,
)

data class PerfSample(
    val fps: Float, val frameMs: Float, val targetFps: Float, val inferenceMs: Float,
    /** 0 — salqin ... 4 va undan yuqori — juda qizigan (Android Thermal Status). */
    val thermal: Int, val batteryPercent: Int, val charging: Boolean, val freeRamMb: Int,
)

data class PerfPlan(val tier: Tier, val renderScale: Float, val targetFps: Int, val inferenceFps: Int, val reason: String)

/** Sifatni qurilma holatiga moslaydi: pastga tez, yuqoriga ehtiyotkor. */
class PerfGovernor(private val caps: DeviceCaps) {
    /** Qurilma kuchiga ko'ra eng yuqori ruxsat etilgan daraja. */
    val ceiling: Tier = when {
        caps.lowRam || caps.ramMb < 2800 || caps.cores < 6 -> Tier.LITE
        caps.ramMb < 5200 -> Tier.STANDARD
        caps.ramMb < 10500 || caps.glMajor * 10 + caps.glMinor < 32 -> Tier.ADVANCED
        else -> Tier.ULTRA
    }
    /** null — avtomatik. */
    var manual: Tier? = null
        set(v) { field = v; tier = v?.let { if (it > ceiling) ceiling else it } ?: start(); scale = tier.renderScale; bad = 0f; good = 0f }
    private fun start() = if (ceiling > Tier.ADVANCED) Tier.ADVANCED else ceiling
    private var tier = start()
    private var scale = tier.renderScale
    private var bad = 0f
    private var good = 0f
    private var cooldown = 0f
    private var failedTier: Tier? = null
    private val maxRate = caps.refreshRates.maxOrNull() ?: 60f

    fun plan(reason: String = ""): PerfPlan = PerfPlan(tier, scale, target(0, 100, true), tier.inferenceFps, reason)

    private fun target(thermal: Int, battery: Int, charging: Boolean): Int {
        val cap = when {
            thermal >= 3 || (battery < 15 && !charging) -> 30f
            thermal == 2 || (battery < 30 && !charging) || tier <= Tier.STANDARD -> 60f
            tier == Tier.ADVANCED -> 90f
            else -> 120f
        }
        // Ekran qo'llamaydigan chastota so'ralmaydi.
        return (caps.refreshRates.filter { it <= cap + 1 }.maxOrNull() ?: min(cap, maxRate)).toInt().let { if (cap < 60f) 30 else it }
    }

    fun update(s: PerfSample, dt: Float): PerfPlan {
        cooldown = max(0f, cooldown - dt)
        val want = s.targetFps
        var reason = ""
        val slow = s.fps < want * .82f || s.inferenceMs > 70f
        val fast = s.fps > want * .95f && s.frameMs < 1000f / want * .7f && s.inferenceMs < 40f
        bad = if (slow) bad + dt else max(0f, bad - dt * 2)
        good = if (fast && s.thermal < 2) good + dt else 0f
        val pressed = s.thermal >= 3 || s.freeRamMb in 1..250
        if (cooldown == 0f) {
            if (manual == null && (pressed || bad > 2.5f)) {
                // Avval o'lcham biroz kamayadi, yetmasa daraja tushadi.
                if (!pressed && scale > .62f) { scale = max(.6f, scale - .12f); reason = "Tasvir o‘lchami kamaytirildi" }
                else if (tier > Tier.LITE) {
                    failedTier = tier; tier = Tier.entries[tier.ordinal - 1]; scale = tier.renderScale
                    reason = if (s.thermal >= 3) "Telefon qizidi" else if (pressed) "Xotira kam" else "FPS past"
                }
                bad = 0f; cooldown = 3f
            } else if (manual == null && good > 12f) {
                if (scale < tier.renderScale) { scale = min(tier.renderScale, scale + .1f); reason = "Tasvir o‘lchami oshirildi" }
                else if (tier < ceiling && failedTier != Tier.entries[tier.ordinal + 1]) {
                    tier = Tier.entries[tier.ordinal + 1]; scale = tier.renderScale; reason = "Zaxira bor"
                }
                good = 0f; cooldown = 5f
            }
        }
        val fps = target(s.thermal, s.batteryPercent, s.charging)
        val ai = when {
            s.thermal >= 3 -> min(15, tier.inferenceFps)
            s.inferenceMs > 45f -> min(20, tier.inferenceFps)
            s.batteryPercent < 15 && !s.charging -> 20
            else -> tier.inferenceFps
        }
        return PerfPlan(tier, scale, fps, ai, reason)
    }
}

/** FPS, tushib qolgan kadrlar va kadr vaqti. */
class RenderStats {
    private val times = ArrayDeque<Long>()
    private var work = 0f
    var dropped = 0; private set
    fun frame(nowNs: Long, workMs: Float, refreshHz: Float) {
        times.lastOrNull()?.let { if (nowNs - it in (1.7e9 / refreshHz).toLong()..500_000_000) dropped += ((nowNs - it) * refreshHz / 1e9).toInt() - 1 }
        times.addLast(nowNs)
        while (nowNs - times.first() > 1_000_000_000) times.removeFirst()
        work += (workMs - work) * .1f
    }
    val fps get() = times.size.toFloat()
    val frameMs get() = work
    fun reset() { times.clear(); dropped = 0 }
}
