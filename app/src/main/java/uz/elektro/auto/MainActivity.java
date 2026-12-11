package uz.elektro.auto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.webkit.ProfileStore;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity {
    private static final String START = "https://elektrolearn-mobile.uzbekistonmet.uz/";
    private static final String HOST = "https://elektrolearn-mobile.uzbekistonmet.uz";
    private static final int REQ_WEB = 1001;
    private static final int REQ_DB = 1002;
    private static final int REQ_ACC = 1003;
    private static final int REQ_CAM = 1004;
    private static final int REQ_MIC = 1005;
    private static final int MAX_ACCOUNTS = 1000;
    private static final long STALL_MS = 300000L;
    private static final int[] SIZES = {66, 9, 6, 4, 2, 1};
    private static final String[] SPEED = {"max", "fast", "normal", "slow"};
    private static final String[] SPEED_LABEL = {"Maks", "Tez", "Normal", "Sekin"};

    // umumiy xotira (barcha oynalar va akkauntlar uchun)
    static SharedPreferences prefs;
    static final Object LOCK = new Object();
    static long lastAiAt = 0;
    static boolean aiBusy = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String script = "";
    private String loginScript = "";
    private ValueCallback<Uri[]> filePathCallback;
    private WebChromeClient chrome;
    private FrameLayout grid;
    private final List<WebView> webs = new ArrayList<WebView>();
    private final List<FrameLayout> cells = new ArrayList<FrameLayout>();
    private final List<String[]> accounts = new ArrayList<String[]>();

    private int pageSize = 9;
    private int page = 0;
    private int focused = -1;
    private int speedIdx = 1;
    private int quota = 40;
    private int pageMinutes = 12;
    private int parallelPages = 1;
    private int activeN = 30;
    private int group = 0;
    private int[] attempts = new int[0];
    private int[] lastSeen = new int[0];
    private Button btnRun;
    private Button btnActive;
    private int batchStart = 0;
    private final List<Integer> accOf = new ArrayList<Integer>();
    private View cover;
    private boolean aiOn = true;
    private boolean guessOn = true;
    private boolean runningAll = false;
    private boolean warnedProfiles = false;
    private long pageStart = 0;
    private int[] okCnt = new int[9];
    private int[] quotaBase = new int[0];
    private int[] lastOk = new int[9];
    private long[] lastChange = new long[9];

    private Button btnPage;
    private Button btnSpeed;
    private Button btnAi;
    private Button btnSize;
    private Button btnReport;
    private Button btnAcc;
    private Button btnGuess;
    private Button btnCorrect;
    private Button btnUnknown;
    private Button btnVoice;
    private Button btnLang;
    private Button btnSpeak;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("murod", MODE_PRIVATE);
        pageSize = prefs.getInt("pageSize", 66);
        if (!prefs.getBoolean("v33", false)) {
            // 3.3: asosiy ekran 6x11 (66 oyna), barcha akkauntlar bir vaqtda ishlaydi
            pageSize = 66;
            prefs.edit().putInt("pageSize", 66).putInt("parallel", 1000).putBoolean("v33", true).apply();
        }
        page = prefs.getInt("page", 0);
        speedIdx = prefs.getInt("speed", 1);
        quota = prefs.getInt("quota", 40);
        pageMinutes = prefs.getInt("pageMinutes", 0);
        parallelPages = prefs.getInt("parallel", 1000);
        if (!prefs.getBoolean("v34", false)) {
            // 3.4: guruhlab ishlash — bir vaqtda N akkaunt, har biri 800 urinishdan keyin keyingi guruh
            prefs.edit().putInt("activeN", 30).putInt("quota", 800).putInt("pageMinutes", 0).putInt("group", 0).putBoolean("v34", true).apply();
        }
        activeN = prefs.getInt("activeN", 30);
        group = prefs.getInt("group", 0);
        aiOn = prefs.getBoolean("ai", true);
        guessOn = prefs.getBoolean("guess", true);
        langIdx = prefs.getInt("lang", 0);
        speakOn = prefs.getBoolean("speak", true);
        loadAccounts();
        script = readAsset();
        loginScript = readAssetFile("login.js");

        chrome = new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, "Fayl tanlang"), REQ_WEB);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        };

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setBackgroundColor(0xFF0F1B27);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));

        btnRun = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (runningAll) {
                    stopAll();
                } else {
                    startAll();
                }
            }
        });
        bar.addView(btnRun);
        btnActive = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeDialog();
            }
        });
        bar.addView(btnActive);
        bar.addView(mkBtn("◀", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goPage(page - 1);
            }
        }));
        btnPage = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askPage();
            }
        });
        bar.addView(btnPage);
        bar.addView(mkBtn("▶", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goPage(page + 1);
            }
        }));
        btnReport = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showReport();
            }
        });
        bar.addView(btnReport);
        btnCorrect = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCorrect();
            }
        });
        bar.addView(btnCorrect);
        btnUnknown = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showUnknown();
            }
        });
        bar.addView(btnUnknown);
        btnAcc = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                accountsDialog();
            }
        });
        bar.addView(btnAcc);
        bar.addView(mkBtn("Baza +", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                bazaDialog();
            }
        }));
        btnSpeed = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speedIdx = (speedIdx + 1) % SPEED.length;
                prefs.edit().putInt("speed", speedIdx).apply();
                refreshButtons();
                callAll("setSpeed('" + SPEED[speedIdx] + "')");
            }
        });
        bar.addView(btnSpeed);
        btnAi = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                aiOn = !aiOn;
                prefs.edit().putBoolean("ai", aiOn).apply();
                refreshButtons();
                callAll("setAI(" + aiOn + ")");
            }
        });
        bar.addView(btnAi);
        btnGuess = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                guessOn = !guessOn;
                prefs.edit().putBoolean("guess", guessOn).apply();
                refreshButtons();
                callAll("setGuess(" + guessOn + ")");
            }
        });
        bar.addView(btnGuess);
        bar.addView(mkBtn("📷 Kamera", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCamera();
            }
        }));
        btnVoice = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleVoice();
            }
        });
        bar.addView(btnVoice);
        btnLang = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                langIdx = (langIdx + 1) % VOICE_LANGS.length;
                prefs.edit().putInt("lang", langIdx).apply();
                refreshButtons();
                if (voiceOn) {
                    restartListening();
                }
            }
        });
        bar.addView(btnLang);
        btnSpeak = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speakOn = !speakOn;
                prefs.edit().putBoolean("speak", speakOn).apply();
                refreshButtons();
            }
        });
        bar.addView(btnSpeak);
        btnSize = mkBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int next = SIZES[0];
                for (int i = 0; i < SIZES.length; i++) {
                    if (SIZES[i] == pageSize) {
                        next = SIZES[(i + 1) % SIZES.length];
                    }
                }
                pageSize = next;
                prefs.edit().putInt("pageSize", pageSize).apply();
                page = Math.min(page, pages() - 1);
                build();
            }
        });
        bar.addView(btnSize);
        bar.addView(mkBtn("Sozlama", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settingsDialog();
            }
        }));
        bar.addView(mkBtn("Tashxis", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                diagnose();
            }
        }));
        bar.addView(mkBtn("⟳", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (WebView w : webs) {
                    w.reload();
                }
            }
        }));

        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        // tepada: START/STOP, sahifalar va hisobotlar; qolgan tugmalar chap tomonda vertikal
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackgroundColor(0xFF0F1B27);
        int cutAt = bar.indexOfChild(btnAcc);
        while (cutAt >= 0 && bar.getChildCount() > cutAt) {
            View v = bar.getChildAt(cutAt);
            bar.removeViewAt(cutAt);
            if (v instanceof Button) {
                ((Button) v).setTextSize(8);
                v.setPadding(dp(1), 0, dp(1), 0);
            }
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
            sl.topMargin = dp(2);
            side.addView(v, sl);
        }
        ScrollView sideScroll = new ScrollView(this);
        sideScroll.addView(side, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(sideScroll, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT));
        grid = new FrameLayout(this);
        grid.setBackgroundColor(Color.BLACK);
        body.addView(grid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout rootFrame = new FrameLayout(this);
        rootFrame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setupCameraLayer(rootFrame);
        setupEngine(rootFrame);
        setContentView(rootFrame);
        initTts();

        grid.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                    layoutCells();
                }
            }
        });
        refreshButtons();
        grid.post(new Runnable() {
            @Override
            public void run() {
                build();
            }
        });
        handler.postDelayed(uiTick, 3000);
    }

    // ---------- yordamchi funksiyalar ----------
    private String readAsset() {
        try {
            InputStream in = getAssets().open("elektro-auto.js");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return out.toString("UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    private String readAssetFile(String name) {
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return out.toString("UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    // Energo ID (OAuth) kirish sahifasi: login.js faqat shu sahifalarga qo'yiladi
    static boolean isLoginUrl(String url, boolean fromHost) {
        if (url == null || !url.startsWith("https://")) {
            return false;
        }
        String host = "";
        try {
            host = Uri.parse(url).getHost();
        } catch (Exception e) {
            host = "";
        }
        if (host == null) {
            host = "";
        }
        host = host.toLowerCase(Locale.ROOT);
        if (host.contains("energo") || host.endsWith("uzbekistonmet.uz")) {
            return true;
        }
        String low = url.toLowerCase(Locale.ROOT);
        return fromHost && (low.contains("oauth") || low.contains("authorize") || low.contains("/auth") || low.contains("login") || low.contains("sso"));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Button mkBtn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0xFF334A60);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        lp.leftMargin = dp(2);
        b.setLayoutParams(lp);
        return b;
    }

    private int total() {
        return accounts.isEmpty() ? pageSize : Math.min(accounts.size(), MAX_ACCOUNTS);
    }

    private int groups() {
        return Math.max(1, (total() + Math.max(1, activeN) - 1) / Math.max(1, activeN));
    }

    private int groupFrom() {
        return Math.min(group, groups() - 1) * Math.max(1, activeN);
    }

    private int groupTo() {
        return Math.min(total(), groupFrom() + Math.max(1, activeN));
    }

    // ko'rinadigan sahifalar soni (faqat joriy guruh ichida)
    private int pages() {
        return Math.max(1, (groupTo() - groupFrom() + pageSize - 1) / pageSize);
    }

    private void refreshRun() {
        if (btnRun == null) {
            return;
        }
        btnRun.setText(runningAll ? "■ STOP" : "▶ START");
        btnRun.setBackgroundColor(runningAll ? 0xFFB3261E : 0xFF1F6FB2);
    }

    private void refreshButtons() {
        btnPage.setText("Guruh " + (Math.min(group, groups() - 1) + 1) + "/" + groups() + " · sahifa " + (page + 1) + "/" + pages());
        btnActive.setText("Faol: " + webs.size() + " / " + total());
        refreshRun();
        btnSpeed.setText("Tezlik: " + SPEED_LABEL[speedIdx]);
        btnAi.setText(aiOn ? "AI: ON" : "AI: OFF");
        btnGuess.setText(guessOn ? "Taxmin: ON" : "Taxmin: OFF");
        btnSize.setText(pageSize + " ta oyna");
        btnAcc.setText("Akkauntlar: " + accounts.size());
        btnVoice.setText(voiceOn ? "🎤 Ovoz: ON" : "🎤 Ovoz: OFF");
        btnLang.setText("Til: " + VOICE_LABEL[langIdx]);
        btnSpeak.setText(speakOn ? "Gapirish: ON" : "Gapirish: OFF");
        updateReportButton();
    }

    private void updateReportButton() {
        int unk = 0;
        int wr = 0;
        int ok = 0;
        synchronized (LOCK) {
            unk = repCount("unknown");
            wr = repCount("wrong");
            ok = repCount("correct");
        }
        btnReport.setText("Hisobot " + unk + "/" + wr);
        btnCorrect.setText("✔ To'g'ri: " + ok);
        btnUnknown.setText("❓ Aniqlanmagan: " + pendingUnknown());
    }

    private final Runnable uiTick = new Runnable() {
        @Override
        public void run() {
            updateReportButton();
            if (engineReady && (camActive || voiceOn)) {
                engine.evaluateJavascript("__engine.rebuild()", null);
            }
            handler.postDelayed(this, 3000);
        }
    };

    private void callAll(String js) {
        for (WebView w : webs) {
            w.evaluateJavascript("window.__murodApi&&window.__murodApi." + js, null);
        }
    }

    // ---------- akkauntlar ----------
    private void loadAccounts() {
        accounts.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("accounts", "[]"));
            for (int i = 0; i < a.length() && i < MAX_ACCOUNTS; i++) {
                JSONArray r = (JSONArray) a.get(i);
                accounts.add(new String[]{r.optString(0), r.optString(1)});
            }
        } catch (Exception e) {
            accounts.clear();
        }
    }

    private void saveAccounts() {
        JSONArray a = new JSONArray();
        for (String[] c : accounts) {
            JSONArray r = new JSONArray();
            r.put(c[0]);
            r.put(c[1]);
            a.put(r);
        }
        prefs.edit().putString("accounts", a.toString()).apply();
    }

    private List<String[]> parseAccounts(String text) {
        List<String[]> out = new ArrayList<String[]>();
        String[] lines = text.split("\\r?\\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.length() == 0 || out.size() >= MAX_ACCOUNTS) {
                continue;
            }
            int idx = -1;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == ':' || c == ';' || c == ',' || c == '\t' || c == ' ') {
                    idx = i;
                    break;
                }
            }
            if (idx <= 0) {
                out.add(new String[]{line, ""});
            } else {
                out.add(new String[]{line.substring(0, idx).trim(), line.substring(idx + 1).trim()});
            }
        }
        return out;
    }

    private void accountsDialog() {
        final EditText et = new EditText(this);
        et.setHint("Har qatorda bitta akkaunt:\nlogin:parol\n(1000 tagacha)");
        et.setMinLines(8);
        et.setGravity(Gravity.TOP);
        StringBuilder sb = new StringBuilder();
        for (String[] c : accounts) {
            sb.append(c[0]).append(':').append(c[1]).append('\n');
        }
        et.setText(sb.toString());
        new AlertDialog.Builder(this)
                .setTitle("Akkauntlar (login:parol)")
                .setView(et)
                .setPositiveButton("Saqlash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        applyAccounts(parseAccounts(et.getText().toString()));
                    }
                })
                .setNeutralButton("Fayldan", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pickFile(REQ_ACC);
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void applyAccounts(List<String[]> list) {
        stopAll();
        accounts.clear();
        accounts.addAll(list);
        saveAccounts();
        page = 0;
        prefs.edit().putInt("page", 0).apply();
        Toast.makeText(this, accounts.size() + " ta akkaunt saqlandi", Toast.LENGTH_SHORT).show();
        build();
    }

    // ---------- sahifalar (3x3 "kitob varag'i") ----------
    private int par() {
        return Math.max(1, Math.min(parallelPages, pages()));
    }

    private void goPage(int p) {
        int pp = pages();
        if (p >= 0 && p < pp) {
            page = p;
            focused = -1;
            layoutCells();
            refreshButtons();
            return;
        }
        int g = groups();
        if (g <= 1) {
            return;
        }
        group = (p >= pp) ? (group + 1) % g : (group - 1 + g) % g;
        page = 0;
        prefs.edit().putInt("group", group).apply();
        build();
    }

    private void askPage() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setHint("1 - " + groups());
        new AlertDialog.Builder(this)
                .setTitle("Qaysi guruhga o'tish (1 guruh = " + activeN + " akkaunt)")
                .setView(et)
                .setPositiveButton("O'tish", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            int g = Integer.parseInt(et.getText().toString().trim()) - 1;
                            if (g >= 0 && g < groups()) {
                                group = g;
                                page = 0;
                                prefs.edit().putInt("group", group).apply();
                                build();
                            }
                        } catch (Exception e) {
                            // e'tiborsiz
                        }
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void activeDialog() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(activeN));
        new AlertDialog.Builder(this)
                .setTitle("Bir vaqtda nechta akkaunt ishlasin?")
                .setMessage("Jami: " + total() + " ta. Shuncha akkaunt birdaniga ishlaydi; har biri " + quota
                        + " ta urinishdan keyin keyingi guruhga o'tiladi, oxiridan yana boshiga. Ko'p bo'lsa telefon sekinlashishi yoki ilova yopilishi mumkin.")
                .setView(et)
                .setPositiveButton("Saqlash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            int n = Math.max(1, Math.min(MAX_ACCOUNTS, Integer.parseInt(et.getText().toString().trim())));
                            activeN = n;
                            group = 0;
                            page = 0;
                            prefs.edit().putInt("activeN", n).putInt("group", 0).apply();
                            build();
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Raqam kiriting", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private void build() {
        for (WebView w : webs) {
            try {
                w.stopLoading();
                w.destroy();
            } catch (Exception e) {
                // e'tiborsiz
            }
        }
        webs.clear();
        cells.clear();
        accOf.clear();
        grid.removeAllViews();
        focused = -1;
        if (group >= groups()) {
            group = 0;
        }
        if (page >= pages()) {
            page = 0;
        }
        int from = groupFrom();
        int to = groupTo();
        int n = Math.max(0, to - from);
        attempts = new int[n];
        lastSeen = new int[n];
        okCnt = new int[n];
        lastOk = new int[n];
        lastChange = new long[n];
        pageStart = System.currentTimeMillis();
        for (int i = 0; i < n; i++) {
            final int g = from + i;
            lastChange[i] = pageStart;
            FrameLayout cell = new FrameLayout(this);
            cell.setBackgroundColor(0xFF222222);
            WebView w = makeWeb(g);
            cell.addView(w, new FrameLayout.LayoutParams(100, 100));
            TextView badge = new TextView(this);
            badge.setText(String.valueOf(g + 1));
            badge.setTextColor(Color.WHITE);
            badge.setBackgroundColor(0xCC16476E);
            badge.setGravity(Gravity.CENTER);
            boolean tiny = pageSize > 9;
            badge.setTextSize(tiny ? 21 : 33);
            FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            badge.setPadding(dp(3), 0, dp(3), 0);
            bl.gravity = Gravity.TOP | Gravity.RIGHT;
            cell.addView(badge, bl);
            final int idx = i;
            badge.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    focused = (focused == idx) ? -1 : idx;
                    layoutCells();
                }
            });
            grid.addView(cell, new FrameLayout.LayoutParams(100, 100));
            webs.add(w);
            cells.add(cell);
            accOf.add(g);
        }
        cover = new View(this);
        cover.setBackgroundColor(Color.BLACK);
        grid.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshButtons();
        layoutCells();
        // sahifalarni birdaniga emas, navbat bilan yuklaymiz (telefon qotmasligi uchun)
        for (int i = 0; i < webs.size(); i++) {
            final WebView w = webs.get(i);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (webs.contains(w)) {
                        w.loadUrl(START);
                    }
                }
            }, i * 400L);
        }
    }

    private WebView makeWeb(final int g) {
        WebView w = new WebView(this);
        // har bir akkaunt uchun alohida profil = alohida login/cookie (setProfile boshqa hamma narsadan oldin chaqirilishi shart)
        boolean ok = false;
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                String name = "acc" + (g + 1);
                ProfileStore.getInstance().getOrCreateProfile(name);
                WebViewCompat.setProfile(w, name);
                ok = true;
            }
        } catch (Exception e) {
            ok = false;
        }
        if (!ok && !warnedProfiles) {
            warnedProfiles = true;
            Toast.makeText(this, "Bu telefonda WebView alohida akkauntni qo'llamaydi: hamma oynada umumiy login bo'ladi. Android System WebView'ni yangilang.", Toast.LENGTH_LONG).show();
        }
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        w.setWebChromeClient(chrome);
        String[] cred = (g < accounts.size()) ? accounts.get(g) : null;
        final MurodBridge bridge = new MurodBridge(w, cred);
        w.addJavascriptInterface(bridge, "MurodNative");
        final int slot = (g % pageSize) + 1;
        final int acc = g + 1;
        w.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                bridge.trusted = (url != null && url.startsWith(HOST));
                bridge.loginOk = bridge.trusted || isLoginUrl(url, bridge.fromHost);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null && url.startsWith(HOST) && !script.isEmpty()) {
                    bridge.trusted = true;
                    bridge.loginOk = true;
                    bridge.fromHost = true;
                    String boot = "window.__murod={slot:" + slot + ",acc:" + acc + ",tick:250,big:" + (pageSize > 1) + ",headless:true};";
                    String post = "\nwindow.__murodApi&&(__murodApi.setSpeed('" + SPEED[speedIdx] + "'),__murodApi.setAI(" + aiOn + "),__murodApi.setGuess(" + guessOn + "),"
                            + (runningAll ? "__murodApi.start()" : "__murodApi.stop()") + ");";
                    view.evaluateJavascript(boot + script + post, null);
                } else if (url != null && bridge.loginOk && !loginScript.isEmpty()) {
                    view.evaluateJavascript("window.__murod={acc:" + acc + "};" + loginScript, null);
                }
            }
        });
        return w;
    }

    private void layoutCells() {
        int gw = grid.getWidth();
        int gh = grid.getHeight();
        int n = cells.size();
        if (gw <= 0 || gh <= 0 || n == 0 || cover == null) {
            return;
        }
        int cols;
        int rows;
        if (pageSize == 1) {
            cols = 1;
            rows = 1;
        } else if (pageSize == 2) {
            cols = 1;
            rows = 2;
        } else if (pageSize == 4) {
            cols = 2;
            rows = 2;
        } else if (pageSize == 66) {
            cols = 6;
            rows = 11;
        } else if (pageSize == 6) {
            cols = 2;
            rows = 3;
        } else {
            cols = 3;
            rows = 3;
        }
        int cw = gw / cols;
        int ch = gh / rows;
        int vStart = groupFrom() + page * pageSize;
        for (int i = 0; i < n; i++) {
            int pos = accOf.get(i) - vStart;
            if (pos >= 0 && pos < pageSize) {
                continue;
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(cw, ch);
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            cells.get(i).setLayoutParams(lp);
            sizeWeb(webs.get(i), cw, ch);
        }
        cover.bringToFront();
        for (int i = 0; i < n; i++) {
            int pos = accOf.get(i) - vStart;
            if (pos < 0 || pos >= pageSize) {
                continue;
            }
            int x = (pos % cols) * cw;
            int y = (pos / cols) * ch;
            int w = cw;
            int h = ch;
            if (focused == i) {
                x = 0;
                y = 0;
                w = gw;
                h = gh;
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
            lp.leftMargin = x;
            lp.topMargin = y;
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            cells.get(i).setLayoutParams(lp);
            sizeWeb(webs.get(i), w, h);
            cells.get(i).bringToFront();
        }
        if (focused >= 0 && focused < n) {
            cells.get(focused).bringToFront();
        }
    }

    // sahifa har doim ~360 dp kenglikda chiziladi, katak kichik bo'lsa kichraytirib ko'rsatiladi
    private void sizeWeb(WebView web, int w, int h) {
        int base = dp(360);
        float s;
        int vw;
        int vh;
        if (w >= base) {
            s = 1f;
            vw = w;
            vh = h;
        } else {
            s = (float) w / (float) base;
            vw = base;
            vh = Math.round(h / s);
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(vw, vh);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        web.setLayoutParams(lp);
        web.setPivotX(0f);
        web.setPivotY(0f);
        web.setScaleX(s);
        web.setScaleY(s);
    }


    // ======================= DVIGATEL: kamera va ovoz uchun savol topuvchi =======================
    private static final String[] VOICE_LANGS = {"uz-UZ", "ru-RU", "en-US"};
    private static final String[] VOICE_LABEL = {"UZ", "RU", "EN"};
    private WebView engine;
    private MurodBridge engBridge;
    private boolean engineReady = false;
    private int langIdx = 0;
    private boolean speakOn = true;
    private boolean voiceOn = false;
    private boolean speaking = false;
    private SpeechRecognizer speech;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String lastKey = "";
    private String lastQ = "";
    private String lastA = "";
    private String lastSpoken = "";

    private void setupEngine(FrameLayout host) {
        engine = new WebView(this);
        WebSettings s = engine.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        engBridge = new MurodBridge(engine, null);
        engBridge.trusted = true;
        engine.addJavascriptInterface(engBridge, "MurodNative");
        engine.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!engineReady) {
                    view.evaluateJavascript(readEngine(), null);
                    engineReady = true;
                }
            }
        });
        host.addView(engine, new FrameLayout.LayoutParams(2, 2));
        engine.loadDataWithBaseURL(HOST + "/engine", "<html><body></body></html>", "text/html", "UTF-8", null);
    }

    private String readEngine() {
        try {
            InputStream in = getAssets().open("engine.js");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return out.toString("UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    private void engineCall(String js, final ValueCallback<String> cb) {
        if (!engineReady) {
            Toast.makeText(this, "Dvigatel hali tayyor emas", Toast.LENGTH_SHORT).show();
            return;
        }
        engine.evaluateJavascript(js, cb);
    }

    // ======================= TTS: ovozli javob =======================
    private void initTts() {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ttsReady = (status == TextToSpeech.SUCCESS);
                if (ttsReady) {
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(String utteranceId) {
                            speaking = true;
                        }

                        @Override
                        public void onDone(String utteranceId) {
                            speaking = false;
                        }

                        @Override
                        public void onError(String utteranceId) {
                            speaking = false;
                        }
                    });
                }
            }
        });
    }

    private static boolean hasCyr(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0x0400 && c <= 0x04FF) {
                return true;
            }
        }
        return false;
    }

    private void say(String text) {
        if (!speakOn || !ttsReady || text == null || text.length() == 0) {
            return;
        }
        // O'zbek ovozi bo'lmasa: lotin yozuv uchun turk, kirill uchun rus ovozi eng yaqin
        Locale[] lat = {new Locale("uz", "UZ"), new Locale("tr", "TR"), Locale.ENGLISH};
        Locale[] cyr = {new Locale("uz", "UZ"), new Locale("ru", "RU"), Locale.ENGLISH};
        Locale[] pick = hasCyr(text) ? cyr : lat;
        for (Locale l : pick) {
            if (tts.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE) {
                tts.setLanguage(l);
                break;
            }
        }
        speaking = true;
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "murod");
    }

    // ======================= OVOZ: START/STOP buyruqlari va og'zaki savollar =======================
    private void toggleVoice() {
        if (voiceOn) {
            voiceOn = false;
            stopListening();
            refreshButtons();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Bu telefonda ovozni tanish xizmati yo'q (Google ilovasini o'rnating/yangilang)", Toast.LENGTH_LONG).show();
            return;
        }
        voiceOn = true;
        refreshButtons();
        if (speech == null) {
            speech = SpeechRecognizer.createSpeechRecognizer(this);
            speech.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                }

                @Override
                public void onBeginningOfSpeech() {
                }

                @Override
                public void onRmsChanged(float rmsdB) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                }

                @Override
                public void onError(int error) {
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        voiceOn = false;
                        refreshButtons();
                        return;
                    }
                    scheduleListen(error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1500 : 700);
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (list != null && !list.isEmpty()) {
                        handleVoice(list);
                    }
                    scheduleListen(500);
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });
        }
        scheduleListen(200);
    }

    private final Runnable listenRun = new Runnable() {
        @Override
        public void run() {
            if (!voiceOn || speech == null) {
                return;
            }
            if (speaking) {
                handler.postDelayed(this, 700);
                return;
            }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, VOICE_LANGS[langIdx]);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            try {
                speech.startListening(i);
            } catch (Exception e) {
                handler.postDelayed(this, 1500);
            }
        }
    };

    private void scheduleListen(long delay) {
        handler.removeCallbacks(listenRun);
        if (voiceOn) {
            handler.postDelayed(listenRun, delay);
        }
    }

    private void restartListening() {
        try {
            if (speech != null) {
                speech.cancel();
            }
        } catch (Exception e) {
            // e'tiborsiz
        }
        scheduleListen(300);
    }

    private void stopListening() {
        handler.removeCallbacks(listenRun);
        try {
            if (speech != null) {
                speech.cancel();
            }
        } catch (Exception e) {
            // e'tiborsiz
        }
    }

    private static boolean hasWord(List<String> alts, String[] words, int maxWords) {
        for (String a : alts) {
            String low = a.toLowerCase().replace("'", "").replace("‘", "").replace("’", "").replace("ʻ", "").trim();
            String[] parts = low.split("\\s+");
            if (parts.length > maxWords) {
                continue;
            }
            for (String p : parts) {
                for (String w : words) {
                    if (p.equals(w)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void handleVoice(List<String> alts) {
        final String[] startW = {"start", "старт", "стар", "boshla", "boshlash", "boshlang", "бошла", "ishga"};
        final String[] stopW = {"stop", "стоп", "toxta", "toxtat", "toxtating", "tugat", "тухта", "остановись"};
        final String[] wrongW = {"xato", "notogri", "xato!", "хато", "неверно", "неправильно", "wrong"};
        if (hasWord(alts, startW, 3)) {
            startAll();
            say("Boshladim");
            return;
        }
        if (hasWord(alts, stopW, 3)) {
            stopAll();
            say("To'xtadim");
            return;
        }
        if (hasWord(alts, wrongW, 3)) {
            markLastWrong();
            return;
        }
        answerVoice(alts.get(0));
    }

    private void answerVoice(final String text) {
        Toast.makeText(this, "Savol: " + text, Toast.LENGTH_SHORT).show();
        engineCall("__engine.answerQuestion(" + JSONObject.quote(text) + ")", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                JSONObject o = statusOf(v);
                if (o != null && "ok".equals(o.optString("status"))) {
                    lastKey = o.optString("key");
                    lastQ = o.optString("q");
                    lastA = o.optString("a");
                    Toast.makeText(MainActivity.this, "Javob: " + lastA, Toast.LENGTH_LONG).show();
                    say(lastA);
                } else {
                    askAiVoice(text);
                }
            }
        });
    }

    // bazada yo'q savol: bepul AI taxmini (internet bo'lsa); hisobotga yoziladi
    private void askAiVoice(final String text) {
        if (engBridge != null) {
            try {
                JSONObject o = new JSONObject();
                o.put("q", text);
                o.put("opts", new JSONArray());
                engBridge.rep("unknown", "voice" + nk(text), o.toString());
            } catch (Exception e) {
                // e'tiborsiz
            }
        }
        if (!aiOn) {
            say("Bazada bu savol yo'q");
            return;
        }
        final String prompt = "Elektr qurilmalarini ishlatishda xavfsizlik texnikasi qoidalari (O'zbekiston) bo'yicha qisqa va aniq javob bering (bitta jumla). Savol: " + text;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String res = "";
                try {
                    res = MurodBridge.fetchAi(prompt, false);
                } catch (Exception e) {
                    res = "";
                }
                final String ans = res.length() > 300 ? res.substring(0, 300) : res;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (ans.length() == 0) {
                            say("Bazada bu savol yo'q, AI ham javob bermadi");
                        } else {
                            lastKey = "voice" + nk(text);
                            lastQ = text;
                            lastA = ans;
                            Toast.makeText(MainActivity.this, "AI taxmin: " + ans, Toast.LENGTH_LONG).show();
                            say(ans);
                        }
                    }
                });
            }
        }).start();
    }

    // "xato" deyilsa: oxirgi aytilgan javob bazadan o'chiriladi va xatolar hisobotiga yoziladi
    private void markLastWrong() {
        if (lastKey.length() == 0 || engBridge == null) {
            say("Avval savol bering");
            return;
        }
        try {
            engBridge.putRemoved(lastKey);
            JSONObject o = new JSONObject();
            o.put("q", lastQ);
            o.put("ours", lastA);
            o.put("correct", "");
            o.put("how", "ovoz/kamera");
            engBridge.rep("wrong", lastKey, o.toString());
            engineCall("__engine.rebuild()", null);
            say("Xato deb belgiladim, esladim");
        } catch (Exception e) {
            // e'tiborsiz
        }
    }

    // ======================= KAMERA: boshqa telefondagi testni o'qish =======================
    private FrameLayout camLayer;
    private PreviewView previewView;
    private HighlightView highlight;
    private TextView camResult;
    private ProcessCameraProvider camProvider;
    private TextRecognizer recognizer;
    private boolean camActive = false;
    private boolean ocrBusy = false;
    private final CamOwner camOwner = new CamOwner();

    static class CamOwner implements LifecycleOwner {
        private final LifecycleRegistry reg = new LifecycleRegistry(this);

        CamOwner() {
            reg.setCurrentState(Lifecycle.State.STARTED);
        }

        @Override
        public Lifecycle getLifecycle() {
            return reg;
        }
    }

    static class HighlightView extends View {
        private final Paint paint = new Paint();
        private float[] box = null;

        HighlightView(Context c) {
            super(c);
            paint.setColor(0xFF22C55E);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(8f);
        }

        void setBox(float[] b) {
            box = b;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (box != null) {
                canvas.drawRect(box[0] - 6f, box[1] - 6f, box[2] + 6f, box[3] + 6f, paint);
            }
        }
    }

    private void setupCameraLayer(FrameLayout host) {
        camLayer = new FrameLayout(this);
        camLayer.setBackgroundColor(Color.BLACK);
        previewView = new PreviewView(this);
        camLayer.addView(previewView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        highlight = new HighlightView(this);
        camLayer.addView(highlight, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        camResult = new TextView(this);
        camResult.setTextColor(Color.WHITE);
        camResult.setTextSize(16);
        camResult.setBackgroundColor(0xDD0F1B27);
        camResult.setPadding(dp(12), dp(8), dp(12), dp(8));
        camResult.setText("Telefonni boshqa telefondagi test savoliga qarating. Savol va variantlar to'liq ko'rinsin.");
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.gravity = Gravity.BOTTOM;
        camLayer.addView(camResult, rl);
        Button close = mkBtn("✕ Yopish", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeCamera();
            }
        });
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        cl.gravity = Gravity.TOP | Gravity.RIGHT;
        camLayer.addView(close, cl);
        Button wrong = mkBtn("Xato!", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                markLastWrong();
            }
        });
        wrong.setBackgroundColor(0xFFB3261E);
        FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        wl.gravity = Gravity.TOP | Gravity.LEFT;
        camLayer.addView(wrong, wl);
        camLayer.setVisibility(View.GONE);
        host.addView(camLayer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void openCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
            return;
        }
        camLayer.setVisibility(View.VISIBLE);
        if (recognizer == null) {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        }
        final ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(new Runnable() {
            @Override
            public void run() {
                try {
                    camProvider = f.get();
                    Preview pv = new Preview.Builder().build();
                    pv.setSurfaceProvider(previewView.getSurfaceProvider());
                    camProvider.unbindAll();
                    camProvider.bindToLifecycle(camOwner, CameraSelector.DEFAULT_BACK_CAMERA, pv);
                    camActive = true;
                    handler.removeCallbacks(ocrLoop);
                    handler.postDelayed(ocrLoop, 1500);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Kamerani ochib bo'lmadi: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    camLayer.setVisibility(View.GONE);
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void closeCamera() {
        camActive = false;
        handler.removeCallbacks(ocrLoop);
        try {
            if (camProvider != null) {
                camProvider.unbindAll();
            }
        } catch (Exception e) {
            // e'tiborsiz
        }
        highlight.setBox(null);
        camLayer.setVisibility(View.GONE);
    }

    private final Runnable ocrLoop = new Runnable() {
        @Override
        public void run() {
            if (!camActive) {
                return;
            }
            if (!ocrBusy && engineReady) {
                Bitmap bmp = previewView.getBitmap();
                if (bmp != null) {
                    recognize(bmp);
                }
            }
            handler.postDelayed(this, 1300);
        }
    };

    private void recognize(Bitmap bmp) {
        ocrBusy = true;
        InputImage img = InputImage.fromBitmap(bmp, 0);
        recognizer.process(img)
                .addOnSuccessListener(new OnSuccessListener<Text>() {
                    @Override
                    public void onSuccess(Text t) {
                        handleOcr(t);
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(Exception e) {
                        ocrBusy = false;
                    }
                });
    }

    private void handleOcr(Text t) {
        JSONArray arr = new JSONArray();
        try {
            for (Text.TextBlock b : t.getTextBlocks()) {
                for (Text.Line l : b.getLines()) {
                    Rect r = l.getBoundingBox();
                    if (r == null) {
                        continue;
                    }
                    JSONObject o = new JSONObject();
                    o.put("t", l.getText());
                    o.put("l", r.left);
                    o.put("tp", r.top);
                    o.put("r", r.right);
                    o.put("b", r.bottom);
                    arr.put(o);
                }
            }
        } catch (Exception e) {
            ocrBusy = false;
            return;
        }
        if (arr.length() < 3) {
            ocrBusy = false;
            return;
        }
        engine.evaluateJavascript("__engine.matchOCR(" + arr.toString() + ")", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                ocrBusy = false;
                JSONObject o = statusOf(v);
                if (o == null || !"ok".equals(o.optString("status"))) {
                    return;
                }
                String a = o.optString("a");
                lastKey = o.optString("key");
                lastQ = o.optString("q");
                camResult.setText("TO'G'RI JAVOB:\n" + a + "\n\nSavol: " + lastQ);
                JSONArray box = o.optJSONArray("box");
                if (box != null && box.length() == 4) {
                    try {
                        highlight.setBox(new float[]{(float) box.getDouble(0), (float) box.getDouble(1), (float) box.getDouble(2), (float) box.getDouble(3)});
                    } catch (Exception e) {
                        highlight.setBox(null);
                    }
                } else {
                    highlight.setBox(null);
                }
                if (!a.equals(lastSpoken)) {
                    lastSpoken = a;
                    lastA = a;
                    say(a);
                }
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQ_CAM) {
            if (ok) {
                openCamera();
            } else {
                Toast.makeText(this, "Kamera ruxsati berilmadi", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_MIC) {
            if (ok) {
                toggleVoice();
            } else {
                Toast.makeText(this, "Mikrofon ruxsati berilmadi", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ---------- umumiy START / STOP va sahifalarni avtomatik almashtirish ----------
    private void startAll() {
        runningAll = true;
        refreshRun();
        startKeepAlive(true);
        long now = System.currentTimeMillis();
        pageStart = now;
        for (int i = 0; i < lastChange.length; i++) {
            lastChange[i] = now;
            lastOk[i] = 0;
            okCnt[i] = 0;
        }
        quotaBase = new int[webs.size()];
        callAll("start()");
        handler.removeCallbacks(monitor);
        handler.postDelayed(monitor, 3000);
        Toast.makeText(this, "START: " + total() + " ta akkaunt, bir vaqtda " + webs.size() + " ta; har biri " + quota + " urinishdan keyin keyingi guruh", Toast.LENGTH_LONG).show();
    }

    private void startKeepAlive(boolean on) {
        try {
            Intent i = new Intent(this, KeepAliveService.class);
            if (on) {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1006);
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(i);
                } else {
                    startService(i);
                }
            } else {
                stopService(i);
            }
        } catch (Exception e) {
            // fon xizmati ishga tushmasa ham ilova ishlayveradi
        }
    }

    private void stopAll() {
        startKeepAlive(false);
        runningAll = false;
        refreshRun();
        runningAll = false;
        handler.removeCallbacks(monitor);
        callAll("stop()");
    }

    private final Runnable monitor = new Runnable() {
        @Override
        public void run() {
            if (!runningAll) {
                return;
            }
            checkPage();
            handler.postDelayed(this, 3000);
        }
    };

    private void checkPage() {
        long now = System.currentTimeMillis();
        boolean allDone = !webs.isEmpty();
        for (int i = 0; i < webs.size() && i < attempts.length; i++) {
            boolean quotaDone = attempts[i] >= quota;
            boolean stalled = (now - lastChange[i] > STALL_MS) && (now - pageStart > STALL_MS);
            if (!quotaDone && !stalled) {
                allDone = false;
            }
        }
        boolean timeUp = pageMinutes > 0 && now - pageStart > pageMinutes * 60000L;
        if (allDone || timeUp) {
            if (groups() <= 1) {
                // barcha akkauntlar bitta guruhda: hisobni yangilab, davom etamiz
                pageStart = now;
                for (int i = 0; i < attempts.length; i++) {
                    attempts[i] = 0;
                    lastChange[i] = now;
                }
            } else {
                group = (group + 1) % groups();
                page = 0;
                prefs.edit().putInt("group", group).apply();
                build();
                Toast.makeText(this, "Keyingi guruh: " + (group + 1) + "/" + groups(), Toast.LENGTH_SHORT).show();
            }
            return;
        }
        for (int i = 0; i < webs.size(); i++) {
            final int idx = i;
            final WebView w = webs.get(i);
            w.evaluateJavascript("window.__murodApi?window.__murodApi.status():'{}'", new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String v) {
                    JSONObject o = statusOf(v);
                    if (o == null || idx >= attempts.length || idx >= webs.size() || webs.get(idx) != w || !o.has("ok")) {
                        return;
                    }
                    int ok = o.optInt("ok");
                    int add = ok >= lastSeen[idx] ? ok - lastSeen[idx] : ok;   // sahifa qayta yuklansa hisob 0 dan boshlanadi
                    lastSeen[idx] = ok;
                    if (add > 0) {
                        attempts[idx] += add;
                        okCnt[idx] = attempts[idx];
                        lastChange[idx] = System.currentTimeMillis();
                    }
                }
            });
        }
    }

    private JSONObject statusOf(String v) {
        try {
            if (v == null || v.equals("null")) {
                return null;
            }
            String s = v;
            if (s.startsWith("\"")) {
                s = (String) new JSONTokener(s).nextValue();
            }
            return new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    private void diagnose() {
        final StringBuilder sb = new StringBuilder();
        final int n = webs.size();
        final int[] got = {0};
        if (n == 0) {
            Toast.makeText(this, "Oyna yo'q", Toast.LENGTH_SHORT).show();
            return;
        }
        for (int i = 0; i < n; i++) {
            final int g = accOf.get(i);
            final String wurl = webs.get(i).getUrl();
            webs.get(i).evaluateJavascript("window.__murodApi?window.__murodApi.status():'{}'", new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String v) {
                    JSONObject o = statusOf(v);
                    sb.append("#").append(g + 1).append(" [").append(wurl == null ? "-" : wurl).append("]: ");
                    if (o == null || o.length() == 0) {
                        sb.append("asosiy skript yo'q (kirish sahifasi, sayt yuklanmagan yoki internet yo'q)\n");
                    } else {
                        sb.append(o.optString("kind")).append(" | bosildi ").append(o.optInt("ok"))
                                .append(", noma'lum ").append(o.optInt("unk")).append(", xato ").append(o.optInt("wrong"))
                                .append("\n   ").append(o.optString("last")).append("\n");
                    }
                    got[0]++;
                    if (got[0] == n) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Tashxis (faol " + n + " ta akkaunt)")
                                .setMessage(sb.toString())
                                .setPositiveButton("OK", null)
                                .show();
                    }
                }
            });
        }
    }

    // ---------- sozlamalar ----------
    private void settingsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        TextView t1 = new TextView(this);
        t1.setText("Har bir akkaunt nechta urinishdan (to'g'ri yoki xato javob bosish) keyin keyingi guruhga o'tilsin:");
        final EditText e1 = new EditText(this);
        e1.setInputType(InputType.TYPE_CLASS_NUMBER);
        e1.setText(String.valueOf(quota));
        TextView t2 = new TextView(this);
        t2.setText("Bir guruh uchun vaqt chegarasi, daqiqa (0 = cheksiz):");
        final EditText e2 = new EditText(this);
        e2.setInputType(InputType.TYPE_CLASS_NUMBER);
        e2.setText(String.valueOf(pageMinutes));
        box.addView(t1);
        box.addView(e1);
        box.addView(t2);
        box.addView(e2);
        new AlertDialog.Builder(this)
                .setTitle("Sozlama")
                .setView(box)
                .setPositiveButton("Saqlash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            quota = Math.max(1, Integer.parseInt(e1.getText().toString().trim()));
                            pageMinutes = Math.max(0, Integer.parseInt(e2.getText().toString().trim()));
                            prefs.edit().putInt("quota", quota).putInt("pageMinutes", pageMinutes).apply();
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Raqam kiriting", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    // ---------- fayl tanlash: savol-javob bazasi (docx / json / html) va akkaunt ro'yxati ----------
    private void pickFile(int req) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(Intent.createChooser(intent, "Fayl tanlang"), req);
        } catch (Exception e) {
            Toast.makeText(this, "Fayl tanlab bo'lmadi", Toast.LENGTH_SHORT).show();
        }
    }

    private byte[] readAll(Uri uri) throws IOException {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("ochilmadi");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        return out.toByteArray();
    }

    static String nk(String s) {
        StringBuilder b = new StringBuilder();
        String low = s.toLowerCase();
        for (int i = 0; i < low.length(); i++) {
            char c = low.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                b.append(c);
            }
        }
        return b.toString();
    }

    static String unescapeXml(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }

    static List<String> docxParagraphs(byte[] data) throws IOException {
        List<String> out = new ArrayList<String>();
        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data));
        ZipEntry e;
        String xml = null;
        while ((e = zis.getNextEntry()) != null) {
            if (e.getName().equals("word/document.xml")) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = zis.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                }
                xml = bo.toString("UTF-8");
                break;
            }
        }
        zis.close();
        if (xml == null) {
            return out;
        }
        Pattern pt = Pattern.compile("<w:t(?: [^>]*)?>(.*?)</w:t>|<w:tab/>|<w:br/>", Pattern.DOTALL);
        String[] paras = xml.split("</w:p>");
        for (String p : paras) {
            StringBuilder sb = new StringBuilder();
            Matcher m = pt.matcher(p);
            while (m.find()) {
                if (m.group(1) != null) {
                    sb.append(m.group(1));
                } else {
                    sb.append(' ');
                }
            }
            out.add(unescapeXml(sb.toString()));
        }
        return out;
    }

    // docx: bo'sh bo'lmagan abzaclar ketma-ket: savol, javob (javob ikki qatorga bo'lingan bo'lsa birlashtiriladi)
    static List<String[]> pairParagraphs(List<String> paras) {
        List<String> nz = new ArrayList<String>();
        for (String p : paras) {
            String t = p.trim();
            if (t.length() > 0) {
                nz.add(t);
            }
        }
        List<String[]> out = new ArrayList<String[]>();
        int i = 0;
        while (i < nz.size()) {
            String q = nz.get(i++);
            StringBuilder a = new StringBuilder();
            if (i < nz.size()) {
                a.append(nz.get(i++));
            }
            while (i < nz.size() && !nz.get(i).endsWith("?") && (i + 1 >= nz.size() || nz.get(i + 1).endsWith("?"))) {
                a.append(' ').append(nz.get(i++));
            }
            if (a.length() > 0) {
                out.add(new String[]{q, a.toString()});
            }
        }
        return out;
    }

    static List<String[]> parseJsonPairs(String text) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        String s = text;
        Matcher m = Pattern.compile("<script[^>]*id=[\"']data[\"'][^>]*>([\\s\\S]*?)</script>", Pattern.CASE_INSENSITIVE).matcher(text);
        if (m.find()) {
            s = m.group(1);
        }
        s = s.trim();
        if (s.startsWith("[")) {
            JSONArray a = new JSONArray(s);
            for (int i = 0; i < a.length(); i++) {
                JSONArray r = a.optJSONArray(i);
                if (r != null) {
                    out.add(new String[]{r.optString(0), r.optString(1)});
                } else {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) {
                        out.add(new String[]{o.optString("q"), o.optString("a")});
                        if (o.optString("qk").length() > 0) {
                            out.add(new String[]{o.optString("qk"), o.optString("ak")});
                        }
                    }
                }
            }
        } else if (s.startsWith("{")) {
            JSONObject o = new JSONObject(s);
            String[] keys = {"L", "K"};
            for (String k : keys) {
                JSONArray arr = o.optJSONArray(k);
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONArray r = arr.optJSONArray(i);
                        if (r != null) {
                            out.add(new String[]{r.optString(0), r.optString(1)});
                        }
                    }
                }
            }
        }
        return out;
    }

    private void importDb(Uri uri) {
        try {
            byte[] data = readAll(uri);
            List<String[]> pairs;
            if (data.length > 3 && data[0] == 'P' && data[1] == 'K') {
                pairs = pairParagraphs(docxParagraphs(data));
            } else {
                pairs = parseJsonPairs(new String(data, "UTF-8"));
            }
            int added = addPairs(pairs);
            new AlertDialog.Builder(this)
                    .setTitle("Baza yangilandi")
                    .setMessage("Faylda " + pairs.size() + " ta savol-javob topildi, yangi qo'shildi: " + added + ". Oynalar bir necha soniyada yangilanadi.")
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Faylni o'qib bo'lmadi: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // yangi savol-javoblarni bazaga qo'shadi (takrorlarsiz); qo'shilganlar sonini qaytaradi
    private int addPairs(List<String[]> pairs) throws Exception {
        int added = 0;
        synchronized (LOCK) {
            JSONArray ex = new JSONArray(prefs.getString("extra", "[]"));
            Set<String> seen = new HashSet<String>();
            for (int i = 0; i < ex.length(); i++) {
                JSONArray r = (JSONArray) ex.get(i);
                seen.add(nk(r.optString(0)) + "|" + nk(r.optString(1)));
            }
            for (String[] p : pairs) {
                if (p[0].trim().length() == 0 || p[1].trim().length() == 0) {
                    continue;
                }
                String key = nk(p[0]) + "|" + nk(p[1]);
                if (seen.add(key)) {
                    JSONArray r = new JSONArray();
                    r.put(p[0].trim());
                    r.put(p[1].trim());
                    r.put("");
                    r.put("");
                    ex.put(r);
                    added++;
                }
            }
            prefs.edit().putString("extra", ex.toString()).apply();
        }
        return added;
    }

    private void bazaDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Bazaga savol-javob qo'shish")
                .setMessage("Fayl: .docx (savol va javob ketma-ket abzaslarda), .json yoki .html.\nQo'lda: har qatorda  savol | javob")
                .setPositiveButton("Fayldan", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pickFile(REQ_DB);
                    }
                })
                .setNeutralButton("Qo'lda yozish", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        manualDbDialog();
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    static List<String[]> parseManual(String text) {
        List<String[]> out = new ArrayList<String[]>();
        String[] lines = text.split("\\r?\\n");
        boolean piped = false;
        for (String l : lines) {
            if (l.contains("|")) {
                piped = true;
                break;
            }
        }
        if (piped) {
            for (String l : lines) {
                int i = l.indexOf('|');
                if (i > 0 && i < l.length() - 1) {
                    out.add(new String[]{l.substring(0, i).trim(), l.substring(i + 1).trim()});
                }
            }
            return out;
        }
        List<String> paras = new ArrayList<String>();
        for (String l : lines) {
            paras.add(l);
        }
        return pairParagraphs(paras);
    }

    private void manualDbDialog() {
        final EditText et = new EditText(this);
        et.setHint("Savol | to'g'ri javob\nSavol | to'g'ri javob\n(yoki savol va javob ketma-ket qatorlarda)");
        et.setMinLines(8);
        et.setGravity(Gravity.TOP);
        new AlertDialog.Builder(this)
                .setTitle("Qo'lda savol-javob qo'shish")
                .setView(et)
                .setPositiveButton("Qo'shish", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            List<String[]> pairs = parseManual(et.getText().toString());
                            int added = addPairs(pairs);
                            Toast.makeText(MainActivity.this, pairs.size() + " ta topildi, " + added + " ta yangi qo'shildi", Toast.LENGTH_LONG).show();
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Xato: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    // ---------- to'g'ri javoblar: har ishlangan savol va uning to'g'ri javobi (takrorsiz) ----------
    private String buildCorrect() {
        StringBuilder sb = new StringBuilder();
        try {
            JSONObject all;
            synchronized (LOCK) {
                all = new JSONObject(prefs.getString("rep_correct", "{}"));
            }
            sb.append("Ishlangan savollar: ").append(all.length()).append("\n\n");
            Iterator<String> it = all.keys();
            int n = 0;
            while (it.hasNext()) {
                JSONObject o = all.getJSONObject(it.next());
                n++;
                sb.append(n).append(". ").append(o.optString("q")).append("\n   ✔ ").append(o.optString("a")).append("\n\n");
            }
        } catch (Exception e) {
            sb.append("Xato: ").append(e.getMessage());
        }
        return sb.toString();
    }

    private int pendingUnknown() {
        try {
            JSONObject all;
            synchronized (LOCK) {
                all = new JSONObject(prefs.getString("rep_unknown", "{}"));
            }
            int n = 0;
            Iterator<String> it = all.keys();
            while (it.hasNext()) {
                if (all.getJSONObject(it.next()).optString("correct").length() == 0) {
                    n++;
                }
            }
            return n;
        } catch (Exception e) {
            return 0;
        }
    }

    private String buildUnknown() {
        StringBuilder open = new StringBuilder();
        StringBuilder done = new StringBuilder();
        int no = 0;
        int nd = 0;
        try {
            JSONObject all;
            synchronized (LOCK) {
                all = new JSONObject(prefs.getString("rep_unknown", "{}"));
            }
            Iterator<String> it = all.keys();
            while (it.hasNext()) {
                JSONObject o = all.getJSONObject(it.next());
                String c = o.optString("correct");
                JSONArray tr = o.optJSONArray("triedRaw");
                StringBuilder tried = new StringBuilder();
                if (tr != null) {
                    for (int k = 0; k < tr.length(); k++) {
                        tried.append("\n   ✖ taxmin: ").append(tr.optString(k));
                    }
                }
                if (c.length() == 0) {
                    no++;
                    open.append(no).append(". ").append(o.optString("q")).append(tried).append("\n\n");
                } else {
                    nd++;
                    done.append(nd).append(". ").append(o.optString("q")).append(tried).append("\n   ✔ to'g'ri: ").append(c).append("\n\n");
                }
            }
        } catch (Exception e) {
            return "Xato: " + e.getMessage();
        }
        return "=== HALI ANIQLANMAGAN (" + no + ") ===\n" + (no == 0 ? "(yo'q)\n\n" : open.toString())
                + "=== ANIQLANDI (" + nd + ") — to'g'ri javoblarga qo'shildi ===\n" + (nd == 0 ? "(yo'q)\n" : done.toString());
    }

    private void showUnknown() {
        final String text = buildUnknown();
        new AlertDialog.Builder(this)
                .setTitle("Aniqlanmagan javoblar")
                .setMessage(text)
                .setPositiveButton("Nusxalash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Aniqlanmagan", text));
                            Toast.makeText(MainActivity.this, "Nusxalandi", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Yopish", null)
                .show();
    }

    private void showCorrect() {
        final String text = buildCorrect();
        new AlertDialog.Builder(this)
                .setTitle("To'g'ri javoblar")
                .setMessage(text)
                .setPositiveButton("Nusxalash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("To'g'ri javoblar", text));
                            Toast.makeText(MainActivity.this, "Nusxalandi", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNeutralButton("Ulashish", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, text);
                        startActivity(Intent.createChooser(send, "To'g'ri javoblarni ulashish"));
                    }
                })
                .setNegativeButton("Yopish", null)
                .show();
    }

    private void importAccounts(Uri uri) {
        try {
            String text = new String(readAll(uri), "UTF-8");
            applyAccounts(parseAccounts(text));
        } catch (Exception e) {
            Toast.makeText(this, "Faylni o'qib bo'lmadi: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_WEB && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
            return;
        }
        if ((requestCode == REQ_DB || requestCode == REQ_ACC) && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (requestCode == REQ_DB) {
                importDb(data.getData());
            } else {
                importAccounts(data.getData());
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    // ---------- hisobot (doim yig'iladi, takrorlanmaydi) ----------
    static int repCount(String kind) {
        try {
            return new JSONObject(prefs.getString("rep_" + kind, "{}")).length();
        } catch (Exception e) {
            return 0;
        }
    }

    private void showReport() {
        final String text = buildReport();
        new AlertDialog.Builder(this)
                .setTitle("Hisobot")
                .setMessage(text)
                .setPositiveButton("Nusxalash", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Hisobot", text));
                            Toast.makeText(MainActivity.this, "Nusxalandi", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNeutralButton("Ulashish", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, text);
                        startActivity(Intent.createChooser(send, "Hisobotni ulashish"));
                    }
                })
                .setNegativeButton("Yopish", null)
                .show();
    }

    private String buildReport() {
        StringBuilder sb = new StringBuilder();
        try {
            JSONObject unk;
            JSONObject wrong;
            JSONObject ai;
            JSONObject lf;
            int learned;
            int removed;
            synchronized (LOCK) {
                unk = new JSONObject(prefs.getString("rep_unknown", "{}"));
                wrong = new JSONObject(prefs.getString("rep_wrong", "{}"));
                ai = new JSONObject(prefs.getString("rep_ai", "{}"));
                lf = new JSONObject(prefs.getString("rep_loginfail", "{}"));
                learned = new JSONObject(prefs.getString("learned", "{}")).length();
                removed = new JSONArray(prefs.getString("removed", "[]")).length();
            }
            int aiOkN = 0;
            int aiBadN = 0;
            Iterator<String> it0 = ai.keys();
            while (it0.hasNext()) {
                if (ai.getJSONObject(it0.next()).optBoolean("ok")) {
                    aiOkN++;
                } else {
                    aiBadN++;
                }
            }
            sb.append("Bazada yo'q savollar: ").append(unk.length()).append("\n");
            sb.append("Xato javoblar (bazadan o'chirilgan): ").append(wrong.length()).append("\n");
            sb.append("Yodlangan to'g'ri javoblar: ").append(learned).append("\n");
            sb.append("Bazadan o'chirilgan savollar: ").append(removed).append("\n");
            sb.append("AI taxminlari: to'g'ri ").append(aiOkN).append(", xato ").append(aiBadN).append("\n");
            sb.append("Login o'tmagan akkauntlar: ").append(lf.length()).append("\n\n");

            sb.append("=== XATO JAVOBLAR ===\n");
            Iterator<String> it = wrong.keys();
            while (it.hasNext()) {
                JSONObject o = wrong.getJSONObject(it.next());
                sb.append("• ").append(o.optString("q")).append("\n   Bizniki (xato): ").append(o.optString("ours"))
                        .append("\n   TO'G'RI: ").append(o.optString("correct")).append("\n");
            }
            sb.append("\n=== BAZADA YO'Q SAVOLLAR ===\n");
            it = unk.keys();
            while (it.hasNext()) {
                JSONObject o = unk.getJSONObject(it.next());
                sb.append("• ").append(o.optString("q")).append("\n");
                JSONArray opts = o.optJSONArray("opts");
                if (opts != null) {
                    for (int k = 0; k < opts.length(); k++) {
                        sb.append("   ").append(k + 1).append(") ").append(opts.optString(k)).append("\n");
                    }
                }
                if (o.optString("correct").length() > 0) {
                    sb.append("   TO'G'RI JAVOB: ").append(o.optString("correct")).append("\n");
                } else {
                    sb.append("   (to'g'ri javob hali aniqlanmagan)\n");
                }
            }
            sb.append("\n=== AI JAVOBLARI ===\n");
            it = ai.keys();
            while (it.hasNext()) {
                JSONObject o = ai.getJSONObject(it.next());
                sb.append(o.optBoolean("ok") ? "✔ " : "✖ ").append(o.optString("q")).append("\n   AI: ")
                        .append(o.optString("ai")).append("\n   TO'G'RI: ").append(o.optString("correct")).append("\n");
            }
            sb.append("\n=== LOGIN O'TMAGAN AKKAUNTLAR ===\n");
            it = lf.keys();
            while (it.hasNext()) {
                JSONObject o = lf.getJSONObject(it.next());
                sb.append("• #").append(o.optString("acc")).append(" ").append(o.optString("login")).append("\n");
            }
        } catch (Exception e) {
            sb.append("Xato: ").append(e.getMessage());
        }
        return sb.toString();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && focused >= 0) {
            focused = -1;
            layoutCells();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(monitor);
        handler.removeCallbacks(uiTick);
        handler.removeCallbacks(ocrLoop);
        handler.removeCallbacks(listenRun);
        try {
            if (speech != null) {
                speech.destroy();
            }
            if (tts != null) {
                tts.shutdown();
            }
        } catch (Exception e) {
            // e'tiborsiz
        }
        for (WebView w : webs) {
            try {
                w.destroy();
            } catch (Exception e) {
                // e'tiborsiz
            }
        }
        super.onDestroy();
    }

    // ---------- JavaScript <-> ilova ko'prigi (faqat sayt sahifasi uchun) ----------
    static class MurodBridge {
        private final WebView web;
        private final String[] cred;
        volatile boolean trusted = false;
        volatile boolean loginOk = false;
        volatile boolean fromHost = false;

        MurodBridge(WebView w, String[] c) {
            web = w;
            cred = c;
        }

        @JavascriptInterface
        public String getCred() {
            if (!loginOk || cred == null || cred[0].length() == 0) {
                return "";
            }
            try {
                JSONObject o = new JSONObject();
                o.put("u", cred[0]);
                o.put("p", cred[1]);
                return o.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public String getRep(String kind) {
            if (!trusted || kind == null) {
                return "{}";
            }
            synchronized (LOCK) {
                return prefs.getString("rep_" + kind, "{}");
            }
        }

        @JavascriptInterface
        public String getExtra() {
            if (!trusted) {
                return "[]";
            }
            synchronized (LOCK) {
                return prefs.getString("extra", "[]");
            }
        }

        @JavascriptInterface
        public String getRemoved() {
            if (!trusted) {
                return "[]";
            }
            synchronized (LOCK) {
                return prefs.getString("removed", "[]");
            }
        }

        @JavascriptInterface
        public void putRemoved(String key) {
            if (!trusted || key == null || key.length() == 0) {
                return;
            }
            try {
                synchronized (LOCK) {
                    JSONArray a = new JSONArray(prefs.getString("removed", "[]"));
                    for (int i = 0; i < a.length(); i++) {
                        if (key.equals(a.optString(i))) {
                            return;
                        }
                    }
                    a.put(key);
                    prefs.edit().putString("removed", a.toString()).apply();
                }
            } catch (Exception e) {
                // e'tiborsiz
            }
        }

        @JavascriptInterface
        public String getLearned() {
            if (!trusted) {
                return "[]";
            }
            try {
                synchronized (LOCK) {
                    JSONObject o = new JSONObject(prefs.getString("learned", "{}"));
                    JSONArray arr = new JSONArray();
                    Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        arr.put(o.getJSONArray(it.next()));
                    }
                    return arr.toString();
                }
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public void putLearned(String key, String entryJson) {
            if (!trusted) {
                return;
            }
            try {
                synchronized (LOCK) {
                    JSONObject o = new JSONObject(prefs.getString("learned", "{}"));
                    o.remove(key);
                    o.put(key, new JSONArray(entryJson));
                    prefs.edit().putString("learned", o.toString()).apply();
                }
            } catch (Exception e) {
                // e'tiborsiz
            }
        }

        // hisobot yozuvi: bitta savol = bitta yozuv (kalit bo'yicha), takrorlanmaydi
        @JavascriptInterface
        public void rep(String kind, String key, String json) {
            if (kind == null || key == null || key.length() == 0) {
                return;
            }
            if (!trusted && !(loginOk && "loginfail".equals(kind))) {
                return;
            }
            try {
                synchronized (LOCK) {
                    String name = "rep_" + kind;
                    JSONObject all = new JSONObject(prefs.getString(name, "{}"));
                    JSONObject neu = new JSONObject(json);
                    JSONObject cur = all.optJSONObject(key);
                    if (cur == null) {
                        cur = neu;
                    } else {
                        Iterator<String> it = neu.keys();
                        while (it.hasNext()) {
                            String k = it.next();
                            cur.put(k, neu.get(k));
                        }
                    }
                    all.put(key, cur);
                    prefs.edit().putString(name, all.toString()).apply();
                }
            } catch (Exception e) {
                // e'tiborsiz
            }
        }

        // bepul AI (kalitsiz): bir vaqtda faqat bitta so'rov; band bo'lsa false qaytaradi (oyna o'tkazib yuboradi)
        @JavascriptInterface
        public boolean ask(final int id, final String prompt) {
            if (!trusted) {
                return false;
            }
            synchronized (LOCK) {
                long now = System.currentTimeMillis();
                if (aiBusy || now - lastAiAt < 4000) {
                    return false;
                }
                aiBusy = true;
                lastAiAt = now;
            }
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String res = "";
                    try {
                        res = fetchAi(prompt, true);
                    } catch (Exception e) {
                        res = "";
                    }
                    synchronized (LOCK) {
                        aiBusy = false;
                    }
                    final String js = "window.__murodAI&&window.__murodAI(" + id + "," + JSONObject.quote(res) + ")";
                    web.post(new Runnable() {
                        @Override
                        public void run() {
                            web.evaluateJavascript(js, null);
                        }
                    });
                }
            }).start();
            return true;
        }

        private static String fetchAi(String prompt, boolean needDigit) throws Exception {
            String[] models = {"openai", "mistral"};
            String enc = URLEncoder.encode(prompt, "UTF-8").replace("+", "%20");
            for (String m : models) {
                HttpURLConnection c = null;
                try {
                    URL u = new URL("https://text.pollinations.ai/" + enc + "?model=" + m);
                    c = (HttpURLConnection) u.openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(20000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0");
                    if (c.getResponseCode() == 200) {
                        BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null && sb.length() < 4000) {
                            sb.append(line).append("\n");
                        }
                        br.close();
                        String body = sb.toString().trim();
                        if (body.length() > 0 && (!needDigit || body.matches("(?s).*[1-9].*"))) {
                            return body;
                        }
                    }
                } catch (Exception e) {
                    // keyingi modelga o'tamiz
                } finally {
                    if (c != null) {
                        c.disconnect();
                    }
                }
            }
            return "";
        }
    }
}
