package com.murodai.app.buildx.telemetry

import android.content.Context
import android.os.Process
import android.os.SystemClock
import com.murodai.app.core.DeviceMonitor
import com.murodai.app.core.SecretStore
import java.io.File

/**
 * Haqiqiy qurilma va jarayon o'lchovlari. O'lchab bo'lmaydigan narsa null qaytadi (dashboard: "Mavjud emas").
 * CPU: Android 8+ /proc/stat'ni yopgan, shuning uchun faqat O'Z jarayonimizning CPU vaqti o'lchanadi
 * (Process.getElapsedCpuTime) — ikki o'lchov orasidagi farq / devor soati / yadrolar soni.
 */
class TelemetrySampler(private val context: Context, private val monitor: DeviceMonitor, private val secrets: SecretStore) {
    private var lastCpuMs = -1L
    private var lastWallMs = -1L
    private val startedAt = SystemClock.elapsedRealtime()
    private var secretOk: Boolean? = null

    data class Device(
        val totalRamMb: Long?, val availRamMb: Long?, val lowMemory: Boolean, val heapUsedMb: Long?, val heapMaxMb: Long?,
        val freeStorageMb: Long?, val appStorageMb: Long?, val thermal: Int?, val battery: Int?, val charging: Boolean,
        val network: Boolean, val cpuPercent: Double?, val uptimeMs: Long, val socModel: String, val androidVersion: String, val cores: Int,
    )

    fun sampleDevice(): Device {
        val s = runCatching { monitor.snapshot() }.getOrNull()
        val cpu = runCatching {
            val cpuNow = Process.getElapsedCpuTime()
            val wallNow = SystemClock.elapsedRealtime()
            val pct = if (lastCpuMs >= 0 && wallNow > lastWallMs) {
                (cpuNow - lastCpuMs).toDouble() / (wallNow - lastWallMs) / Runtime.getRuntime().availableProcessors() * 100
            } else null
            lastCpuMs = cpuNow; lastWallMs = wallNow
            pct?.coerceIn(0.0, 100.0)
        }.getOrNull()
        return Device(
            totalRamMb = s?.totalRamMb, availRamMb = s?.availRamMb, lowMemory = s?.lowMemory ?: false,
            heapUsedMb = s?.appHeapUsedMb, heapMaxMb = s?.appHeapMaxMb, freeStorageMb = s?.freeStorageMb,
            appStorageMb = runCatching { (dirSize(context.filesDir) + dirSize(context.cacheDir)) / (1024 * 1024) }.getOrNull(),
            thermal = s?.thermalStatus?.takeIf { it >= 0 }, battery = s?.batteryPercent?.takeIf { it >= 0 }, charging = s?.charging ?: false,
            network = s?.networkAvailable ?: false, cpuPercent = cpu, uptimeMs = SystemClock.elapsedRealtime() - startedAt,
            socModel = s?.socModel ?: "?", androidVersion = s?.androidVersion ?: "?", cores = Runtime.getRuntime().availableProcessors(),
        )
    }

    /** Keystore'ni bir marta haqiqiy shifrlash/ochish bilan sinaydi. */
    fun secretStoreOk(): Boolean = secretOk ?: runCatching {
        val probe = "probe-" + System.nanoTime()
        secrets.put("buildx_probe", probe)
        val ok = secrets.get("buildx_probe") == probe
        secrets.remove("buildx_probe")
        ok
    }.getOrDefault(false).also { secretOk = it }

    private var cachedSize = -1L
    private var cachedAt = 0L

    /** Papka hajmi (har 60 soniyada bir marta qayta sanaladi — katta model fayllari bo'lishi mumkin). */
    private fun dirSize(dir: File?): Long {
        if (dir == null) return 0
        val now = SystemClock.elapsedRealtime()
        if (dir == context.filesDir && cachedSize >= 0 && now - cachedAt < 60_000) return cachedSize
        val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        if (dir == context.filesDir) { cachedSize = size; cachedAt = now }
        return size
    }
}

/** Ushlanmagan xatolarni faylga yozadi: keyingi ishga tushishda dashboard ko'rsatadi. */
object CrashRecorder {
    private const val FILE = "buildx_last_crash.txt"

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val text = "${java.util.Date()} · thread=${t.name}\n" + com.murodai.app.buildx.core.Redactor.redact(e.stackTraceToString()).take(6000)
                File(context.filesDir, FILE).writeText(text)
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun last(context: Context): String? = runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()
    fun clear(context: Context) { runCatching { File(context.filesDir, FILE).delete() } }
}
