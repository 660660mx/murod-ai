package PACKAGE;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.AdvertisingOptions;
import com.google.android.gms.nearby.connection.ConnectionInfo;
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback;
import com.google.android.gms.nearby.connection.ConnectionResolution;
import com.google.android.gms.nearby.connection.ConnectionsClient;
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo;
import com.google.android.gms.nearby.connection.DiscoveryOptions;
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback;
import com.google.android.gms.nearby.connection.Payload;
import com.google.android.gms.nearby.connection.PayloadCallback;
import com.google.android.gms.nearby.connection.PayloadTransferUpdate;
import com.google.android.gms.nearby.connection.Strategy;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Yonma-yon oʻyin: Bluetooth va Wi-Fi orqali toʻgʻridan-toʻgʻri, internetsiz (Google Nearby Connections). */
@CapacitorPlugin(name = "Near", permissions = {
    @Permission(alias = "bt", strings = { Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN }),
    @Permission(alias = "wifi", strings = { Manifest.permission.NEARBY_WIFI_DEVICES }),
    @Permission(alias = "loc", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION })
})
public class Near extends Plugin {
    private static final String ID = "uz.go108.near";
    private ConnectionsClient c;
    private String me = "108";
    private final Lan lan = new Lan((t, id, k, v) -> ev(t, id, k, v));
    private WifiManager.MulticastLock lock;

    @Override public void load() {
        c = Nearby.getConnectionsClient(getContext());
        lan.net = new Lan.Net() {
            @Override public boolean bind(Socket s) { try { Network n = wifi(); if (n == null) return false; n.bindSocket(s); return true; } catch (IOException | RuntimeException e) { return false; } }
            @Override public boolean bind(DatagramSocket s) { try { Network n = wifi(); if (n == null) return false; n.bindSocket(s); return true; } catch (IOException | RuntimeException e) { return false; } }
        };
    }
    @SuppressWarnings("deprecation") private Network wifi() { ConnectivityManager m = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE); if (m == null) return null; for (Network n : m.getAllNetworks()) { NetworkCapabilities k = m.getNetworkCapabilities(n); if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return n; } return null; }
    /** h – «modem» (hotspot) sozlamasi, w – Wi-Fi roʻyxati */
    @PluginMethod public void open(PluginCall call) { boolean h = "h".equals(call.getString("k", "h")); Intent[] a = h ? new Intent[] { new Intent("android.settings.TETHER_SETTINGS"), new Intent(Settings.ACTION_WIRELESS_SETTINGS) } : new Intent[] { new Intent(Settings.ACTION_WIFI_SETTINGS) }; for (Intent i : a) try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); getContext().startActivity(i); call.resolve(); return; } catch (RuntimeException e) { /* keyingisi */ } call.reject("yoʻq"); }

    /** usul: a – ikkalasi, b – Bluetooth va toʻgʻridan-toʻgʻri Wi-Fi, w – bitta Wi-Fi tarmogʻi */
    private static boolean bt(PluginCall call) { return !"w".equals(call.getString("how", "b")); }
    private static boolean wf(PluginCall call) { return !"b".equals(call.getString("how", "b")); }
    private void hear(boolean on) { try { if (on && lock == null) { WifiManager w = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE); lock = w.createMulticastLock("go108"); lock.setReferenceCounted(false); lock.acquire(); } else if (!on && lock != null) { lock.release(); lock = null; } } catch (RuntimeException e) { lock = null; } }

    private String[] need() {
        List<String> l = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) l.add("bt");
        if (Build.VERSION.SDK_INT >= 33) l.add("wifi"); else l.add("loc");
        return l.toArray(new String[0]);
    }
    private boolean granted() { for (String a : need()) if (getPermissionState(a) != PermissionState.GRANTED) return false; return true; }

    @PluginMethod public void allow(PluginCall call) { if (!bt(call) || granted()) answer(call); else requestPermissionForAliases(need(), call, "answer"); }
    @PermissionCallback private void answer(PluginCall call) { JSObject o = new JSObject(); o.put("ok", !bt(call) || granted()); call.resolve(o); }

    private void ev(String t, String id, String k, Object v) { JSObject o = new JSObject(); o.put("t", t); o.put("id", id); if (k != null) o.put(k, v); notifyListeners("near", o); }

    private final PayloadCallback pay = new PayloadCallback() {
        @Override public void onPayloadReceived(String id, Payload p) { if (p.getType() == Payload.Type.BYTES && p.asBytes() != null) ev("msg", id, "x", new String(p.asBytes(), StandardCharsets.UTF_8)); }
        @Override public void onPayloadTransferUpdate(String id, PayloadTransferUpdate u) { }
    };
    private final ConnectionLifecycleCallback life = new ConnectionLifecycleCallback() {
        @Override public void onConnectionInitiated(String id, ConnectionInfo i) { ev("ask", id, "n", i.getEndpointName()); c.acceptConnection(id, pay); }
        @Override public void onConnectionResult(String id, ConnectionResolution r) { ev(r.getStatus().isSuccess() ? "in" : "fail", id, null, null); }
        @Override public void onDisconnected(String id) { ev("out", id, null, null); }
    };

    @PluginMethod public void host(PluginCall call) {
        me = call.getString("n", "108"); final JSObject o = new JSObject(); boolean w = false;
        if (wf(call)) try { int p = lan.host(me, call.getString("k", "")); hear(true); List<String> l = Lan.ips(); if (!l.isEmpty()) { o.put("ip", l.get(0)); o.put("port", p); w = true; } } catch (IOException e) { o.put("lan", String.valueOf(e.getMessage())); }
        if (!bt(call)) { if (w) call.resolve(o); else call.reject("wifi"); return; }
        final boolean ok = w; if (!granted()) { if (ok) call.resolve(o); else call.reject("ruxsat"); return; }
        c.startAdvertising(me, ID, life, new AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build()).addOnSuccessListener(x -> { o.put("bt", true); call.resolve(o); }).addOnFailureListener(e -> { if (ok || String.valueOf(e.getMessage()).contains("8001")) call.resolve(o); else call.reject(String.valueOf(e.getMessage())); });
    }
    @PluginMethod public void find(PluginCall call) {
        me = call.getString("n", "108"); final boolean w = wf(call); if (w) { hear(true); lan.find(); }
        if (!bt(call) || !granted()) { if (w) call.resolve(); else call.reject("ruxsat"); return; }
        c.startDiscovery(ID, new EndpointDiscoveryCallback() {
            @Override public void onEndpointFound(String id, DiscoveredEndpointInfo i) { if (ID.equals(i.getServiceId())) ev("see", id, "n", i.getEndpointName()); }
            @Override public void onEndpointLost(String id) { ev("lost", id, null, null); }
        }, new DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build()).addOnSuccessListener(x -> call.resolve()).addOnFailureListener(e -> { if (w || String.valueOf(e.getMessage()).contains("8002")) call.resolve(); else call.reject(String.valueOf(e.getMessage())); });
    }
    @PluginMethod public void join(PluginCall call) {
        String id = call.getString("id", ""); if (id.startsWith("lan:")) { lan.join(id, me); call.resolve(); return; }
        c.requestConnection(me, id, life).addOnSuccessListener(x -> call.resolve()).addOnFailureListener(e -> { if (String.valueOf(e.getMessage()).contains("8003")) call.resolve(); else call.reject(String.valueOf(e.getMessage())); });
    }
    @PluginMethod public void send(PluginCall call) throws Exception {
        JSArray a = call.getArray("ids"); String x = call.getString("x", ""); if (a == null || a.length() == 0) { call.resolve(); return; } byte[] b = x.getBytes(StandardCharsets.UTF_8); if (b.length > 32000) { call.reject("katta"); return; }
        List<String> far = new ArrayList<>(); for (Object i : a.toList()) { String id = String.valueOf(i); if (id.startsWith("lan:")) lan.send(id, x); else far.add(id); }
        if (!far.isEmpty()) c.sendPayload(far, Payload.fromBytes(b)); call.resolve();
    }
    @PluginMethod public void drop(PluginCall call) { String id = call.getString("id", ""); if (id.startsWith("lan:")) lan.drop(id); else c.disconnectFromEndpoint(id); call.resolve(); }
    /** yangi odam qidirish toʻxtaydi, ulanganlar qoladi */
    @PluginMethod public void quiet(PluginCall call) { lan.quiet(); c.stopAdvertising(); c.stopDiscovery(); call.resolve(); }
    @PluginMethod public void stop(PluginCall call) { lan.stop(); hear(false); c.stopAdvertising(); c.stopDiscovery(); c.stopAllEndpoints(); call.resolve(); }
    @Override protected void handleOnDestroy() { lan.stop(); hear(false); if (c != null) { c.stopAdvertising(); c.stopDiscovery(); c.stopAllEndpoints(); } super.handleOnDestroy(); }
}
