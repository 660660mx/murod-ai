package PACKAGE;

import android.Manifest;
import android.os.Build;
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

    @Override public void load() { c = Nearby.getConnectionsClient(getContext()); }

    private String[] need() {
        List<String> l = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) l.add("bt");
        if (Build.VERSION.SDK_INT >= 33) l.add("wifi"); else l.add("loc");
        return l.toArray(new String[0]);
    }
    private boolean granted() { for (String a : need()) if (getPermissionState(a) != PermissionState.GRANTED) return false; return true; }

    @PluginMethod public void allow(PluginCall call) { if (granted()) answer(call); else requestPermissionForAliases(need(), call, "answer"); }
    @PermissionCallback private void answer(PluginCall call) { JSObject o = new JSObject(); o.put("ok", granted()); call.resolve(o); }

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
        me = call.getString("n", "108"); if (!granted()) { call.reject("ruxsat"); return; }
        c.startAdvertising(me, ID, life, new AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build()).addOnSuccessListener(x -> call.resolve()).addOnFailureListener(e -> { if (String.valueOf(e.getMessage()).contains("8001")) call.resolve(); else call.reject(String.valueOf(e.getMessage())); });
    }
    @PluginMethod public void find(PluginCall call) {
        me = call.getString("n", "108"); if (!granted()) { call.reject("ruxsat"); return; }
        c.startDiscovery(ID, new EndpointDiscoveryCallback() {
            @Override public void onEndpointFound(String id, DiscoveredEndpointInfo i) { if (ID.equals(i.getServiceId())) ev("see", id, "n", i.getEndpointName()); }
            @Override public void onEndpointLost(String id) { ev("lost", id, null, null); }
        }, new DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build()).addOnSuccessListener(x -> call.resolve()).addOnFailureListener(e -> { if (String.valueOf(e.getMessage()).contains("8002")) call.resolve(); else call.reject(String.valueOf(e.getMessage())); });
    }
    @PluginMethod public void join(PluginCall call) { c.requestConnection(me, call.getString("id", ""), life).addOnSuccessListener(x -> call.resolve()).addOnFailureListener(e -> { if (String.valueOf(e.getMessage()).contains("8003")) call.resolve(); else call.reject(String.valueOf(e.getMessage())); }); }
    @PluginMethod public void send(PluginCall call) throws Exception {
        JSArray a = call.getArray("ids"); String x = call.getString("x", ""); if (a == null || a.length() == 0) { call.resolve(); return; } byte[] b = x.getBytes(StandardCharsets.UTF_8); if (b.length > 32000) { call.reject("katta"); return; }
        c.sendPayload(a.<String>toList(), Payload.fromBytes(b)); call.resolve();
    }
    @PluginMethod public void drop(PluginCall call) { c.disconnectFromEndpoint(call.getString("id", "")); call.resolve(); }
    /** yangi odam qidirish toʻxtaydi, ulanganlar qoladi */
    @PluginMethod public void quiet(PluginCall call) { c.stopAdvertising(); c.stopDiscovery(); call.resolve(); }
    @PluginMethod public void stop(PluginCall call) { c.stopAdvertising(); c.stopDiscovery(); c.stopAllEndpoints(); call.resolve(); }
    @Override protected void handleOnDestroy() { if (c != null) { c.stopAdvertising(); c.stopDiscovery(); c.stopAllEndpoints(); } super.handleOnDestroy(); }
}
