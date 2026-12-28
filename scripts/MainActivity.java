package PACKAGE;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

/** YouTube'dagi «Ulashish» tugmasidan kelgan havolani ilovaga oddiy havola qilib uzatadi. */
public class MainActivity extends BridgeActivity {
    private static Intent shared(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return i;
        String s = i.getStringExtra(Intent.EXTRA_TEXT);
        if (s == null) s = "";
        Uri u = Uri.parse("https://go108.share/").buildUpon().appendQueryParameter("yt", s.length() > 500 ? s.substring(0, 500) : s).build();
        return new Intent(Intent.ACTION_VIEW, u);
    }

    @Override
    public void onCreate(Bundle state) {
        setIntent(shared(getIntent()));
        registerPlugin(Go108.class); registerPlugin(Near.class);
        super.onCreate(state);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(shared(intent));
    }
}
