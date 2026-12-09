package com.murodai.app.core.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

data class DeviceSnapshot(
    val totalRamMb: Long,
    val availRamMb: Long,
    val lowMemory: Boolean,
    val appHeapUsedMb: Long,
    val appHeapMaxMb: Long,
    val batteryPercent: Int,
    val charging: Boolean,
    val thermalStatus: Int, // PowerManager.THERMAL_STATUS_*; API<29 da -1
    val networkAvailable: Boolean,
    val freeStorageMb: Long,
    val abis: List<String>,
    val socModel: String,
    val androidVersion: String,
) {
    /** Resurs menejeri qoidasi: xotira kam, qizib ketgan yoki batareya juda past (zaryadlanmayapti). */
    val isStressed: Boolean
        get() = lowMemory || thermalStatus >= THERMAL_SEVERE || (batteryPercent in 0..10 && !charging)

    companion object { const val THERMAL_SEVERE = 3 }
}

/** Haqiqiy qurilma holatini o'qiydi (soxta ko'rsatkichlar yo'q). */
class DeviceMonitor(private val context: Context) {
    fun snapshot(): DeviceSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val rt = Runtime.getRuntime()
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= 29) pm.currentThermalStatus else -1
        val soc = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE
        return DeviceSnapshot(
            totalRamMb = mem.totalMem / MB,
            availRamMb = mem.availMem / MB,
            lowMemory = mem.lowMemory,
            appHeapUsedMb = (rt.totalMemory() - rt.freeMemory()) / MB,
            appHeapMaxMb = rt.maxMemory() / MB,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else -1,
            charging = plugged,
            thermalStatus = thermal,
            networkAvailable = isNetworkAvailable(),
            freeStorageMb = context.filesDir.usableSpace / MB,
            abis = Build.SUPPORTED_ABIS.toList(),
            socModel = soc,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    companion object {
        private const val MB = 1024L * 1024L
        fun thermalLabel(status: Int): String = when (status) {
            -1 -> "Noma'lum"
            0 -> "Normal"
            1 -> "Yengil"
            2 -> "O'rtacha"
            3 -> "Jiddiy"
            4 -> "Kritik"
            5 -> "Favqulodda"
            6 -> "O'chish arafasida"
            else -> "?"
        }
    }
}
