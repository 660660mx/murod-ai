package uz.m1.v5.car

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.car.LatLon

/**
 * Haqiqiy joy (GPS + tarmoq): ruxsatni so'raydi, joylashuv o'chiq bo'lsa sozlamani ochishni taklif qiladi.
 * Eng aniq va yangi o'lchov saqlanadi: joy, aniqlik (m), yo'nalish (gradus) va tezlik (m/s).
 */
class GeoLocator(private val host: MainActivity) : LocationListener {
    @Volatile var last: LatLon? = null; private set
    @Volatile var accuracy = 0f; private set
    @Volatile var bearing = Float.NaN; private set
    @Volatile var speed = 0f; private set
    @Volatile var at = 0L; private set
    var onFix: ((LatLon) -> Unit)? = null
    private var running = false
    private val lm get() = host.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    val permitted get() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(host, it) == PackageManager.PERMISSION_GRANTED }

    val enabled get() = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

    /** Ruxsat va joylashuvni tekshirib ishga tushiradi. [status] — foydalanuvchiga matn. */
    fun start(status: (String) -> Unit) {
        if (!permitted) {
            status("Joylashuv ruxsatini bering")
            host.requestPerms(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) {
                if (permitted) start(status) else status("Joylashuv ruxsati berilmadi")
            }
            return
        }
        if (!enabled) {
            status("Telefonda joylashuv (GPS) o'chiq — yoqing")
            runCatching { host.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            return
        }
        listen()
        status(if (last == null) "Joyingiz aniqlanmoqda…" else "Joyingiz topildi")
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        if (running || !permitted) return
        running = true
        val m = lm
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (runCatching { m.isProviderEnabled(p) }.getOrDefault(false)) {
                runCatching { m.requestLocationUpdates(p, 1000L, 0f, this, Looper.getMainLooper()) }
                runCatching { m.getLastKnownLocation(p)?.let { onLocationChanged(it) } }
            }
        }
    }

    fun stop() {
        if (!running) return
        running = false
        runCatching { lm.removeUpdates(this) }
    }

    override fun onLocationChanged(l: Location) {
        val now = System.currentTimeMillis()
        // Tarmoq (taxminiy) o'lchovi yangi va aniqroq GPS o'lchovini almashtirmaydi.
        if (last != null && l.provider == LocationManager.NETWORK_PROVIDER && now - at < 10_000 && l.accuracy > accuracy) return
        val p = LatLon(l.latitude, l.longitude)
        last = p; accuracy = l.accuracy; at = now
        if (l.hasSpeed()) speed = l.speed
        if (l.hasBearing() && l.speed > 1.5f) bearing = l.bearing
        onFix?.invoke(p)
    }

    @Deprecated("Eski API") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}
}
