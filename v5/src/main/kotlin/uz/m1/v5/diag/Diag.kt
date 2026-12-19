package uz.m1.v5.diag

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import uz.m1.v5.kernel.ConfidenceMeter
import uz.m1.v5.kernel.JankMeter
import uz.m1.v5.kernel.LatencyStats
import uz.m1.v5.kernel.RateMeter

/**
 * Diagnostika ma'lumotlari (NF-02). Kuzatuv oqimi va asosiy oqim yozadi, oyna o'qiydi.
 * Har o'lchov arzon: asosiy oqimga yuk bo'lmaydi.
 */
object Diag {
    val uiFps = RateMeter()
    val uiJank = JankMeter()
    val trackFps = RateMeter()
    val cameraFps = RateMeter()
    val latency = LatencyStats()
    val hand = ConfidenceMeter()
    val face = ConfidenceMeter()
    val pose = ConfidenceMeter()

    @Volatile var models = "o'chiq"
    @Volatile var camera = "—"
    @Volatile var tier = "yuqori"
    @Volatile var droppedFrames = 0
    @Volatile var lastError: String? = null
    @Volatile var voice = "o'chiq"
    @Volatile var voiceMs = 0
    @Volatile var net = "ulanmagan"

    @Volatile var thermalStatus = 0; private set
    @Volatile var batteryTempC = Float.NaN; private set
    private var lastSensors = 0L

    /** Harorat ma'lumotini ko'pi bilan 2 soniyada bir marta yangilaydi. */
    fun refreshSensors(ctx: Context) {
        val now = SystemClock.uptimeMillis()
        if (now - lastSensors < 2000) return
        lastSensors = now
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (Build.VERSION.SDK_INT >= 29) thermalStatus = pm.currentThermalStatus
        val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        batteryTempC = if (t == Int.MIN_VALUE) Float.NaN else t / 10f
    }

    fun javaHeapMb(): Pair<Long, Long> {
        val rt = Runtime.getRuntime()
        return ((rt.totalMemory() - rt.freeMemory()) shr 20) to (rt.maxMemory() shr 20)
    }

    fun nativeHeapMb() = Debug.getNativeHeapAllocatedSize() shr 20

    fun thermalLabel(s: Int = thermalStatus) = when (s) {
        0 -> "me'yorda"
        1 -> "iliq"
        2 -> "issiq"
        3 -> "juda issiq"
        4 -> "xavfli"
        else -> "o'ta xavfli"
    }

    fun resetTracking() {
        latency.clear(); hand.reset(); face.reset(); pose.reset(); droppedFrames = 0
    }
}
