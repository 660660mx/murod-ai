package uz.m1.v5.net

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Strategy

/**
 * Yaqindagi o'yinchilar (Bluetooth / Wi-Fi, internetsiz topiladi): har telefon o'z ismi va identifikatorini
 * e'lon qiladi va boshqalarni qidiradi. Ulanish shart emas — topilgach bir bosishda do'st qilinadi.
 */
class NearbyFinder(ctx: Context, private val onFound: (id: String, name: String) -> Unit, private val onLost: (String) -> Unit) {
    private val client = Nearby.getConnectionsClient(ctx)
    private val endpoints = HashMap<String, String>()
    var error: String? = null; private set

    fun start(onError: (String) -> Unit) {
        val me = "${NetHub.myName.take(20)}|${NetHub.myId}"
        val strategy = Strategy.P2P_CLUSTER
        client.startAdvertising(me, SERVICE, object : ConnectionLifecycleCallback() {
            override fun onConnectionInitiated(id: String, info: ConnectionInfo) { client.rejectConnection(id) }
            override fun onConnectionResult(id: String, r: ConnectionResolution) {}
            override fun onDisconnected(id: String) {}
        }, AdvertisingOptions.Builder().setStrategy(strategy).build()).addOnFailureListener { onError("E'lon qilib bo'lmadi: ${it.message}") }
        client.startDiscovery(SERVICE, object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                val parts = info.endpointName.split('|')
                if (parts.size == 2 && parts[1] != NetHub.myId) { endpoints[endpointId] = parts[1]; onFound(parts[1], parts[0]) }
            }
            override fun onEndpointLost(endpointId: String) { endpoints.remove(endpointId)?.let(onLost) }
        }, DiscoveryOptions.Builder().setStrategy(strategy).build()).addOnFailureListener { onError("Qidirib bo'lmadi: ${it.message}") }
    }

    fun stop() {
        client.stopAdvertising(); client.stopDiscovery(); endpoints.clear()
    }

    companion object {
        const val SERVICE = "uz.m1.v5.oyin"

        /** Yaqindagilarni topish uchun Android so'raydigan ruxsatlar. */
        fun perms(): Array<String> = when {
            android.os.Build.VERSION.SDK_INT >= 33 -> arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_ADVERTISE,
                android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.NEARBY_WIFI_DEVICES)
            android.os.Build.VERSION.SDK_INT >= 31 -> arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_ADVERTISE,
                android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.ACCESS_FINE_LOCATION)
            else -> arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}
