package PACKAGE;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import com.getcapacitor.BridgeActivity;

/** YouTube'dagi «Ulashish» tugmasidan kelgan havolani ilovaga oddiy havola qilib uzatadi.
 *  Qoʻngʻiroqni «Koʻtarish»da ilovani qulf ustida ochadi va oʻyinga qoʻngʻiroqni uzatadi. */
public class MainActivity extends BridgeActivity {
    private static Intent shared(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return i;
        String s = i.getStringExtra(Intent.EXTRA_TEXT);
        if (s == null) s = "";
        Uri u = Uri.parse("https://go108.share/").buildUpon().appendQueryParameter("yt", s.length() > 500 ? s.substring(0, 500) : s).build();
        return new Intent(Intent.ACTION_VIEW, u);
    }

    private void call(Intent i) {
        if (i == null || !i.getBooleanExtra("call_answer", false)) return;
        Go108.PEND_CHAT = i.getStringExtra("call_chat");
        Go108.PEND_VIDEO = i.getBooleanExtra("call_video", false);
        i.removeExtra("call_answer");
        FcmService.endRing(this);
        overLock(true);
    }

    /** Ilova qulf ustida faqat javob berilgan qoʻngʻiroq davomida koʻrinadi, tugashi bilan qulf qaytadi */
    void overLock(boolean on) {
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(on); setTurnScreenOn(on); return; }
        int f = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON;
        if (on) getWindow().addFlags(f); else getWindow().clearFlags(f);
    }

    @Override
    public void onCreate(Bundle state) {
        setIntent(shared(getIntent()));
        registerPlugin(Go108.class); registerPlugin(Near.class);
        super.onCreate(state);
        call(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(shared(intent));
        call(intent);
    }
}
