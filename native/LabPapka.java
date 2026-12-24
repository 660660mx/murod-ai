package uz.murod.labustoz;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.WindowManager;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.CRC32;

/** LabUstoz papkasi: Yangi (navbat), Oqilgan, Yaroqsiz, Malumot. Faqat foydalanuvchi koʻrsatgan papka ichida ishlaydi. */
@CapacitorPlugin(name = "LabPapka")
public class LabPapka extends Plugin {
    private static final String[] ICHKI = { "Yangi", "Oqilgan", "Yaroqsiz", "Malumot" };
    private static final String PAPKA = Document.MIME_TYPE_DIR;
    private final ExecutorService ish = Executors.newSingleThreadExecutor();

    private interface Vazifa { JSObject bajar() throws Exception; }

    private void fonda(PluginCall call, Vazifa v) {
        ish.execute(() -> {
            try { JSObject r = v.bajar(); if (r == null) call.resolve(); else call.resolve(r); }
            catch (Throwable e) { call.reject(e.getMessage() == null ? e.toString() : e.getMessage()); }
        });
    }

    private ContentResolver cr() { return getContext().getContentResolver(); }
    private SharedPreferences xotira() { return getContext().getSharedPreferences("labustoz", 0); }

    private Uri daraxt() {
        String s = xotira().getString("papka", null);
        if (s == null) return null;
        for (UriPermission p : cr().getPersistedUriPermissions()) if (p.getUri().toString().equals(s) && p.isWritePermission()) return p.getUri();
        return null;
    }

    private static class Hujjat { Uri uri; String nom, tur; long hajm; }

    private Uri ildiz(Uri t) { return DocumentsContract.buildDocumentUriUsingTree(t, DocumentsContract.getTreeDocumentId(t)); }

    private List<Hujjat> ichi(Uri t, Uri papka) {
        List<Hujjat> r = new ArrayList<>();
        Uri u = DocumentsContract.buildChildDocumentsUriUsingTree(t, DocumentsContract.getDocumentId(papka));
        try (Cursor c = cr().query(u, new String[] { Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE }, null, null, null)) {
            while (c != null && c.moveToNext()) {
                Hujjat h = new Hujjat();
                h.uri = DocumentsContract.buildDocumentUriUsingTree(t, c.getString(0));
                h.nom = c.getString(1) == null ? "video" : c.getString(1);
                h.tur = c.getString(2) == null ? "" : c.getString(2);
                h.hajm = c.isNull(3) ? 0 : c.getLong(3);
                r.add(h);
            }
        }
        return r;
    }

    private Uri top(Uri t, Uri ota, String nom) { for (Hujjat h : ichi(t, ota)) if (h.nom.equals(nom)) return h.uri; return null; }

    private Uri ichki(Uri t, String nom) throws IOException {
        Uri i = ildiz(t), u = top(t, i, nom);
        if (u == null) u = DocumentsContract.createDocument(cr(), i, PAPKA, nom);
        if (u == null) throw new IOException("Papka ochilmadi: " + nom);
        return u;
    }

    private Uri kerak() throws IOException { Uri t = daraxt(); if (t == null) throw new IOException("Papkaga ruxsat yoʻq. Uni qayta tanlang."); return t; }

    private static boolean video(Hujjat h) {
        if (h.tur.startsWith("video/")) return true;
        String n = h.nom.toLowerCase(Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".webm") || n.endsWith(".mov") || n.endsWith(".3gp") || n.endsWith(".m4v");
    }

    @PluginMethod
    public void holat(PluginCall call) {
        fonda(call, () -> { JSObject o = new JSObject(); Uri t = daraxt(); o.put("bor", t != null); return o; });
    }

    @PluginMethod
    public void tanla(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(call, i, "tanlandi");
    }

    @ActivityCallback
    private void tanlandi(PluginCall call, ActivityResult r) {
        if (call == null) return;
        Uri u = r.getResultCode() == Activity.RESULT_OK && r.getData() != null ? r.getData().getData() : null;
        if (u == null) { call.reject("BEKOR"); return; }
        fonda(call, () -> {
            cr().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            xotira().edit().putString("papka", u.toString()).commit();
            for (String s : ICHKI) ichki(u, s);
            return null;
        });
    }

    /** Navbat: Yangi ichidagi videolar. Yangi ichida odam ismi bilan papka boʻlsa, ism ham olinadi. */
    @PluginMethod
    public void royxat(PluginCall call) {
        fonda(call, () -> {
            JSArray a = new JSArray();
            Uri t = daraxt();
            if (t != null) { Uri y = ichki(t, "Yangi"); for (Hujjat h : ichi(t, y)) { if (h.tur.equals(PAPKA)) { for (Hujjat k : ichi(t, h.uri)) if (video(k)) a.put(yoz(k, h.uri, h.nom)); } else if (video(h)) a.put(yoz(h, y, "")); } }
            return new JSObject().put("fayllar", a);
        });
    }

    private JSObject yoz(Hujjat h, Uri ota, String odam) { return new JSObject().put("uri", h.uri.toString()).put("ota", ota.toString()).put("nom", h.nom).put("hajm", h.hajm).put("odam", odam); }

    @PluginMethod
    public void qosh(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(call, i, "qoshildi");
    }

    @ActivityCallback
    private void qoshildi(PluginCall call, ActivityResult r) {
        if (call == null) return;
        if (r.getResultCode() != Activity.RESULT_OK || r.getData() == null) { call.reject("BEKOR"); return; }
        List<Uri> l = new ArrayList<>();
        ClipData c = r.getData().getClipData();
        if (c != null) for (int i = 0; i < c.getItemCount(); i++) l.add(c.getItemAt(i).getUri()); else if (r.getData().getData() != null) l.add(r.getData().getData());
        fonda(call, () -> {
            Uri t = kerak(), y = ichki(t, "Yangi");
            for (Uri u : l) { String nom = "video.mp4"; try (Cursor q = cr().query(u, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) nom = q.getString(0); } nusxaHujjat(u, y, nom); }
            return new JSObject().put("soni", l.size());
        });
    }

    /** Nusxa olib, hajmini solishtiradi; toʻliq boʻlmasa yarim nusxani oʻchiradi */
    private Uri nusxaHujjat(Uri manba, Uri papka, String nom) throws IOException {
        String tur = cr().getType(manba);
        Uri y = DocumentsContract.createDocument(cr(), papka, tur == null ? "video/mp4" : tur, nom);
        if (y == null) throw new IOException("Fayl yaratilmadi: " + nom);
        try { long n = 0, m = 0; try (InputStream a = och(manba); OutputStream b = cr().openOutputStream(y, "w")) { if (b == null) throw new IOException("Fayl yozilmadi"); n = quy(a, b); } try (InputStream a = och(y)) { m = quy(a, null); } if (n == 0 || n != m) throw new IOException("Nusxa toʻliq chiqmadi: " + nom); return y; }
        catch (IOException | RuntimeException e) { try { DocumentsContract.deleteDocument(cr(), y); } catch (Exception x) { /* yarim nusxa qolsa ham aslga tegilmaydi */ } throw e; }
    }

    private InputStream och(Uri u) throws IOException { InputStream i = cr().openInputStream(u); if (i == null) throw new FileNotFoundException("Fayl ochilmadi"); return i; }
    private static long quy(InputStream a, OutputStream b) throws IOException { byte[] q = new byte[1 << 16]; long n = 0; int k; while ((k = a.read(q)) > 0) { if (b != null) b.write(q, 0, k); n += k; } return n; }

    private File ish() { File d = new File(getContext().getCacheDir(), "labustoz"); d.mkdirs(); return d; }

    @PluginMethod
    public void nusxa(PluginCall call) {
        fonda(call, () -> { bosh(); File f = new File(ish(), "v" + System.nanoTime() + ".mp4"); /* har safar yangi nom: brauzer eskisini keshdan bermasin */ try (InputStream a = och(Uri.parse(call.getString("uri"))); OutputStream b = new FileOutputStream(f)) { if (quy(a, b) == 0) throw new IOException("Video boʻsh"); } return new JSObject().put("yol", f.getAbsolutePath()); });
    }

    private void bosh() { File[] l = ish().listFiles(); if (l != null) for (File f : l) f.delete(); }

    @PluginMethod
    public void tozala(PluginCall call) { fonda(call, () -> { bosh(); return null; }); }

    /** Video ovozi -> 16 kHz, bitta kanal, 16 bit */
    @PluginMethod
    public void ovoz(PluginCall call) {
        fonda(call, () -> {
            File o = new File(ish(), "o" + System.nanoTime() + ".bin");
            MediaExtractor x = new MediaExtractor();
            MediaCodec c = null;
            try (OutputStream b = new BufferedOutputStream(new FileOutputStream(o), 1 << 16)) {
                x.setDataSource(call.getString("yol"));
                MediaFormat f = null;
                for (int i = 0; i < x.getTrackCount(); i++) { MediaFormat q = x.getTrackFormat(i); String m = q.getString(MediaFormat.KEY_MIME); if (m != null && m.startsWith("audio/")) { f = q; x.selectTrack(i); break; } }
                if (f == null) throw new IOException("OVOZYOQ");
                int sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), kan = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                boolean haq = false, kirTugadi = false;
                c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
                c.configure(f, null, null, 0);
                c.start();
                MediaCodec.BufferInfo in = new MediaCodec.BufferInfo();
                Namuna r = new Namuna(b);
                boolean birinchi = true;
                long oxirgi = System.currentTimeMillis();
                while (true) {
                    if (!kirTugadi) { int i = c.dequeueInputBuffer(5000); if (i >= 0) { ByteBuffer q = c.getInputBuffer(i); int n = q == null ? -1 : x.readSampleData(q, 0); if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); kirTugadi = true; } else { c.queueInputBuffer(i, 0, n, x.getSampleTime(), 0); x.advance(); } } }
                    int i = c.dequeueOutputBuffer(in, 5000);
                    if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { MediaFormat q = c.getOutputFormat(); sr = q.getInteger(MediaFormat.KEY_SAMPLE_RATE); kan = q.getInteger(MediaFormat.KEY_CHANNEL_COUNT); haq = q.containsKey(MediaFormat.KEY_PCM_ENCODING) && q.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT; }
                    else if (i >= 0) {
                        ByteBuffer q = c.getOutputBuffer(i);
                        if (q != null && in.size > 0) {
                            q.position(in.offset); q.limit(in.offset + in.size); q.order(ByteOrder.LITTLE_ENDIAN);
                            // ovoz videodan kechroq boshlansa, oʻrnini jimlik bilan toʻldiramiz: vaqtlar mos qolsin
                            if (birinchi) { birinchi = false; r.jim(Math.max(0, in.presentationTimeUs)); }
                            int kadr = in.size / ((haq ? 4 : 2) * kan);
                            for (int k = 0; k < kadr; k++) { float s = 0; for (int j = 0; j < kan; j++) s += haq ? q.getFloat() : q.getShort() / 32768f; r.qosh(s / kan, sr); }
                            oxirgi = System.currentTimeMillis();
                        }
                        c.releaseOutputBuffer(i, false);
                        if ((in.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                    }
                    if (System.currentTimeMillis() - oxirgi > 20000) throw new IOException("Ovoz ochilmadi");
                }
            } finally { if (c != null) { try { c.stop(); } catch (IllegalStateException e) { /* allaqachon toʻxtagan */ } c.release(); } x.release(); }
            return new JSObject().put("yol", o.getAbsolutePath());
        });
    }

    /** Har qanday chastotadan 16 kHz ga: oraliq oʻrtachasi (yuqori tovushlar buzilib qoʻshilmaydi) */
    static class Namuna {
        private final OutputStream b; private double joy = 0, yig = 0, ogir = 0; private float oldi = 0;
        Namuna(OutputStream b) { this.b = b; }
        void jim(long us) throws IOException { long n = us * 16 / 1000; for (long i = 0; i < n; i++) chiqar(0); }
        void qosh(float s, int sr) throws IOException {
            double q = 16000.0 / sr;
            if (q >= 1) { joy += q; while (joy >= 1) { joy -= 1; float u = (float) (1 - joy / q); chiqar(oldi + (s - oldi) * Math.max(0, Math.min(1, u))); } oldi = s; return; }
            double qol = q;
            while (joy + qol >= 1) { double k = 1 - joy; yig += s * k; ogir += k; chiqar((float) (yig / ogir)); yig = 0; ogir = 0; qol -= k; joy = 0; }
            yig += s * qol; ogir += qol; joy += qol;
        }
        private void chiqar(float v) throws IOException { int i = Math.round(Math.max(-1, Math.min(1, v)) * 32767); b.write(i & 255); b.write((i >> 8) & 255); }
    }

    /** .lab fayl boʻlaklab yoziladi */
    @PluginMethod
    public void yoz(PluginCall call) {
        fonda(call, () -> {
            Uri t = kerak(), p = ichki(t, "Malumot"); String nom = call.getString("nom"); boolean d = Boolean.TRUE.equals(call.getBoolean("davomi", false));
            Uri u = top(t, p, nom); if (!d && u != null) { DocumentsContract.deleteDocument(cr(), u); u = null; } if (u == null) { if (d) throw new IOException("Fayl yoʻqoldi"); u = DocumentsContract.createDocument(cr(), p, "application/octet-stream", nom); } if (u == null) throw new IOException("Fayl yaratilmadi");
            try (OutputStream o = cr().openOutputStream(u, d ? "wa" : "w")) { if (o == null) throw new IOException("Fayl yozilmadi"); o.write(Base64.decode(call.getString("data"), Base64.DEFAULT)); }
            return null;
        });
    }

    /** Diskdan qayta oʻqib, hajmi va nazorat soni: shu mos kelmaguncha video oʻchirilmaydi */
    @PluginMethod
    public void tekshir(PluginCall call) {
        fonda(call, () -> { Uri t = kerak(), u = top(t, ichki(t, "Malumot"), call.getString("nom")); if (u == null) throw new IOException("Fayl topilmadi"); CRC32 c = new CRC32(); long n = 0; byte[] q = new byte[1 << 16]; try (InputStream a = och(u)) { int k; while ((k = a.read(q)) > 0) { c.update(q, 0, k); n += k; } } return new JSObject().put("hajm", n).put("crc", c.getValue()); });
    }

    /** Faqat tanlangan papkaning Yangi qismidagi video oʻchiriladi */
    private Uri yangidagi(PluginCall call) throws IOException { Uri t = kerak(), u = Uri.parse(call.getString("uri")), y = ichki(t, "Yangi"); for (Hujjat h : ichi(t, y)) { if (h.uri.equals(u)) return u; if (h.tur.equals(PAPKA)) for (Hujjat k : ichi(t, h.uri)) if (k.uri.equals(u)) return u; } throw new IOException("Video Yangi papkasida topilmadi"); }

    @PluginMethod
    public void ochir(PluginCall call) { fonda(call, () -> { if (!DocumentsContract.deleteDocument(cr(), yangidagi(call))) throw new IOException("Video oʻchmadi"); return null; }); }

    @PluginMethod
    public void kochir(PluginCall call) {
        fonda(call, () -> {
            Uri u = yangidagi(call), t = kerak(), joy = ichki(t, call.getString("joy"));
            try { if (DocumentsContract.moveDocument(cr(), u, Uri.parse(call.getString("ota")), joy) != null) return null; } catch (Exception e) { /* baʼzi telefonlar koʻchirishni bilmaydi: nusxa olamiz */ }
            nusxaHujjat(u, joy, call.getString("nom")); // hajmi tekshirilgan nusxa; shundan keyingina asli oʻchadi
            if (!DocumentsContract.deleteDocument(cr(), u)) throw new IOException("Video koʻchmadi");
            return null;
        });
    }

    @PluginMethod
    public void ekran(PluginCall call) { boolean y = Boolean.TRUE.equals(call.getBoolean("yoq", false)); getActivity().runOnUiThread(() -> { if (y) getActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); call.resolve(); }); }
}
