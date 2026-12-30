package PACKAGE;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Bitta Wi-Fi (yoki telefon tarqatgan hotspot) ichida oʻyin: internet kerak emas. Android'ga bogʻliq emas, oddiy Java'da ham sinaladi. */
class Lan {
    interface Cb { void ev(String t, String id, String k, String v); }
    /** Android: internetsiz Wi-Fi (doʻst hotspoti) boʻlsa ham aynan Wi-Fi orqali chiqish uchun. Aks holda telefon mobil internetga yoʻllab yuboradi */
    interface Net { boolean bind(Socket s); boolean bind(DatagramSocket s); }
    volatile Net net;
    static final int PORT = 41108, UDP = 41109, MAX = 12, LINE = 64000;
    private final Cb cb; private final int udp;
    private final Map<String, Peer> peers = new ConcurrentHashMap<>();
    private final AtomicInteger num = new AtomicInteger();
    private volatile ServerSocket srv; private volatile DatagramSocket ans, ask; private volatile String name = "108", key = ""; private volatile int gen = 0;
    Lan(Cb cb) { this(cb, UDP); }
    Lan(Cb cb, int udp) { this.cb = cb; this.udp = udp; }

    private static void run(String n, Runnable r) { Thread t = new Thread(r, "lan-" + n); t.setDaemon(true); t.start(); }
    private static void shut(java.io.Closeable c) { if (c != null) try { c.close(); } catch (IOException e) { /* yopilgan */ } }

    /** shu telefonning tarmoqdagi manzillari, Wi-Fi birinchi */
    static List<String> ips() {
        List<String> a = new ArrayList<>(), b = new ArrayList<>();
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) { if (!n.isUp() || n.isLoopback()) continue; String m = n.getName(); if (m.startsWith("rmnet") || m.startsWith("ccmni") || m.startsWith("tun") || m.startsWith("ppp")) continue; for (InetAddress i : Collections.list(n.getInetAddresses())) if (i instanceof Inet4Address && !i.isLinkLocalAddress()) (m.startsWith("wlan") || m.startsWith("ap") || m.startsWith("swlan") ? a : b).add(i.getHostAddress()); } } catch (Exception e) { /* tarmoq yoʻq */ }
        a.addAll(b); return a;
    }

    /* ---------- stol ochgan telefon ---------- */
    synchronized int host(String n, String k) throws IOException {
        stop(); name = clean(n); key = clean(k); final int g = ++gen; ServerSocket s = null;
        for (int p = PORT; p < PORT + 8 && s == null; p++) { ServerSocket z = new ServerSocket(); z.setReuseAddress(true); try { z.bind(new InetSocketAddress(p)); s = z; } catch (IOException e) { shut(z); } }
        if (s == null) s = new ServerSocket(0); srv = s; final ServerSocket fs = s;
        run("accept", () -> { while (g == gen) try { Socket c = fs.accept(); if (peers.size() >= MAX) { shut(c); continue; } run("in", () -> greet(c)); } catch (IOException e) { if (fs.isClosed()) return; } });
        try { DatagramSocket d = new DatagramSocket(null); d.setReuseAddress(true); d.bind(new InetSocketAddress(udp)); ans = d; run("answer", () -> { byte[] b = new byte[200]; while (g == gen) try { DatagramPacket p = new DatagramPacket(b, b.length); d.receive(p); if (!new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).equals("108?")) continue; byte[] r = ("108!" + fs.getLocalPort() + "|" + key + "|" + name).getBytes(StandardCharsets.UTF_8); d.send(new DatagramPacket(r, r.length, p.getSocketAddress())); } catch (IOException e) { if (d.isClosed()) return; } }); } catch (IOException e) { /* qidiruvsiz ham QR orqali kiriladi */ }
        return s.getLocalPort();
    }
    private void greet(Socket c) {
        try { c.setSoTimeout(6000); Peer p = new Peer(c, "lan:" + num.incrementAndGet()); String[] f = String.valueOf(p.line()).split("\\|", 3); if (f.length < 3 || !f[0].equals("J") || !f[1].equals(key)) { p.write("N"); shut(c); return; } p.write("Y"); live(p, f[2]); } catch (IOException e) { shut(c); }
    }

    /* ---------- mehmon ---------- */
    void find() {
        quiet(); final DatagramSocket d; try { d = new DatagramSocket(); if (net != null) net.bind(d); d.setBroadcast(true); } catch (IOException e) { return; } ask = d;
        run("seek", () -> { byte[] q = "108?".getBytes(StandardCharsets.UTF_8); while (!d.isClosed()) { for (InetAddress a : casts()) try { d.send(new DatagramPacket(q, q.length, a, udp)); } catch (IOException e) { /* bu tarmoqda boʻlmadi */ } try { Thread.sleep(1500); } catch (InterruptedException e) { return; } } });
        run("hear", () -> { byte[] b = new byte[300]; while (!d.isClosed()) try { DatagramPacket p = new DatagramPacket(b, b.length); d.receive(p); String x = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8); if (!x.startsWith("108!")) continue; String[] f = x.substring(4).split("\\|", 3); if (f.length == 3) cb.ev("see", "lan:" + p.getAddress().getHostAddress() + ":" + Integer.parseInt(f[0]) + ":" + f[1], "n", f[2]); } catch (IOException | NumberFormatException e) { if (d.isClosed()) return; } });
    }
    private static List<InetAddress> casts() {
        List<InetAddress> l = new ArrayList<>(); try { l.add(InetAddress.getByName("255.255.255.255")); for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp()) for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) l.add(a.getBroadcast()); else if (n.isLoopback() && a.getAddress() instanceof Inet4Address) l.add(a.getAddress()); } catch (Exception e) { /* tarmoq yoʻq */ } return l;
    }
    /** id: lan:IP:PORT:KALIT */
    void join(String id, String me) {
        run("join", () -> { String[] f = id.split(":", 4); Socket c = new Socket(); final Net w = net; boolean tied = w != null && w.bind(c); try { InetAddress a = InetAddress.getByName(f[1].matches("[0-9.]+") ? f[1] : "0.0.0.0"); if (!a.isSiteLocalAddress() && !a.isLoopbackAddress()) throw new IOException("mahalliy emas"); InetSocketAddress to = new InetSocketAddress(a, Integer.parseInt(f[2])); try { c.connect(to, 4500); } catch (IOException e) { if (!tied) throw e; shut(c); c = new Socket(); c.connect(to, 4500); } c.setSoTimeout(6000); Peer p = new Peer(c, id); p.write("J|" + f[3] + "|" + clean(me)); if (!"Y".equals(p.line())) throw new IOException("kalit"); live(p, ""); } catch (Exception e) { shut(c); cb.ev("fail", id, null, null); } });
    }

    /* ---------- ulanish ---------- */
    private void live(Peer p, String n) {
        peers.put(p.id, p); cb.ev("in", p.id, "n", n); run("beat", () -> { while (peers.get(p.id) == p) { try { Thread.sleep(4000); } catch (InterruptedException e) { return; } p.write("P"); } });
        try { p.c.setSoTimeout(15000); for (String x; (x = p.line()) != null; ) if (x.startsWith("M")) cb.ev("msg", p.id, "x", x.substring(1)); } catch (IOException e) { /* uzildi */ }
        gone(p);
    }
    private void gone(Peer p) { shut(p.c); p.out.shutdownNow(); if (peers.remove(p.id, p)) cb.ev("out", p.id, null, null); }
    void send(String id, String x) { Peer p = peers.get(id); if (p != null) p.write("M" + x.replace('\n', ' ').replace('\r', ' ')); }
    void drop(String id) { Peer p = peers.get(id); if (p != null) gone(p); }
    void quiet() { DatagramSocket d = ask; ask = null; if (d != null) d.close(); }
    synchronized void stop() { gen++; quiet(); shut(srv); srv = null; DatagramSocket d = ans; ans = null; if (d != null) d.close(); for (Peer p : new ArrayList<>(peers.values())) { peers.remove(p.id); p.bye(); } }
    private static String clean(String s) { s = String.valueOf(s).replaceAll("[\\r\\n|]", " "); return s.length() > 60 ? s.substring(0, 60) : s; }

    private static class Peer {
        final Socket c; final String id; final BufferedReader in; final OutputStream os; final ExecutorService out = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "lan-out"); t.setDaemon(true); return t; });
        Peer(Socket c, String id) throws IOException { this.c = c; this.id = id; c.setTcpNoDelay(true); in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8), 16384); os = c.getOutputStream(); }
        /** cheksiz uzun qator xotirani toʻldirmasin */
        String line() throws IOException { StringBuilder b = new StringBuilder(); for (int k; (k = in.read()) != '\n'; ) { if (k < 0) return null; if (b.length() > LINE) throw new IOException("uzun"); b.append((char) k); } return b.toString(); }
        void write(String x) { try { out.execute(() -> { try { os.write((x + "\n").getBytes(StandardCharsets.UTF_8)); os.flush(); } catch (IOException e) { shut(c); } }); } catch (java.util.concurrent.RejectedExecutionException e) { /* yopilgan */ } }
        /** navbatdagi xabarlar ketib boʻlgach yopiladi */
        void bye() { try { out.execute(() -> shut(c)); } catch (java.util.concurrent.RejectedExecutionException e) { shut(c); } out.shutdown(); }
    }
}
