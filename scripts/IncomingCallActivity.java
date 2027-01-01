package PACKAGE;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Qulflangan yoki yopiq telefonda toʻliq ekranli qoʻngʻiroq: ism, yumaloq yashil va qizil tugma.
 *  Orqaga tugmasi rad etmaydi: telefon jiringlayveradi, bildirishnoma qoladi. */
public class IncomingCallActivity extends Activity {
    private float d;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d = getResources().getDisplayMetrics().density;
        draw();
    }

    @Override
    protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); draw(); }

    private int dp(float v) { return Math.round(v * d); }
    private String x(String k) { String s = getIntent().getStringExtra(k); return s == null ? "" : s; }

    private void draw() {
        if (!FcmService.show(this, x("call_chat"))) { finish(); return; }
        String name = x("call_name"), l = x("lang"); if (name.isEmpty()) name = "108 (101) Card club"; boolean video = getIntent().getBooleanExtra("call_video", false);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xff17635a, 0xff0a3733, 0xff051d1b }));
        root.setPadding(dp(24), dp(88), dp(24), dp(64));

        TextView av = text(name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(), 54, Color.WHITE, true); av.setGravity(Gravity.CENTER);
        GradientDrawable o = new GradientDrawable(); o.setShape(GradientDrawable.OVAL); o.setColor(0xff1d7f73); o.setStroke(dp(3), 0x55ffffff); av.setBackground(o);
        root.addView(av, new LinearLayout.LayoutParams(dp(136), dp(136)));
        TextView nm = text(name, 31, Color.WHITE, true); nm.setMaxLines(2); nm.setEllipsize(TextUtils.TruncateAt.END); LinearLayout.LayoutParams np = wrap(); np.topMargin = dp(24); root.addView(nm, np);
        LinearLayout.LayoutParams kp = wrap(); kp.topMargin = dp(8); root.addView(text(FcmService.tx(l, video ? 1 : 0), 17, 0xffd3e9e5, false), kp);
        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER);
        row.addView(btn(FcmService.tx(l, 2), 0xffe0342f, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(btn(FcmService.tx(l, 3), 0xff1faa59, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT); }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }

    private View btn(String label, int color, final boolean no) {
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER_HORIZONTAL); b.setClipChildren(false); b.setClipToPadding(false);
        ImageView c = new ImageView(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color);
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff), g, null)); c.setImageResource(android.R.drawable.sym_action_call); c.setColorFilter(Color.WHITE);
        c.setScaleType(ImageView.ScaleType.FIT_CENTER); int p = dp(20); c.setPadding(p, p, p, p); c.setContentDescription(label); c.setElevation(dp(6)); if (no) c.setRotation(135);
        c.setOnClickListener(v -> { if (no) decline(); else accept(); });
        b.addView(c, new LinearLayout.LayoutParams(dp(76), dp(76)));
        LinearLayout.LayoutParams lp = wrap(); lp.topMargin = dp(12); b.addView(text(label, 15, Color.WHITE, false), lp); b.setPadding(0, dp(10), 0, 0);
        if (!no) {
            ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(c, PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.09f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.09f));
            a.setDuration(600); a.setRepeatCount(ValueAnimator.INFINITE); a.setRepeatMode(ValueAnimator.REVERSE); a.start();
        }
        return b;
    }

    private void accept() {
        final Intent i = FcmService.answer(this, x("call_chat"), getIntent().getBooleanExtra("call_video", false));
        FcmService.stopRing(); startActivity(i); FcmService.endRing(this); finish();
    }

    private void decline() { sendBroadcast(FcmService.decline(this, x("call_chat"), x("u"), x("k"), x("url"))); finish(); }

    /* ovoz balandligi tugmasi: jiringlash jim boʻladi, qoʻngʻiroq qoladi (telefondagidek) */
    @Override
    public boolean onKeyDown(int k, android.view.KeyEvent e) {
        if (k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || k == android.view.KeyEvent.KEYCODE_VOLUME_UP) { FcmService.stopRing(); return true; }
        return super.onKeyDown(k, e);
    }
}
