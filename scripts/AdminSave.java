package PACKAGE;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Fayl (arxiv, roʻyxat) telefonning «Yuklanmalar» papkasiga boʻlak-boʻlak yoziladi. */
@CapacitorPlugin(name = "AdminSave")
public class AdminSave extends Plugin {
    private OutputStream out;
    private Uri uri;
    private String where = "";

    @PluginMethod
    public void part(PluginCall call) {
        try {
            if (Boolean.TRUE.equals(call.getBoolean("first", false))) {
                if (out != null) out.close();
                String name = call.getString("name", "fayl.txt");
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues(); v.put(MediaStore.Downloads.DISPLAY_NAME, name); v.put(MediaStore.Downloads.MIME_TYPE, call.getString("mime", "application/octet-stream")); v.put(MediaStore.Downloads.IS_PENDING, 1);
                    uri = getContext().getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v); out = getContext().getContentResolver().openOutputStream(uri); where = "Yuklanmalar (Download) / " + name;
                } else { File f = new File(getContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name); out = new FileOutputStream(f); uri = null; where = f.getAbsolutePath(); }
            }
            out.write(Base64.decode(call.getString("data", ""), Base64.DEFAULT));
            if (Boolean.TRUE.equals(call.getBoolean("last", false))) {
                out.close(); out = null;
                if (uri != null && Build.VERSION.SDK_INT >= 29) { ContentValues v = new ContentValues(); v.put(MediaStore.Downloads.IS_PENDING, 0); getContext().getContentResolver().update(uri, v, null, null); }
            }
            call.resolve(new JSObject().put("where", where));
        } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); }
    }

    /* barmoq izi, yuz yoki PIN: telefonning oʻz oynasi. Parol va barmoq izi ilovaga berilmaydi */
    @PluginMethod
    public void canLock(PluginCall call) {
        android.app.KeyguardManager k = (android.app.KeyguardManager) getContext().getSystemService(android.content.Context.KEYGUARD_SERVICE);
        call.resolve(new com.getcapacitor.JSObject().put("ok", k != null && k.isDeviceSecure()));
    }

    @PluginMethod
    @SuppressWarnings("deprecation")
    public void unlock(PluginCall call) {
        android.app.KeyguardManager k = (android.app.KeyguardManager) getContext().getSystemService(android.content.Context.KEYGUARD_SERVICE);
        android.content.Intent i = k == null ? null : k.createConfirmDeviceCredentialIntent(call.getString("title", ""), "");
        if (i == null) { call.resolve(new com.getcapacitor.JSObject().put("ok", false).put("none", true)); return; }
        startActivityForResult(call, i, "unlocked");
    }

    @com.getcapacitor.annotation.ActivityCallback
    private void unlocked(PluginCall call, androidx.activity.result.ActivityResult r) {
        if (call != null) call.resolve(new com.getcapacitor.JSObject().put("ok", r.getResultCode() == android.app.Activity.RESULT_OK));
    }
}
