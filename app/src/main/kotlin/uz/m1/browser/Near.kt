package uz.m1.browser

import android.content.Context
import android.os.Handler
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import uz.m1.core.net.Client
import uz.m1.core.net.Pipe
import uz.m1.core.net.Server
import uz.m1.core.net.Wire

/**
 * Internetsiz va routersiz yaqindagi o'yin: Google Nearby Connections telefonlarni Bluetooth va Wi-Fi Direct
 * orqali o'zi ulaydi. Xonalar shu telefondagi [Server] da, har mehmon unga [Server.Gate] orqali kiradi.
 */
class Near(ctx: Context, private val main: Handler) {
    private val c = Nearby.getConnectionsClient(ctx)
    private val strategy = Strategy.P2P_STAR
    class Spot(val id: String, val name: String)
    /** Topilgan xonalar; o'zgarsa [changed] chaqiriladi. */
    val found = LinkedHashMap<String, Spot>()
    var changed: () -> Unit = {}
    var advertising = false; private set
    var discovering = false; private set
    private val gates = HashMap<String, Server.Gate>()
    val guests get() = gates.size

    /** Uy egasi: xona e'lon qilinadi, kelgan har kim avtomatik qabul qilinadi (faqat o'yin xabarlari almashiladi). */
    fun advertise(name: String, server: Server, fail: (String) -> Unit) {
        if (advertising) return
        val life = object : ConnectionLifecycleCallback() {
            override fun onConnectionInitiated(id: String, info: ConnectionInfo) {
                c.acceptConnection(id, object : PayloadCallback() {
                    override fun onPayloadReceived(id: String, p: Payload) { val b = p.asBytes() ?: return; gates[id]?.text(String(b)) }
                    override fun onPayloadTransferUpdate(id: String, u: PayloadTransferUpdate) {}
                })
            }
            override fun onConnectionResult(id: String, r: ConnectionResolution) {
                if (r.status.isSuccess) main.post { gates[id] = server.Gate({ t -> send(id, t) }, { c.disconnectFromEndpoint(id); drop(id) }); changed() }
            }
            override fun onDisconnected(id: String) { main.post { drop(id) } }
        }
        c.startAdvertising(name.take(24), SERVICE, life, AdvertisingOptions.Builder().setStrategy(strategy).build())
            .addOnSuccessListener { advertising = true; changed() }
            .addOnFailureListener { e -> advertising = false; fail(explain(e)); changed() }
    }
    private fun drop(id: String) { gates.remove(id)?.gone(); changed() }
    private fun send(id: String, t: String) { c.sendPayload(id, Payload.fromBytes(t.toByteArray())) }

    /** Mehmon: yaqindagi xonalarni qidiradi. */
    fun discover(fail: (String) -> Unit) {
        if (discovering) return
        found.clear()
        c.startDiscovery(SERVICE, object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(id: String, info: DiscoveredEndpointInfo) { main.post { found[id] = Spot(id, info.endpointName); changed() } }
            override fun onEndpointLost(id: String) { main.post { found.remove(id); changed() } }
        }, DiscoveryOptions.Builder().setStrategy(strategy).build())
            .addOnSuccessListener { discovering = true; changed() }
            .addOnFailureListener { e -> discovering = false; fail(explain(e)); changed() }
    }

    /** Topilgan xonaga ulanish: xuddi server o'yinchisidek salomlashadi. */
    fun join(id: String, me: String, name: () -> String, face: () -> Int, onText: (String) -> Unit, onState: (Client.State) -> Unit): Pipe = object : Pipe {
        @Volatile var open = false; @Volatile var session = "new"; @Volatile var pingAt = 0L
        override var pingMs = -1
        private val tick = object : Runnable { override fun run() { if (!open) return; pingAt = System.currentTimeMillis(); send("ping", pingAt); main.postDelayed(this, 4000) } }
        override fun open(): Pipe {
            onState(Client.State.CONNECTING)
            c.requestConnection(me.take(24), id, object : ConnectionLifecycleCallback() {
                override fun onConnectionInitiated(e: String, info: ConnectionInfo) {
                    c.acceptConnection(e, object : PayloadCallback() {
                        override fun onPayloadReceived(e: String, p: Payload) {
                            val t = String(p.asBytes() ?: return)
                            if (t.startsWith("welcome\t")) { session = Wire.split(t)[2]; onState(Client.State.ONLINE) }
                            if (t.startsWith("pong\t")) pingMs = (System.currentTimeMillis() - pingAt).toInt().coerceAtLeast(0)
                            onText(t)
                        }
                        override fun onPayloadTransferUpdate(e: String, u: PayloadTransferUpdate) {}
                    })
                }
                override fun onConnectionResult(e: String, r: ConnectionResolution) {
                    if (r.status.isSuccess) { open = true; send("hello", Server.VERSION, name(), face(), session); main.postDelayed(tick, 4000) } else onState(Client.State.CLOSED)
                }
                override fun onDisconnected(e: String) { open = false; onState(Client.State.CLOSED) }
            }).addOnFailureListener { onState(Client.State.CLOSED) }
            return this
        }
        override fun send(vararg f: Any) { if (open) c.sendPayload(id, Payload.fromBytes(Wire.pack(*f).toByteArray())) }
        override fun close() { open = false; c.disconnectFromEndpoint(id); onState(Client.State.CLOSED) }
    }

    fun stop() {
        if (advertising) c.stopAdvertising(); if (discovering) c.stopDiscovery(); advertising = false; discovering = false
        c.stopAllEndpoints(); gates.values.forEach { it.gone() }; gates.clear(); found.clear(); changed()
    }
    fun stopDiscovery() { if (discovering) c.stopDiscovery(); discovering = false }

    private fun explain(e: Exception): String {
        val m = e.message ?: ""
        return when {
            "8032" in m || "MISSING_PERMISSION" in m -> "Bluetooth va yaqindagi qurilmalar ruxsati kerak"
            "8007" in m || "RADIO" in m -> "Bluetooth yoki Wi‑Fi o‘chiq. Ularni yoqing"
            "8001" in m || "ALREADY" in m -> "Allaqachon ishlayapti"
            else -> "Yaqindagi aloqa ishlamadi: Google Play xizmatlari yangilanganini tekshiring"
        }
    }
    companion object { const val SERVICE = "uz.m1.oyin.v4" }
}
