package PACKAGE;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Yopiq/qulflangan telefonga qoʻngʻiroq kelganda toʻliq ekran: ism, «Koʻtarish» (yashil) / «Rad etish» (qizil). */
public class IncomingCallActivity extends Activity {
    private String chat; private boolean video;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        Intent in = getIntent();
        String name = in.getStringExtra("call_name"); if (name == null || name.isEmpty()) name = "108 (101) Card club";
        video = in.getBooleanExtra("call_video", false);
        chat = in.getStringExtra("call_chat");
        int d = (int) getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#082c2a"));
        root.setPadding(24 * d, 70 * d, 24 * d, 48 * d);

        TextView top = new TextView(this); top.setText(video ? "\uD83D\uDCF9 Video qoʻngʻiroq" : "\uD83D\uDCDE Qoʻngʻiroq");
        top.setTextColor(Color.parseColor("#cfe8e3")); top.setTextSize(16); top.setGravity(Gravity.CENTER);
        root.addView(top);

        TextView circle = new TextView(this); circle.setText(name.substring(0, 1).toUpperCase());
        circle.setTextColor(Color.WHITE); circle.setTextSize(52); circle.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Color.parseColor("#b3202e"));
        circle.setBackground(g);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(130 * d, 130 * d); cp.topMargin = 48 * d; cp.bottomMargin = 24 * d;
        circle.setLayoutParams(cp); root.addView(circle);

        TextView nm = new TextView(this); nm.setText(name); nm.setTextColor(Color.WHITE); nm.setTextSize(28);
        nm.setTypeface(Typeface.DEFAULT_BOLD); nm.setGravity(Gravity.CENTER); root.addView(nm);

        View sp = new View(this); sp.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1f)); root.addView(sp);

        LinearLayout btns = new LinearLayout(this); btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btns.setWeightSum(2f);
        btns.addView(bigBtn("\u2715  Rad etish", "#e23b3b", true, d));
        btns.addView(bigBtn("\u260E  Koʻtarish", "#1f9d57", false, d));
        root.addView(btns);

        setContentView(root);
    }

    private Button bigBtn(String text, String color, boolean decline, int d) {
        Button b = new Button(this); b.setText(text); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setTextSize(16);
        GradientDrawable g = new GradientDrawable(); g.setColor(Color.parseColor(color)); g.setCornerRadius(40 * d); b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 56 * d, 1f); p.setMargins(8 * d, 0, 8 * d, 0); b.setLayoutParams(p);
        b.setOnClickListener(v -> { if (decline) decline(); else accept(); });
        return b;
    }

    private void clear() {
        FcmService.stopRing();
        NotificationManager n = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (n != null) n.cancel(9);
    }

    private void accept() {
        clear();
        startActivity(new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("call_chat", chat).putExtra("call_video", video).putExtra("call_answer", true));
        finish();
    }

    private void decline() { clear(); finish(); }

    @Override public void onBackPressed() { decline(); }
}
